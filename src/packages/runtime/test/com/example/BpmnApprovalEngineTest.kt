package com.example

import com.example.studio.bpmn.ApprovalDecision
import com.example.studio.bpmn.BpmnApprovalEngine
import com.example.studio.bpmn.BpmnFlowCondition
import com.example.studio.bpmn.BpmnInstanceStatus
import com.example.studio.bpmn.BpmnNode
import com.example.studio.bpmn.BpmnNodeType
import com.example.studio.bpmn.BpmnPresets
import com.example.studio.bpmn.BpmnSequenceFlow
import com.example.studio.bpmn.BpmnWorkflowDefinition
import com.example.studio.kernel.PiumartaKernel
import com.example.studio.kernel.TernaryState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BpmnApprovalEngineTest {

    @Test
    fun `cab change approval advances through service task, pauses for sign-off, and completes on approve`() {
        val kernel = PiumartaKernel()
        val engine = BpmnApprovalEngine(kernel, persistence = null)
        val wf = BpmnPresets.cabChangeApproval()

        val started = engine.startInstance(wf, "CAB-001")
        assertEquals(BpmnInstanceStatus.AWAITING_APPROVAL, started.status)
        assertEquals(listOf("appr_cab"), started.activeNodeIds)
        assertTrue("svc_preflight" in started.completedNodeIds)
        assertEquals(TernaryState.UNBOUND, kernel.getTernarySlot("MaudeRewriter_vt", "bpmn_appr_cab")?.state)

        val finished = engine.submitApproval(
            instance = started,
            definition = wf,
            nodeId = "appr_cab",
            actorName = "Freddie",
            decision = ApprovalDecision.APPROVED,
            comment = "LGTM — verified UKI digest",
        )
        assertEquals(BpmnInstanceStatus.COMPLETED, finished.status)
        assertTrue("svc_deploy" in finished.completedNodeIds)
        assertTrue("end_ok" in finished.completedNodeIds)
        assertEquals(1, finished.approvalReceipts.size)
        assertEquals(TernaryState.RESOLVED, kernel.getTernarySlot("MaudeRewriter_vt", "bpmn_appr_cab")?.state)
    }

    @Test
    fun `cab rejection routes through xor gateway to rework and ends rejected with epistemic -1`() {
        val kernel = PiumartaKernel()
        val engine = BpmnApprovalEngine(kernel, persistence = null)
        val wf = BpmnPresets.cabChangeApproval()

        val started = engine.startInstance(wf, "CAB-002")
        val rejected = engine.submitApproval(
            instance = started,
            definition = wf,
            nodeId = "appr_cab",
            actorName = "Freddie",
            decision = ApprovalDecision.REJECTED,
            comment = "Missing rollback test",
        )
        assertEquals(BpmnInstanceStatus.REJECTED_END, rejected.status)
        assertTrue("svc_rework" in rejected.completedNodeIds)
        assertTrue("end_rej" in rejected.completedNodeIds)
        assertEquals(TernaryState.REJECTED, kernel.getTernarySlot("MaudeRewriter_vt", "bpmn_appr_cab")?.state)
    }

    @Test
    fun `parallel release gate enforces AND fork, 2-of-2 quorum, and AND join synchronization`() {
        val kernel = PiumartaKernel()
        val engine = BpmnApprovalEngine(kernel, persistence = null)
        val wf = BpmnPresets.parallelReleaseGate()

        val started = engine.startInstance(wf, "REL-1.0")
        assertEquals(BpmnInstanceStatus.AWAITING_APPROVAL, started.status)
        assertEquals(setOf("appr_sec", "appr_arch"), started.activeNodeIds.toSet())

        // Approve Security (1/1) -> waits at AND join while Architecture still needs 2/2
        val afterSec = engine.submitApproval(started, wf, "appr_sec", "SecOps", ApprovalDecision.APPROVED, "No CVEs")
        assertEquals(BpmnInstanceStatus.AWAITING_APPROVAL, afterSec.status)
        assertEquals(listOf("appr_arch"), afterSec.activeNodeIds)
        assertTrue(afterSec.pendingJoinTokens["gw_join"]?.contains("appr_sec") == true)

        // First Architecture approval (1/2) -> still awaiting 2nd quorum signature
        val afterArch1 = engine.submitApproval(afterSec, wf, "appr_arch", "Architect 1", ApprovalDecision.APPROVED, "ADR compliant")
        assertEquals(BpmnInstanceStatus.AWAITING_APPROVAL, afterArch1.status)
        assertEquals(1, afterArch1.approvalCounts["appr_arch"])
        assertEquals(listOf("appr_arch"), afterArch1.activeNodeIds)

        // Second Architecture approval (2/2) -> satisfies quorum, synchronizes AND join, publishes release!
        val afterArch2 = engine.submitApproval(afterArch1, wf, "appr_arch", "Freddie", ApprovalDecision.APPROVED, "Approved")
        assertEquals(BpmnInstanceStatus.COMPLETED, afterArch2.status)
        assertTrue("gw_join" in afterArch2.completedNodeIds)
        assertTrue("svc_release" in afterArch2.completedNodeIds)
        assertTrue("end_rel" in afterArch2.completedNodeIds)
    }

    @Test
    fun `validator detects deadlock trap and exports valid bpmn 2_0 xml`() {
        val engine = BpmnApprovalEngine(PiumartaKernel(), persistence = null)
        val broken = BpmnWorkflowDefinition(
            id = "wf-broken",
            name = "Trap Flow",
            nodes = listOf(
                BpmnNode("start", BpmnNodeType.START_EVENT, "Start", 50f, 100f),
                BpmnNode("trap", BpmnNodeType.APPROVAL_TASK, "Dead End Approval", 250f, 100f),
                BpmnNode("end", BpmnNodeType.END_EVENT, "Unreachable End", 450f, 100f),
            ),
            flows = listOf(
                BpmnSequenceFlow("f1", "start", "trap", BpmnFlowCondition.ALWAYS),
            ),
        )
        val brokenReport = engine.validateWorkflow(broken)
        assertFalse(brokenReport.isDeadlockFree)
        assertTrue(brokenReport.findings.any { it.message.contains("Deadlock trap") })

        val validWf = BpmnPresets.cabChangeApproval()
        val validReport = engine.validateWorkflow(validWf)
        assertTrue(validReport.isDeadlockFree)
        assertTrue(validReport.maudeSpecPreview.contains("Deadlock-Free!"))

        val xml = engine.exportBpmnXml(validWf)
        assertTrue(xml.contains("<bpmn:definitions"))
        assertTrue(xml.contains("<bpmn:userTask"))
        assertTrue(xml.contains("aegis:approverRole=\"CAB Lead\""))
        assertTrue(xml.contains("<bpmn:exclusiveGateway"))
        assertTrue(xml.contains("<bpmndi:BPMNDiagram"))
    }

    @Test
    fun `json persistence codec round-trips workflows, quorum counts, and prov-o receipts losslessly`() {
        val engine = BpmnApprovalEngine(PiumartaKernel(), persistence = null)
        val wf = BpmnPresets.parallelReleaseGate()
        val started = engine.startInstance(wf, "REL-2.0")
        val afterSec = engine.submitApproval(started, wf, "appr_sec", "SecOps", ApprovalDecision.APPROVED, "Clean scan")

        val encoded = engine.encodeBundleJson(wf, listOf(afterSec))
        val decoded = engine.decodeBundlePair(encoded)
        assertTrue(decoded != null)
        val (restoredWf, restoredInstances) = decoded!!
        assertEquals(wf.id, restoredWf.id)
        assertEquals(wf.nodes.size, restoredWf.nodes.size)
        assertEquals(wf.flows.size, restoredWf.flows.size)
        assertEquals(1, restoredInstances.size)
        assertEquals(afterSec.status, restoredInstances.first().status)
        assertEquals(afterSec.pendingJoinTokens, restoredInstances.first().pendingJoinTokens)
        assertEquals(1, restoredInstances.first().approvalReceipts.size)
        assertEquals("SecOps", restoredInstances.first().approvalReceipts.first().actorName)
    }
}
