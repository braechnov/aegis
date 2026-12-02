package com.example

import com.example.aegis.boot.AegisHardwareAttestationManager
import com.example.aegis.kernel.AegisEpistemicFederationEngine
import com.example.aegis.kernel.FederatedEpistemicSlot
import com.example.studio.bpmn.ApprovalDecision
import com.example.studio.bpmn.ApprovalReceipt
import com.example.studio.interop.AegisOpenInteropAdapter
import com.example.studio.interop.InteropExportFormat
import com.example.studio.kernel.PiumartaKernel
import com.example.studio.kernel.TernaryState
import com.example.studio.persistence.IpfsHttpRpcClient
import com.example.studio.persistence.TorOnionMeshClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AegisP9ToP11Test {

    @Test
    fun `p10 open interop exports JSON-LD PROV-O, ServiceNow, and Foundry formats and imports back into kernel`() {
        val kernel = PiumartaKernel()
        kernel.setTernarySlot("ItsmCore_vt", "incident_sla", "15m", TernaryState.RESOLVED)
        val adapter = AegisOpenInteropAdapter(kernel)
        val sampleReceipt = ApprovalReceipt(
            id = "rcpt-01",
            nodeId = "appr_cab",
            nodeLabel = "CAB Sign-Off",
            actorName = "Freddie",
            role = "CAB Lead",
            decision = ApprovalDecision.APPROVED,
            comment = "Verified UKI digest",
            timestampIso = "12:00:00",
            epistemicState = "RESOLVED (+1)",
        )

        val jsonLd = adapter.export(InteropExportFormat.JSON_LD_PROV_O, listOf(sampleReceipt))
        assertTrue(jsonLd.contains("\"@context\""))
        assertTrue(jsonLd.contains("http://www.w3.org/ns/prov#"))
        assertTrue(jsonLd.contains("urn:aegis:approval:rcpt-01"))

        val snow = adapter.export(InteropExportFormat.SERVICENOW_TABLE, listOf(sampleReceipt))
        assertTrue(snow.contains("sysapproval_approver"))
        assertTrue(snow.contains("\"state\": \"approved\""))

        val foundry = adapter.export(InteropExportFormat.FOUNDRY_ONTOLOGY, listOf(sampleReceipt))
        assertTrue(foundry.contains("aegis-sovereign-os"))
        assertTrue(foundry.contains("ApprovalReceipt"))

        // Import ServiceNow payload into a fresh kernel and verify live ternary slot mutation
        val targetKernel = PiumartaKernel()
        val targetAdapter = AegisOpenInteropAdapter(targetKernel)
        val receipt = targetAdapter.importInterchangeBundle(snow)
        assertTrue(receipt.importedEntities >= 1)
        assertTrue(receipt.mutatedSlots >= 1)
        assertEquals(TernaryState.RESOLVED, targetKernel.getTernarySlot("SnowMigrator_vt", "snow_rcpt-01")?.state)
    }

    @Test
    fun `p10 ipfs client computes deterministic RFC base32 CIDv1 multihash`() {
        val ipfs = IpfsHttpRpcClient()
        val payload = """{"schema":"aegis.epoch0/v1","objects":21}""".toByteArray(Charsets.UTF_8)
        val cid1 = ipfs.computeLocalCidV1(payload)
        val cid2 = ipfs.computeLocalCidV1(payload)
        val otherCid = ipfs.computeLocalCidV1("different".toByteArray(Charsets.UTF_8))

        assertTrue("CIDv1 must start with multibase 'b' + 'afk'", cid1.startsWith("bafk"))
        assertEquals(cid1, cid2)
        assertNotEquals(cid1, otherCid)
    }

    @Test
    fun `p10 tor mesh client derives valid 56-char v3 onion addresses, validates checksums, and computes XOR distance`() {
        val tor = TorOnionMeshClient()
        val addrA = tor.deriveV3OnionAddress("aegis-node-alpha-ed25519-pub-seed-32b".toByteArray())
        val addrB = tor.deriveV3OnionAddress("aegis-node-beta-ed25519-pub-seed-32b".toByteArray())

        assertTrue(addrA.endsWith(".onion"))
        assertEquals(56, addrA.removeSuffix(".onion").length)
        assertTrue(tor.isValidV3OnionAddress(addrA))
        assertTrue(tor.isValidV3OnionAddress(addrB))
        assertFalse(tor.isValidV3OnionAddress("invalid-short.onion"))
        // Tamper one character -> checksum must fail
        val tampered = (if (addrA[0] == 'a') 'b' else 'a') + addrA.substring(1)
        assertFalse(tor.isValidV3OnionAddress(tampered))

        val distAB = tor.kademliaXorDistanceHex(addrA, addrB)
        val distBA = tor.kademliaXorDistanceHex(addrB, addrA)
        assertEquals(distAB, distBA) // XOR metric symmetry
        assertEquals("0x00000000", tor.kademliaXorDistanceHex(addrA, addrA))
    }

    @Test
    fun `p11 hardware attestation signs envelopes, rotates keys, and rejects revoked-key envelopes`() {
        val mgr = AegisHardwareAttestationManager()
        val canonical = """{"knot":"GEN-001","objects":21}"""

        val key1 = mgr.ensureActiveKey()
        val env1 = mgr.signCanonicalSeed(canonical, epoch = 0)
        assertTrue(mgr.verifyEnvelopeWithRevocation(env1).verified)

        // Rotate key and revoke prior key
        val key2 = mgr.rotateSigningKey(revokePrevious = true)
        assertNotEquals(key1.keyId, key2.keyId)
        val snap = mgr.snapshot()
        assertTrue(key1.keyId in snap.revokedKeyIds)

        // Envelope signed by revoked key1 must now be rejected by CRL enforcement
        val checkOld = mgr.verifyEnvelopeWithRevocation(env1)
        assertFalse(checkOld.verified)
        assertTrue(checkOld.detail.contains("revocation list"))

        // Envelope signed by active key2 verifies cleanly
        val env2 = mgr.signCanonicalSeed(canonical, epoch = 1)
        assertTrue(mgr.verifyEnvelopeWithRevocation(env2).verified)
    }

    @Test
    fun `p11 multi-node epistemic federation enforces commutative, associative, idempotent Freddie 4-state lattice`() {
        val kernelA = PiumartaKernel()
        val fedA = AegisEpistemicFederationEngine("node-a", kernelA)

        val sUnobserved = FederatedEpistemicSlot("Fed_vt", "gate", "init", TernaryState.UNOBSERVED, 5, "n1")
        val sUnbound = FederatedEpistemicSlot("Fed_vt", "gate", "pending", TernaryState.UNBOUND, 5, "n2")
        val sResolved = FederatedEpistemicSlot("Fed_vt", "gate", "ok", TernaryState.RESOLVED, 5, "n3")
        val sRejected = FederatedEpistemicSlot("Fed_vt", "gate", "tamper", TernaryState.REJECTED, 5, "n4")

        // Idempotency
        assertEquals(sResolved, fedA.joinEpistemicSlots(sResolved, sResolved))
        // Commutativity
        assertEquals(fedA.joinEpistemicSlots(sResolved, sUnbound), fedA.joinEpistemicSlots(sUnbound, sResolved))
        assertEquals(fedA.joinEpistemicSlots(sResolved, sRejected), fedA.joinEpistemicSlots(sRejected, sResolved))
        // Safety veto dominance within same epoch
        assertEquals(TernaryState.REJECTED, fedA.joinEpistemicSlots(sResolved, sRejected).state)
        // Associativity
        assertEquals(
            fedA.joinEpistemicSlots(fedA.joinEpistemicSlots(sUnobserved, sUnbound), sResolved),
            fedA.joinEpistemicSlots(sUnobserved, fedA.joinEpistemicSlots(sUnbound, sResolved)),
        )

        // Full JSON delta merge across two independent kernels
        val kernelB = PiumartaKernel()
        val fedB = AegisEpistemicFederationEngine("node-b", kernelB)
        kernelA.setTernarySlot("Federation_vt", "uki_hash", "ok_a", TernaryState.RESOLVED)
        val deltaFromB = fedB.encodeDeltaJson(
            nodeId = "node-b",
            epoch = kernelA.snapshot().epoch,
            slots = listOf(
                FederatedEpistemicSlot("Federation_vt", "uki_hash", "veto_b", TernaryState.REJECTED, kernelA.snapshot().epoch, "node-b"),
            ),
        )
        val mergeReport = fedA.mergeRemoteDeltaJson(deltaFromB, "node-b.onion")
        assertEquals(1, mergeReport.vetoConflicts)
        assertEquals(TernaryState.REJECTED, kernelA.getTernarySlot("Federation_vt", "uki_hash")?.state)
    }

    @Test
    fun `bpmn 2_0 xml importer round-trips aegis exports and imports external camunda xml`() {
        val engine = com.example.studio.bpmn.BpmnApprovalEngine(PiumartaKernel(), persistence = null)
        val original = com.example.studio.bpmn.BpmnPresets.cabChangeApproval()
        val xml = engine.exportBpmnXml(original)
        val roundTripped = engine.importBpmnXml(xml)

        assertEquals(original.id, roundTripped.id)
        assertEquals(original.nodes.size, roundTripped.nodes.size)
        assertEquals(original.flows.size, roundTripped.flows.size)
        val cabNode = roundTripped.nodes.first { it.id == "appr_cab" }
        assertEquals("CAB Lead", cabNode.approverRole)
        assertTrue(engine.validateWorkflow(roundTripped).isDeadlockFree)

        // External Camunda-style BPMN 2.0 XML without DI bounds -> autoLayout + candidateGroups mapping
        val camundaXml = """
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL" xmlns:camunda="http://camunda.org/schema/1.0/bpmn">
              <process id="camunda_release" name="Camunda Release Gate">
                <startEvent id="s1" name="Open" />
                <userTask id="u1" name="Security Review" camunda:candidateGroups="SecOps" />
                <endEvent id="e1" name="Done" />
                <sequenceFlow id="sf1" sourceRef="s1" targetRef="u1" />
                <sequenceFlow id="sf2" sourceRef="u1" targetRef="e1" name="approved" />
              </process>
            </definitions>
        """.trimIndent()
        val parsed = engine.importBpmnXml(camundaXml)
        assertEquals("Camunda Release Gate", parsed.name)
        assertEquals(3, parsed.nodes.size)
        assertEquals("SecOps", parsed.nodes.first { it.id == "u1" }.approverRole)
        assertEquals(com.example.studio.bpmn.BpmnFlowCondition.APPROVED, parsed.flows.first { it.id == "sf2" }.condition)
    }

    @Test
    fun `hardware crl json codec persists revocations and ws broker protocol encodes federation deltas and tv fleet telemetry`() {
        val mgr1 = AegisHardwareAttestationManager()
        val k1 = mgr1.ensureActiveKey()
        mgr1.rotateSigningKey(revokePrevious = true)
        val exportedCrl = mgr1.exportRevocationStateJson()

        val mgr2 = AegisHardwareAttestationManager()
        mgr2.restoreRevocationStateJson(exportedCrl)
        assertTrue(k1.keyId in mgr2.snapshot().revokedKeyIds)

        val fed = AegisEpistemicFederationEngine("node-alpha", PiumartaKernel())
        val delta = fed.encodeDeltaJson(
            "node-alpha",
            9,
            listOf(FederatedEpistemicSlot("Federation_vt", "gate_ok", "yes", TernaryState.RESOLVED, 9, "node-alpha")),
        )
        val wireFrame = com.example.runtime.TelemetryBrokerProtocol.encodeFederationDelta(delta)
        val decoded = com.example.runtime.TelemetryBrokerProtocol.decodeInbound(wireFrame)
        assertTrue(decoded is com.example.runtime.TelemetryBrokerInboundEvent.FederationDelta)
        assertTrue((decoded as com.example.runtime.TelemetryBrokerInboundEvent.FederationDelta).deltaJson.contains("node-alpha"))

        val tvSnap = com.example.runtime.TvWallboardSnapshot(
            projectName = "aegis",
            epoch0Hash = "abc",
            epoch0ObjectCount = 21,
            vts46To48Pass = 43,
            vts46To48Total = 43,
            vts01To45Pass = 41,
            vts01To45Total = 41,
            sovereignMountPath = "/obj/aegis",
            mountedVTablesCount = 54,
            piumartaEpoch = 9,
            monorepoPackages = listOf("@aegis/kernel"),
            activeChannel = 1,
            activeSdlcPhase = "P2",
            s3Mode = "S3_WRITE_THROUGH",
            s3BucketDisplay = "aegis-bucket",
            s3Region = "eu-north-1",
            copilotRole = "Architect",
            copilotModel = "Gemini",
            copilotThreads = 1,
            kanban = com.example.runtime.TvKanbanSummary(1, 1, 1, 1),
            channels = emptyList(),
            timestampIso = "12:00:00",
            federatedPeerCount = 3,
            hardwareAttestationBacking = "KS_STRONGBOX",
            pendingBpmnApprovals = 2,
            vtableHierarchy = listOf(
                com.example.runtime.TvVTableNode(
                    name = "object_vt",
                    parent = "",
                    domain = "Bootstrap",
                    slotCount = 2,
                    methodCount = 4,
                    sendCount = 14,
                    epistemicSymbol = "1",
                    isBootstrapKnot = true,
                    telemetryHint = "root_invariant=self_describing",
                ),
                com.example.runtime.TvVTableNode(
                    name = "vtable_vt",
                    parent = "object_vt",
                    domain = "Bootstrap",
                    slotCount = 3,
                    methodCount = 3,
                    sendCount = 22,
                    epistemicSymbol = "1",
                    isBootstrapKnot = true,
                    telemetryHint = "knot_degree=5",
                ),
            ),
        )
        val tvJson = com.example.runtime.AegisTvWallboardRenderer.renderJsonSnapshot(tvSnap)
        assertTrue(tvJson.contains("\"federatedPeerCount\":3"))
        assertTrue(tvJson.contains("\"hardwareAttestationBacking\":\"KS_STRONGBOX\""))
        assertTrue(tvJson.contains("\"pendingBpmnApprovals\":2"))
        assertTrue(tvJson.contains("\"vtableHierarchy\":["))
        assertTrue(tvJson.contains("\"name\":\"vtable_vt\""))
        assertTrue(tvJson.contains("\"isBootstrapKnot\":true"))

        val html = com.example.runtime.AegisTvWallboardRenderer.renderPanasonicHtml(tvSnap, livePollEnabled = false)
        assertTrue(html.contains("id=\"vtable-inspector-panel\""))
        assertTrue(html.contains("VTable Inspector"))
        assertTrue(html.contains("renderVTableInspector"))
        assertTrue(html.contains("__aegisSelectVTable"))
        assertTrue(html.contains("d3.min.js"))
        assertTrue(html.contains("id=\"vtable-trend-chart\""))
        assertTrue(html.contains("renderVTableSendTrend"))
        assertTrue(html.contains("vtableSendHistory"))
    }
}
