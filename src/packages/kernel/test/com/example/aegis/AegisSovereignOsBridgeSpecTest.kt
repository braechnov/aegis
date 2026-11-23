package com.example.aegis

import com.example.aegis.data.AegisCorpus
import com.example.aegis.kernel.AegisGenesisKernel
import com.example.aegis.kernel.AegisSovereignOsBridge
import com.example.studio.kernel.PiumartaKernel
import com.example.studio.kernel.TernaryState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SEALED IMMUTABLE SOVEREIGN OS BRIDGE & P4->P5 CLOSURE BDD/TDD SPEC (RULES-001).
 * Authored RED-FIRST prior to production bridge code. Never weaken or edit assertions to force GREEN.
 */
class AegisSovereignOsBridgeSpecTest {

    @Test
    fun `Aegis M3-M1 SPOTs mount cleanly into Sovereign OS Piumarta _vt kernel under obj aegis VFS`() {
        val aegisKernel = AegisGenesisKernel()
        val piumartaKernel = PiumartaKernel()
        val bridge = AegisSovereignOsBridge(aegisKernel, piumartaKernel)

        val mount = bridge.syncSpotsToSovereignVfs()
        assertTrue("Bridge must mount at least 6 vtables into Piumarta kernel", mount.mountedVTables.size >= 6)
        assertTrue("ObjVfs_vt must record /obj/aegis mount point", mount.vfsMountPath == "/obj/aegis")

        // Verify Freddie 4-state ternary slots on ObjVfs_vt & AegisBridge_vt
        val vfsSlot = piumartaKernel.getTernarySlot("ObjVfs_vt", "aegis_mount")
        assertNotNull("ObjVfs_vt.aegis_mount slot must exist", vfsSlot)
        assertEquals("/obj/aegis", vfsSlot?.value)
        assertEquals(TernaryState.RESOLVED, vfsSlot?.state)

        val incidentSlot = piumartaKernel.getTernarySlot("Aegis_Incident_vt", "curie")
        assertNotNull("Aegis_Incident_vt must be projected into Piumarta kernel", incidentSlot)
        assertEquals("itsm:Incident", incidentSlot?.value)
        assertEquals(TernaryState.RESOLVED, incidentSlot?.state)

        // Verify live Piumarta message dispatches directly invoke Aegis kernel operations
        val compileOut = piumartaKernel.send("AegisBridge_vt", "s_compileToImage")
        assertTrue("s_compileToImage via Piumarta send must verify stage1===stage2===stage3", compileOut.contains("stage1===stage2===stage3"))

        val astOut = piumartaKernel.send("AegisBridge_vt", "s_toAST", "itsm:Incident")
        assertTrue("s_toAST via Piumarta send must project itsm:Incident AstNode", astOut.contains("AstNode(ns=itsm:Incident"))

        val lookupOut = piumartaKernel.send("AegisBridge_vt", "trace_lookups", "itsm:Incident")
        assertTrue("trace_lookups via Piumarta send must resolve 5/5 LOOKUP-001 mechanisms", lookupOut.contains("5/5"))

        val slotSyncOut = piumartaKernel.send("AegisBridge_vt", "sync_spot_slot", "itsm:Incident|sla_status|verified_p5|1")
        assertTrue("sync_spot_slot must confirm update", slotSyncOut.contains("RESOLVED"))
        assertEquals("verified_p5", piumartaKernel.getTernarySlot("Aegis_Incident_vt", "sla_status")?.value)
    }

    @Test
    fun `RIP-004 is reconciled and P0 through P5 build phases are verified for sovereign release`() {
        val rip004 = AegisCorpus.initialRippleEvents.firstOrNull { it.id == "RIP-004" }
        assertNotNull("RIP-004 must exist in ripple audit log", rip004)
        assertTrue("RIP-004 must be reconciled before P5 closure", rip004!!.reconciled)
        assertTrue("All initial ripple audit events must be reconciled", AegisCorpus.initialRippleEvents.all { it.reconciled })

        val p4 = AegisCorpus.buildPhases.first { it.code == "P4" }
        val p5 = AegisCorpus.buildPhases.first { it.code == "P5" }
        assertEquals("P4 must be verified", "verified", p4.status)
        assertEquals("P5 must be verified for sovereign release", "verified", p5.status)
    }
}
