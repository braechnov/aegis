package com.example

import com.example.aegis.kernel.AegisEventBus
import com.example.aegis.kernel.AegisGenesisKernel
import com.example.aegis.kernel.AegisSovereignOsBridge
import com.example.runtime.AegisLanTvServer
import com.example.runtime.AegisUnifiedApi
import com.example.runtime.TableauAggregation
import com.example.runtime.TableauClientPlatform
import com.example.runtime.TableauMarkType
import com.example.runtime.TableauQueryRequest
import com.example.runtime.TvChannelSummary
import com.example.runtime.TvKanbanSummary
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

class AegisTableauUnifiedTest {

    private fun createApi(): Triple<AegisEventBus, PiumartaKernel, AegisUnifiedApi> {
        val bus = AegisEventBus()
        val piumarta = PiumartaKernel(eventBus = bus)
        val genesis = AegisGenesisKernel()
        val bridge = AegisSovereignOsBridge(genesis, piumarta, eventBus = bus)
        val bpmn = BpmnApprovalEngine(piumarta, persistence = null)
        val sdlc = SdlcGovernanceEngine(piumarta)
        val api = AegisUnifiedApi(bus, piumarta, genesis, bridge, bpmn, sdlc)
        return Triple(bus, piumarta, api)
    }

    private fun sampleSnapshot(channel: Int = 5): TvWallboardSnapshot = TvWallboardSnapshot(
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
        monorepoPackages = listOf("@aegis/app", "@aegis/kernel", "@aegis/runtime"),
        activeChannel = channel,
        activeSdlcPhase = "P2 · Implement",
        s3Mode = "LOCAL_FALLBACK_UNCONFIGURED",
        s3BucketDisplay = "aegis-sovereign-seed-eu-north-1",
        s3Region = "eu-north-1",
        copilotRole = "Architect",
        copilotModel = "Gemini 3.8 Flash",
        copilotThreads = 2,
        kanban = TvKanbanSummary(backlog = 2, inProgress = 2, review = 1, done = 4),
        channels = (1..9).map { ch ->
            TvChannelSummary(ch, "ch-$ch", "Channel $ch", "Studio", "Summary $ch")
        },
        timestampIso = "15:00:00",
    )

    @Test
    fun `unified tableau engine produces identical vizql workbook across web android and ios`() {
        val (_, _, api) = createApi()

        val androidWb = api.tableauEngine.buildWorkbook(TableauClientPlatform.ANDROID)
        val webWb = api.tableauEngine.buildWorkbook(TableauClientPlatform.WEB)
        val iosWb = api.tableauEngine.buildWorkbook(TableauClientPlatform.IOS)

        assertEquals(androidWb.workbookId, webWb.workbookId)
        assertEquals(webWb.workbookId, iosWb.workbookId)
        assertEquals(androidWb.surfaceDescriptor.parityHash, webWb.surfaceDescriptor.parityHash)
        assertEquals(webWb.surfaceDescriptor.parityHash, iosWb.surfaceDescriptor.parityHash)
        assertEquals(3, androidWb.allPlatformDescriptors.size)
        assertTrue(androidWb.activeSheet.points.isNotEmpty())
        assertTrue(
            androidWb.availableDataSources.containsAll(
                listOf("kernel_vtables", "metacompiler_grammars", "workflow_pipelines", "ledger_stores", "eventbus_stream"),
            ),
        )
        assertFalse(
            "Tableau availableDataSources must not expose sys_* names",
            androidWb.availableDataSources.any { it.startsWith("sys_") },
        )

        // Interactive VizQL query with aggregation, mark type, and cross-filter
        val ringQuery = TableauQueryRequest(
            dataSource = "workflow_pipelines",
            markType = TableauMarkType.DISTRIBUTION_RING,
            aggregation = TableauAggregation.COUNT,
            searchFilter = "",
        )
        val queried = api.tableauEngine.executeQuery(ringQuery, TableauClientPlatform.IOS)
        assertEquals(TableauClientPlatform.IOS, queried.targetPlatform)
        assertEquals(TableauMarkType.DISTRIBUTION_RING, queried.activeSheet.markType)
        assertEquals("SwiftUI + Charts Declarative Spec", queried.surfaceDescriptor.uiFramework)
        assertTrue(queried.surfaceDescriptor.declarativeRootSpec.contains("TableauUnifiedWorkbookView"))
    }

    @Test
    fun `unified api dispatches tableau module messages purely through eventbus`() {
        val (bus, _, api) = createApi()
        val before = bus.totalCount()

        val wbRes = api.dispatch(
            module = "tableau",
            selector = "get_workbook",
            params = buildJsonObject { put("platform", "ios") },
            source = "unit-test",
        )
        assertTrue(wbRes.ok)
        assertEquals("tableau", wbRes.module)
        assertTrue(bus.totalCount() > before)

        val vizRes = api.dispatch(
            module = "tableau",
            selector = "query_viz",
            params = buildJsonObject {
                put("platform", "web")
                put("dataSource", "kernel_vtables")
                put("markType", "trend_line")
                put("aggregation", "avg")
            },
            source = "unit-test",
        )
        assertTrue(vizRes.ok)
        val jsonObj = Json.parseToJsonElement(vizRes.dataJson).jsonObject
        assertEquals("web", jsonObj["targetPlatform"]!!.jsonPrimitive.content)
        assertEquals("trend_line", jsonObj["activeSheet"]!!.jsonObject["markType"]!!.jsonPrimitive.content)

        val bundleRes = api.dispatch(
            module = "tableau",
            selector = "export_client_bundle",
            params = buildJsonObject { put("platform", "ios") },
            source = "unit-test",
        )
        assertTrue(bundleRes.ok)
        val bundleObj = Json.parseToJsonElement(bundleRes.dataJson).jsonObject
        assertTrue(bundleObj["platforms"]!!.jsonArray.size == 3)
        assertTrue(bundleObj["swiftUiViewManifest"]!!.jsonPrimitive.content.contains("NavigationSplitView"))
    }

    @Test
    fun `lan server serves self contained tableau web app and cross platform json endpoints`() {
        val (_, _, api) = createApi()
        val server = AegisLanTvServer(
            snapshotProvider = { sampleSnapshot() },
            unifiedApi = api,
        )
        try {
            val status = server.start(preferredPort = 0)
            assertTrue(status.isRunning)

            // 1. Live Tableau Web SPA at GET /tableau (zero external CDN URLs)
            val htmlConn = URL("http://127.0.0.1:${status.port}/tableau").openConnection() as HttpURLConnection
            assertEquals(200, htmlConn.responseCode)
            val html = htmlConn.inputStream.bufferedReader().readText()
            htmlConn.disconnect()
            assertFalse("Tableau Web HTML must not rely on external CDN scripts", html.contains("https://cdn"))
            assertTrue(html.contains("<svg"))
            assertTrue(html.contains("/api/v1/dispatch"))
            assertTrue(html.contains("Web"))
            assertTrue(html.contains("Android"))
            assertTrue(html.contains("iOS"))

            // 2. Cross-platform declarative JSON spec at GET /api/v1/tableau?platform=ios
            val iosConn = URL("http://127.0.0.1:${status.port}/api/v1/tableau?platform=ios").openConnection() as HttpURLConnection
            assertEquals(200, iosConn.responseCode)
            val iosBody = iosConn.inputStream.bufferedReader().readText()
            iosConn.disconnect()
            val iosJson = Json.parseToJsonElement(iosBody).jsonObject
            assertEquals("ios", iosJson["targetPlatform"]!!.jsonPrimitive.content)
            assertEquals("aegis-unified-tableau", iosJson["workbookId"]!!.jsonPrimitive.content)
        } finally {
            server.stop()
        }
    }
}
