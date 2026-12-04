package com.example

import com.example.aegis.kernel.AegisEventBus
import com.example.aegis.kernel.AegisGenesisKernel
import com.example.aegis.kernel.AegisSovereignOsBridge
import com.example.runtime.AegisLanTvServer
import com.example.runtime.AegisUnifiedApi
import com.example.runtime.TvWallboardSnapshot
import com.example.studio.bpmn.BpmnApprovalEngine
import com.example.studio.kernel.PiumartaKernel
import com.example.studio.sdlc.SdlcGovernanceEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

class AegisUnifiedTowerAndTruffleApiTest {

    @Test
    fun `unified api compiles circular binary tower, DSL API routes, DSL IDE, and Truffle polyglot modules`() {
        val bus = AegisEventBus()
        val piumarta = PiumartaKernel(eventBus = bus)
        val genesis = AegisGenesisKernel()
        val bridge = AegisSovereignOsBridge(genesis, piumarta, eventBus = bus)
        val bpmn = BpmnApprovalEngine(piumarta, persistence = null)
        val sdlc = SdlcGovernanceEngine(piumarta)
        val unified = AegisUnifiedApi(bus, piumarta, genesis, bridge, bpmn, sdlc)

        // 1. Run full circular meta-compiler -> binary tower via Unified API
        val towerRes = unified.dispatch(
            module = "metacompiler",
            selector = "run_circular_tower",
            params = buildJsonObject { put("target", "aarch64") },
            source = "unit-test",
        )
        assertTrue("Circular tower dispatch failed: ${towerRes.output}", towerRes.ok)
        val towerJson = Json.parseToJsonElement(towerRes.dataJson).jsonObject
        assertEquals("true", towerJson["allStagesVerified"]!!.jsonPrimitive.content)
        assertTrue(towerJson["circularFixpointHash"]!!.jsonPrimitive.content.length == 64)

        // 2. Register a Truffle polyglot module (e.g. Python/Ruby/JS/WASM/LLVM) exposed in DSL IDE & API
        val truffleRes = unified.dispatch(
            module = "truffle",
            selector = "register_module",
            params = buildJsonObject {
                put("moduleName", "risk_scorer")
                put("language", "python")
                put("source", "def score(severity): return 95 if severity == 'P1' else 40")
            },
            source = "unit-test",
        )
        assertTrue("Truffle module registration failed: ${truffleRes.output}", truffleRes.ok)

        // 3. Export tower state via HTTP GET /api/v1/tower
        val snap = TvWallboardSnapshot(
            projectName = "aegis",
            epoch0Hash = "fnv1a64:deadbeef12345678",
            epoch0ObjectCount = 21,
            vts46To48Pass = 43,
            vts46To48Total = 43,
            vts01To45Pass = 41,
            vts01To45Total = 41,
            sovereignMountPath = "/obj/aegis",
            mountedVTablesCount = 52,
            piumartaEpoch = 7,
            monorepoPackages = listOf("@aegis/app", "@aegis/metacompiler", "@aegis/runtime"),
            activeChannel = 1,
            activeSdlcPhase = "P2 · Implement",
            s3Mode = "LOCAL",
            s3BucketDisplay = "aegis-sovereign-seed-eu-north-1",
            s3Region = "eu-north-1",
            copilotRole = "Architect",
            copilotModel = "Gemini 3.8 Flash",
            copilotThreads = 1,
            kanban = com.example.runtime.TvKanbanSummary(1, 1, 1, 1),
            channels = listOf(com.example.runtime.TvChannelSummary(1, "ch-1", "Overview", "Studio", "Ready")),
            timestampIso = "16:45:00",
        )
        val server = AegisLanTvServer(
            snapshotProvider = { snap },
            unifiedApi = unified,
        )
        try {
            val st = server.start(preferredPort = 0)
            val conn = URL("http://127.0.0.1:${st.port}/api/v1/tower").openConnection() as HttpURLConnection
            assertEquals(200, conn.responseCode)
            val body = conn.inputStream.bufferedReader().readText()
            val obj = Json.parseToJsonElement(body).jsonObject
            assertTrue(obj["moduleBinaries"]!!.jsonArray.isNotEmpty())
            assertTrue(obj["truffleModules"]!!.jsonArray.any { it.jsonObject["moduleName"]!!.jsonPrimitive.content == "risk_scorer" })
            assertTrue(obj["idePanels"]!!.jsonArray.isNotEmpty())
            conn.disconnect()
        } finally {
            server.stop()
        }
    }
}
