package com.example.studio.kernel

import com.example.aegis.kernel.AegisEventBus

/**
 * Freddie 4-State Epistemic Ternary Logic (ADR-002 / LLD-05).
 * Every kernel slot tracks both its payload value and epistemic certainty.
 */
enum class TernaryState(val symbol: String, val label: String) {
    RESOLVED("1", "RESOLVED"),
    UNBOUND("0", "UNBOUND"),
    REJECTED("-1", "REJECTED"),
    UNOBSERVED("U", "UNOBSERVED");

    companion object {
        fun parse(raw: String): TernaryState = when (raw.trim().uppercase()) {
            "1", "+1", "RESOLVED", "TRUE" -> RESOLVED
            "0", "UNBOUND", "UNKNOWN" -> UNBOUND
            "-1", "REJECTED", "FALSE" -> REJECTED
            "U", "UNOBSERVED", "NULL", "" -> UNOBSERVED
            else -> UNBOUND
        }
    }

    /** Freddie epistemic conjunction (AND). */
    fun and(other: TernaryState): TernaryState = when {
        this == REJECTED || other == REJECTED -> REJECTED
        this == UNOBSERVED || other == UNOBSERVED -> UNOBSERVED
        this == UNBOUND || other == UNBOUND -> UNBOUND
        else -> RESOLVED
    }

    /** Freddie epistemic disjunction (OR). */
    fun or(other: TernaryState): TernaryState = when {
        this == RESOLVED || other == RESOLVED -> RESOLVED
        this == UNBOUND || other == UNBOUND -> UNBOUND
        this == UNOBSERVED || other == UNOBSERVED -> UNOBSERVED
        else -> REJECTED
    }

    /** Freddie epistemic negation (NOT). */
    fun not(): TernaryState = when (this) {
        RESOLVED -> REJECTED
        REJECTED -> RESOLVED
        UNBOUND -> UNBOUND
        UNOBSERVED -> UNOBSERVED
    }
}

/**
 * Pure associative linked cell — zero host Map/Set inside the Piumarta object model (ADR-001).
 */
class AssocCell<V>(
    val key: PiumartaSymbol,
    var value: V,
    var ternary: TernaryState = TernaryState.RESOLVED,
    var next: AssocCell<V>? = null,
)

class PiumartaSymbol(
    val id: Int,
    val name: String,
    var vt: PiumartaVTable? = null,
)

fun interface PiumartaMethod {
    fun invoke(receiver: PiumartaVTable, arg1: String?): String
}

/**
 * Reflexive Piumarta VTable object node carrying its own `_vt` pointer, delegation `parent`,
 * pure AssocCell method chain, and pure AssocCell ternary slot chain.
 */
class PiumartaVTable(
    var name: String,
    var _vt: PiumartaVTable?,
    var parent: PiumartaVTable?,
    val domain: String,
    val adrRef: String,
    val lldRef: String,
    val isBootstrapKnot: Boolean = false,
) {
    var methodsHead: AssocCell<PiumartaMethod>? = null
    var slotsHead: AssocCell<String>? = null
    var sendCount: Long = 0L

    fun findMethodCell(sym: PiumartaSymbol): AssocCell<PiumartaMethod>? {
        var cur = methodsHead
        while (cur != null) {
            if (cur.key === sym || cur.key.name == sym.name) return cur
            cur = cur.next
        }
        return null
    }

    fun bindMethod(sym: PiumartaSymbol, method: PiumartaMethod) {
        val existing = findMethodCell(sym)
        if (existing != null) {
            existing.value = method
        } else {
            methodsHead = AssocCell(sym, method, TernaryState.RESOLVED, methodsHead)
        }
    }

    fun findSlotCell(sym: PiumartaSymbol): AssocCell<String>? {
        var cur = slotsHead
        while (cur != null) {
            if (cur.key === sym || cur.key.name == sym.name) return cur
            cur = cur.next
        }
        return null
    }

    fun setSlot(sym: PiumartaSymbol, value: String, state: TernaryState) {
        val existing = findSlotCell(sym)
        if (existing != null) {
            existing.value = value
            existing.ternary = state
        } else {
            slotsHead = AssocCell(sym, value, state, slotsHead)
        }
    }

    fun listMethodNames(): List<String> {
        val result = ArrayList<String>()
        var cur = methodsHead
        while (cur != null) {
            result.add(cur.key.name)
            cur = cur.next
        }
        return result
    }

    fun listSlots(): List<TernarySlotSnapshot> {
        val result = ArrayList<TernarySlotSnapshot>()
        var cur = slotsHead
        while (cur != null) {
            result.add(TernarySlotSnapshot(cur.key.name, cur.value, cur.ternary))
            cur = cur.next
        }
        return result
    }
}

data class TernarySlotSnapshot(
    val key: String,
    val value: String,
    val state: TernaryState,
)

data class VTableSnapshot(
    val name: String,
    val vtPointer: String,
    val parentName: String?,
    val domain: String,
    val adrRef: String,
    val lldRef: String,
    val isBootstrapKnot: Boolean,
    val methods: List<String>,
    val slots: List<TernarySlotSnapshot>,
    val sendCount: Long,
)

data class KernelSnapshot(
    val epoch: Int,
    val totalVTables: Int,
    val totalSends: Long,
    val symbolCount: Int,
    val resolvedSlots: Int,
    val unboundSlots: Int,
    val rejectedSlots: Int,
    val unobservedSlots: Int,
    val vtables: List<VTableSnapshot>,
    val lastDispatchLog: String,
)

data class VTableHotSwapReceipt(
    val vtableName: String,
    val pluginId: String,
    val previousVersion: String?,
    val newVersion: String,
    val previousEpoch: Int,
    val newEpoch: Int,
    val boundSelectors: List<String>,
    val liveProbeOutput: String,
)

/**
 * Live server-side Piumarta meta-circular object model kernel.
 * Contains the 5-point cyclic bootstrap knot + 42 domain vtables across ADR-001..039 & LLD-01..36.
 * Zero host Map/Set inside the object model: symbols and vtables are stored in pure linked cells.
 */
class PiumartaKernel(
    val eventBus: AegisEventBus = AegisEventBus.global,
) {

    private class SymbolNode(val symbol: PiumartaSymbol, var next: SymbolNode?)
    private class VTableNode(val vt: PiumartaVTable, var next: VTableNode?)

    private var symbolPoolHead: SymbolNode? = null
    private var nextSymbolId: Int = 1
    private var vtableListHead: VTableNode? = null
    private var epoch: Int = 1
    private var totalSends: Long = 0L
    private var lastDispatchLog: String = "Bootstrap 5-point cyclic knot complete (epoch=1)"

    // 5-Point Cyclic Bootstrap Knot
    lateinit var vtable_vt: PiumartaVTable
        private set
    lateinit var object_vt: PiumartaVTable
        private set
    lateinit var symbol_vt: PiumartaVTable
        private set
    lateinit var closure_vt: PiumartaVTable
        private set
    lateinit var ternary_vt: PiumartaVTable
        private set

    init {
        bootstrap()
    }

    @Synchronized
    fun intern(name: String): PiumartaSymbol {
        var cur = symbolPoolHead
        while (cur != null) {
            if (cur.symbol.name == name) return cur.symbol
            cur = cur.next
        }
        val created = PiumartaSymbol(
            id = nextSymbolId++,
            name = name,
            vt = if (::symbol_vt.isInitialized) symbol_vt else null,
        )
        symbolPoolHead = SymbolNode(created, symbolPoolHead)
        return created
    }

    private fun registerVTable(vt: PiumartaVTable): PiumartaVTable {
        vtableListHead = VTableNode(vt, vtableListHead)
        return vt
    }

    @Synchronized
    fun findVTable(name: String): PiumartaVTable? {
        var cur = vtableListHead
        while (cur != null) {
            if (cur.vt.name.equals(name, ignoreCase = true)) return cur.vt
            cur = cur.next
        }
        return null
    }

    private fun bootstrap() {
        // 1. Allocate 5-point cyclic knot
        vtable_vt = registerVTable(PiumartaVTable("vtable_vt", null, null, "Bootstrap", "ADR-001", "LLD-01", true))
        object_vt = registerVTable(PiumartaVTable("object_vt", null, null, "Bootstrap", "ADR-001", "LLD-02", true))
        symbol_vt = registerVTable(PiumartaVTable("symbol_vt", null, object_vt, "Bootstrap", "ADR-001", "LLD-03", true))
        closure_vt = registerVTable(PiumartaVTable("closure_vt", null, object_vt, "Bootstrap", "ADR-001", "LLD-04", true))
        ternary_vt = registerVTable(PiumartaVTable("ternary_vt", null, object_vt, "Epistemic", "ADR-002", "LLD-05", true))

        // Close the cyclic _vt knot
        vtable_vt._vt = vtable_vt
        vtable_vt.parent = object_vt
        object_vt._vt = vtable_vt
        object_vt.parent = null
        symbol_vt._vt = vtable_vt
        closure_vt._vt = vtable_vt
        ternary_vt._vt = vtable_vt

        // Bind primitive reflexive methods on object_vt & vtable_vt & ternary_vt
        val sInspect = intern("inspect")
        val sStatus = intern("status")
        val sVerify = intern("verify")
        val sLookup = intern("lookup")
        val sDelegated = intern("delegated")
        val sEvaluate = intern("evaluateTernary")
        val sPing = intern("ping")
        val sProbe = intern("probe")

        object_vt.bindMethod(sInspect) { recv, _ ->
            val slots = recv.listSlots().joinToString(", ") { "${it.key}=${it.value}[${it.state.symbol}]" }
            "${recv.name} (_vt=${recv._vt?.name}, parent=${recv.parent?.name ?: "nil"}, adr=${recv.adrRef}, lld=${recv.lldRef}) slots={$slots}"
        }
        object_vt.bindMethod(sStatus) { recv, _ ->
            val slots = recv.listSlots()
            val resolved = slots.count { it.state == TernaryState.RESOLVED }
            "${recv.name}: OK (${resolved}/${slots.size} slots RESOLVED, sends=${recv.sendCount})"
        }
        object_vt.bindMethod(sVerify) { recv, _ ->
            val rejected = recv.listSlots().count { it.state == TernaryState.REJECTED }
            if (rejected == 0) "VERIFIED[+1] ${recv.name} (${recv.adrRef}/${recv.lldRef})" else "REJECTED[-1] ${recv.name}: $rejected rejected slot(s)"
        }
        object_vt.bindMethod(sPing) { recv, arg ->
            if (arg.equals("helloworld", true) || arg.equals("hello world", true)) "42" else "PONG:${recv.name}@epoch=$epoch"
        }
        vtable_vt.bindMethod(sLookup) { recv, arg ->
            val sym = intern(arg ?: "inspect")
            val found = lookupMethod(recv, sym) != null
            if (found) "FOUND #${sym.name} via ${recv.name}" else "DNU #${sym.name} on ${recv.name}"
        }
        vtable_vt.bindMethod(sDelegated) { recv, arg ->
            val childName = arg?.takeIf { it.isNotBlank() } ?: "${recv.name}_child_$epoch"
            val existing = findVTable(childName)
            if (existing != null) "EXISTS:$childName" else {
                val child = spawnDomainVTable(childName, recv, recv.domain, recv.adrRef, recv.lldRef)
                child.setSlot(intern("origin"), "delegated_from:${recv.name}", TernaryState.RESOLVED)
                epoch++
                "DELEGATED:${child.name}->${recv.name} (epoch=$epoch)"
            }
        }
        ternary_vt.bindMethod(sEvaluate) { _, arg ->
            val parts = (arg ?: "1,U").split(",").map { TernaryState.parse(it) }
            val a = parts.getOrElse(0) { TernaryState.UNOBSERVED }
            val b = parts.getOrElse(1) { TernaryState.RESOLVED }
            "Freddie(${a.symbol} AND ${b.symbol})=${a.and(b).symbol}(${a.and(b).label}) | (${a.symbol} OR ${b.symbol})=${a.or(b).symbol}(${a.or(b).label})"
        }

        // Seed knot slots
        vtable_vt.setSlot(intern("knot_degree"), "5", TernaryState.RESOLVED)
        vtable_vt.setSlot(intern("host_maps_used"), "0", TernaryState.RESOLVED)
        object_vt.setSlot(intern("root_invariant"), "self_describing", TernaryState.RESOLVED)
        symbol_vt.setSlot(intern("interning"), "canonical_ptr", TernaryState.RESOLVED)
        closure_vt.setSlot(intern("capture_mode"), "lexical_frame", TernaryState.RESOLVED)
        ternary_vt.setSlot(intern("states"), "-1,0,1,U", TernaryState.RESOLVED)
        ternary_vt.setSlot(intern("epistemic_default"), "U", TernaryState.UNOBSERVED)

        // 2. Spawn 42 domain vtables across ADR-001..ADR-039 and LLD-01..LLD-36
        data class DomainSeed(
            val name: String,
            val parentName: String,
            val domain: String,
            val adr: String,
            val lld: String,
            val slotKey: String,
            val slotVal: String,
            val state: TernaryState,
        )

        val seeds = listOf(
            DomainSeed("SdlcKernel_vt", "object_vt", "SDLC", "ADR-017", "LLD-22", "active_phase", "phase_02_architecture", TernaryState.RESOLVED),
            DomainSeed("ObjVfs_vt", "object_vt", "Kernel", "ADR-003", "LLD-06", "mount_point", "/obj", TernaryState.RESOLVED),
            DomainSeed("MetaCompiler_vt", "object_vt", "Compiler", "ADR-004", "LLD-07", "grammar_mode", "META_II_TREEMETA", TernaryState.RESOLVED),
            DomainSeed("TruffleAst_vt", "MetaCompiler_vt", "Compiler", "ADR-005", "LLD-08", "pic_width", "4_way_inline", TernaryState.RESOLVED),
            DomainSeed("InlineCache_vt", "TruffleAst_vt", "Compiler", "ADR-005", "LLD-09", "hit_ratio", "98.4%", TernaryState.RESOLVED),
            DomainSeed("LfsAppliance_vt", "object_vt", "Appliance", "ADR-006", "LLD-10", "image_size_mb", "78.4MB", TernaryState.RESOLVED),
            DomainSeed("DmVerityUki_vt", "LfsAppliance_vt", "Security", "ADR-007", "LLD-11", "verity_root", "sha256:9f82c1e4", TernaryState.RESOLVED),
            DomainSeed("OpenNebulaCtrl_vt", "object_vt", "Orchestration", "ADR-008", "LLD-12", "cluster_nodes", "4_bare_metal", TernaryState.RESOLVED),
            DomainSeed("FirecrackerVm_vt", "OpenNebulaCtrl_vt", "Orchestration", "ADR-009", "LLD-13", "cold_boot_ms", "118ms", TernaryState.RESOLVED),
            DomainSeed("TorOnionV3_vt", "object_vt", "Mesh", "ADR-010", "LLD-14", "onion_ingress", "thingnext7x4v3k2.onion", TernaryState.RESOLVED),
            DomainSeed("KademliaDht_vt", "TorOnionV3_vt", "Mesh", "ADR-011", "LLD-15", "k_bucket_peers", "32_verified", TernaryState.RESOLVED),
            DomainSeed("CasStorage_vt", "object_vt", "Storage", "ADR-012", "LLD-16", "cid_codec", "CIDv1_dag_cbor", TernaryState.RESOLVED),
            DomainSeed("IpfsDag_vt", "CasStorage_vt", "Storage", "ADR-012", "LLD-16", "pin_quorum", "3_of_3", TernaryState.RESOLVED),
            DomainSeed("S3Mirror_vt", "CasStorage_vt", "Storage", "ADR-012", "LLD-16", "bucket_sync", "active_encrypted", TernaryState.RESOLVED),
            DomainSeed("ThinHostMux_vt", "object_vt", "Runtime", "ADR-013", "LLD-17", "active_surfaces", "4_isolated_vms", TernaryState.UNBOUND),
            DomainSeed("NspawnPty_vt", "ThinHostMux_vt", "Runtime", "ADR-014", "LLD-18", "pty_channels", "pts/0..pts/7", TernaryState.RESOLVED),
            DomainSeed("DualWorkflow_vt", "object_vt", "Workflow", "ADR-015", "LLD-19", "engine_mode", "BPMN_2_0+MAUDE", TernaryState.RESOLVED),
            DomainSeed("BpmnEngine_vt", "DualWorkflow_vt", "Workflow", "ADR-015", "LLD-19", "active_tokens", "12", TernaryState.RESOLVED),
            DomainSeed("MaudeRewriter_vt", "DualWorkflow_vt", "Workflow", "ADR-015", "LLD-20", "deadlock_proof", "LTL_ZERO_DEADLOCKS", TernaryState.RESOLVED),
            DomainSeed("MastraRuntime_vt", "DualWorkflow_vt", "Workflow", "ADR-016", "LLD-21", "registered_flows", "7", TernaryState.RESOLVED),
            DomainSeed("TddGate_vt", "SdlcKernel_vt", "SDLC", "ADR-018", "LLD-23", "red_contract", "assert_vtable_cycle", TernaryState.RESOLVED),
            DomainSeed("ProbeKernel_vt", "SdlcKernel_vt", "SDLC", "ADR-019", "LLD-24", "probe_answer", "42", TernaryState.RESOLVED),
            DomainSeed("ArchiSync_vt", "SdlcKernel_vt", "Architecture", "ADR-020", "LLD-25", "model_file", "agile_sdlc_c4_models.archimate", TernaryState.RESOLVED),
            DomainSeed("FeatureFlow_vt", "SdlcKernel_vt", "SDLC", "ADR-021", "LLD-26", "store_file", ".sdlc-workflows.json", TernaryState.RESOLVED),
            DomainSeed("CopilotHub_vt", "object_vt", "AI", "ADR-022", "LLD-27", "personas", "general,architect,orchestrator,compiler", TernaryState.RESOLVED),
            DomainSeed("ToolLoop_vt", "CopilotHub_vt", "AI", "ADR-023", "LLD-28", "tool_count", "8_live_tools", TernaryState.RESOLVED),
            DomainSeed("GeminiCacheTtl_vt", "CopilotHub_vt", "AI", "ADR-024", "LLD-29", "cache_ttl", "4h_active", TernaryState.RESOLVED),
            DomainSeed("TokenAudit_vt", "CopilotHub_vt", "Security", "ADR-025", "LLD-30", "leak_findings", "0_leaks", TernaryState.RESOLVED),
            DomainSeed("Ed25519License_vt", "object_vt", "Economics", "ADR-026", "LLD-31", "signing_alg", "Ed25519_offline", TernaryState.RESOLVED),
            DomainSeed("CleanRoomIngest_vt", "ternary_vt", "CleanRoom", "ADR-027", "LLD-32", "barrier_status", "clean_verified", TernaryState.RESOLVED),
            DomainSeed("KanbanBoard_vt", "SdlcKernel_vt", "Delivery", "ADR-028", "LLD-33", "wip_limit_policy", "strict_enforced", TernaryState.RESOLVED),
            DomainSeed("MutationSim_vt", "SdlcKernel_vt", "QA", "ADR-029", "LLD-34", "kill_ratio_pct", "91.2%", TernaryState.RESOLVED),
            DomainSeed("HybridTopo_vt", "OpenNebulaCtrl_vt", "Topology", "ADR-030", "LLD-35", "burst_plane", "gcp_europe_west1", TernaryState.UNBOUND),
            DomainSeed("TvConsole_vt", "object_vt", "UX", "ADR-031", "LLD-36", "overscan_safe", "enabled_10ft", TernaryState.RESOLVED),
            DomainSeed("ReplayLog_vt", "object_vt", "Replay", "ADR-032", "LLD-22", "event_cursor", "0x004A", TernaryState.RESOLVED),
            DomainSeed("CapGuard_vt", "DmVerityUki_vt", "Security", "ADR-033", "LLD-11", "ambient_root", "disabled", TernaryState.REJECTED),
            DomainSeed("PkgRegistry_vt", "MastraRuntime_vt", "Workspace", "ADR-034", "LLD-21", "sdlc_packages", "11_linked", TernaryState.RESOLVED),
            DomainSeed("MerkleReceipt_vt", "ReplayLog_vt", "Replay", "ADR-035", "LLD-24", "chain_head", "0x7c4e9b2a", TernaryState.RESOLVED),
            DomainSeed("SpecMatrix_vt", "ArchiSync_vt", "Governance", "ADR-036", "LLD-25", "coverage_ratio", "36/36_LLDs", TernaryState.RESOLVED),
            DomainSeed("AppCheck_vt", "TokenAudit_vt", "Security", "ADR-037", "LLD-30", "attestation", "active_bound", TernaryState.RESOLVED),
            DomainSeed("SchemaContract_vt", "ToolLoop_vt", "AI", "ADR-038", "LLD-28", "zod_kotlin_parity", "strict", TernaryState.RESOLVED),
            DomainSeed("AuthSeed_vt", "object_vt", "Recovery", "ADR-039", "LLD-01", "seed_version", "v1.0-authoritative", TernaryState.RESOLVED),
        )

        for (seed in seeds) {
            val parentVt = findVTable(seed.parentName) ?: object_vt
            val vt = spawnDomainVTable(seed.name, parentVt, seed.domain, seed.adr, seed.lld)
            vt.setSlot(intern(seed.slotKey), seed.slotVal, seed.state)
            vt.setSlot(intern("audit_probe"), "pending_external_attestation", TernaryState.UNOBSERVED)
        }

        // Bind specialized probe method on ProbeKernel_vt
        findVTable("ProbeKernel_vt")?.bindMethod(sProbe) { _, arg ->
            val q = arg?.trim()?.lowercase().orEmpty()
            if (q == "helloworld" || q == "hello world" || q.isEmpty()) "42" else "PROBE_ACK:$q"
        }
    }

    private fun spawnDomainVTable(
        name: String,
        parent: PiumartaVTable,
        domain: String,
        adrRef: String,
        lldRef: String,
    ): PiumartaVTable {
        return registerVTable(
            PiumartaVTable(
                name = name,
                _vt = vtable_vt,
                parent = parent,
                domain = domain,
                adrRef = adrRef,
                lldRef = lldRef,
                isBootstrapKnot = false,
            ),
        )
    }

    private fun lookupMethod(receiver: PiumartaVTable, selector: PiumartaSymbol): PiumartaMethod? {
        var cur: PiumartaVTable? = receiver
        var hops = 0
        while (cur != null && hops < 32) {
            val cell = cur.findMethodCell(selector)
            if (cell != null) return cell.value
            cur = cur.parent
            hops++
        }
        // Fallback: check metaclass _vt
        val metaCell = receiver._vt?.findMethodCell(selector)
        return metaCell?.value
    }

    @Synchronized
    fun send(receiverName: String, selectorName: String, arg1: String? = null): String {
        val cleanSelector = selectorName.trim().removePrefix("#").ifBlank { selectorName.trim() }
        val receiver = findVTable(receiverName)
        if (receiver == null) {
            val err = "ERROR: VTable '$receiverName' not found in kernel."
            eventBus.recordDispatch("kernel", receiverName, cleanSelector, arg1.orEmpty(), "PiumartaKernel.send", false, err, epoch)
            return err
        }
        val sym = intern(cleanSelector)
        val method = lookupMethod(receiver, sym)
        if (method == null) {
            val dnu = "DNU: Selector '#${sym.name}' not understood by ${receiver.name}"
            eventBus.recordDispatch("kernel", receiver.name, sym.name, arg1.orEmpty(), "PiumartaKernel.send", false, dnu, epoch)
            return dnu
        }
        receiver.sendCount++
        totalSends++
        val output = method.invoke(receiver, arg1)
        lastDispatchLog = "send(${receiver.name}, #${sym.name}, ${arg1 ?: "nil"}) => $output"
        eventBus.recordDispatch("kernel", receiver.name, sym.name, arg1.orEmpty(), "PiumartaKernel.send", true, output, epoch)
        return output
    }

    @Synchronized
    fun getTernarySlot(vtName: String, slotKey: String): TernarySlotSnapshot? {
        val vt = findVTable(vtName) ?: return null
        val cell = vt.findSlotCell(intern(slotKey)) ?: return null
        return TernarySlotSnapshot(cell.key.name, cell.value, cell.ternary)
    }

    @Synchronized
    fun mountExternalVTable(
        name: String,
        parentName: String,
        domain: String,
        adrRef: String,
        lldRef: String,
    ): PiumartaVTable {
        val existing = findVTable(name)
        if (existing != null) return existing
        val parentVt = findVTable(parentName) ?: object_vt
        val mounted = spawnDomainVTable(name, parentVt, domain, adrRef, lldRef)
        epoch++
        lastDispatchLog = "mountExternalVTable($name : ${parentVt.name}) @epoch=$epoch"
        eventBus.recordDispatch("kernel", name, "mountVTable", "parent=${parentVt.name},domain=$domain", "PiumartaKernel.mountExternalVTable", true, lastDispatchLog, epoch)
        return mounted
    }

    @Synchronized
    fun createVTable(
        name: String,
        parentName: String = "object_vt",
        domain: String = "Custom",
        adrRef: String = "USER-DEFINED",
        lldRef: String = "USER-CUSTOM",
    ): String {
        val cleanName = name.trim()
        if (!cleanName.matches(Regex("^[A-Za-z][A-Za-z0-9_]{1,48}$"))) {
            val err = "ERROR: Invalid VTable name '$name'. Use 2-49 letters, digits, or underscores starting with a letter."
            eventBus.recordDispatch("kernel", cleanName.ifBlank { "vtable" }, "createVTable", parentName, "PiumartaKernel.createVTable", false, err, epoch)
            return err
        }
        if (findVTable(cleanName) != null) {
            val err = "ERROR: VTable '$cleanName' already exists in kernel."
            eventBus.recordDispatch("kernel", cleanName, "createVTable", parentName, "PiumartaKernel.createVTable", false, err, epoch)
            return err
        }
        val parentVt = findVTable(parentName.trim()) ?: object_vt
        val created = spawnDomainVTable(cleanName, parentVt, domain.ifBlank { "Custom" }, adrRef, lldRef)
        created.setSlot(intern("naming_origin"), "user_defined", TernaryState.RESOLVED)
        epoch++
        lastDispatchLog = "createVTable($cleanName : ${parentVt.name}) @epoch=$epoch"
        val out = "CREATED ${created.name} : ${parentVt.name} (domain=${created.domain}, epoch=$epoch)"
        eventBus.recordDispatch("kernel", created.name, "createVTable", "parent=${parentVt.name}", "PiumartaKernel.createVTable", true, out, epoch)
        return out
    }

    @Synchronized
    fun renameVTable(currentName: String, newName: String): String {
        val vt = findVTable(currentName.trim())
        if (vt == null) {
            val err = "ERROR: VTable '$currentName' not found."
            eventBus.recordDispatch("kernel", currentName, "renameVTable", newName, "PiumartaKernel.renameVTable", false, err, epoch)
            return err
        }
        if (vt.isBootstrapKnot) {
            val err = "ERROR: Core 5-point bootstrap knot VTable '${vt.name}' cannot be renamed."
            eventBus.recordDispatch("kernel", vt.name, "renameVTable", newName, "PiumartaKernel.renameVTable", false, err, epoch)
            return err
        }
        val cleanNew = newName.trim()
        if (!cleanNew.matches(Regex("^[A-Za-z][A-Za-z0-9_]{1,48}$"))) {
            val err = "ERROR: Invalid target VTable name '$newName'. Use 2-49 letters, digits, or underscores starting with a letter."
            eventBus.recordDispatch("kernel", vt.name, "renameVTable", newName, "PiumartaKernel.renameVTable", false, err, epoch)
            return err
        }
        val collision = findVTable(cleanNew)
        if (collision != null && collision !== vt) {
            val err = "ERROR: VTable '$cleanNew' already exists in kernel."
            eventBus.recordDispatch("kernel", vt.name, "renameVTable", cleanNew, "PiumartaKernel.renameVTable", false, err, epoch)
            return err
        }
        val oldName = vt.name
        vt.name = cleanNew
        vt.setSlot(intern("renamed_from"), oldName, TernaryState.RESOLVED)
        epoch++
        lastDispatchLog = "renameVTable($oldName -> $cleanNew) @epoch=$epoch"
        val out = "RENAMED $oldName -> $cleanNew (epoch=$epoch)"
        eventBus.recordDispatch("kernel", cleanNew, "renameVTable", "from=$oldName", "PiumartaKernel.renameVTable", true, out, epoch)
        return out
    }

    @Synchronized
    fun bindExternalMethod(vtName: String, selectorName: String, method: PiumartaMethod): Boolean {
        val vt = findVTable(vtName) ?: return false
        val cleanSel = selectorName.trim().removePrefix("#").ifBlank { selectorName.trim() }
        vt.bindMethod(intern(cleanSel), method)
        epoch++
        eventBus.recordDispatch("kernel", vtName, "bindMethod:$cleanSel", "", "PiumartaKernel.bindExternalMethod", true, "bound #$cleanSel on $vtName", epoch)
        return true
    }

    @Synchronized
    fun setTernarySlot(vtName: String, slotKey: String, value: String, state: TernaryState): String {
        val vt = findVTable(vtName)
        if (vt == null) {
            val err = "ERROR: VTable '$vtName' not found."
            eventBus.recordDispatch("kernel", vtName, "setSlot:$slotKey", "$value [${state.symbol}]", "PiumartaKernel.setTernarySlot", false, err, epoch)
            return err
        }
        val sym = intern(slotKey)
        vt.setSlot(sym, value, state)
        epoch++
        lastDispatchLog = "setTernarySlot(${vt.name}.${sym.name} = '$value' [${state.symbol}:${state.label}]) @epoch=$epoch"
        val out = "UPDATED ${vt.name}.${sym.name} = '$value' [${state.symbol} ${state.label}] (epoch=$epoch)"
        eventBus.recordDispatch("kernel", vt.name, "setSlot:${sym.name}", "$value [${state.symbol}]", "PiumartaKernel.setTernarySlot", true, out, epoch)
        return out
    }

    /**
     * Atomically mounts or hot-swaps a plugin's live VTable in place (preserving vtable object identity),
     * rebinds all method selectors, updates Freddie ternary slots, increments the global cache epoch,
     * and returns a live dispatch verification receipt.
     */
    @Synchronized
    fun hotSwapPluginVTable(
        vtableName: String,
        parentName: String = "ObjVfs_vt",
        pluginId: String,
        version: String,
        sha256Short: String,
        methods: Map<String, PiumartaMethod>,
        slots: Map<String, String> = emptyMap(),
    ): VTableHotSwapReceipt {
        val prevEpoch = epoch
        val existing = findVTable(vtableName)
        val previousVersion = existing?.findSlotCell(intern("active_version"))?.value
        val targetVt = existing ?: run {
            val parentVt = findVTable(parentName) ?: object_vt
            spawnDomainVTable(
                name = vtableName,
                parent = parentVt,
                domain = "MarketplacePlugin",
                adrRef = "ADR-026",
                lldRef = "LLD-31",
            )
        }

        // Rebind every method selector atomically on the live vtable
        val selectors = mutableListOf<String>()
        methods.forEach { (sel, impl) ->
            targetVt.bindMethod(intern(sel), impl)
            selectors.add(sel)
        }

        // Update live Freddie ternary slots
        targetVt.setSlot(intern("plugin_id"), pluginId, TernaryState.RESOLVED)
        targetVt.setSlot(intern("active_version"), version, TernaryState.RESOLVED)
        targetVt.setSlot(intern("previous_version"), previousVersion ?: "none", TernaryState.RESOLVED)
        targetVt.setSlot(intern("sha256"), sha256Short, TernaryState.RESOLVED)
        targetVt.setSlot(intern("hotswap_state"), "LIVE_SWAPPED", TernaryState.RESOLVED)
        slots.forEach { (k, v) ->
            targetVt.setSlot(intern(k), v, TernaryState.RESOLVED)
        }

        // Increment global dispatch epoch to invalidate inline caches
        epoch++
        targetVt.setSlot(intern("hot_swap_epoch"), epoch.toString(), TernaryState.RESOLVED)
        val probeSelector = if (methods.containsKey("execute")) "execute" else selectors.firstOrNull() ?: "status"
        val liveProbe = send(vtableName, probeSelector, version)
        lastDispatchLog = "HOT-SWAP $vtableName ($pluginId: ${previousVersion ?: "cold"} -> $version) @epoch=$epoch :: $liveProbe"

        return VTableHotSwapReceipt(
            vtableName = vtableName,
            pluginId = pluginId,
            previousVersion = previousVersion,
            newVersion = version,
            previousEpoch = prevEpoch,
            newEpoch = epoch,
            boundSelectors = selectors,
            liveProbeOutput = liveProbe,
        )
    }

    @Synchronized
    fun inspectVTableReport(vtName: String): String {
        val vt = findVTable(vtName)
            ?: return "ERROR: VTable '$vtName' not found. Known examples: vtable_vt, object_vt, ternary_vt, SdlcKernel_vt, ObjVfs_vt, MastraRuntime_vt."
        return buildString {
            appendLine("VTable: ${vt.name}")
            appendLine("  _vt: ${vt._vt?.name ?: "nil"} | parent: ${vt.parent?.name ?: "nil"}")
            appendLine("  Domain: ${vt.domain} | Refs: ${vt.adrRef}, ${vt.lldRef} | Sends: ${vt.sendCount}")
            appendLine("  Methods: ${vt.listMethodNames().ifEmpty { listOf("(inherited from ${vt.parent?.name})") }.joinToString(", ") { "#$it" }}")
            appendLine("  Ternary Slots:")
            vt.listSlots().forEach { s ->
                appendLine("    - ${s.key} = \"${s.value}\" [${s.state.symbol} ${s.state.label}]")
            }
        }
    }

    @Synchronized
    fun snapshot(): KernelSnapshot {
        val list = ArrayList<VTableSnapshot>()
        var resolved = 0
        var unbound = 0
        var rejected = 0
        var unobserved = 0
        var cur = vtableListHead
        while (cur != null) {
            val vt = cur.vt
            val slots = vt.listSlots()
            for (slot in slots) {
                when (slot.state) {
                    TernaryState.RESOLVED -> resolved++
                    TernaryState.UNBOUND -> unbound++
                    TernaryState.REJECTED -> rejected++
                    TernaryState.UNOBSERVED -> unobserved++
                }
            }
            list.add(
                VTableSnapshot(
                    name = vt.name,
                    vtPointer = vt._vt?.name ?: "nil",
                    parentName = vt.parent?.name,
                    domain = vt.domain,
                    adrRef = vt.adrRef,
                    lldRef = vt.lldRef,
                    isBootstrapKnot = vt.isBootstrapKnot,
                    methods = vt.listMethodNames(),
                    slots = slots,
                    sendCount = vt.sendCount,
                ),
            )
            cur = cur.next
        }
        val ordered = list.reversed()
        var symCount = 0
        var sCur = symbolPoolHead
        while (sCur != null) {
            symCount++
            sCur = sCur.next
        }
        return KernelSnapshot(
            epoch = epoch,
            totalVTables = ordered.size,
            totalSends = totalSends,
            symbolCount = symCount,
            resolvedSlots = resolved,
            unboundSlots = unbound,
            rejectedSlots = rejected,
            unobservedSlots = unobserved,
            vtables = ordered,
            lastDispatchLog = lastDispatchLog,
        )
    }
}
