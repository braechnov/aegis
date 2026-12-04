package com.example

import com.example.aegis.kernel.AegisEventBus
import com.example.aegis.kernel.AegisGenesisKernel
import com.example.aegis.kernel.AegisSovereignOsBridge
import com.example.runtime.AegisLanTvServer
import com.example.runtime.AegisUnifiedApi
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

class AegisUnifiedApiAndEventBusTest {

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
        monorepoPackages = listOf("@aegis/app", "@aegis/kernel", "@aegis/metacompiler", "@aegis/runtime"),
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
    fun `pure eventbus captures piumarta kernel sends, slot mutations, and unified adapter dispatches`() {
        val bus = AegisEventBus()
        val piumarta = PiumartaKernel(eventBus = bus)
        val genesis = AegisGenesisKernel()
        val bridge = AegisSovereignOsBridge(genesis, piumarta, eventBus = bus)
        val bpmn = BpmnApprovalEngine(piumarta, persistence = null)
        val sdlc = SdlcGovernanceEngine(piumarta)
        val unified = AegisUnifiedApi(
            eventBus = bus,
            piumartaKernel = piumarta,
            genesisKernel = genesis,
            sovereignBridge = bridge,
            bpmnEngine = bpmn,
            sdlcEngine = sdlc,
        )

        val beforeTotal = bus.totalCount()
        val sendRes = unified.dispatch(
            module = "kernel",
            selector = "send",
            params = buildJsonObject {
                put("receiver", "ProbeKernel_vt")
                put("selector", "#probe")
                put("arg", "helloworld")
            },
            source = "unit-test",
        )
        assertTrue("Expected unified send to succeed: ${sendRes.output}", sendRes.ok)
        assertEquals("42", sendRes.output)

        // Single polymorphic send loop handles all DB/ledger adapters without per-table switch loops
        val dbRes = unified.dispatch(
            module = "persistence",
            selector = "adapter_roundtrip",
            params = buildJsonObject { put("adapter", "sqlite") },
            source = "unit-test",
        )
        assertTrue("Expected adapter roundtrip via unified dispatch: ${dbRes.output}", dbRes.ok)

        val events = bus.recentEvents(200)
        assertTrue("EventBus must record new message dispatches", bus.totalCount() > beforeTotal)
        assertTrue(events.any { it.receiver == "ProbeKernel_vt" && it.selector.contains("probe") })
        assertTrue(events.any { it.module == "persistence" && it.selector == "adapter_roundtrip" })
    }

    @Test
    fun `unified api supports continuous development of workflows, metacompiler, dsl compilers, and dynamic routes`() {
        val bus = AegisEventBus()
        val piumarta = PiumartaKernel(eventBus = bus)
        val genesis = AegisGenesisKernel()
        val bridge = AegisSovereignOsBridge(genesis, piumarta, eventBus = bus)
        val bpmn = BpmnApprovalEngine(piumarta, persistence = null)
        val sdlc = SdlcGovernanceEngine(piumarta)
        val unified = AegisUnifiedApi(
            eventBus = bus,
            piumartaKernel = piumarta,
            genesisKernel = genesis,
            sovereignBridge = bridge,
            bpmnEngine = bpmn,
            sdlcEngine = sdlc,
        )

        // 1. Create a BPMN workflow cleanly via unified API + EventBus
        val wfRes = unified.dispatch(
            module = "workflows",
            selector = "create_bpmn",
            params = buildJsonObject {
                put("id", "wf-mcp-continuous-dev")
                put("name", "MCP Continuous Compiler Promotion")
                put("approverRole", "Kernel Architect")
                put("targetVTable", "MetaCompiler_vt")
                put("targetSelector", "#verify")
                put("autoStart", true)
            },
            source = "mcp-test",
        )
        assertTrue("Workflow creation failed: ${wfRes.output}", wfRes.ok)
        assertTrue(wfRes.output.contains("wf-mcp-continuous-dev"))
        assertEquals(1, unified.listCustomWorkflows().count { it.id == "wf-mcp-continuous-dev" })

        // 2. Modify a metacompiler grammar definition and verify fixpoint
        val customGrammar = """
            .SYNTAX PROG
            STMT = 'emit' .STRING .OUT('RESULT=' *) ;
            PROG = '.LANG' ${'$'} STMT '.END' ;
            .END
        """.trimIndent()
        val metaRes = unified.dispatch(
            module = "metacompiler",
            selector = "update_grammar",
            params = buildJsonObject {
                put("id", "aegis-emit-lang")
                put("name", "Minimal Emit Language")
                put("grammar", customGrammar)
                put("sampleInput", ".LANG emit 'ok' .END")
            },
            source = "mcp-test",
        )
        assertTrue("Metacompiler grammar update failed: ${metaRes.output}", metaRes.ok)
        assertTrue(metaRes.output.contains("fixpoint"))

        // 3. Compile a program written in the modified DSL compiler and register + call a live VTable method
        val evalRes = unified.dispatch(
            module = "compiler",
            selector = "compile_with_grammar",
            params = buildJsonObject {
                put("grammarId", "aegis-emit-lang")
                put("program", ".LANG emit 'hello_aegis' .END")
            },
            source = "mcp-test",
        )
        assertTrue("DSL compile failed: ${evalRes.output}", evalRes.ok)
        assertTrue(evalRes.output.contains("hello_aegis"))

        val dslRes = unified.dispatch(
            module = "compiler",
            selector = "eval_cola_dsl",
            params = buildJsonObject {
                put(
                    "source",
                    """
                    .COLA
                    vtable CustomDsl_vt : object_vt [
                      method greet "dsl:hello"
                    ]
                    send CustomDsl_vt greet ("world")
                    .END
                    """.trimIndent(),
                )
            },
            source = "mcp-test",
        )
        assertTrue("COLA DSL eval failed: ${dslRes.output}", dslRes.ok)
        assertEquals("dsl:hello(world)", piumarta.send("CustomDsl_vt", "greet", "world"))

        // 4. Define an API endpoint in DSL/metadata backed by pure EventBus dispatch
        val regRouteRes = unified.dispatch(
            module = "api",
            selector = "register_route",
            params = buildJsonObject {
                put("path", "/api/v1/custom/hello")
                put("module", "kernel")
                put("selector", "send")
                put("receiver", "ProbeKernel_vt")
                put("vtableSelector", "probe")
                put("defaultArg", "helloworld")
            },
            source = "mcp-test",
        )
        assertTrue("Dynamic route registration failed: ${regRouteRes.output}", regRouteRes.ok)

        val customInvoke = unified.invokeDynamicRoute("/api/v1/custom/hello", buildJsonObject { })
        assertTrue(customInvoke != null && customInvoke.ok)
        assertEquals("42", customInvoke!!.output)

        // 5. Inspect native-code refactoring TODO audit
        val todoRes = unified.dispatch("api", "audit_native_todos", buildJsonObject { }, source = "mcp-test")
        assertTrue("Native TODO audit should report targets", todoRes.ok)
        val parsed = Json.parseToJsonElement(todoRes.dataJson).jsonObject
        val items = parsed["items"]!!.jsonArray
        assertTrue("Expected >= 4 native TODO audit targets, got ${items.size}", items.size >= 4)
        assertFalse(items.first().jsonObject["tag"]!!.jsonPrimitive.content.isBlank())
    }

    @Test
    fun `embedded lan server exposes unified dispatch, schema, eventbus, todos, and dynamic dsl routes over http`() {
        val bus = AegisEventBus()
        val piumarta = PiumartaKernel(eventBus = bus)
        val genesis = AegisGenesisKernel()
        val bridge = AegisSovereignOsBridge(genesis, piumarta, eventBus = bus)
        val bpmn = BpmnApprovalEngine(piumarta, persistence = null)
        val sdlc = SdlcGovernanceEngine(piumarta)
        val unified = AegisUnifiedApi(bus, piumarta, genesis, bridge, bpmn, sdlc)

        val server = AegisLanTvServer(
            snapshotProvider = { sampleSnapshot() },
            unifiedApi = unified,
        )
        try {
            val status = server.start(preferredPort = 0)
            assertTrue(status.isRunning)

            // 1. Schema endpoint lists all unified codebase modules
            val schemaConn = URL("http://127.0.0.1:${status.port}/api/v1/schema").openConnection() as HttpURLConnection
            assertEquals(200, schemaConn.responseCode)
            val schemaBody = schemaConn.inputStream.bufferedReader().readText()
            assertTrue(schemaBody.contains("\"modules\""))
            assertTrue(schemaBody.contains("metacompiler"))
            assertTrue(schemaBody.contains("workflows"))
            schemaConn.disconnect()

            // 2. Unified HTTP POST /api/v1/dispatch invokes any module through EventBus
            val postConn = (URL("http://127.0.0.1:${status.port}/api/v1/dispatch").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            postConn.outputStream.use {
                it.write("""{"module":"kernel","selector":"send","params":{"receiver":"ProbeKernel_vt","selector":"probe","arg":"helloworld"}}""".toByteArray())
            }
            assertEquals(200, postConn.responseCode)
            val postBody = postConn.inputStream.bufferedReader().readText()
            assertTrue(postBody.contains("\"ok\":true"))
            assertTrue(postBody.contains("\"output\":\"42\""))
            postConn.disconnect()

            // 3. Register a dynamic route over HTTP and invoke it directly
            val regConn = (URL("http://127.0.0.1:${status.port}/api/v1/dispatch").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            regConn.outputStream.use {
                it.write("""{"module":"api","selector":"register_route","params":{"path":"/api/v1/custom/ping","module":"kernel","selector":"send","receiver":"ProbeKernel_vt","vtableSelector":"probe","defaultArg":"helloworld"}}""".toByteArray())
            }
            assertEquals(200, regConn.responseCode)
            regConn.disconnect()

            val customConn = URL("http://127.0.0.1:${status.port}/api/v1/custom/ping").openConnection() as HttpURLConnection
            assertEquals(200, customConn.responseCode)
            val customBody = customConn.inputStream.bufferedReader().readText()
            assertTrue(customBody.contains("\"output\":\"42\""))
            customConn.disconnect()

            // 4. EventBus & TODO audit endpoints
            val evtConn = URL("http://127.0.0.1:${status.port}/api/v1/events").openConnection() as HttpURLConnection
            assertEquals(200, evtConn.responseCode)
            assertTrue(evtConn.inputStream.bufferedReader().readText().contains("\"events\""))
            evtConn.disconnect()

            val todoConn = URL("http://127.0.0.1:${status.port}/api/v1/todos").openConnection() as HttpURLConnection
            assertEquals(200, todoConn.responseCode)
            assertTrue(todoConn.inputStream.bufferedReader().readText().contains("TODO(aegis-pure-dispatch)"))
            todoConn.disconnect()
        } finally {
            server.stop()
        }
    }

    @Test
    fun `independent table and vtable catalog avoids sys_ copycat names and lets users create, rename, and configure vtables`() {
        val bus = AegisEventBus()
        val piumarta = PiumartaKernel(eventBus = bus)
        val genesis = AegisGenesisKernel()
        val bridge = AegisSovereignOsBridge(genesis, piumarta, eventBus = bus)
        val bpmn = BpmnApprovalEngine(piumarta, persistence = null)
        val sdlc = SdlcGovernanceEngine(piumarta)
        val unified = AegisUnifiedApi(bus, piumarta, genesis, bridge, bpmn, sdlc)

        // 1. Verify sensible independent names and zero sys_* / sysId remnants
        val areas = unified.getAdminAreaCatalog()
        val tableNames = areas.map { it.tableName } + areas.flatMap { a -> a.instances.map { it.tableName } }
        assertTrue("Expected sensible kernel_vtables name", tableNames.contains("kernel_vtables"))
        assertTrue("Expected sensible workflow_pipelines name", tableNames.contains("workflow_pipelines"))
        assertTrue("Expected sensible ledger_stores name", tableNames.contains("ledger_stores"))
        assertFalse("Internal catalog must not use ServiceNow sys_* table names", tableNames.any { it.startsWith("sys_") })

        val schemaJson = unified.describeSchemaJson()
        assertTrue(schemaJson.contains("\"recordId\""))
        assertFalse(schemaJson.contains("\"sysId\""))
        assertFalse(schemaJson.contains("\"sys_vtable\""))

        // 2. User chooses a custom VTable name and spawns it via Unified API
        val createRes = unified.dispatch(
            module = "kernel",
            selector = "create_vtable",
            params = buildJsonObject {
                put("name", "TenantTelemetry_vt")
                put("parent", "object_vt")
                put("domain", "Telemetry")
            },
            source = "unit-test",
        )
        assertTrue("Expected custom VTable creation to succeed: ${createRes.output}", createRes.ok)
        assertTrue(piumarta.findVTable("TenantTelemetry_vt") != null)

        // 3. User renames a non-knot domain VTable cleanly while preserving identity/slots/sendCount
        val renameRes = unified.dispatch(
            module = "kernel",
            selector = "rename_vtable",
            params = buildJsonObject {
                put("currentName", "TenantTelemetry_vt")
                put("newName", "SovereignMetrics_vt")
            },
            source = "unit-test",
        )
        assertTrue("Expected VTable rename to succeed: ${renameRes.output}", renameRes.ok)
        assertTrue(piumarta.findVTable("TenantTelemetry_vt") == null)
        assertTrue(piumarta.findVTable("SovereignMetrics_vt") != null)

        // 4. Core 5-point bootstrap knot VTables remain protected from renaming
        val knotRename = unified.dispatch(
            module = "kernel",
            selector = "rename_vtable",
            params = buildJsonObject {
                put("currentName", "vtable_vt")
                put("newName", "custom_root_vt")
            },
            source = "unit-test",
        )
        assertFalse("Bootstrap knot primitives must remain immutable", knotRename.ok)

        // 5. User can customize an Admin Area's exposed tableName & backing targetVTable
        val cfgRes = unified.dispatch(
            module = "persistence",
            selector = "configure_table_vtable",
            params = buildJsonObject {
                put("areaId", "area_kernel")
                put("tableName", "sovereign_objects")
                put("targetVTable", "SovereignMetrics_vt")
            },
            source = "unit-test",
        )
        assertTrue("Expected admin table/vtable override to succeed: ${cfgRes.output}", cfgRes.ok)
        val updatedKernelArea = unified.getAdminAreaCatalog().first { it.id == "area_kernel" }
        assertEquals("sovereign_objects", updatedKernelArea.tableName)
        assertEquals("SovereignMetrics_vt", updatedKernelArea.targetVTable)
    }
}
