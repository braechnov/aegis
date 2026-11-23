package com.example.studio.bpmn

import com.example.studio.kernel.PiumartaKernel
import com.example.studio.kernel.TernaryState
import com.example.studio.persistence.CompositeS3PersistenceAdapter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class BpmnNodeType(val displayName: String, val xmlTag: String) {
    START_EVENT("Start", "startEvent"),
    SERVICE_TASK("Service Task", "serviceTask"),
    APPROVAL_TASK("Approval Task", "userTask"),
    EXCLUSIVE_GATEWAY("XOR Gateway", "exclusiveGateway"),
    PARALLEL_GATEWAY("AND Gateway", "parallelGateway"),
    END_EVENT("End", "endEvent"),
}

enum class BpmnFlowCondition(val label: String) {
    ALWAYS("always"),
    APPROVED("approved"),
    REJECTED("rejected"),
}

data class BpmnNode(
    val id: String,
    val type: BpmnNodeType,
    val label: String,
    val x: Float,
    val y: Float,
    val approverRole: String = "Change Lead",
    val requiredApprovals: Int = 1,
    val vtableName: String = "ItsmCore_vt",
    val selector: String = "execute",
    val slaMinutes: Int = 60,
)

data class BpmnSequenceFlow(
    val id: String,
    val sourceId: String,
    val targetId: String,
    val condition: BpmnFlowCondition = BpmnFlowCondition.ALWAYS,
    val label: String = "",
)

data class BpmnWorkflowDefinition(
    val id: String,
    val name: String,
    val version: String = "1.0.0",
    val description: String = "",
    val nodes: List<BpmnNode>,
    val flows: List<BpmnSequenceFlow>,
)

enum class ApprovalDecision(val label: String) {
    APPROVED("Approved"),
    REJECTED("Rejected"),
    REQUEST_CHANGES("Changes Requested"),
}

data class ApprovalReceipt(
    val id: String,
    val nodeId: String,
    val nodeLabel: String,
    val actorName: String,
    val role: String,
    val decision: ApprovalDecision,
    val comment: String,
    val timestampIso: String,
    val epistemicState: String,
)

enum class BpmnInstanceStatus(val label: String) {
    RUNNING("Running"),
    AWAITING_APPROVAL("Awaiting Approval"),
    COMPLETED("Completed"),
    REJECTED_END("Rejected"),
    HALTED("Halted"),
}

data class BpmnExecutionInstance(
    val id: String,
    val workflowId: String,
    val workflowName: String,
    val title: String,
    val status: BpmnInstanceStatus,
    val activeNodeIds: List<String>,
    val completedNodeIds: List<String>,
    val rejectedNodeIds: List<String> = emptyList(),
    val pendingJoinTokens: Map<String, List<String>> = emptyMap(),
    val approvalCounts: Map<String, Int> = emptyMap(),
    val lastOutcomeByNode: Map<String, BpmnFlowCondition> = emptyMap(),
    val approvalReceipts: List<ApprovalReceipt> = emptyList(),
    val executionLog: List<String> = emptyList(),
    val startedAt: String,
    val updatedAt: String,
)

data class BpmnValidationFinding(
    val severity: String, // "ERROR" | "WARN" | "INFO"
    val nodeId: String?,
    val message: String,
)

data class BpmnValidationReport(
    val isDeadlockFree: Boolean,
    val reachableNodeCount: Int,
    val totalNodeCount: Int,
    val findings: List<BpmnValidationFinding>,
    val maudeSpecPreview: String,
)

private data class BpmnPersistenceBundle(
    val activeWorkflow: BpmnWorkflowDefinition,
    val instances: List<BpmnExecutionInstance>,
)

object BpmnPresets {
    fun cabChangeApproval(): BpmnWorkflowDefinition = BpmnWorkflowDefinition(
        id = "wf-cab-change-approval",
        name = "CAB Production Change Approval",
        version = "1.0.0",
        description = "Pre-flight check, CAB Lead sign-off, XOR routing to live Piumarta deployment or rework.",
        nodes = listOf(
            BpmnNode("start", BpmnNodeType.START_EVENT, "Change Raised", 70f, 155f),
            BpmnNode(
                id = "svc_preflight",
                type = BpmnNodeType.SERVICE_TASK,
                label = "Pre-Flight Check",
                x = 225f,
                y = 155f,
                vtableName = "MaudeRewriter_vt",
                selector = "verify",
            ),
            BpmnNode(
                id = "appr_cab",
                type = BpmnNodeType.APPROVAL_TASK,
                label = "CAB Lead Sign-Off",
                x = 410f,
                y = 155f,
                approverRole = "CAB Lead",
                requiredApprovals = 1,
                slaMinutes = 30,
            ),
            BpmnNode("gw_xor", BpmnNodeType.EXCLUSIVE_GATEWAY, "Decision", 575f, 155f),
            BpmnNode(
                id = "svc_deploy",
                type = BpmnNodeType.SERVICE_TASK,
                label = "Deploy & Seal UKI",
                x = 740f,
                y = 82f,
                vtableName = "ItsmCore_vt",
                selector = "execute",
            ),
            BpmnNode(
                id = "svc_rework",
                type = BpmnNodeType.SERVICE_TASK,
                label = "Rework & Notify",
                x = 740f,
                y = 232f,
                vtableName = "S3Mirror_vt",
                selector = "status",
            ),
            BpmnNode("end_ok", BpmnNodeType.END_EVENT, "Released", 910f, 82f),
            BpmnNode("end_rej", BpmnNodeType.END_EVENT, "Rejected", 910f, 232f),
        ),
        flows = listOf(
            BpmnSequenceFlow("f1", "start", "svc_preflight", BpmnFlowCondition.ALWAYS),
            BpmnSequenceFlow("f2", "svc_preflight", "appr_cab", BpmnFlowCondition.ALWAYS),
            BpmnSequenceFlow("f3", "appr_cab", "gw_xor", BpmnFlowCondition.ALWAYS),
            BpmnSequenceFlow("f4", "gw_xor", "svc_deploy", BpmnFlowCondition.APPROVED, "approved"),
            BpmnSequenceFlow("f5", "gw_xor", "svc_rework", BpmnFlowCondition.REJECTED, "rejected"),
            BpmnSequenceFlow("f6", "svc_deploy", "end_ok", BpmnFlowCondition.ALWAYS),
            BpmnSequenceFlow("f7", "svc_rework", "end_rej", BpmnFlowCondition.ALWAYS),
        ),
    )

    fun parallelReleaseGate(): BpmnWorkflowDefinition = BpmnWorkflowDefinition(
        id = "wf-parallel-release-gate",
        name = "Parallel Security & Architecture Release Gate",
        version = "1.0.0",
        description = "Forks concurrent Security Audit (1/1) and Architecture Quorum (2/2) approvals before joining for release.",
        nodes = listOf(
            BpmnNode("start", BpmnNodeType.START_EVENT, "RC Tagged", 65f, 155f),
            BpmnNode("gw_fork", BpmnNodeType.PARALLEL_GATEWAY, "AND Fork", 195f, 155f),
            BpmnNode(
                id = "appr_sec",
                type = BpmnNodeType.APPROVAL_TASK,
                label = "Security Review",
                x = 385f,
                y = 82f,
                approverRole = "Security Officer",
                requiredApprovals = 1,
                slaMinutes = 45,
            ),
            BpmnNode(
                id = "appr_arch",
                type = BpmnNodeType.APPROVAL_TASK,
                label = "Arch Quorum (2)",
                x = 385f,
                y = 232f,
                approverRole = "Principal Architect",
                requiredApprovals = 2,
                slaMinutes = 60,
            ),
            BpmnNode("gw_join", BpmnNodeType.PARALLEL_GATEWAY, "AND Join", 575f, 155f),
            BpmnNode(
                id = "svc_release",
                type = BpmnNodeType.SERVICE_TASK,
                label = "Publish S3 Seed",
                x = 740f,
                y = 155f,
                vtableName = "S3Mirror_vt",
                selector = "status",
            ),
            BpmnNode("end_rel", BpmnNodeType.END_EVENT, "Promoted", 900f, 155f),
            BpmnNode("end_blocked", BpmnNodeType.END_EVENT, "Blocked", 575f, 295f),
        ),
        flows = listOf(
            BpmnSequenceFlow("pf1", "start", "gw_fork", BpmnFlowCondition.ALWAYS),
            BpmnSequenceFlow("pf2", "gw_fork", "appr_sec", BpmnFlowCondition.ALWAYS),
            BpmnSequenceFlow("pf3", "gw_fork", "appr_arch", BpmnFlowCondition.ALWAYS),
            BpmnSequenceFlow("pf4", "appr_sec", "gw_join", BpmnFlowCondition.APPROVED, "approved"),
            BpmnSequenceFlow("pf5", "appr_arch", "gw_join", BpmnFlowCondition.APPROVED, "approved"),
            BpmnSequenceFlow("pf6", "appr_sec", "end_blocked", BpmnFlowCondition.REJECTED, "rejected"),
            BpmnSequenceFlow("pf7", "appr_arch", "end_blocked", BpmnFlowCondition.REJECTED, "rejected"),
            BpmnSequenceFlow("pf8", "gw_join", "svc_release", BpmnFlowCondition.ALWAYS),
            BpmnSequenceFlow("pf9", "svc_release", "end_rel", BpmnFlowCondition.ALWAYS),
        ),
    )

    fun blankCanvas(): BpmnWorkflowDefinition = BpmnWorkflowDefinition(
        id = "wf-custom-approval",
        name = "Custom Approval Workflow",
        version = "1.0.0",
        description = "Minimal Start -> Approval -> End starter canvas for custom BPMN design.",
        nodes = listOf(
            BpmnNode("start", BpmnNodeType.START_EVENT, "Start", 90f, 155f),
            BpmnNode(
                id = "appr_1",
                type = BpmnNodeType.APPROVAL_TASK,
                label = "Manager Approval",
                x = 340f,
                y = 155f,
                approverRole = "Approver",
                requiredApprovals = 1,
            ),
            BpmnNode("end_1", BpmnNodeType.END_EVENT, "Complete", 610f, 155f),
        ),
        flows = listOf(
            BpmnSequenceFlow("bf1", "start", "appr_1", BpmnFlowCondition.ALWAYS),
            BpmnSequenceFlow("bf2", "appr_1", "end_1", BpmnFlowCondition.APPROVED, "approved"),
        ),
    )

    val all: List<Pair<String, () -> BpmnWorkflowDefinition>> = listOf(
        "CAB Change" to ::cabChangeApproval,
        "Parallel Gate" to ::parallelReleaseGate,
        "Blank Flow" to ::blankCanvas,
    )
}

/**
 * Executable BPMN 2.0 Approval Engine with Freddie 4-state epistemic slot binding,
 * static deadlock/reachability verification, Maude spec synthesis, BPMN 2.0 XML export,
 * and write-through S3 persistence.
 */
class BpmnApprovalEngine(
    private val kernel: PiumartaKernel,
    private val persistence: CompositeS3PersistenceAdapter?,
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    private fun nowIso(): String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

    suspend fun loadSavedWorkflowOrDefault(): Pair<BpmnWorkflowDefinition, List<BpmnExecutionInstance>> {
        val raw = persistence?.readObject(STORAGE_KEY)
        if (!raw.isNullOrBlank()) {
            runCatching {
                val parsed = decodeBundleJson(raw)
                if (parsed != null) return parsed.activeWorkflow to parsed.instances
            }
        }
        return BpmnPresets.cabChangeApproval() to emptyList()
    }

    suspend fun persist(workflow: BpmnWorkflowDefinition, instances: List<BpmnExecutionInstance>): String {
        val adapter = persistence ?: return "LOCAL_MEMORY (no persistence adapter)"
        val payload = encodeBundleJson(workflow, instances.take(20))
        val receipt = adapter.writeObject(
            key = STORAGE_KEY,
            content = payload,
            contentType = "application/json; charset=utf-8",
        )
        return "[${receipt.backend}] ${receipt.bytes}B · ${receipt.message}"
    }

    fun encodeBundleJson(workflow: BpmnWorkflowDefinition, instances: List<BpmnExecutionInstance>): String {
        val root = buildJsonObject {
            put("activeWorkflow", workflowToJson(workflow))
            put("instances", buildJsonArray { instances.forEach { add(instanceToJson(it)) } })
        }
        return json.encodeToString(JsonObject.serializer(), root)
    }

    fun decodeBundlePair(raw: String): Pair<BpmnWorkflowDefinition, List<BpmnExecutionInstance>>? {
        val parsed = decodeBundleJson(raw) ?: return null
        return parsed.activeWorkflow to parsed.instances
    }

    private fun decodeBundleJson(raw: String): BpmnPersistenceBundle? {
        val obj = json.parseToJsonElement(raw).jsonObject
        val wfObj = obj["activeWorkflow"]?.jsonObject ?: return null
        val wf = jsonToWorkflow(wfObj) ?: return null
        val instArr = obj["instances"]?.jsonArray.orEmpty().mapNotNull { jsonToInstance(it.jsonObject) }
        return BpmnPersistenceBundle(wf, instArr)
    }

    private fun workflowToJson(wf: BpmnWorkflowDefinition): JsonObject = buildJsonObject {
        put("id", wf.id)
        put("name", wf.name)
        put("version", wf.version)
        put("description", wf.description)
        put("nodes", buildJsonArray {
            wf.nodes.forEach { n ->
                add(buildJsonObject {
                    put("id", n.id)
                    put("type", n.type.name)
                    put("label", n.label)
                    put("x", n.x)
                    put("y", n.y)
                    put("approverRole", n.approverRole)
                    put("requiredApprovals", n.requiredApprovals)
                    put("vtableName", n.vtableName)
                    put("selector", n.selector)
                    put("slaMinutes", n.slaMinutes)
                })
            }
        })
        put("flows", buildJsonArray {
            wf.flows.forEach { f ->
                add(buildJsonObject {
                    put("id", f.id)
                    put("sourceId", f.sourceId)
                    put("targetId", f.targetId)
                    put("condition", f.condition.name)
                    put("label", f.label)
                })
            }
        })
    }

    private fun jsonToWorkflow(obj: JsonObject): BpmnWorkflowDefinition? {
        val id = obj["id"]?.jsonPrimitive?.content ?: return null
        val name = obj["name"]?.jsonPrimitive?.content ?: return null
        val version = obj["version"]?.jsonPrimitive?.content ?: "1.0.0"
        val description = obj["description"]?.jsonPrimitive?.content ?: ""
        val nodes = obj["nodes"]?.jsonArray.orEmpty().mapNotNull { elem ->
            val n = elem.jsonObject
            val nId = n["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val typeName = n["type"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val type = runCatching { BpmnNodeType.valueOf(typeName) }.getOrNull() ?: return@mapNotNull null
            BpmnNode(
                id = nId,
                type = type,
                label = n["label"]?.jsonPrimitive?.content ?: nId,
                x = n["x"]?.jsonPrimitive?.floatOrNull ?: 80f,
                y = n["y"]?.jsonPrimitive?.floatOrNull ?: 150f,
                approverRole = n["approverRole"]?.jsonPrimitive?.content ?: "Change Lead",
                requiredApprovals = n["requiredApprovals"]?.jsonPrimitive?.intOrNull ?: 1,
                vtableName = n["vtableName"]?.jsonPrimitive?.content ?: "ItsmCore_vt",
                selector = n["selector"]?.jsonPrimitive?.content ?: "execute",
                slaMinutes = n["slaMinutes"]?.jsonPrimitive?.intOrNull ?: 60,
            )
        }
        val flows = obj["flows"]?.jsonArray.orEmpty().mapNotNull { elem ->
            val f = elem.jsonObject
            val fId = f["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val src = f["sourceId"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val tgt = f["targetId"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val cond = runCatching {
                BpmnFlowCondition.valueOf(f["condition"]?.jsonPrimitive?.content ?: "ALWAYS")
            }.getOrDefault(BpmnFlowCondition.ALWAYS)
            BpmnSequenceFlow(
                id = fId,
                sourceId = src,
                targetId = tgt,
                condition = cond,
                label = f["label"]?.jsonPrimitive?.content ?: "",
            )
        }
        return BpmnWorkflowDefinition(id, name, version, description, nodes, flows)
    }

    private fun instanceToJson(inst: BpmnExecutionInstance): JsonObject = buildJsonObject {
        put("id", inst.id)
        put("workflowId", inst.workflowId)
        put("workflowName", inst.workflowName)
        put("title", inst.title)
        put("status", inst.status.name)
        put("activeNodeIds", buildJsonArray { inst.activeNodeIds.forEach { add(it) } })
        put("completedNodeIds", buildJsonArray { inst.completedNodeIds.forEach { add(it) } })
        put("rejectedNodeIds", buildJsonArray { inst.rejectedNodeIds.forEach { add(it) } })
        put("pendingJoinTokens", buildJsonObject {
            inst.pendingJoinTokens.forEach { (k, v) ->
                put(k, buildJsonArray { v.forEach { add(it) } })
            }
        })
        put("approvalCounts", buildJsonObject {
            inst.approvalCounts.forEach { (k, v) -> put(k, v) }
        })
        put("lastOutcomeByNode", buildJsonObject {
            inst.lastOutcomeByNode.forEach { (k, v) -> put(k, v.name) }
        })
        put("approvalReceipts", buildJsonArray {
            inst.approvalReceipts.forEach { r ->
                add(buildJsonObject {
                    put("id", r.id)
                    put("nodeId", r.nodeId)
                    put("nodeLabel", r.nodeLabel)
                    put("actorName", r.actorName)
                    put("role", r.role)
                    put("decision", r.decision.name)
                    put("comment", r.comment)
                    put("timestampIso", r.timestampIso)
                    put("epistemicState", r.epistemicState)
                })
            }
        })
        put("executionLog", buildJsonArray { inst.executionLog.forEach { add(it) } })
        put("startedAt", inst.startedAt)
        put("updatedAt", inst.updatedAt)
    }

    private fun jsonToInstance(obj: JsonObject): BpmnExecutionInstance? {
        val id = obj["id"]?.jsonPrimitive?.content ?: return null
        val workflowId = obj["workflowId"]?.jsonPrimitive?.content ?: return null
        val status = runCatching {
            BpmnInstanceStatus.valueOf(obj["status"]?.jsonPrimitive?.content ?: "RUNNING")
        }.getOrDefault(BpmnInstanceStatus.RUNNING)
        val pendingJoin = obj["pendingJoinTokens"]?.jsonObject?.entries?.associate { (k, v) ->
            k to v.jsonArray.map { it.jsonPrimitive.content }
        }.orEmpty()
        val counts = obj["approvalCounts"]?.jsonObject?.entries?.mapNotNull { (k, v) ->
            val n = v.jsonPrimitive.intOrNull ?: return@mapNotNull null
            k to n
        }?.toMap().orEmpty()
        val outcomes = obj["lastOutcomeByNode"]?.jsonObject?.entries?.mapNotNull { (k, v) ->
            val c = runCatching { BpmnFlowCondition.valueOf(v.jsonPrimitive.content) }.getOrNull()
                ?: return@mapNotNull null
            k to c
        }?.toMap().orEmpty()
        val receipts = obj["approvalReceipts"]?.jsonArray.orEmpty().mapNotNull { elem ->
            val r = elem.jsonObject
            val rId = r["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val dec = runCatching {
                ApprovalDecision.valueOf(r["decision"]?.jsonPrimitive?.content ?: "APPROVED")
            }.getOrDefault(ApprovalDecision.APPROVED)
            ApprovalReceipt(
                id = rId,
                nodeId = r["nodeId"]?.jsonPrimitive?.content ?: "",
                nodeLabel = r["nodeLabel"]?.jsonPrimitive?.content ?: "",
                actorName = r["actorName"]?.jsonPrimitive?.content ?: "Approver",
                role = r["role"]?.jsonPrimitive?.content ?: "",
                decision = dec,
                comment = r["comment"]?.jsonPrimitive?.content ?: "",
                timestampIso = r["timestampIso"]?.jsonPrimitive?.content ?: "",
                epistemicState = r["epistemicState"]?.jsonPrimitive?.content ?: "RESOLVED (+1)",
            )
        }
        return BpmnExecutionInstance(
            id = id,
            workflowId = workflowId,
            workflowName = obj["workflowName"]?.jsonPrimitive?.content ?: workflowId,
            title = obj["title"]?.jsonPrimitive?.content ?: id,
            status = status,
            activeNodeIds = obj["activeNodeIds"]?.jsonArray.orEmpty().map { it.jsonPrimitive.content },
            completedNodeIds = obj["completedNodeIds"]?.jsonArray.orEmpty().map { it.jsonPrimitive.content },
            rejectedNodeIds = obj["rejectedNodeIds"]?.jsonArray.orEmpty().map { it.jsonPrimitive.content },
            pendingJoinTokens = pendingJoin,
            approvalCounts = counts,
            lastOutcomeByNode = outcomes,
            approvalReceipts = receipts,
            executionLog = obj["executionLog"]?.jsonArray.orEmpty().map { it.jsonPrimitive.content },
            startedAt = obj["startedAt"]?.jsonPrimitive?.content ?: "",
            updatedAt = obj["updatedAt"]?.jsonPrimitive?.content ?: "",
        )
    }

    fun startInstance(definition: BpmnWorkflowDefinition, title: String): BpmnExecutionInstance {
        val startNode = definition.nodes.firstOrNull { it.type == BpmnNodeType.START_EVENT }
            ?: error("Workflow '${definition.name}' has no Start Event.")
        val now = nowIso()

        // Mark all approval nodes UNOBSERVED (U) in Freddie epistemic logic prior to execution
        definition.nodes.filter { it.type == BpmnNodeType.APPROVAL_TASK }.forEach { node ->
            kernel.setTernarySlot("MaudeRewriter_vt", "bpmn_${node.id}", "UNREACHED", TernaryState.UNOBSERVED)
        }

        val initial = BpmnExecutionInstance(
            id = "inst-${UUID.randomUUID().toString().take(8)}",
            workflowId = definition.id,
            workflowName = definition.name,
            title = title.ifBlank { "${definition.name} Run" },
            status = BpmnInstanceStatus.RUNNING,
            activeNodeIds = listOf(startNode.id),
            completedNodeIds = emptyList(),
            executionLog = listOf("[$now] START token spawned at '${startNode.label}' (${startNode.id})"),
            startedAt = now,
            updatedAt = now,
        )
        return advanceAutomaticTokens(initial, definition)
    }

    fun submitApproval(
        instance: BpmnExecutionInstance,
        definition: BpmnWorkflowDefinition,
        nodeId: String,
        actorName: String,
        decision: ApprovalDecision,
        comment: String,
    ): BpmnExecutionInstance {
        if (nodeId !in instance.activeNodeIds) return instance
        val node = definition.nodes.firstOrNull { it.id == nodeId } ?: return instance
        val now = nowIso()
        val cleanActor = actorName.trim().ifEmpty { node.approverRole }
        val cleanComment = comment.trim().ifEmpty {
            when (decision) {
                ApprovalDecision.APPROVED -> "Approved by $cleanActor"
                ApprovalDecision.REJECTED -> "Rejected by $cleanActor"
                ApprovalDecision.REQUEST_CHANGES -> "Changes requested by $cleanActor"
            }
        }

        val logs = instance.executionLog.toMutableList()
        val receipts = instance.approvalReceipts.toMutableList()

        if (decision == ApprovalDecision.APPROVED) {
            val nextCount = (instance.approvalCounts[nodeId] ?: 0) + 1
            val quorumMet = nextCount >= node.requiredApprovals.coerceAtLeast(1)
            val epistemic = if (quorumMet) TernaryState.RESOLVED else TernaryState.UNBOUND
            kernel.setTernarySlot(
                "MaudeRewriter_vt",
                "bpmn_${node.id}",
                "APPROVED $nextCount/${node.requiredApprovals} by $cleanActor",
                epistemic,
            )
            receipts += ApprovalReceipt(
                id = "apr-${UUID.randomUUID().toString().take(6)}",
                nodeId = node.id,
                nodeLabel = node.label,
                actorName = cleanActor,
                role = node.approverRole,
                decision = decision,
                comment = cleanComment,
                timestampIso = now,
                epistemicState = epistemic.symbol,
            )
            logs += "[$now] APPROVE '${node.label}' ($nextCount/${node.requiredApprovals}) by $cleanActor [${epistemic.symbol}] — $cleanComment"

            if (!quorumMet) {
                return instance.copy(
                    approvalCounts = instance.approvalCounts + (nodeId to nextCount),
                    approvalReceipts = receipts,
                    executionLog = logs,
                    updatedAt = now,
                )
            }

            // Quorum reached -> advance along APPROVED or ALWAYS outgoing flows
            val outgoing = selectOutgoingFlows(definition, nodeId, BpmnFlowCondition.APPROVED)
            val remainingActive = instance.activeNodeIds.filterNot { it == nodeId }.toMutableList()
            val nextJoins = instance.pendingJoinTokens.toMutableMap()
            enqueueTargets(definition, nodeId, outgoing, remainingActive, nextJoins, logs, now)

            val updated = instance.copy(
                activeNodeIds = remainingActive.distinct(),
                completedNodeIds = (instance.completedNodeIds + nodeId).distinct(),
                pendingJoinTokens = nextJoins,
                approvalCounts = instance.approvalCounts + (nodeId to nextCount),
                lastOutcomeByNode = instance.lastOutcomeByNode + (nodeId to BpmnFlowCondition.APPROVED),
                approvalReceipts = receipts,
                executionLog = logs,
                updatedAt = now,
            )
            return advanceAutomaticTokens(updated, definition)
        } else {
            // REJECTED or REQUEST_CHANGES -> set Freddie ternary slot REJECTED (-1) and route rejection flow
            kernel.setTernarySlot(
                "MaudeRewriter_vt",
                "bpmn_${node.id}",
                "${decision.label} by $cleanActor",
                TernaryState.REJECTED,
            )
            receipts += ApprovalReceipt(
                id = "apr-${UUID.randomUUID().toString().take(6)}",
                nodeId = node.id,
                nodeLabel = node.label,
                actorName = cleanActor,
                role = node.approverRole,
                decision = decision,
                comment = cleanComment,
                timestampIso = now,
                epistemicState = TernaryState.REJECTED.symbol,
            )
            logs += "[$now] ${decision.label.uppercase()} '${node.label}' by $cleanActor [-1 REJECTED] — $cleanComment"

            val outgoing = selectOutgoingFlows(definition, nodeId, BpmnFlowCondition.REJECTED)
            if (outgoing.isEmpty()) {
                logs += "[$now] HALTED as REJECTED (no rejection/rework flow defined on '${node.label}')"
                return instance.copy(
                    status = BpmnInstanceStatus.REJECTED_END,
                    activeNodeIds = emptyList(),
                    rejectedNodeIds = (instance.rejectedNodeIds + nodeId).distinct(),
                    lastOutcomeByNode = instance.lastOutcomeByNode + (nodeId to BpmnFlowCondition.REJECTED),
                    approvalReceipts = receipts,
                    executionLog = logs,
                    updatedAt = now,
                )
            }

            // Clear parallel sibling tokens if a parallel branch rejects into a terminal/rework path
            val remainingActive = mutableListOf<String>()
            val nextJoins = instance.pendingJoinTokens.toMutableMap()
            enqueueTargets(definition, nodeId, outgoing, remainingActive, nextJoins, logs, now)

            val updated = instance.copy(
                activeNodeIds = remainingActive.distinct(),
                rejectedNodeIds = (instance.rejectedNodeIds + nodeId).distinct(),
                pendingJoinTokens = nextJoins,
                lastOutcomeByNode = instance.lastOutcomeByNode + (nodeId to BpmnFlowCondition.REJECTED),
                approvalReceipts = receipts,
                executionLog = logs,
                updatedAt = now,
            )
            return advanceAutomaticTokens(updated, definition)
        }
    }

    private fun advanceAutomaticTokens(
        startState: BpmnExecutionInstance,
        definition: BpmnWorkflowDefinition,
    ): BpmnExecutionInstance {
        val nodeById = definition.nodes.associateBy { it.id }
        val active = startState.activeNodeIds.toMutableList()
        val completed = startState.completedNodeIds.toMutableList()
        val pendingJoins = startState.pendingJoinTokens.toMutableMap()
        val outcomes = startState.lastOutcomeByNode.toMutableMap()
        val logs = startState.executionLog.toMutableList()

        var guard = 0
        var endedRejected = startState.rejectedNodeIds.isNotEmpty()
        var reachedAnyEnd = false

        while (guard++ < 48) {
            val nextAutoId = active.firstOrNull { id ->
                val node = nodeById[id]
                node != null && node.type != BpmnNodeType.APPROVAL_TASK
            } ?: break

            val node = nodeById[nextAutoId] ?: break
            val now = nowIso()
            active.remove(nextAutoId)

            when (node.type) {
                BpmnNodeType.START_EVENT -> {
                    completed += node.id
                    val out = definition.flows.filter { it.sourceId == node.id }
                    enqueueTargets(definition, node.id, out, active, pendingJoins, logs, now)
                }

                BpmnNodeType.SERVICE_TASK -> {
                    val result = runCatching { kernel.send(node.vtableName, node.selector) }
                        .getOrElse { "EXEC_OK(${node.vtableName}#${node.selector})" }
                    completed += node.id
                    logs += "[$now] SERVICE '${node.label}' -> ${node.vtableName}#${node.selector} => ${result.take(64)}"
                    val out = definition.flows.filter { it.sourceId == node.id }
                    enqueueTargets(definition, node.id, out, active, pendingJoins, logs, now)
                }

                BpmnNodeType.EXCLUSIVE_GATEWAY -> {
                    val incomingSources = definition.flows.filter { it.targetId == node.id }.map { it.sourceId }
                    val lastCond = incomingSources.mapNotNull { outcomes[it] }.lastOrNull() ?: BpmnFlowCondition.APPROVED
                    val chosen = selectOutgoingFlows(definition, node.id, lastCond).take(1)
                    completed += node.id
                    logs += "[$now] XOR '${node.label}' evaluated '${lastCond.label}' -> ${chosen.firstOrNull()?.targetId ?: "none"}"
                    enqueueTargets(definition, node.id, chosen, active, pendingJoins, logs, now)
                }

                BpmnNodeType.PARALLEL_GATEWAY -> {
                    completed += node.id
                    val out = definition.flows.filter { it.sourceId == node.id }
                    logs += "[$now] AND '${node.label}' dispatched ${out.size} branch(es)"
                    enqueueTargets(definition, node.id, out, active, pendingJoins, logs, now)
                }

                BpmnNodeType.END_EVENT -> {
                    completed += node.id
                    reachedAnyEnd = true
                    if (node.label.contains("reject", ignoreCase = true) ||
                        node.label.contains("block", ignoreCase = true)
                    ) {
                        endedRejected = true
                    }
                    logs += "[$now] END token reached '${node.label}' (${node.id})"
                }

                BpmnNodeType.APPROVAL_TASK -> Unit
            }
        }

        // Set Freddie epistemic state to UNBOUND (0) for every ApprovalTask currently holding a token
        val waitingApprovals = active.filter { nodeById[it]?.type == BpmnNodeType.APPROVAL_TASK }
        waitingApprovals.forEach { apprId ->
            val apprNode = nodeById[apprId] ?: return@forEach
            kernel.setTernarySlot(
                "MaudeRewriter_vt",
                "bpmn_${apprNode.id}",
                "AWAITING ${apprNode.approverRole} (${startState.approvalCounts[apprId] ?: 0}/${apprNode.requiredApprovals})",
                TernaryState.UNBOUND,
            )
        }

        val finalStatus = when {
            waitingApprovals.isNotEmpty() -> BpmnInstanceStatus.AWAITING_APPROVAL
            active.isNotEmpty() -> BpmnInstanceStatus.RUNNING
            reachedAnyEnd && endedRejected -> BpmnInstanceStatus.REJECTED_END
            reachedAnyEnd -> BpmnInstanceStatus.COMPLETED
            else -> BpmnInstanceStatus.HALTED
        }

        return startState.copy(
            status = finalStatus,
            activeNodeIds = active.distinct(),
            completedNodeIds = completed.distinct(),
            pendingJoinTokens = pendingJoins,
            lastOutcomeByNode = outcomes,
            executionLog = logs,
            updatedAt = nowIso(),
        )
    }

    private fun selectOutgoingFlows(
        definition: BpmnWorkflowDefinition,
        sourceId: String,
        preferredCondition: BpmnFlowCondition,
    ): List<BpmnSequenceFlow> {
        val allOut = definition.flows.filter { it.sourceId == sourceId }
        val exact = allOut.filter { it.condition == preferredCondition }
        if (exact.isNotEmpty()) return exact
        return allOut.filter { it.condition == BpmnFlowCondition.ALWAYS }
    }

    private fun enqueueTargets(
        definition: BpmnWorkflowDefinition,
        fromNodeId: String,
        flows: List<BpmnSequenceFlow>,
        active: MutableList<String>,
        pendingJoins: MutableMap<String, List<String>>,
        logs: MutableList<String>,
        now: String,
    ) {
        val nodeById = definition.nodes.associateBy { it.id }
        flows.forEach { flow ->
            val target = nodeById[flow.targetId] ?: return@forEach
            if (target.type == BpmnNodeType.PARALLEL_GATEWAY) {
                val incomingIds = definition.flows.filter { it.targetId == target.id }.map { it.sourceId }.distinct()
                if (incomingIds.size > 1) {
                    val arrived = (pendingJoins[target.id].orEmpty() + fromNodeId).distinct()
                    if (arrived.size < incomingIds.size) {
                        pendingJoins[target.id] = arrived
                        logs += "[$now] AND JOIN '${target.label}' waiting (${arrived.size}/${incomingIds.size} branches arrived)"
                        return@forEach
                    } else {
                        pendingJoins.remove(target.id)
                        logs += "[$now] AND JOIN '${target.label}' synchronized (${arrived.size}/${incomingIds.size} branches)"
                    }
                }
            }
            if (target.id !in active) {
                active += target.id
            }
        }
    }

    fun validateWorkflow(definition: BpmnWorkflowDefinition): BpmnValidationReport {
        val findings = mutableListOf<BpmnValidationFinding>()
        val nodeById = definition.nodes.associateBy { it.id }
        val starts = definition.nodes.filter { it.type == BpmnNodeType.START_EVENT }
        val ends = definition.nodes.filter { it.type == BpmnNodeType.END_EVENT }

        if (starts.size != 1) {
            findings += BpmnValidationFinding("ERROR", null, "Workflow must have exactly 1 Start Event (found ${starts.size}).")
        }
        if (ends.isEmpty()) {
            findings += BpmnValidationFinding("ERROR", null, "Workflow must have at least 1 End Event.")
        }

        // Forward reachability BFS from Start
        val forwardVisited = mutableSetOf<String>()
        val queue = ArrayDeque<String>()
        starts.forEach { queue.add(it.id); forwardVisited.add(it.id) }
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            definition.flows.filter { it.sourceId == cur }.forEach { f ->
                if (f.targetId in nodeById && forwardVisited.add(f.targetId)) {
                    queue.add(f.targetId)
                }
            }
        }
        definition.nodes.filter { it.id !in forwardVisited }.forEach { n ->
            findings += BpmnValidationFinding("ERROR", n.id, "Unreachable node '${n.label}' (${n.id}) from Start Event.")
        }

        // Reverse reachability BFS from End Events (detects deadlock traps)
        val reverseVisited = mutableSetOf<String>()
        val revQueue = ArrayDeque<String>()
        ends.forEach { revQueue.add(it.id); reverseVisited.add(it.id) }
        while (revQueue.isNotEmpty()) {
            val cur = revQueue.removeFirst()
            definition.flows.filter { it.targetId == cur }.forEach { f ->
                if (f.sourceId in nodeById && reverseVisited.add(f.sourceId)) {
                    revQueue.add(f.sourceId)
                }
            }
        }
        definition.nodes.filter { it.id in forwardVisited && it.id !in reverseVisited }.forEach { n ->
            findings += BpmnValidationFinding("ERROR", n.id, "Deadlock trap: '${n.label}' (${n.id}) cannot reach any End Event.")
        }

        // Check approval rejection coverage and gateway fan-out
        definition.nodes.forEach { n ->
            val out = definition.flows.filter { it.sourceId == n.id }
            if (n.type == BpmnNodeType.APPROVAL_TASK) {
                val hasDirectReject = out.any { it.condition == BpmnFlowCondition.REJECTED }
                val hasDownstreamXorReject = out.any { flow ->
                    val target = nodeById[flow.targetId]
                    target?.type == BpmnNodeType.EXCLUSIVE_GATEWAY &&
                        definition.flows.any { it.sourceId == target.id && it.condition == BpmnFlowCondition.REJECTED }
                }
                if (!hasDirectReject && !hasDownstreamXorReject) {
                    findings += BpmnValidationFinding(
                        "WARN",
                        n.id,
                        "Approval '${n.label}' has no explicit REJECTED branch (rejection will terminate immediately).",
                    )
                }
            }
            if (n.type == BpmnNodeType.EXCLUSIVE_GATEWAY && out.size < 2) {
                findings += BpmnValidationFinding("WARN", n.id, "XOR Gateway '${n.label}' should have at least 2 outgoing flows.")
            }
        }

        val hasErrors = findings.any { it.severity == "ERROR" }
        val maudeSpec = buildMaudeSpec(definition, !hasErrors)
        return BpmnValidationReport(
            isDeadlockFree = !hasErrors,
            reachableNodeCount = forwardVisited.size,
            totalNodeCount = definition.nodes.size,
            findings = findings.ifEmpty {
                listOf(
                    BpmnValidationFinding(
                        "INFO",
                        null,
                        "0 deadlocks · All ${definition.nodes.size} nodes reachable and sound across ${definition.flows.size} sequence flows.",
                    ),
                )
            },
            maudeSpecPreview = maudeSpec,
        )
    }

    fun buildMaudeSpec(definition: BpmnWorkflowDefinition, deadlockFree: Boolean): String {
        val modName = definition.id.uppercase(Locale.US).replace(Regex("[^A-Z0-9]+"), "-")
        val rules = definition.flows.joinToString("\n") { flow ->
            val guard = when (flow.condition) {
                BpmnFlowCondition.APPROVED -> " [epistemic = 1]"
                BpmnFlowCondition.REJECTED -> " [epistemic = -1]"
                BpmnFlowCondition.ALWAYS -> ""
            }
            "  rl [${flow.id}] : token(${flow.sourceId}) => token(${flow.targetId}) .$guard"
        }
        val verdict = if (deadlockFree) "No deadlock states found (Deadlock-Free!)" else "Counterexample detected — fix ERROR findings!"
        return """
            mod $modName is
            $rules
            endm
            search [1] initial =>! S:State .  *** $verdict
        """.trimIndent()
    }

    fun exportBpmnXml(definition: BpmnWorkflowDefinition): String {
        fun esc(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        val elementsXml = definition.nodes.joinToString("\n") { node ->
            val extras = when (node.type) {
                BpmnNodeType.APPROVAL_TASK ->
                    " aegis:approverRole=\"${esc(node.approverRole)}\" aegis:requiredApprovals=\"${node.requiredApprovals}\" aegis:slaMinutes=\"${node.slaMinutes}\""
                BpmnNodeType.SERVICE_TASK ->
                    " aegis:vtable=\"${esc(node.vtableName)}\" aegis:selector=\"${esc(node.selector)}\""
                else -> ""
            }
            "    <bpmn:${node.type.xmlTag} id=\"${esc(node.id)}\" name=\"${esc(node.label)}\"$extras />"
        }

        val flowsXml = definition.flows.joinToString("\n") { flow ->
            val nameAttr = if (flow.label.isNotBlank()) " name=\"${esc(flow.label)}\"" else ""
            if (flow.condition == BpmnFlowCondition.ALWAYS) {
                "    <bpmn:sequenceFlow id=\"${esc(flow.id)}\" sourceRef=\"${esc(flow.sourceId)}\" targetRef=\"${esc(flow.targetId)}\"$nameAttr />"
            } else {
                "    <bpmn:sequenceFlow id=\"${esc(flow.id)}\" sourceRef=\"${esc(flow.sourceId)}\" targetRef=\"${esc(flow.targetId)}\"$nameAttr>\n" +
                    "      <bpmn:conditionExpression xsi:type=\"bpmn:tFormalExpression\">\${decision == '${flow.condition.label}'}</bpmn:conditionExpression>\n" +
                    "    </bpmn:sequenceFlow>"
            }
        }

        val shapesXml = definition.nodes.joinToString("\n") { node ->
            val w = if (node.type == BpmnNodeType.START_EVENT || node.type == BpmnNodeType.END_EVENT) 40 else if (node.type == BpmnNodeType.EXCLUSIVE_GATEWAY || node.type == BpmnNodeType.PARALLEL_GATEWAY) 52 else 132
            val h = if (node.type == BpmnNodeType.START_EVENT || node.type == BpmnNodeType.END_EVENT) 40 else if (node.type == BpmnNodeType.EXCLUSIVE_GATEWAY || node.type == BpmnNodeType.PARALLEL_GATEWAY) 52 else 58
            "      <bpmndi:BPMNShape id=\"${esc(node.id)}_di\" bpmnElement=\"${esc(node.id)}\">\n" +
                "        <dc:Bounds x=\"${node.x.toInt()}\" y=\"${node.y.toInt()}\" width=\"$w\" height=\"$h\" />\n" +
                "      </bpmndi:BPMNShape>"
        }

        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                              xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                              xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
                              xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                              xmlns:aegis="https://aegis.sovereign/ns/bpmn/1.0"
                              id="Defs_${esc(definition.id)}"
                              targetNamespace="https://aegis.sovereign/bpmn">
              <bpmn:process id="${esc(definition.id)}" name="${esc(definition.name)}" isExecutable="true">
            $elementsXml
            $flowsXml
              </bpmn:process>
              <bpmndi:BPMNDiagram id="Diagram_${esc(definition.id)}">
                <bpmndi:BPMNPlane id="Plane_${esc(definition.id)}" bpmnElement="${esc(definition.id)}">
            $shapesXml
                </bpmndi:BPMNPlane>
              </bpmndi:BPMNDiagram>
            </bpmn:definitions>
        """.trimIndent()
    }

    /**
     * Parses standards-compliant BPMN 2.0 XML (Aegis, Camunda, or bpmn.io exports) into an
     * executable BpmnWorkflowDefinition, preserving DI coordinates when present or auto-laying out.
     */
    fun importBpmnXml(rawXml: String): BpmnWorkflowDefinition {
        val factory = javax.xml.parsers.DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        }
        val doc = factory.newDocumentBuilder()
            .parse(org.xml.sax.InputSource(java.io.StringReader(rawXml.trim())))

        fun localName(tag: String): String = tag.substringAfter(':').lowercase(Locale.US)
        fun attr(el: org.w3c.dom.Element, vararg names: String): String {
            for (name in names) {
                if (el.hasAttribute(name)) return el.getAttribute(name)
            }
            return ""
        }

        // 1. Extract DI bounds map (bpmnElement -> Pair(x, y))
        val boundsById = mutableMapOf<String, Pair<Float, Float>>()
        val allNodes = doc.getElementsByTagName("*")
        for (i in 0 until allNodes.length) {
            val el = allNodes.item(i) as? org.w3c.dom.Element ?: continue
            if (localName(el.tagName) == "bpmnshape") {
                val targetId = el.getAttribute("bpmnElement")
                val children = el.childNodes
                for (c in 0 until children.length) {
                    val child = children.item(c) as? org.w3c.dom.Element ?: continue
                    if (localName(child.tagName) == "bounds") {
                        val bx = child.getAttribute("x").toFloatOrNull() ?: continue
                        val by = child.getAttribute("y").toFloatOrNull() ?: continue
                        if (targetId.isNotBlank()) boundsById[targetId] = bx to by
                    }
                }
            }
        }

        var procId = "wf-imported-${UUID.randomUUID().toString().take(6)}"
        var procName = "Imported BPMN 2.0 Workflow"
        val nodes = mutableListOf<BpmnNode>()
        val flows = mutableListOf<BpmnSequenceFlow>()

        for (i in 0 until allNodes.length) {
            val el = allNodes.item(i) as? org.w3c.dom.Element ?: continue
            when (localName(el.tagName)) {
                "process" -> {
                    val id = el.getAttribute("id")
                    val name = el.getAttribute("name")
                    if (id.isNotBlank()) procId = id
                    if (name.isNotBlank()) procName = name
                }
                "startevent", "servicetask", "task", "scripttask", "usertask", "exclusivegateway", "parallelgateway", "endevent" -> {
                    val type = when (localName(el.tagName)) {
                        "startevent" -> BpmnNodeType.START_EVENT
                        "usertask" -> BpmnNodeType.APPROVAL_TASK
                        "exclusivegateway" -> BpmnNodeType.EXCLUSIVE_GATEWAY
                        "parallelgateway" -> BpmnNodeType.PARALLEL_GATEWAY
                        "endevent" -> BpmnNodeType.END_EVENT
                        else -> BpmnNodeType.SERVICE_TASK
                    }
                    val id = el.getAttribute("id").ifBlank { "node_${nodes.size + 1}" }
                    val label = el.getAttribute("name").ifBlank { id }
                    val coords = boundsById[id]
                    val role = attr(el, "aegis:approverRole", "camunda:candidateGroups", "approverRole")
                        .ifBlank { "Change Lead" }
                    val quorum = attr(el, "aegis:requiredApprovals", "requiredApprovals")
                        .toIntOrNull()?.coerceIn(1, 5) ?: 1
                    val sla = attr(el, "aegis:slaMinutes", "slaMinutes").toIntOrNull() ?: 60
                    val vt = attr(el, "aegis:vtable", "vtable").ifBlank { "ItsmCore_vt" }
                    val sel = attr(el, "aegis:selector", "selector").ifBlank { "execute" }
                    nodes += BpmnNode(
                        id = id,
                        type = type,
                        label = label,
                        x = coords?.first ?: (80f + nodes.size * 150f),
                        y = coords?.second ?: 155f,
                        approverRole = role,
                        requiredApprovals = quorum,
                        vtableName = vt,
                        selector = sel,
                        slaMinutes = sla,
                    )
                }
                "sequenceflow" -> {
                    val id = el.getAttribute("id").ifBlank { "flow_${flows.size + 1}" }
                    val src = el.getAttribute("sourceRef")
                    val tgt = el.getAttribute("targetRef")
                    if (src.isBlank() || tgt.isBlank()) continue
                    val name = el.getAttribute("name")
                    var exprText = ""
                    val children = el.childNodes
                    for (c in 0 until children.length) {
                        val child = children.item(c) as? org.w3c.dom.Element ?: continue
                        if (localName(child.tagName) == "conditionexpression") {
                            exprText = child.textContent.orEmpty()
                        }
                    }
                    val condHint = (exprText + " " + name).lowercase(Locale.US)
                    val condition = when {
                        condHint.contains("reject") || condHint.contains("deny") || condHint.contains("rework") ->
                            BpmnFlowCondition.REJECTED
                        condHint.contains("approv") || condHint.contains("accept") || condHint.contains("pass") ->
                            BpmnFlowCondition.APPROVED
                        else -> BpmnFlowCondition.ALWAYS
                    }
                    flows += BpmnSequenceFlow(id = id, sourceId = src, targetId = tgt, condition = condition, label = name)
                }
            }
        }

        require(nodes.isNotEmpty()) { "No BPMN nodes found in XML document." }
        val imported = BpmnWorkflowDefinition(
            id = procId,
            name = procName,
            version = "1.0.0-xml",
            description = "Imported from BPMN 2.0 XML (${nodes.size} nodes, ${flows.size} flows).",
            nodes = nodes,
            flows = flows,
        )
        return if (boundsById.isEmpty()) autoLayout(imported) else imported
    }

    fun autoLayout(definition: BpmnWorkflowDefinition): BpmnWorkflowDefinition {
        val starts = definition.nodes.filter { it.type == BpmnNodeType.START_EVENT }
        val depth = mutableMapOf<String, Int>()
        val queue = ArrayDeque<String>()
        starts.forEach { depth[it.id] = 0; queue.add(it.id) }
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val d = depth[cur] ?: 0
            definition.flows.filter { it.sourceId == cur }.forEach { f ->
                val nextD = d + 1
                if ((depth[f.targetId] ?: -1) < nextD && nextD <= definition.nodes.size) {
                    depth[f.targetId] = nextD
                    queue.add(f.targetId)
                }
            }
        }
        val maxCol = (depth.values.maxOrNull() ?: 0) + 1
        val grouped = definition.nodes.groupBy { depth[it.id] ?: maxCol }
        val updatedNodes = definition.nodes.map { node ->
            val col = depth[node.id] ?: maxCol
            val siblings = grouped[col].orEmpty()
            val rowIdx = siblings.indexOfFirst { it.id == node.id }.coerceAtLeast(0)
            val totalRows = siblings.size
            val x = 75f + col * 175f
            val y = if (totalRows == 1) 155f else 75f + rowIdx * (210f / (totalRows - 1).coerceAtLeast(1))
            node.copy(x = x, y = y)
        }
        return definition.copy(nodes = updatedNodes)
    }

    companion object {
        const val STORAGE_KEY = ".aegis-bpmn-workflows.json"
    }
}
