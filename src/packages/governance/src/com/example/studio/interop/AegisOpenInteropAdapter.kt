package com.example.studio.interop

import com.example.studio.bpmn.ApprovalReceipt
import com.example.studio.kernel.PiumartaKernel
import com.example.studio.kernel.TernaryState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class InteropExportFormat(val label: String, val mimeType: String, val extension: String) {
    JSON_LD_PROV_O("W3C JSON-LD / PROV-O", "application/ld+json", "jsonld"),
    SERVICENOW_TABLE("ServiceNow Table JSON", "application/json", "snow.json"),
    FOUNDRY_ONTOLOGY("Foundry ObjectSet JSON", "application/json", "ontology.json"),
}

data class InteropImportReceipt(
    val id: String,
    val sourceFormat: String,
    val importedEntities: Int,
    val mutatedSlots: Int,
    val provActivityUri: String,
    val timestampIso: String,
    val summary: String,
)

/**
 * P10 Open-Standard Export/Import Interchange Bridge.
 * Serializes live `/obj/aegis` SPOT vtables, Freddie 4-state epistemic slots, and BPMN
 * approval receipts into W3C JSON-LD 1.1 (PROV-O + BFO + gUFO), ServiceNow Table JSON,
 * or Foundry-compatible Ontology ObjectSet JSON, and imports external records back into
 * `PiumartaKernel` with full provenance tracking and zero vendor lock-in.
 */
class AegisOpenInteropAdapter(
    private val kernel: PiumartaKernel,
) {
    private val prettyJson = Json { prettyPrint = true; ignoreUnknownKeys = true }

    init {
        kernel.mountExternalVTable("SnowMigrator_vt", "ObjVfs_vt", "Interop", "ADR-026", "LLD-31")
    }

    private fun nowIso(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())

    fun export(
        format: InteropExportFormat,
        approvalReceipts: List<ApprovalReceipt> = emptyList(),
        namespaceFilter: String? = null,
    ): String {
        val snap = kernel.snapshot()
        val vtables = snap.vtables.filter { vt ->
            namespaceFilter.isNullOrBlank() || vt.name.contains(namespaceFilter, ignoreCase = true)
        }
        val ts = nowIso()

        val root: JsonObject = when (format) {
            InteropExportFormat.JSON_LD_PROV_O -> buildJsonLdProvO(snap.epoch, vtables, approvalReceipts, ts)
            InteropExportFormat.SERVICENOW_TABLE -> buildServiceNowTableJson(snap.epoch, vtables, approvalReceipts, ts)
            InteropExportFormat.FOUNDRY_ONTOLOGY -> buildFoundryObjectSetJson(snap.epoch, vtables, approvalReceipts, ts)
        }
        return prettyJson.encodeToString(JsonObject.serializer(), root)
    }

    private fun buildJsonLdProvO(
        epoch: Int,
        vtables: List<com.example.studio.kernel.VTableSnapshot>,
        receipts: List<ApprovalReceipt>,
        timestampIso: String,
    ): JsonObject = buildJsonObject {
        put("@context", buildJsonObject {
            put("prov", "http://www.w3.org/ns/prov#")
            put("bfo", "http://purl.obolibrary.org/obo/BFO_")
            put("gufo", "http://purl.org/nemo/gufo#")
            put("aegis", "https://aegis.sovereign.os/ontology/v1#")
            put("itsm", "https://aegis.sovereign.os/itsm/v1#")
            put("epistemicState", "aegis:epistemicState")
            put("vtable", "aegis:vtable")
        })
        put("@id", "urn:aegis:export:epoch-$epoch")
        put("@type", buildJsonArray {
            add("prov:Bundle")
            add("aegis:SovereignSnapshot")
        })
        put("prov:generatedAtTime", timestampIso)
        put("aegis:epoch", epoch)
        put("@graph", buildJsonArray {
            vtables.take(24).forEach { vt ->
                add(buildJsonObject {
                    put("@id", "urn:aegis:vtable:${vt.name}")
                    put("@type", buildJsonArray {
                        add("bfo:0000031") // Generically Dependent Continuant
                        add("prov:Entity")
                        add("aegis:VTable")
                    })
                    put("aegis:name", vt.name)
                    put("aegis:parent", vt.parentName ?: "sys:Nil")
                    put("aegis:slots", buildJsonArray {
                        vt.slots.forEach { slot ->
                            add(buildJsonObject {
                                put("@id", "urn:aegis:slot:${vt.name}:${slot.key}")
                                put("@type", "aegis:EpistemicSlot")
                                put("aegis:key", slot.key)
                                put("aegis:value", slot.value)
                                put("epistemicState", slot.state.name)
                                put("aegis:ternarySymbol", slot.state.symbol)
                            })
                        }
                    })
                })
            }
            receipts.forEach { r ->
                add(buildJsonObject {
                    put("@id", "urn:aegis:approval:${r.id}")
                    put("@type", buildJsonArray {
                        add("prov:Activity")
                        add("gufo:Event")
                        add("itsm:ApprovalDecision")
                    })
                    put("prov:endedAtTime", r.timestampIso)
                    put("prov:wasAssociatedWith", "urn:aegis:agent:${r.actorName.replace(" ", "_")}")
                    put("itsm:role", r.role)
                    put("itsm:nodeId", r.nodeId)
                    put("itsm:nodeLabel", r.nodeLabel)
                    put("itsm:decision", r.decision.name)
                    put("itsm:comment", r.comment)
                    put("epistemicState", r.epistemicState)
                })
            }
        })
    }

    private fun buildServiceNowTableJson(
        epoch: Int,
        vtables: List<com.example.studio.kernel.VTableSnapshot>,
        receipts: List<ApprovalReceipt>,
        timestampIso: String,
    ): JsonObject = buildJsonObject {
        put("schema", "servicenow.table.interop/v1")
        put("exported_at", timestampIso)
        put("aegis_epoch", epoch)
        put("result", buildJsonArray {
            receipts.forEach { r ->
                add(buildJsonObject {
                    put("sys_id", r.id)
                    put("table", "sysapproval_approver")
                    put("state", when (r.decision.name) {
                        "APPROVED" -> "approved"
                        "REJECTED" -> "rejected"
                        else -> "requested"
                    })
                    put("approver", r.actorName)
                    put("assignment_group", r.role)
                    put("short_description", "${r.nodeLabel}: ${r.comment}")
                    put("u_aegis_epistemic", r.epistemicState)
                    put("sys_updated_on", r.timestampIso)
                })
            }
            vtables.take(12).forEach { vt ->
                add(buildJsonObject {
                    put("sys_id", "ci_${vt.name}")
                    put("table", "cmdb_ci_service")
                    put("name", vt.name)
                    put("operational_status", "1")
                    put("u_parent_vtable", vt.parentName ?: "sys:Nil")
                    put("u_slot_count", vt.slots.size)
                    put("u_slots_summary", vt.slots.joinToString("; ") { "${it.key}=${it.value}[${it.state.symbol}]" })
                })
            }
        })
    }

    private fun buildFoundryObjectSetJson(
        epoch: Int,
        vtables: List<com.example.studio.kernel.VTableSnapshot>,
        receipts: List<ApprovalReceipt>,
        timestampIso: String,
    ): JsonObject = buildJsonObject {
        put("ontologyApiName", "aegis-sovereign-os")
        put("schemaVersion", "open-ontology-objectset/v1")
        put("epoch", epoch)
        put("generatedAt", timestampIso)
        put("data", buildJsonArray {
            vtables.take(16).forEach { vt ->
                add(buildJsonObject {
                    put("__apiName", "AegisVTable")
                    put("__primaryKey", vt.name)
                    put("parentVTable", vt.parentName ?: "sys:Nil")
                    put("epistemicProperties", buildJsonObject {
                        vt.slots.forEach { slot ->
                            put(slot.key, buildJsonObject {
                                put("value", slot.value)
                                put("freddieState", slot.state.name)
                                put("symbol", slot.state.symbol)
                            })
                        }
                    })
                })
            }
            receipts.forEach { r ->
                add(buildJsonObject {
                    put("__apiName", "ApprovalReceipt")
                    put("__primaryKey", r.id)
                    put("actor", r.actorName)
                    put("role", r.role)
                    put("decision", r.decision.name)
                    put("epistemicState", r.epistemicState)
                    put("comment", r.comment)
                })
            }
        })
    }

    /**
     * Ingests external JSON-LD / W3C PROV-O, ServiceNow `result[]`, or Foundry `data[]` payloads,
     * projecting entities and epistemic states directly into `InteropBridge_vt` and target vtables.
     */
    fun importInterchangeBundle(rawJson: String): InteropImportReceipt {
        val root = prettyJson.parseToJsonElement(rawJson).jsonObject
        val ts = nowIso()
        val id = "imp-${UUID.randomUUID().toString().take(8)}"
        var entities = 0
        var mutated = 0
        val sourceFormat: String

        when {
            root.containsKey("@graph") -> {
                sourceFormat = "W3C JSON-LD / PROV-O"
                val graph = root["@graph"]?.jsonArray ?: JsonArray(emptyList())
                graph.forEach { elem ->
                    val obj = elem.jsonObject
                    val targetVt = obj["aegis:name"]?.jsonPrimitive?.content ?: "SnowMigrator_vt"
                    val slots = obj["aegis:slots"]?.jsonArray
                    if (slots != null) {
                        entities++
                        kernel.mountExternalVTable(targetVt, "ObjVfs_vt", "Interop", "ADR-026", "LLD-31")
                        slots.forEach { sElem ->
                            val sObj = sElem.jsonObject
                            val key = sObj["aegis:key"]?.jsonPrimitive?.content ?: return@forEach
                            val value = sObj["aegis:value"]?.jsonPrimitive?.content ?: ""
                            val state = parseEpistemicState(sObj["epistemicState"]?.jsonPrimitive?.content)
                            kernel.setTernarySlot(targetVt, key, value, state)
                            mutated++
                        }
                    } else if (obj.containsKey("itsm:decision")) {
                        entities++
                        val nodeId = obj["itsm:nodeId"]?.jsonPrimitive?.content ?: "ext_$entities"
                        val dec = obj["itsm:decision"]?.jsonPrimitive?.content ?: "APPROVED"
                        val state = mapDecisionToTernary(dec)
                        kernel.setTernarySlot("SnowMigrator_vt", "prov_$nodeId", dec, state)
                        mutated++
                    }
                }
            }
            root.containsKey("result") -> {
                sourceFormat = "ServiceNow Table JSON"
                val results = root["result"]?.jsonArray ?: JsonArray(emptyList())
                results.forEach { elem ->
                    val rec = elem.jsonObject
                    entities++
                    val sysId = rec["sys_id"]?.jsonPrimitive?.content ?: "snow_$entities"
                    val stateStr = rec["state"]?.jsonPrimitive?.content
                        ?: rec["operational_status"]?.jsonPrimitive?.content
                        ?: "unknown"
                    val label = rec["short_description"]?.jsonPrimitive?.content
                        ?: rec["name"]?.jsonPrimitive?.content
                        ?: sysId
                    val ternary = when (stateStr.lowercase(Locale.US)) {
                        "approved", "1", "resolved", "closed" -> TernaryState.RESOLVED
                        "rejected", "cancelled", "6", "7" -> TernaryState.REJECTED
                        "requested", "in_progress", "2" -> TernaryState.UNBOUND
                        else -> TernaryState.UNOBSERVED
                    }
                    kernel.setTernarySlot("SnowMigrator_vt", "snow_${sysId.take(24)}", label.take(48), ternary)
                    mutated++
                }
            }
            root.containsKey("data") -> {
                sourceFormat = "Foundry ObjectSet JSON"
                val items = root["data"]?.jsonArray ?: JsonArray(emptyList())
                items.forEach { elem ->
                    val rec = elem.jsonObject
                    entities++
                    val pk = rec["__primaryKey"]?.jsonPrimitive?.content ?: "obj_$entities"
                    val props = rec["epistemicProperties"]?.jsonObject
                    if (props != null) {
                        props.entries.forEach { (k, v) ->
                            val pObj = v.jsonObject
                            val value = pObj["value"]?.jsonPrimitive?.content ?: ""
                            val state = parseEpistemicState(pObj["freddieState"]?.jsonPrimitive?.content)
                            kernel.setTernarySlot("SnowMigrator_vt", "${pk.take(12)}_$k", value, state)
                            mutated++
                        }
                    } else {
                        val dec = rec["decision"]?.jsonPrimitive?.content ?: "IMPORTED"
                        kernel.setTernarySlot("SnowMigrator_vt", "obj_${pk.take(20)}", dec, mapDecisionToTernary(dec))
                        mutated++
                    }
                }
            }
            else -> {
                sourceFormat = "Generic JSON Document"
                root.entries.take(16).forEach { (k, v) ->
                    entities++
                    val text = (v as? JsonPrimitive)?.content ?: v.toString().take(48)
                    kernel.setTernarySlot("SnowMigrator_vt", "ext_${k.take(20)}", text, TernaryState.RESOLVED)
                    mutated++
                }
            }
        }

        val provUri = "urn:aegis:prov:import:$id"
        kernel.setTernarySlot("SnowMigrator_vt", "last_interop_import", "$sourceFormat:$mutated", TernaryState.RESOLVED)
        return InteropImportReceipt(
            id = id,
            sourceFormat = sourceFormat,
            importedEntities = entities,
            mutatedSlots = mutated,
            provActivityUri = provUri,
            timestampIso = ts,
            summary = "Ingested $entities entity(s) ($mutated ternary slots) from $sourceFormat",
        )
    }

    private fun parseEpistemicState(raw: String?): TernaryState {
        val norm = raw?.trim()?.uppercase(Locale.US).orEmpty()
        return when {
            norm.contains("RESOLVED") || norm == "1" || norm == "+1" -> TernaryState.RESOLVED
            norm.contains("REJECTED") || norm == "-1" -> TernaryState.REJECTED
            norm.contains("UNBOUND") || norm == "0" -> TernaryState.UNBOUND
            else -> TernaryState.UNOBSERVED
        }
    }

    private fun mapDecisionToTernary(decision: String): TernaryState = when (decision.uppercase(Locale.US)) {
        "APPROVED", "RESOLVED", "COMPLETE" -> TernaryState.RESOLVED
        "REJECTED", "DENIED" -> TernaryState.REJECTED
        "REQUEST_CHANGES", "PENDING", "REQUESTED" -> TernaryState.UNBOUND
        else -> TernaryState.UNOBSERVED
    }
}
