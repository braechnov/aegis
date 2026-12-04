package com.example.runtime

import com.example.aegis.kernel.AdapterKind
import com.example.aegis.kernel.AegisEventBus
import com.example.aegis.kernel.AegisGenesisKernel
import com.example.aegis.kernel.AegisSovereignOsBridge
import com.example.aegis.kernel.fnv1a64Hex
import com.example.aegis.peg.AegisMetaCompiler
import com.example.aegis.peg.AegisPegEngine
import com.example.aegis.peg.MetaPreset
import com.example.aegis.peg.PegMode
import com.example.metacompiler.AegisCircularTowerCompiler
import com.example.metacompiler.COLA_DSL_GRAMMAR
import com.example.metacompiler.CircularTowerReport
import com.example.metacompiler.DslModuleSpec
import com.example.metacompiler.MetaIICompiler
import com.example.metacompiler.NativeBinaryTarget
import com.example.metacompiler.SELF_HOSTING_META_II_GRAMMAR
import com.example.metacompiler.TrufflePolyglotLanguage
import com.example.metacompiler.TrufflePolyglotModuleResult
import com.example.studio.bpmn.BpmnApprovalEngine
import com.example.studio.bpmn.BpmnExecutionInstance
import com.example.studio.bpmn.BpmnFlowCondition
import com.example.studio.bpmn.BpmnNode
import com.example.studio.bpmn.BpmnNodeType
import com.example.studio.bpmn.BpmnPresets
import com.example.studio.bpmn.BpmnSequenceFlow
import com.example.studio.bpmn.BpmnWorkflowDefinition
import com.example.studio.kernel.PiumartaKernel
import com.example.studio.kernel.PiumartaMethod
import com.example.studio.kernel.TernaryState
import com.example.studio.sdlc.SdlcGovernanceEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.Locale

data class AdminTableRecord(
    val recordId: String,
    val tableName: String,
    val adminAreaId: String,
    val title: String,
    val summary: String,
    val vtableRef: String,
    val routeHint: String,
    val stateBadge: String,
    val attributes: Map<String, String> = emptyMap(),
)

data class AdminAreaDefinition(
    val id: String,
    val tableName: String,
    val label: String,
    val category: String,
    val description: String,
    val targetVTable: String,
    val instances: List<AdminTableRecord>,
)

data class CustomDslCompilerDef(
    val id: String,
    val name: String,
    val grammarId: String,
    val dslSource: String,
    val lastCompiledOutput: String,
    val targetVTables: List<String>,
)

data class DynamicDslRoute(
    val path: String,
    val module: String,
    val selector: String,
    val receiver: String,
    val vtableSelector: String,
    val defaultArg: String? = null,
    val description: String = "DSL-defined pure message route",
)

data class UnifiedDispatchResult(
    val ok: Boolean,
    val module: String,
    val selector: String,
    val output: String,
    val epoch: Int,
    val eventId: String,
    val dataJson: String = "{}",
)

/**
 * Single Unified Codebase API & Aegis Admin Table/Instance Registry
 * backed exclusively by pure [AegisEventBus] message dispatches.
 *
 * Serves as the shared facade for all `@aegis` modules (`kernel`, `metacompiler`,
 * `compiler`, `workflows`, `persistence`, `governance`, `tables`, `api`) and powers
 * the HTTP LAN server, Telemetry WS broker, MCP continuous-development server, and GCP M3 UI.
 */
class AegisUnifiedApi(
    val eventBus: AegisEventBus,
    val piumartaKernel: PiumartaKernel,
    val genesisKernel: AegisGenesisKernel,
    val sovereignBridge: AegisSovereignOsBridge,
    val bpmnEngine: BpmnApprovalEngine,
    val sdlcEngine: SdlcGovernanceEngine,
    private val metaCompiler: AegisMetaCompiler = AegisMetaCompiler(),
    private val pegEngine: AegisPegEngine = AegisPegEngine(genesisKernel),
    private val onWorkflowCreatedCallback: ((BpmnWorkflowDefinition, BpmnExecutionInstance?) -> Unit)? = null,
    private val onKernelMutatedCallback: (() -> Unit)? = null,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()

    private val grammars = linkedMapOf<String, MetaPreset>()
    private val dslCompilers = linkedMapOf<String, CustomDslCompilerDef>()
    private val customWorkflows = linkedMapOf<String, BpmnWorkflowDefinition>()
    private val customWorkflowInstances = mutableListOf<BpmnExecutionInstance>()
    private val dynamicRoutes = linkedMapOf<String, DynamicDslRoute>()
    private val customAreaTableNames = linkedMapOf<String, String>()
    private val customAreaTargetVTables = linkedMapOf<String, String>()
    private val dslModules = linkedMapOf<String, DslModuleSpec>()
    private val truffleModules = linkedMapOf<String, TrufflePolyglotModuleResult>()
    private var circularTarget: NativeBinaryTarget = NativeBinaryTarget.LINUX_AARCH64
    private var apiDslSource: String = AegisCircularTowerCompiler.AEGIS_UNIFIED_API_IN_DSL
    private var ideDslSource: String = AegisCircularTowerCompiler.DEFAULT_IDE_IN_AEGIS_DSL
    private var latestTowerReport: CircularTowerReport? = null

    val tableauEngine: AegisTableauEngine by lazy {
        AegisTableauEngine(
            piumartaKernel = piumartaKernel,
            eventBus = eventBus,
            areasProvider = { getAdminAreaCatalog() },
        )
    }

    init {
        piumartaKernel.mountExternalVTable(
            name = "ApiGateway_vt",
            parentName = "ObjVfs_vt",
            domain = "UnifiedAPI",
            adrRef = "ADR-001/038",
            lldRef = "LLD-28",
        )
        piumartaKernel.mountExternalVTable(
            name = "TableauViz_vt",
            parentName = "ApiGateway_vt",
            domain = "TableauBI",
            adrRef = "ADR-038",
            lldRef = "LLD-36",
        )
        piumartaKernel.setTernarySlot("ApiGateway_vt", "dispatch_mode", "pure_eventbus_send", TernaryState.RESOLVED)
        piumartaKernel.setTernarySlot("ApiGateway_vt", "mcp_endpoint", "stdio+@aegis/mcp-server", TernaryState.RESOLVED)
        piumartaKernel.setTernarySlot("TableauViz_vt", "unified_platforms", "web,android,ios", TernaryState.RESOLVED)

        grammars["self-hosting-meta-ii"] = MetaPreset(
            id = "self-hosting-meta-ii",
            name = "Val Schorre Self-Hosting META II",
            grammar = SELF_HOSTING_META_II_GRAMMAR,
            sampleInput = SELF_HOSTING_META_II_GRAMMAR,
        )
        grammars["cola-dsl"] = MetaPreset(
            id = "cola-dsl",
            name = "COLA VTable & Method DSL",
            grammar = COLA_DSL_GRAMMAR,
            sampleInput = ".COLA vtable Demo_vt : object_vt [ method hello 'hi' ] send Demo_vt hello ('aegis') .END",
        )
        AegisMetaCompiler.presets.forEach { preset ->
            grammars[preset.id] = preset
        }

        dslCompilers["cola-core-compiler"] = CustomDslCompilerDef(
            id = "cola-core-compiler",
            name = "Core COLA VTable Compiler",
            grammarId = "cola-dsl",
            dslSource = ".COLA\nvtable AegisDemo_vt : object_vt [\n  method status \"READY(+1)\"\n]\n.END",
            lastCompiledOutput = "READY",
            targetVTables = listOf("AegisDemo_vt"),
        )

        BpmnPresets.cabChangeApproval().also { customWorkflows[it.id] = it }
        BpmnPresets.parallelReleaseGate().also { customWorkflows[it.id] = it }

        dynamicRoutes["/api/v1/custom/health"] = DynamicDslRoute(
            path = "/api/v1/custom/health",
            module = "kernel",
            selector = "send",
            receiver = "ApiGateway_vt",
            vtableSelector = "status",
            description = "Default Unified API gateway health message",
        )

        // Seed self-circular META II -> .AEGIS DSL tower modules, API routes, and Truffle polyglot modules
        grammars["aegis-dsl-meta"] = MetaPreset(
            id = "aegis-dsl-meta",
            name = ".AEGIS DSL (written in META II)",
            grammar = AegisCircularTowerCompiler.AEGIS_DSL_IN_META_II_GRAMMAR,
            sampleInput = AegisCircularTowerCompiler.META_COMPILER_IN_AEGIS_DSL_SOURCE,
        )
        AegisCircularTowerCompiler.defaultDslModules().forEach { mod ->
            dslModules[mod.moduleName] = mod
            piumartaKernel.mountExternalVTable(mod.vtableName, mod.parentVTable, "DSL-Module", "ADR-004", "LLD-07")
            mod.methods.forEach { (mSel, mVal) ->
                piumartaKernel.bindExternalMethod(
                    mod.vtableName,
                    mSel,
                    PiumartaMethod { _, arg -> if (arg.isNullOrBlank()) mVal else "$mVal($arg)" },
                )
            }
        }
        val bootstrapTower = AegisCircularTowerCompiler(circularTarget)
        bootstrapTower.parseDslApiRoutes(apiDslSource).forEach { r ->
            val targetVt = dslModules[r.moduleName]?.vtableName ?: "ApiGateway_vt"
            dynamicRoutes[r.path] = DynamicDslRoute(
                path = r.path,
                module = "kernel",
                selector = "send",
                receiver = targetVt,
                vtableSelector = r.methodSelector,
                defaultArg = r.defaultArg.takeIf { it.isNotBlank() },
                description = r.description,
            )
        }
        latestTowerReport = bootstrapTower.buildFullCircularTowerReport(
            customModules = dslModules.values.toList(),
            apiSource = apiDslSource,
            ideSource = ideDslSource,
        ).also { rep ->
            rep.truffleModules.forEach { tm -> truffleModules[tm.moduleName] = tm }
        }
    }

    fun listCustomWorkflows(): List<BpmnWorkflowDefinition> = synchronized(lock) {
        customWorkflows.values.toList()
    }

    fun listGrammars(): List<MetaPreset> = synchronized(lock) {
        grammars.values.toList()
    }

    fun listDslCompilers(): List<CustomDslCompilerDef> = synchronized(lock) {
        dslCompilers.values.toList()
    }

    fun listDynamicRoutes(): List<DynamicDslRoute> = synchronized(lock) {
        dynamicRoutes.values.toList()
    }

    /**
     * Independent Aegis Admin Area & Table Instance projection unifying `@aegis` modules
     * for both the GCP Material 3 App Bar/Navigator browser and the MCP server.
     */
    fun getAdminAreaCatalog(): List<AdminAreaDefinition> = synchronized(lock) {
        val kSnap = piumartaKernel.snapshot()
        val sdlcSnap = sdlcEngine.snapshot()
        val kernelTable = customAreaTableNames["area_kernel"] ?: "kernel_vtables"
        val kernelTargetVt = customAreaTargetVTables["area_kernel"] ?: "vtable_vt"
        val metaTable = customAreaTableNames["area_metacompiler"] ?: "metacompiler_grammars"
        val metaTargetVt = customAreaTargetVTables["area_metacompiler"] ?: "MetaCompiler_vt"
        val wfTable = customAreaTableNames["area_workflows"] ?: "workflow_pipelines"
        val wfTargetVt = customAreaTargetVTables["area_workflows"] ?: "BpmnEngine_vt"
        val ledgerTable = customAreaTableNames["area_persistence"] ?: "ledger_stores"
        val ledgerTargetVt = customAreaTargetVTables["area_persistence"] ?: "CasStorage_vt"
        val apiTable = customAreaTableNames["area_api_mcp"] ?: "gateway_routes"
        val apiTargetVt = customAreaTargetVTables["area_api_mcp"] ?: "ApiGateway_vt"
        val tableauTable = customAreaTableNames["area_tableau"] ?: "analytics_workbooks"
        val tableauTargetVt = customAreaTargetVTables["area_tableau"] ?: "TableauViz_vt"

        listOf(
            AdminAreaDefinition(
                id = "area_kernel",
                tableName = kernelTable,
                label = "Kernel & Object Model",
                category = "KERNEL",
                description = "Piumarta _vt nodes, SPOT namespaces, and Freddie 4-state slots dispatched via single send().",
                targetVTable = kernelTargetVt,
                instances = kSnap.vtables.take(12).map { vt ->
                    AdminTableRecord(
                        recordId = vt.name,
                        tableName = kernelTable,
                        adminAreaId = "area_kernel",
                        title = vt.name,
                        summary = "parent=${vt.parentName ?: "nil"} · ${vt.methods.size} methods · ${vt.slots.size} slots · ${vt.sendCount} sends",
                        vtableRef = vt.name,
                        routeHint = "kernel-control",
                        stateBadge = if (vt.isBootstrapKnot) "KNOT" else vt.domain.uppercase(Locale.US),
                        attributes = mapOf(
                            "domain" to vt.domain,
                            "adrRef" to vt.adrRef,
                            "lldRef" to vt.lldRef,
                        ),
                    )
                },
            ),
            AdminAreaDefinition(
                id = "area_metacompiler",
                tableName = metaTable,
                label = "Meta-Compiler & DSL Compilers",
                category = "METACOMPILER",
                description = "Self-hosting META II / TreeMeta grammars and .COLA compilers editable over MCP & API.",
                targetVTable = metaTargetVt,
                instances = grammars.values.map { g ->
                    AdminTableRecord(
                        recordId = g.id,
                        tableName = metaTable,
                        adminAreaId = "area_metacompiler",
                        title = g.name,
                        summary = "${g.id} · ${g.grammar.lines().size} lines · fnv1a=${fnv1a64Hex(g.grammar).take(10)}",
                        vtableRef = metaTargetVt,
                        routeHint = "workshop_spot",
                        stateBadge = "META II",
                    )
                } + dslCompilers.values.map { c ->
                    AdminTableRecord(
                        recordId = c.id,
                        tableName = "dsl_compilers",
                        adminAreaId = "area_metacompiler",
                        title = c.name,
                        summary = "grammar=${c.grammarId} · targets=${c.targetVTables.joinToString(",")}",
                        vtableRef = c.targetVTables.firstOrNull() ?: metaTargetVt,
                        routeHint = "workshop_spot",
                        stateBadge = "DSL COMPILER",
                    )
                },
            ),
            AdminAreaDefinition(
                id = "area_workflows",
                tableName = wfTable,
                label = "Workflows & Governance",
                category = "WORKFLOWS",
                description = "BPMN 2.0 & Mastra pipelines plus active SDLC gate state (${sdlcSnap.currentPhase.gateLabel}).",
                targetVTable = wfTargetVt,
                instances = customWorkflows.values.map { wf ->
                    AdminTableRecord(
                        recordId = wf.id,
                        tableName = wfTable,
                        adminAreaId = "area_workflows",
                        title = wf.name,
                        summary = "${wf.nodes.size} nodes · ${wf.flows.size} flows · v${wf.version}",
                        vtableRef = wfTargetVt,
                        routeHint = "workflow-studio",
                        stateBadge = "BPMN 2.0",
                    )
                },
            ),
            AdminAreaDefinition(
                id = "area_persistence",
                tableName = ledgerTable,
                label = "Ledger & Storage Tables",
                category = "STORAGE",
                description = "PostgreSQL, SQLite, LMDB & GemStone/S dual-ledger W3C PROV tables unified via one send loop.",
                targetVTable = ledgerTargetVt,
                instances = AdapterKind.entries.map { kind ->
                    AdminTableRecord(
                        recordId = "adapter-${kind.name.lowercase(Locale.US)}",
                        tableName = ledgerTable,
                        adminAreaId = "area_persistence",
                        title = kind.displayName,
                        summary = kind.engineSpec,
                        vtableRef = ledgerTargetVt,
                        routeHint = "storage-mesh",
                        stateBadge = "PROV+CAS",
                    )
                },
            ),
            AdminAreaDefinition(
                id = "area_api_mcp",
                tableName = apiTable,
                label = "Unified API, MCP & EventBus",
                category = "API",
                description = "DSL-defined API routes, pure EventBus message ledger (${eventBus.totalCount()} dispatches), and native TODO audit.",
                targetVTable = apiTargetVt,
                instances = dynamicRoutes.values.map { r ->
                    AdminTableRecord(
                        recordId = r.path,
                        tableName = apiTable,
                        adminAreaId = "area_api_mcp",
                        title = r.path,
                        summary = "${r.module}.${r.selector} -> ${r.receiver}.${r.vtableSelector}",
                        vtableRef = r.receiver,
                        routeHint = "admin_browser",
                        stateBadge = "ROUTE",
                    )
                } + AegisEventBus.documentedNativeTodos.map { td ->
                    AdminTableRecord(
                        recordId = td.id,
                        tableName = "native_refactor_audit",
                        adminAreaId = "area_api_mcp",
                        title = "${td.id} · ${td.packageScope}",
                        summary = "${td.nativeConstruct} -> ${td.targetVTable}",
                        vtableRef = td.targetVTable.substringBefore(" "),
                        routeHint = "admin_browser",
                        stateBadge = "TODO",
                    )
                },
            ),
            AdminAreaDefinition(
                id = "area_tableau",
                tableName = tableauTable,
                label = "Tableau Unified BI (Web · Android · iOS)",
                category = "ANALYTICS",
                description = "Single unified Tableau VizQL workbook & declarative UI schema served identically across Web, Android, and iOS.",
                targetVTable = tableauTargetVt,
                instances = TableauClientPlatform.entries.map { plat ->
                    AdminTableRecord(
                        recordId = "tableau-${plat.id}",
                        tableName = tableauTable,
                        adminAreaId = "area_tableau",
                        title = "Tableau ${plat.displayName}",
                        summary = "${plat.uiFramework} · endpoint=${plat.rendererEndpoint}",
                        vtableRef = tableauTargetVt,
                        routeHint = "tableau_bi",
                        stateBadge = plat.id.uppercase(Locale.US),
                        attributes = mapOf(
                            "platform" to plat.id,
                            "framework" to plat.uiFramework,
                            "endpoint" to plat.rendererEndpoint,
                        ),
                    )
                },
            ),
        )
    }

    private fun JsonObject.str(key: String, default: String = ""): String =
        this[key]?.jsonPrimitive?.content ?: default

    fun dispatch(
        module: String,
        selector: String,
        params: JsonObject = buildJsonObject { },
        source: String = "unified-api",
    ): UnifiedDispatchResult {
        val cleanModule = module.trim().lowercase(Locale.US)
        val cleanSelector = selector.trim()
        val res = when (cleanModule) {
            "kernel" -> handleKernel(cleanSelector, params)
            "metacompiler" -> handleMetaCompiler(cleanSelector, params)
            "compiler" -> handleCompiler(cleanSelector, params)
            "workflows", "workflow" -> handleWorkflows(cleanSelector, params)
            "persistence", "db", "tables" -> handlePersistenceAndTables(cleanSelector, params)
            "governance" -> handleGovernance(cleanSelector, params)
            "api" -> handleApiModule(cleanSelector, params)
            "tableau", "vizql", "bi" -> handleTableauModule(cleanSelector, params)
            "truffle", "polyglot" -> handleTruffleModule(cleanSelector, params)
            else -> UnifiedDispatchResult(
                ok = false,
                module = cleanModule,
                selector = cleanSelector,
                output = "Unknown module '$cleanModule'. Valid modules: kernel, metacompiler, compiler, workflows, persistence, governance, tables, api, tableau, truffle.",
                epoch = piumartaKernel.snapshot().epoch,
                eventId = "",
            )
        }
        val evt = eventBus.recordDispatch(
            module = cleanModule,
            receiver = params.str("receiver").ifBlank { params.str("vt").ifBlank { cleanModule } },
            selector = cleanSelector,
            argsSummary = params.toString(),
            source = source,
            ok = res.ok,
            output = res.output,
            epoch = res.epoch,
        )
        if (res.ok) {
            onKernelMutatedCallback?.invoke()
        }
        return res.copy(eventId = evt.id)
    }

    fun invokeDynamicRoute(path: String, params: JsonObject = buildJsonObject { }): UnifiedDispatchResult? {
        val cleanPath = path.trimEnd('/').ifEmpty { "/" }
        val route = synchronized(lock) { dynamicRoutes[cleanPath] } ?: return null
        val mergedParams = buildJsonObject {
            put("receiver", route.receiver)
            put("selector", route.vtableSelector)
            val arg = params.str("arg").ifBlank { route.defaultArg.orEmpty() }
            if (arg.isNotBlank()) put("arg", arg)
            params.forEach { (k, v) -> if (k != "receiver" && k != "selector") put(k, v) }
        }
        return dispatch(route.module, route.selector, mergedParams, source = "route:$cleanPath")
    }

    private fun handleKernel(selector: String, params: JsonObject): UnifiedDispatchResult {
        return when (selector) {
            "send" -> {
                val receiver = params.str("receiver").ifBlank { params.str("vt", "vtable_vt") }
                val sel = params.str("selector", "status").ifBlank { "status" }
                val arg = params.str("arg").takeIf { it.isNotBlank() }
                val out = piumartaKernel.send(receiver, sel, arg)
                val ok = !out.startsWith("ERROR:") && !out.startsWith("DNU:")
                UnifiedDispatchResult(
                    ok = ok,
                    module = "kernel",
                    selector = selector,
                    output = out,
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = buildJsonObject {
                        put("receiver", receiver)
                        put("selector", sel)
                        put("output", out)
                    }.toString(),
                )
            }
            "set_slot", "slot" -> {
                val vt = params.str("receiver").ifBlank { params.str("vt", "vtable_vt") }
                val key = params.str("slotKey", "api_slot")
                val value = params.str("slotValue", "active")
                val tState = TernaryState.parse(params.str("ternaryState", "RESOLVED"))
                val out = piumartaKernel.setTernarySlot(vt, key, value, tState)
                UnifiedDispatchResult(
                    ok = !out.startsWith("ERROR:"),
                    module = "kernel",
                    selector = selector,
                    output = out,
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                )
            }
            "inspect" -> {
                val vt = params.str("receiver").ifBlank { params.str("vt", "vtable_vt") }
                val out = piumartaKernel.inspectVTableReport(vt)
                UnifiedDispatchResult(
                    ok = !out.startsWith("ERROR:"),
                    module = "kernel",
                    selector = selector,
                    output = out,
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                )
            }
            "compile_genesis" -> {
                val compile = genesisKernel.s_compileToImage()
                val out = "Epoch 0 fixpoint=${compile.fixpointVerified} objects=${compile.objectCount} hash=${compile.stage1Hash}"
                UnifiedDispatchResult(
                    ok = compile.fixpointVerified,
                    module = "kernel",
                    selector = selector,
                    output = out,
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                )
            }
            "create_vtable" -> {
                val name = params.str("name").ifBlank { params.str("receiver").ifBlank { params.str("vt") } }
                val parent = params.str("parent", "object_vt").ifBlank { "object_vt" }
                val domain = params.str("domain", "Custom").ifBlank { "Custom" }
                val out = piumartaKernel.createVTable(name = name, parentName = parent, domain = domain)
                val ok = !out.startsWith("ERROR:")
                UnifiedDispatchResult(
                    ok = ok,
                    module = "kernel",
                    selector = selector,
                    output = out,
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = buildJsonObject {
                        put("name", name)
                        put("parent", parent)
                        put("domain", domain)
                    }.toString(),
                )
            }
            "rename_vtable" -> {
                val current = params.str("currentName").ifBlank { params.str("receiver").ifBlank { params.str("vt") } }
                val nextName = params.str("newName").ifBlank { params.str("name") }
                val out = piumartaKernel.renameVTable(currentName = current, newName = nextName)
                val ok = !out.startsWith("ERROR:")
                if (ok) {
                    synchronized(lock) {
                        customAreaTargetVTables.entries.forEach { entry ->
                            if (entry.value.equals(current, ignoreCase = true)) {
                                entry.setValue(nextName.trim())
                            }
                        }
                    }
                }
                UnifiedDispatchResult(
                    ok = ok,
                    module = "kernel",
                    selector = selector,
                    output = out,
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = buildJsonObject {
                        put("previousName", current)
                        put("newName", nextName)
                    }.toString(),
                )
            }
            "list_vtables" -> {
                val snap = piumartaKernel.snapshot()
                val arr = buildJsonArray {
                    snap.vtables.forEach { vt ->
                        add(buildJsonObject {
                            put("name", vt.name)
                            put("parent", vt.parentName ?: "nil")
                            put("domain", vt.domain)
                            put("sendCount", vt.sendCount)
                            put("methods", vt.methods.joinToString(","))
                        })
                    }
                }
                UnifiedDispatchResult(
                    ok = true,
                    module = "kernel",
                    selector = selector,
                    output = "Listed ${snap.vtables.size} live Piumarta VTables",
                    epoch = snap.epoch,
                    eventId = "",
                    dataJson = buildJsonObject { put("vtables", arr) }.toString(),
                )
            }
            else -> UnifiedDispatchResult(
                ok = false,
                module = "kernel",
                selector = selector,
                output = "Unknown kernel selector '$selector'",
                epoch = piumartaKernel.snapshot().epoch,
                eventId = "",
            )
        }
    }

    private fun handleMetaCompiler(selector: String, params: JsonObject): UnifiedDispatchResult {
        return when (selector) {
            "list_grammars" -> {
                val list = listGrammars()
                val arr = buildJsonArray {
                    list.forEach { g ->
                        add(buildJsonObject {
                            put("id", g.id)
                            put("name", g.name)
                            put("hash", fnv1a64Hex(g.grammar))
                        })
                    }
                }
                UnifiedDispatchResult(
                    ok = true,
                    module = "metacompiler",
                    selector = selector,
                    output = "Listed ${list.size} metacompiler grammars",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = buildJsonObject { put("grammars", arr) }.toString(),
                )
            }
            "update_grammar" -> {
                val id = params.str("id", "custom-meta-${grammars.size + 1}").trim()
                val name = params.str("name", id)
                val grammar = params.str("grammar").trim()
                val sample = params.str("sampleInput")
                if (grammar.isEmpty()) {
                    return UnifiedDispatchResult(false, "metacompiler", selector, "grammar text is required", piumartaKernel.snapshot().epoch, "")
                }
                val stage1 = MetaIICompiler.compileGrammar(grammar)
                val fixpoint = metaCompiler.runSelfCompilationFixpoint(grammar)
                val preset = MetaPreset(id = id, name = name, grammar = grammar, sampleInput = sample)
                synchronized(lock) { grammars[id] = preset }
                piumartaKernel.setTernarySlot("MetaCompiler_vt", "grammar_$id", fnv1a64Hex(grammar).take(12), TernaryState.RESOLVED)
                val out = "Updated grammar '$id' · META-II stage1=${stage1.success} · fixpoint=${fixpoint.fixpointReached} (${fixpoint.genesisHash.take(12)})"
                UnifiedDispatchResult(
                    ok = fixpoint.fixpointReached && stage1.success,
                    module = "metacompiler",
                    selector = selector,
                    output = out,
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = buildJsonObject {
                        put("id", id)
                        put("stage1Success", stage1.success)
                        put("fixpointReached", fixpoint.fixpointReached)
                        put("genesisHash", fixpoint.genesisHash)
                        put("assembly", stage1.output)
                    }.toString(),
                )
            }
            "run_fixpoint" -> {
                val id = params.str("id", "meta-ii-self")
                val g = synchronized(lock) { grammars[id] } ?: metaCompiler.let { AegisMetaCompiler.presets.first() }
                val res = metaCompiler.runSelfCompilationFixpoint(g.grammar)
                UnifiedDispatchResult(
                    ok = res.fixpointReached,
                    module = "metacompiler",
                    selector = selector,
                    output = "Fixpoint(${g.id})=${res.fixpointReached} · interim=${res.interimHash.take(12)} == genesis=${res.genesisHash.take(12)}",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = buildJsonObject {
                        put("id", g.id)
                        put("fixpointReached", res.fixpointReached)
                        put("genesisHash", res.genesisHash)
                    }.toString(),
                )
            }
            "run_circular_tower" -> {
                val target = NativeBinaryTarget.parse(params.str("target", circularTarget.id))
                val rep = runCircularTower(target)
                UnifiedDispatchResult(
                    ok = rep.allStagesVerified,
                    module = "metacompiler",
                    selector = selector,
                    output = "${rep.circularProof.summary} · modules=${rep.moduleBinaries.size} · target=${target.id}",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = exportCircularTowerJson(),
                )
            }
            "parse_peg" -> {
                val mode = if (params.str("mode", "pika").equals("packrat", true)) PegMode.PACKRAT else PegMode.PIKA
                val expr = params.str("input", "10 - 3 - 2 + 4 * 2")
                val parsed = pegEngine.parse(mode, expr)
                UnifiedDispatchResult(
                    ok = parsed.matched,
                    module = "metacompiler",
                    selector = selector,
                    output = "${mode.id}('$expr') => ${parsed.evaluatedValue} (${parsed.astTree})",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                )
            }
            else -> UnifiedDispatchResult(false, "metacompiler", selector, "Unknown metacompiler selector '$selector'", piumartaKernel.snapshot().epoch, "")
        }
    }

    private fun handleCompiler(selector: String, params: JsonObject): UnifiedDispatchResult {
        return when (selector) {
            "compile_with_grammar" -> {
                val grammarId = params.str("grammarId", "cola-dsl")
                val program = params.str("program")
                val grammarObj = synchronized(lock) { grammars[grammarId] }
                    ?: return UnifiedDispatchResult(false, "compiler", selector, "Grammar '$grammarId' not found", piumartaKernel.snapshot().epoch, "")
                val res = MetaIICompiler.compileWithGrammar(grammarObj.grammar, program)
                UnifiedDispatchResult(
                    ok = res.success,
                    module = "compiler",
                    selector = selector,
                    output = if (res.success) res.output else "Compile error: ${res.error}",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = buildJsonObject {
                        put("success", res.success)
                        put("steps", res.steps)
                        put("output", res.output)
                        put("assembly", res.assembly)
                    }.toString(),
                )
            }
            "eval_cola_dsl", "update_dsl" -> {
                val compilerId = params.str("compilerId", "live-cola-dsl")
                val source = params.str("source").ifBlank { params.str("colaSource") }
                if (source.isBlank()) {
                    return UnifiedDispatchResult(false, "compiler", selector, "DSL source is required", piumartaKernel.snapshot().epoch, "")
                }
                val evalResult = evaluateAndMountColaDsl(compilerId, source)
                evalResult
            }
            "list_compilers" -> {
                val list = listDslCompilers()
                UnifiedDispatchResult(
                    ok = true,
                    module = "compiler",
                    selector = selector,
                    output = "Listed ${list.size} registered DSL compiler definitions",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                )
            }
            "compile_dsl_to_binary" -> {
                val target = NativeBinaryTarget.parse(params.str("target", circularTarget.id))
                val source = params.str("source").ifBlank { AegisCircularTowerCompiler.META_COMPILER_IN_AEGIS_DSL_SOURCE }
                val compiler = AegisCircularTowerCompiler(target)
                val parsedMods = compiler.parseDslModules(source)
                val compiledMods = if (parsedMods.isNotEmpty()) parsedMods else dslModules.values.take(1)
                synchronized(lock) {
                    parsedMods.forEach { mod ->
                        dslModules[mod.moduleName] = mod
                        piumartaKernel.mountExternalVTable(mod.vtableName, mod.parentVTable, "DSL-Module", "ADR-004", "LLD-07")
                        mod.methods.forEach { (mSel, mVal) ->
                            piumartaKernel.bindExternalMethod(mod.vtableName, mSel, PiumartaMethod { _, arg -> if (arg.isNullOrBlank()) mVal else "$mVal($arg)" })
                        }
                    }
                }
                val stage = compiler.compileDslModuleToBinary(compiledMods.first())
                runCircularTower(target)
                UnifiedDispatchResult(
                    ok = stage.success,
                    module = "compiler",
                    selector = selector,
                    output = stage.summary,
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = buildJsonObject {
                        put("moduleName", compiledMods.first().moduleName)
                        put("sha256", stage.artifact.sha256Hex)
                        put("elfBytes", stage.artifact.elfBytes.size)
                        put("hexHeader", stage.artifact.hexHeaderPreview())
                    }.toString(),
                )
            }
            "compile_api_dsl" -> {
                val target = NativeBinaryTarget.parse(params.str("target", circularTarget.id))
                val apiSrc = params.str("source").ifBlank { apiDslSource }
                synchronized(lock) { apiDslSource = apiSrc }
                val rep = runCircularTower(target)
                UnifiedDispatchResult(
                    ok = rep.apiBinary.success,
                    module = "compiler",
                    selector = selector,
                    output = rep.apiBinary.summary,
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = exportCircularTowerJson(),
                )
            }
            "compile_ide_dsl" -> {
                val target = NativeBinaryTarget.parse(params.str("target", circularTarget.id))
                val ideSrc = params.str("source").ifBlank { ideDslSource }
                synchronized(lock) { ideDslSource = ideSrc }
                val rep = runCircularTower(target)
                UnifiedDispatchResult(
                    ok = rep.ideBinary.success,
                    module = "compiler",
                    selector = selector,
                    output = rep.ideBinary.summary,
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = exportCircularTowerJson(),
                )
            }
            else -> UnifiedDispatchResult(false, "compiler", selector, "Unknown compiler selector '$selector'", piumartaKernel.snapshot().epoch, "")
        }
    }

    private fun evaluateAndMountColaDsl(compilerId: String, source: String): UnifiedDispatchResult {
        // Normalize double-quoted string literals to META II single quotes so COLA_DSL_GRAMMAR parses seamlessly
        val normalizedForMetaII = source.replace(Regex("\"([^\"]*)\"")) { "'${it.groupValues[1]}'" }
        val twoStage = MetaIICompiler.compileWithGrammar(COLA_DSL_GRAMMAR, normalizedForMetaII)

        val mountedVTables = mutableListOf<String>()
        val outputs = mutableListOf<String>()

        // Parse vtable blocks & bind real callable PiumartaVTable methods + slots onto the live kernel
        val vtRegex = Regex("""vtable\s+([A-Za-z0-9_]+)\s*:\s*([A-Za-z0-9_]+)\s*\[(.*?)]""", setOf(RegexOption.DOT_MATCHES_ALL))
        val methodRegex = Regex("""method\s+([A-Za-z0-9_]+)\s+["']([^"']*)["']""")
        for (match in vtRegex.findAll(source)) {
            val vtName = match.groupValues[1]
            val parentName = match.groupValues[2]
            val body = match.groupValues[3]
            piumartaKernel.mountExternalVTable(vtName, parentName, "DSL-Compiler", "ADR-004", "LLD-07")
            piumartaKernel.setTernarySlot(vtName, "dsl_compiler_id", compilerId, TernaryState.RESOLVED)
            mountedVTables += vtName
            for (m in methodRegex.findAll(body)) {
                val mName = m.groupValues[1]
                val mResp = m.groupValues[2]
                piumartaKernel.bindExternalMethod(
                    vtName,
                    mName,
                    PiumartaMethod { _, arg ->
                        if (arg.isNullOrBlank()) mResp else "$mResp($arg)"
                    },
                )
            }
        }

        // Execute any declared `send Target selector (arg)` statements through the pure PiumartaKernel dispatcher
        val sendRegex = Regex("""send\s+([A-Za-z0-9_]+)\s+([A-Za-z0-9_#]+)\s*\(\s*([^)]*)\s*\)""")
        for (sm in sendRegex.findAll(source)) {
            val recv = sm.groupValues[1]
            val sel = sm.groupValues[2].removePrefix("#")
            val rawArg = sm.groupValues[3].trim().trim('"', '\'').takeIf { it.isNotEmpty() }
            outputs += piumartaKernel.send(recv, sel, rawArg)
        }

        val combinedOut = buildString {
            append("DSL compiler '$compilerId' mounted ${mountedVTables.size} VTable(s): ${mountedVTables.joinToString(", ")}")
            if (outputs.isNotEmpty()) append(" · dispatches=[${outputs.joinToString("; ")}]")
            if (twoStage.success) append(" · META-II compiled (${twoStage.steps} VM steps)")
        }
        synchronized(lock) {
            dslCompilers[compilerId] = CustomDslCompilerDef(
                id = compilerId,
                name = compilerId,
                grammarId = "cola-dsl",
                dslSource = source,
                lastCompiledOutput = combinedOut,
                targetVTables = mountedVTables,
            )
        }
        return UnifiedDispatchResult(
            ok = mountedVTables.isNotEmpty() || twoStage.success,
            module = "compiler",
            selector = "eval_cola_dsl",
            output = combinedOut,
            epoch = piumartaKernel.snapshot().epoch,
            eventId = "",
            dataJson = buildJsonObject {
                put("compilerId", compilerId)
                put("registeredVTables", buildJsonArray { mountedVTables.forEach { add(JsonPrimitive(it)) } })
                put("metaIiSuccess", twoStage.success)
                put("metaIiOutput", twoStage.output)
            }.toString(),
        )
    }

    private fun handleWorkflows(selector: String, params: JsonObject): UnifiedDispatchResult {
        return when (selector) {
            "list", "list_workflows" -> {
                val list = listCustomWorkflows()
                val arr = buildJsonArray {
                    list.forEach { wf ->
                        add(buildJsonObject {
                            put("id", wf.id)
                            put("name", wf.name)
                            put("version", wf.version)
                            put("nodes", wf.nodes.size)
                            put("flows", wf.flows.size)
                        })
                    }
                }
                UnifiedDispatchResult(
                    ok = true,
                    module = "workflows",
                    selector = selector,
                    output = "Listed ${list.size} BPMN workflow definitions",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = buildJsonObject { put("workflows", arr) }.toString(),
                )
            }
            "create_bpmn", "create" -> {
                val id = params.str("id", "wf-api-${customWorkflows.size + 1}")
                val name = params.str("name", "API Generated Workflow")
                val approverRole = params.str("approverRole", "Architect")
                val targetVt = params.str("targetVTable", "MetaCompiler_vt")
                val targetSel = params.str("targetSelector", "verify").removePrefix("#")
                val autoStart = params.str("autoStart", "true").equals("true", ignoreCase = true)

                val wf = BpmnWorkflowDefinition(
                    id = id,
                    name = name,
                    version = params.str("version", "1.0.0"),
                    description = params.str("description", "Created via Unified API / EventBus"),
                    nodes = listOf(
                        BpmnNode("start", BpmnNodeType.START_EVENT, "Start", 70f, 155f),
                        BpmnNode("svc_exec", BpmnNodeType.SERVICE_TASK, "Kernel Dispatch", 250f, 155f, vtableName = targetVt, selector = targetSel),
                        BpmnNode("appr_gate", BpmnNodeType.APPROVAL_TASK, "$approverRole Gate", 440f, 155f, approverRole = approverRole, requiredApprovals = 1),
                        BpmnNode("gw_xor", BpmnNodeType.EXCLUSIVE_GATEWAY, "Decision", 620f, 155f),
                        BpmnNode("end_ok", BpmnNodeType.END_EVENT, "Approved", 800f, 90f),
                        BpmnNode("end_rej", BpmnNodeType.END_EVENT, "Rejected", 800f, 220f),
                    ),
                    flows = listOf(
                        BpmnSequenceFlow("f1", "start", "svc_exec", BpmnFlowCondition.ALWAYS),
                        BpmnSequenceFlow("f2", "svc_exec", "appr_gate", BpmnFlowCondition.ALWAYS),
                        BpmnSequenceFlow("f3", "appr_gate", "gw_xor", BpmnFlowCondition.ALWAYS),
                        BpmnSequenceFlow("f4", "gw_xor", "end_ok", BpmnFlowCondition.APPROVED, "approved"),
                        BpmnSequenceFlow("f5", "gw_xor", "end_rej", BpmnFlowCondition.REJECTED, "rejected"),
                    ),
                )
                val report = bpmnEngine.validateWorkflow(wf)
                val instance = if (autoStart && report.isDeadlockFree) {
                    bpmnEngine.startInstance(wf, "${wf.name} #1")
                } else null
                synchronized(lock) {
                    customWorkflows[wf.id] = wf
                    if (instance != null) customWorkflowInstances.add(0, instance)
                }
                piumartaKernel.setTernarySlot("BpmnEngine_vt", "workflow_${wf.id}", wf.name, if (report.isDeadlockFree) TernaryState.RESOLVED else TernaryState.REJECTED)
                onWorkflowCreatedCallback?.invoke(wf, instance)
                val out = "Workflow '${wf.id}' created (deadlockFree=${report.isDeadlockFree}, nodes=${wf.nodes.size}${instance?.let { ", instance=${it.id}" } ?: ""})"
                UnifiedDispatchResult(
                    ok = report.isDeadlockFree,
                    module = "workflows",
                    selector = selector,
                    output = out,
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = buildJsonObject {
                        put("id", wf.id)
                        put("deadlockFree", report.isDeadlockFree)
                        put("instanceId", instance?.id ?: "")
                    }.toString(),
                )
            }
            else -> UnifiedDispatchResult(false, "workflows", selector, "Unknown workflows selector '$selector'", piumartaKernel.snapshot().epoch, "")
        }
    }

    private fun handlePersistenceAndTables(selector: String, params: JsonObject): UnifiedDispatchResult {
        return when (selector) {
            "adapter_roundtrip", "sync" -> {
                val adapterName = params.str("adapter", "sqlite").lowercase(Locale.US)
                val kind = AdapterKind.entries.firstOrNull {
                    it.name.equals(adapterName, ignoreCase = true) || it.displayName.equals(adapterName, ignoreCase = true)
                } ?: AdapterKind.SQLITE
                val report = genesisKernel.runAdapterRoundTrip(kind)
                piumartaKernel.setTernarySlot("CasStorage_vt", "adapter_${kind.name.lowercase(Locale.US)}", report.hydratedImageHash, if (report.roundTripEquivalent) TernaryState.RESOLVED else TernaryState.REJECTED)
                UnifiedDispatchResult(
                    ok = report.roundTripEquivalent,
                    module = "persistence",
                    selector = selector,
                    output = "${kind.displayName} round-trip=${report.roundTripEquivalent} · prov=${report.provLedgerCount} · hash=${report.hydratedImageHash}",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                )
            }
            "list_tables", "admin_areas" -> {
                val areas = getAdminAreaCatalog()
                val arr = buildJsonArray {
                    areas.forEach { a ->
                        add(buildJsonObject {
                            put("id", a.id)
                            put("tableName", a.tableName)
                            put("label", a.label)
                            put("targetVTable", a.targetVTable)
                            put("instanceCount", a.instances.size)
                        })
                    }
                }
                UnifiedDispatchResult(
                    ok = true,
                    module = "persistence",
                    selector = selector,
                    output = "Listed ${areas.size} Aegis admin area tables",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = buildJsonObject { put("adminAreas", arr) }.toString(),
                )
            }
            "configure_table_vtable" -> {
                val areaId = params.str("areaId", "area_kernel").ifBlank { "area_kernel" }
                val newTableName = params.str("tableName").trim()
                val newTargetVt = params.str("targetVTable").trim()
                val validAreaIds = setOf(
                    "area_kernel",
                    "area_metacompiler",
                    "area_workflows",
                    "area_persistence",
                    "area_api_mcp",
                    "area_tableau",
                )
                if (areaId !in validAreaIds) {
                    return UnifiedDispatchResult(false, "persistence", selector, "Unknown admin area '$areaId'", piumartaKernel.snapshot().epoch, "")
                }
                if (newTableName.isNotEmpty() && !newTableName.matches(Regex("^[A-Za-z][A-Za-z0-9_]{1,48}$"))) {
                    return UnifiedDispatchResult(false, "persistence", selector, "Invalid table name '$newTableName'", piumartaKernel.snapshot().epoch, "")
                }
                if (newTargetVt.isNotEmpty() && piumartaKernel.findVTable(newTargetVt) == null) {
                    val createRes = piumartaKernel.createVTable(newTargetVt, "object_vt", "CustomTable")
                    if (createRes.startsWith("ERROR:")) {
                        return UnifiedDispatchResult(false, "persistence", selector, createRes, piumartaKernel.snapshot().epoch, "")
                    }
                }
                synchronized(lock) {
                    if (newTableName.isNotEmpty()) customAreaTableNames[areaId] = newTableName
                    if (newTargetVt.isNotEmpty()) customAreaTargetVTables[areaId] = newTargetVt
                }
                val updated = getAdminAreaCatalog().first { it.id == areaId }
                UnifiedDispatchResult(
                    ok = true,
                    module = "persistence",
                    selector = selector,
                    output = "Configured $areaId -> table=${updated.tableName}, targetVTable=${updated.targetVTable}",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = buildJsonObject {
                        put("areaId", updated.id)
                        put("tableName", updated.tableName)
                        put("targetVTable", updated.targetVTable)
                    }.toString(),
                )
            }
            else -> UnifiedDispatchResult(false, "persistence", selector, "Unknown persistence/table selector '$selector'", piumartaKernel.snapshot().epoch, "")
        }
    }

    private fun handleGovernance(selector: String, params: JsonObject): UnifiedDispatchResult {
        return when (selector) {
            "transition_phase" -> {
                val phaseId = params.str("phaseId", "phase_02_architecture")
                val snap = sdlcEngine.transitionPhase(phaseId, actor = "UnifiedAPI", note = params.str("note", "API transition"))
                UnifiedDispatchResult(
                    ok = true,
                    module = "governance",
                    selector = selector,
                    output = "SDLC active phase -> ${snap.currentPhase.id} (${snap.currentPhase.gateLabel})",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                )
            }
            else -> UnifiedDispatchResult(
                ok = true,
                module = "governance",
                selector = selector,
                output = "SDLC phase=${sdlcEngine.snapshot().currentPhase.id}",
                epoch = piumartaKernel.snapshot().epoch,
                eventId = "",
            )
        }
    }

    private fun handleApiModule(selector: String, params: JsonObject): UnifiedDispatchResult {
        return when (selector) {
            "describe_schema" -> UnifiedDispatchResult(
                ok = true,
                module = "api",
                selector = selector,
                output = "Unified API schema covers kernel, metacompiler, compiler, workflows, persistence, governance, tables, and api",
                epoch = piumartaKernel.snapshot().epoch,
                eventId = "",
                dataJson = describeSchemaJson(),
            )
            "register_route" -> {
                val rawPath = params.str("path", "/api/v1/custom/action").trim()
                val path = if (rawPath.startsWith("/")) rawPath.trimEnd('/') else "/$rawPath".trimEnd('/')
                val route = DynamicDslRoute(
                    path = path,
                    module = params.str("module", "kernel"),
                    selector = params.str("selector", "send"),
                    receiver = params.str("receiver", "ApiGateway_vt"),
                    vtableSelector = params.str("vtableSelector", "status").removePrefix("#"),
                    defaultArg = params.str("defaultArg").takeIf { it.isNotBlank() },
                    description = params.str("description", "Dynamic DSL-registered API route"),
                )
                synchronized(lock) { dynamicRoutes[path] = route }
                piumartaKernel.setTernarySlot("ApiGateway_vt", "route_${fnv1a64Hex(path).take(8)}", "${route.path}->${route.receiver}.${route.vtableSelector}", TernaryState.RESOLVED)
                UnifiedDispatchResult(
                    ok = true,
                    module = "api",
                    selector = selector,
                    output = "Registered dynamic API route '$path' -> ${route.module}.${route.selector}(${route.receiver}.${route.vtableSelector})",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                )
            }
            "invoke_route" -> {
                val path = params.str("path", "/api/v1/custom/health")
                val invoked = invokeDynamicRoute(path, params)
                    ?: return UnifiedDispatchResult(false, "api", selector, "Route '$path' not registered", piumartaKernel.snapshot().epoch, "")
                invoked
            }
            "event_log" -> UnifiedDispatchResult(
                ok = true,
                module = "api",
                selector = selector,
                output = "EventBus has ${eventBus.totalCount()} total pure dispatches",
                epoch = piumartaKernel.snapshot().epoch,
                eventId = "",
                dataJson = exportEventsJson(40),
            )
            "audit_native_todos" -> UnifiedDispatchResult(
                ok = true,
                module = "api",
                selector = selector,
                output = "${AegisEventBus.documentedNativeTodos.size} TODO(aegis-pure-dispatch) native refactoring targets identified",
                epoch = piumartaKernel.snapshot().epoch,
                eventId = "",
                dataJson = exportNativeTodosJson(),
            )
            "export_tower_snapshot" -> UnifiedDispatchResult(
                ok = getCircularTowerReport().allStagesVerified,
                module = "api",
                selector = selector,
                output = "Exported circular binary tower & Truffle polyglot snapshot (${circularTarget.id})",
                epoch = piumartaKernel.snapshot().epoch,
                eventId = "",
                dataJson = exportCircularTowerJson(),
            )
            else -> UnifiedDispatchResult(false, "api", selector, "Unknown api selector '$selector'", piumartaKernel.snapshot().epoch, "")
        }
    }

    private fun handleTableauModule(selector: String, params: JsonObject): UnifiedDispatchResult {
        val platform = TableauClientPlatform.parse(params.str("platform", "android"))
        val query = TableauQueryRequest(
            dataSource = params.str("dataSource", "kernel_vtables").ifBlank { "kernel_vtables" },
            markType = TableauMarkType.parse(params.str("markType", "bar")),
            aggregation = TableauAggregation.parse(params.str("aggregation", "sum")),
            colorDimension = params.str("colorDimension", "domain").ifBlank { "domain" },
            searchFilter = params.str("searchFilter", ""),
            crossFilterKey = params.str("crossFilterKey").takeIf { it.isNotBlank() },
            activeSheetId = params.str("activeSheetId", "sheet_vtable_sends").ifBlank { "sheet_vtable_sends" },
        )
        return when (selector) {
            "get_workbook", "query_viz" -> {
                val wb = tableauEngine.executeQuery(query, platform)
                val wbJson = tableauEngine.exportWorkbookJson(platform, query)
                UnifiedDispatchResult(
                    ok = true,
                    module = "tableau",
                    selector = selector,
                    output = "Tableau(${platform.displayName}) VizQL ${query.dataSource} [${query.markType.id}] parity=${wb.surfaceDescriptor.parityHash} (${wb.activeSheet.points.size} marks)",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = wbJson,
                )
            }
            "export_client_bundle" -> {
                val bundleJson = tableauEngine.exportClientBundleJson(platform, query)
                UnifiedDispatchResult(
                    ok = true,
                    module = "tableau",
                    selector = selector,
                    output = "Exported unified Web/Android/iOS Tableau bundle (target=${platform.id})",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = bundleJson,
                )
            }
            "list_sheets" -> {
                val wb = tableauEngine.buildWorkbook(platform, query)
                UnifiedDispatchResult(
                    ok = true,
                    module = "tableau",
                    selector = selector,
                    output = "Workbook '${wb.workbookId}' exposes ${wb.sheets.size} sheets across Web, Android, and iOS",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = tableauEngine.exportWorkbookJson(platform, query),
                )
            }
            else -> UnifiedDispatchResult(false, "tableau", selector, "Unknown tableau selector '$selector'", piumartaKernel.snapshot().epoch, "")
        }
    }

    private fun handleTruffleModule(selector: String, params: JsonObject): UnifiedDispatchResult {
        val compiler = AegisCircularTowerCompiler(circularTarget)
        return when (selector) {
            "register_module", "compile_module" -> {
                val moduleName = params.str("moduleName").ifBlank { params.str("name", "polyglot_mod") }.trim()
                val lang = TrufflePolyglotLanguage.parse(params.str("language", "python"))
                val source = params.str("source").ifBlank { lang.defaultSampleModule(moduleName) }
                val sampleArg = params.str("sampleArg", "P1").ifBlank { "P1" }
                val compiled = compiler.compileTruffleModule(
                    moduleName = moduleName,
                    language = lang,
                    source = source,
                    sampleArg = sampleArg,
                )
                val targetVt = "${moduleName.replaceFirstChar { it.uppercaseChar() }}_truffle_vt"
                synchronized(lock) {
                    truffleModules[moduleName] = compiled
                    piumartaKernel.mountExternalVTable(targetVt, "ApiGateway_vt", "Truffle-${lang.id}", "ADR-004", "LLD-39")
                    piumartaKernel.setTernarySlot(targetVt, "truffle_lang", lang.truffleLangId, TernaryState.RESOLVED)
                    piumartaKernel.setTernarySlot(targetVt, "elf64_sha256", compiled.binaryArtifact.sha256Hex.take(16), TernaryState.RESOLVED)
                    piumartaKernel.bindExternalMethod(
                        targetVt,
                        "execute",
                        PiumartaMethod { _, arg ->
                            compiler.executeTrufflePolyglotSample(moduleName, lang, source, arg ?: sampleArg)
                        },
                    )
                }
                runCircularTower(circularTarget)
                UnifiedDispatchResult(
                    ok = compiled.compiled,
                    module = "truffle",
                    selector = selector,
                    output = "Truffle[${lang.label}] module '$moduleName' -> AST + ELF64 (${compiled.binaryArtifact.elfBytes.size} B) => ${compiled.loweredSampleOutput}",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = buildJsonObject {
                        put("moduleName", compiled.moduleName)
                        put("language", compiled.language.id)
                        put("truffleAst", compiled.truffleAst)
                        put("sampleOutput", compiled.loweredSampleOutput)
                        put("elfBytes", compiled.binaryArtifact.elfBytes.size)
                        put("sha256", compiled.binaryArtifact.sha256Hex)
                        put("vtable", targetVt)
                    }.toString(),
                )
            }
            "execute_module", "eval" -> {
                val moduleName = params.str("moduleName").ifBlank { params.str("name", "workflow_scorer") }.trim()
                val arg = params.str("arg", "P1").ifBlank { "P1" }
                val existing = synchronized(lock) { truffleModules[moduleName] }
                val lang = if (params.str("language").isNotBlank()) {
                    TrufflePolyglotLanguage.parse(params.str("language"))
                } else {
                    existing?.language ?: TrufflePolyglotLanguage.PYTHON
                }
                val source = params.str("source").ifBlank { existing?.source ?: lang.defaultSampleModule(moduleName) }
                val evalOut = compiler.executeTrufflePolyglotSample(moduleName, lang, source, arg)
                UnifiedDispatchResult(
                    ok = true,
                    module = "truffle",
                    selector = selector,
                    output = evalOut,
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = buildJsonObject {
                        put("moduleName", moduleName)
                        put("language", lang.id)
                        put("arg", arg)
                        put("output", evalOut)
                    }.toString(),
                )
            }
            "list_modules", "list" -> {
                val list = synchronized(lock) { truffleModules.values.toList() }
                val arr = buildJsonArray {
                    list.forEach { tm ->
                        add(buildJsonObject {
                            put("moduleName", tm.moduleName)
                            put("language", tm.language.id)
                            put("truffleAst", tm.truffleAst)
                            put("sampleOutput", tm.loweredSampleOutput)
                            put("elfBytes", tm.binaryArtifact.elfBytes.size)
                            put("sha256", tm.binaryArtifact.sha256Hex)
                        })
                    }
                }
                UnifiedDispatchResult(
                    ok = true,
                    module = "truffle",
                    selector = selector,
                    output = "Listed ${list.size} Truffle polyglot modules",
                    epoch = piumartaKernel.snapshot().epoch,
                    eventId = "",
                    dataJson = buildJsonObject { put("truffleModules", arr) }.toString(),
                )
            }
            else -> UnifiedDispatchResult(false, "truffle", selector, "Unknown truffle selector '$selector'", piumartaKernel.snapshot().epoch, "")
        }
    }

    fun runCircularTower(target: NativeBinaryTarget = circularTarget): CircularTowerReport {
        val (mods, apiSrc, ideSrc, truffles) = synchronized(lock) {
            circularTarget = target
            Quad(
                dslModules.values.toList(),
                apiDslSource,
                ideDslSource,
                truffleModules.values.toList(),
            )
        }
        val compiler = AegisCircularTowerCompiler(target)
        val parsedRoutes = compiler.parseDslApiRoutes(apiSrc)
        synchronized(lock) {
            parsedRoutes.forEach { r ->
                val targetVt = dslModules[r.moduleName]?.vtableName ?: "ApiGateway_vt"
                dynamicRoutes[r.path] = DynamicDslRoute(
                    path = r.path,
                    module = "kernel",
                    selector = "send",
                    receiver = targetVt,
                    vtableSelector = r.methodSelector,
                    defaultArg = r.defaultArg.takeIf { it.isNotBlank() },
                    description = r.description,
                )
            }
        }
        val report = compiler.buildFullCircularTowerReport(
            customModules = mods,
            apiSource = apiSrc,
            ideSource = ideSrc,
            truffleOverrides = truffles,
        )
        synchronized(lock) {
            latestTowerReport = report
        }
        return report
    }

    fun getCircularTowerReport(): CircularTowerReport =
        synchronized(lock) { latestTowerReport } ?: runCircularTower(circularTarget)

    fun exportCircularTowerJson(): String {
        val rep = getCircularTowerReport()
        return buildJsonObject {
            put("target", rep.target.id)
            put("targetLabel", rep.target.label)
            put("allStagesVerified", rep.allStagesVerified)
            put("circularFixpointReached", rep.circularProof.circularFixpointReached)
            put("circularFixpointHash", rep.circularProof.gen1Binary.sha256Hex)
            put("topLevelMetaBinary", stageToJson(rep.topLevelMetaStage))
            put("dslInMetaBinary", stageToJson(rep.dslInMetaStage))
            put("circularProof", buildJsonObject {
                put("fixpoint", rep.circularProof.circularFixpointReached)
                put("gen1Sha256", rep.circularProof.gen1Binary.sha256Hex)
                put("gen2Sha256", rep.circularProof.gen2Binary.sha256Hex)
                put("gen1Bytes", rep.circularProof.gen1Binary.elfBytes.size)
                put("hexHeader", rep.circularProof.gen1Binary.hexHeaderPreview())
                put("summary", rep.circularProof.summary)
            })
            put("moduleBinaries", buildJsonArray {
                rep.moduleBinaries.forEach { add(stageToJson(it)) }
            })
            put("apiBinary", stageToJson(rep.apiBinary))
            put("ideBinary", stageToJson(rep.ideBinary))
            put("apiRoutes", buildJsonArray {
                rep.apiRoutes.forEach { r ->
                    add(buildJsonObject {
                        put("path", r.path)
                        put("moduleName", r.moduleName)
                        put("methodSelector", r.methodSelector)
                        put("defaultArg", r.defaultArg)
                        put("description", r.description)
                    })
                }
            })
            put("idePanels", buildJsonArray {
                rep.ideSpec.panels.forEach { p ->
                    add(buildJsonObject {
                        put("id", p.id)
                        put("title", p.title)
                        put("targetModule", p.targetModule)
                        put("exposedApiPath", p.exposedApiPath)
                        put("actionSelector", p.actionSelector)
                        put("badge", p.badge)
                    })
                }
            })
            put("truffleModules", buildJsonArray {
                rep.truffleModules.forEach { tm ->
                    add(buildJsonObject {
                        put("moduleName", tm.moduleName)
                        put("language", tm.language.id)
                        put("runtimeEngine", tm.language.runtimeEngine)
                        put("truffleAst", tm.truffleAst)
                        put("sampleOutput", tm.loweredSampleOutput)
                        put("elfBytes", tm.binaryArtifact.elfBytes.size)
                        put("sha256", tm.binaryArtifact.sha256Hex)
                        put("exposedIdeAction", tm.exposedIdeAction)
                    })
                }
            })
        }.toString()
    }

    private fun stageToJson(stage: com.example.metacompiler.BinaryCompilationStageResult): JsonObject =
        buildJsonObject {
            put("stageName", stage.stageName)
            put("success", stage.success)
            put("sourceKind", stage.sourceKind)
            put("steps", stage.steps)
            put("name", stage.artifact.name)
            put("target", stage.artifact.target.id)
            put("entryAddress", stage.artifact.entryAddressHex)
            put("elfBytes", stage.artifact.elfBytes.size)
            put("validElf64", stage.artifact.isValidElf64)
            put("sha256", stage.artifact.sha256Hex)
            put("fnv1a64", stage.artifact.fnv1a64Hex)
            put("hexHeader", stage.artifact.hexHeaderPreview())
            put("summary", stage.summary)
        }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    fun describeSchemaJson(): String {
        val areas = getAdminAreaCatalog()
        val obj = buildJsonObject {
            put("service", "@aegis/unified-api")
            put("dispatchArchitecture", "Single polymorphic Piumarta send() over AegisEventBus (no per-DB-table imperative loops)")
            put("mcpServer", "@aegis/mcp-server")
            put("modules", buildJsonArray {
                listOf("kernel", "metacompiler", "compiler", "workflows", "persistence", "governance", "tables", "api", "tableau", "truffle").forEach { add(JsonPrimitive(it)) }
            })
            put("dynamicRoutes", buildJsonArray {
                listDynamicRoutes().forEach { r ->
                    add(buildJsonObject {
                        put("path", r.path)
                        put("target", "${r.module}.${r.selector}(${r.receiver}.${r.vtableSelector})")
                    })
                }
            })
            put("adminAreas", buildJsonArray {
                areas.forEach { area ->
                    add(buildJsonObject {
                        put("id", area.id)
                        put("tableName", area.tableName)
                        put("label", area.label)
                        put("targetVTable", area.targetVTable)
                        put("instances", buildJsonArray {
                            area.instances.forEach { inst ->
                                add(buildJsonObject {
                                    put("recordId", inst.recordId)
                                    put("title", inst.title)
                                    put("summary", inst.summary)
                                    put("stateBadge", inst.stateBadge)
                                })
                            }
                        })
                    })
                }
            })
        }
        return obj.toString()
    }

    fun exportEventsJson(limit: Int = 50): String {
        val events = eventBus.recentEvents(limit)
        return buildJsonObject {
            put("totalDispatches", eventBus.totalCount())
            put("events", buildJsonArray {
                events.forEach { e ->
                    add(buildJsonObject {
                        put("id", e.id)
                        put("timestampIso", e.timestampIso)
                        put("module", e.module)
                        put("receiver", e.receiver)
                        put("selector", e.selector)
                        put("source", e.source)
                        put("ok", e.ok)
                        put("output", e.output)
                        put("epoch", e.epoch)
                    })
                }
            })
        }.toString()
    }

    fun exportNativeTodosJson(): String {
        return buildJsonObject {
            put("count", AegisEventBus.documentedNativeTodos.size)
            put("items", buildJsonArray {
                AegisEventBus.documentedNativeTodos.forEach { td ->
                    add(buildJsonObject {
                        put("id", td.id)
                        put("packageScope", td.packageScope)
                        put("filePath", td.filePath)
                        put("nativeConstruct", td.nativeConstruct)
                        put("targetVTable", td.targetVTable)
                        put("tag", td.tag)
                        put("remediationPlan", td.remediationPlan)
                    })
                }
            })
        }.toString()
    }
}
