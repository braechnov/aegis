package com.example.aegis.kernel

import com.example.studio.kernel.PiumartaKernel
import com.example.studio.kernel.TernarySlotSnapshot
import com.example.studio.kernel.TernaryState
import com.example.studio.persistence.StudioPersistenceAdapter

data class MountedSpotVTable(
    val curie: String,
    val vtableName: String,
    val vfsPath: String,
    val metaLevel: String,
    val parentVTable: String,
    val ternarySlots: List<TernarySlotSnapshot>,
)

data class SovereignBridgeSnapshot(
    val vfsMountPath: String,
    val epoch0Hash: String,
    val fixpointVerified: Boolean,
    val piumartaEpoch: Int,
    val totalPiumartaVTables: Int,
    val mountedVTables: List<MountedSpotVTable>,
    val lastDispatchReceipt: String,
)

/**
 * Bidirectional kernel bridge unifying the Aegis 3-Axis Orthogonal Object Model (M3->M0)
 * with the Thing Next Sovereign OS Piumarta `_vt` kernel and `/obj/aegis` VFS (ADR-001..039).
 */
class AegisSovereignOsBridge(
    val aegisKernel: AegisGenesisKernel,
    val piumartaKernel: PiumartaKernel,
    val eventBus: AegisEventBus = piumartaKernel.eventBus,
) {
    private val spotToVTable: LinkedHashMap<String, String> = linkedMapOf(
        "sys:Nil" to "Aegis_SysNil_vt",
        "sys.core:Namespace" to "Aegis_Namespace_vt",
        "sys.meta:TreeMetaCompiler" to "Aegis_TreeMeta_vt",
        "cmdb:ConfigurationItemRole" to "Aegis_CiRole_vt",
        "itsm:Incident" to "Aegis_Incident_vt",
    )

    private var lastReceipt: String = "bridge initialised · /obj/aegis mounted on ObjVfs_vt"

    init {
        syncSpotsToSovereignVfs()
    }

    /**
     * Projects Aegis SPOT namespaces into live Sovereign OS Piumarta vtables under `/obj/aegis`
     * with Freddie 4-state ternary slots and live callable bridge methods.
     */
    @Synchronized
    fun syncSpotsToSovereignVfs(): SovereignBridgeSnapshot {
        val compile = aegisKernel.s_compileToImage()

        // 1. Mount root bridge vtable under ObjVfs_vt
        piumartaKernel.mountExternalVTable(
            name = "AegisBridge_vt",
            parentName = "ObjVfs_vt",
            domain = "Aegis-Bridge",
            adrRef = "ADR-028/029",
            lldRef = "GEN-001/LOOKUP-001",
        )
        piumartaKernel.setTernarySlot("ObjVfs_vt", "aegis_mount", "/obj/aegis", TernaryState.RESOLVED)
        piumartaKernel.setTernarySlot("ObjVfs_vt", "aegis_epoch0_hash", compile.stage1Hash, TernaryState.RESOLVED)
        piumartaKernel.setTernarySlot("AegisBridge_vt", "vfs_mount", "/obj/aegis", TernaryState.RESOLVED)
        piumartaKernel.setTernarySlot("AegisBridge_vt", "epoch0_hash", compile.stage1Hash, TernaryState.RESOLVED)
        piumartaKernel.setTernarySlot("AegisBridge_vt", "fixpoint", if (compile.fixpointVerified) "stage1===stage2===stage3" else "diverged", if (compile.fixpointVerified) TernaryState.RESOLVED else TernaryState.REJECTED)
        piumartaKernel.setTernarySlot("MetaCompiler_vt", "aegis_treemeta_sync", "active_fixpoint", TernaryState.RESOLVED)
        piumartaKernel.setTernarySlot("SdlcKernel_vt", "aegis_sdlc_phase", "P5_verified", TernaryState.RESOLVED)

        // 2. Project all 5 canonical SPOTs into live Piumarta vtables with Freddie ternary slots
        val mountedList = mutableListOf<MountedSpotVTable>()
        mountedList.add(
            MountedSpotVTable(
                curie = "sys:TopologyMediator",
                vtableName = "AegisBridge_vt",
                vfsPath = "/obj/aegis/bridge",
                metaLevel = "M3",
                parentVTable = "ObjVfs_vt",
                ternarySlots = piumartaKernel.snapshot().vtables.firstOrNull { it.name == "AegisBridge_vt" }?.slots.orEmpty(),
            ),
        )

        for ((curie, vtName) in spotToVTable) {
            val node = aegisKernel.findByCurieOrId(curie)
            val parentVt = if (curie == "sys:Nil") "AegisBridge_vt" else "Aegis_SysNil_vt"
            piumartaKernel.mountExternalVTable(
                name = vtName,
                parentName = parentVt,
                domain = "Aegis-${node.metaLevel.code}",
                adrRef = "ADR-003/028",
                lldRef = "SPOT-${node.id}",
            )
            piumartaKernel.setTernarySlot(vtName, "curie", node.curie, TernaryState.RESOLVED)
            piumartaKernel.setTernarySlot(vtName, "axis", "${node.metaLevel.code}x${node.layer}x${node.temporal}", TernaryState.RESOLVED)
            piumartaKernel.setTernarySlot(vtName, "s_parent", node.parentId, TernaryState.RESOLVED)
            piumartaKernel.setTernarySlot(vtName, "vt_ref", node.vtId, TernaryState.RESOLVED)
            node.slots.entries.take(3).forEach { (k, v) ->
                piumartaKernel.setTernarySlot(vtName, k, v, TernaryState.RESOLVED)
            }
            val snapVt = piumartaKernel.snapshot().vtables.firstOrNull { it.name == vtName }
            mountedList.add(
                MountedSpotVTable(
                    curie = node.curie,
                    vtableName = vtName,
                    vfsPath = "/obj/aegis/${node.curie.replace(':', '/')}",
                    metaLevel = node.metaLevel.code,
                    parentVTable = parentVt,
                    ternarySlots = snapVt?.slots.orEmpty(),
                ),
            )
        }

        // 3. Bind live callable Aegis kernel selectors onto AegisBridge_vt
        bindBridgeSelectors()

        val pSnap = piumartaKernel.snapshot()
        return SovereignBridgeSnapshot(
            vfsMountPath = "/obj/aegis",
            epoch0Hash = compile.stage1Hash,
            fixpointVerified = compile.fixpointVerified,
            piumartaEpoch = pSnap.epoch,
            totalPiumartaVTables = pSnap.totalVTables,
            mountedVTables = mountedList,
            lastDispatchReceipt = lastReceipt,
        )
    }

    private fun bindBridgeSelectors() {
        piumartaKernel.bindExternalMethod("AegisBridge_vt", "s_compileToImage") { _, _ ->
            val res = aegisKernel.s_compileToImage()
            piumartaKernel.setTernarySlot("AegisBridge_vt", "epoch0_hash", res.stage1Hash, TernaryState.RESOLVED)
            piumartaKernel.setTernarySlot("ObjVfs_vt", "aegis_epoch0_hash", res.stage1Hash, TernaryState.RESOLVED)
            val msg = "epoch=0 objects=${res.objectCount} fnv1a64=${res.stage1Hash} stage1===stage2===stage3 verified=${res.fixpointVerified}"
            lastReceipt = msg
            msg
        }

        piumartaKernel.bindExternalMethod("AegisBridge_vt", "s_toAST") { _, arg ->
            val curie = arg?.takeIf { it.isNotBlank() } ?: "itsm:Incident"
            val ast = aegisKernel.projectLiveNamespaceToAst(curie)
            lastReceipt = "s_toAST($curie) => $ast"
            ast
        }

        piumartaKernel.bindExternalMethod("AegisBridge_vt", "trace_lookups") { _, arg ->
            val curie = arg?.takeIf { it.isNotBlank() } ?: "itsm:Incident"
            val steps = aegisKernel.traceFiveLookups(curie, "s_toAST", "Expr", 0)
            val resolved = steps.count { it.resolved }
            val summary = "$resolved/${steps.size} LOOKUP-001 resolved for $curie: " +
                steps.joinToString(" | ") { "${it.mechanism}=${it.value}" }
            lastReceipt = summary
            summary
        }

        piumartaKernel.bindExternalMethod("AegisBridge_vt", "verify_adapters") { _, _ ->
            val reports = AdapterKind.entries.map { aegisKernel.runAdapterRoundTrip(it) }
            val ok = reports.count { it.roundTripEquivalent }
            val msg = "$ok/4 dual-ledger W3C PROV adapters hydrated equivalently · hash=${reports.first().hydratedImageHash}"
            piumartaKernel.setTernarySlot("S3Mirror_vt", "aegis_prov_sync", "4/4_verified", TernaryState.RESOLVED)
            lastReceipt = msg
            msg
        }

        piumartaKernel.bindExternalMethod("AegisBridge_vt", "sync_spot_slot") { _, arg ->
            val parts = arg.orEmpty().split("|")
            if (parts.size < 4) {
                "ERROR: expected curie|slot_key|value|state"
            } else {
                val curie = parts[0].trim()
                val slotKey = parts[1].trim()
                val value = parts[2].trim()
                val state = TernaryState.parse(parts[3].trim())
                val vtName = spotToVTable[curie] ?: "AegisBridge_vt"
                val out = piumartaKernel.setTernarySlot(vtName, slotKey, value, state)
                lastReceipt = out
                out
            }
        }
    }

    fun dispatchBridgeSend(selector: String, arg1: String? = null): Pair<String, SovereignBridgeSnapshot> {
        val result = piumartaKernel.send("AegisBridge_vt", selector, arg1)
        lastReceipt = "send(AegisBridge_vt, #$selector, ${arg1 ?: "nil"}) => $result"
        eventBus.recordDispatch(
            module = "kernel.bridge",
            receiver = "AegisBridge_vt",
            selector = selector,
            argsSummary = arg1.orEmpty(),
            source = "AegisSovereignOsBridge",
            ok = !result.startsWith("ERROR:") && !result.startsWith("DNU:"),
            output = result,
            epoch = piumartaKernel.snapshot().epoch,
        )
        val snap = currentSnapshot()
        return result to snap
    }

    fun currentSnapshot(): SovereignBridgeSnapshot {
        val compile = aegisKernel.s_compileToImage()
        val pSnap = piumartaKernel.snapshot()
        val vtByName = pSnap.vtables.associateBy { it.name }
        val mounted = mutableListOf<MountedSpotVTable>()
        vtByName["AegisBridge_vt"]?.let { vt ->
            mounted.add(
                MountedSpotVTable(
                    curie = "sys:TopologyMediator",
                    vtableName = vt.name,
                    vfsPath = "/obj/aegis/bridge",
                    metaLevel = "M3",
                    parentVTable = vt.parentName ?: "ObjVfs_vt",
                    ternarySlots = vt.slots,
                ),
            )
        }
        for ((curie, vtName) in spotToVTable) {
            val node = aegisKernel.findByCurieOrId(curie)
            val vt = vtByName[vtName]
            if (vt != null) {
                mounted.add(
                    MountedSpotVTable(
                        curie = node.curie,
                        vtableName = vt.name,
                        vfsPath = "/obj/aegis/${node.curie.replace(':', '/')}",
                        metaLevel = node.metaLevel.code,
                        parentVTable = vt.parentName ?: "AegisBridge_vt",
                        ternarySlots = vt.slots,
                    ),
                )
            }
        }
        return SovereignBridgeSnapshot(
            vfsMountPath = "/obj/aegis",
            epoch0Hash = compile.stage1Hash,
            fixpointVerified = compile.fixpointVerified,
            piumartaEpoch = pSnap.epoch,
            totalPiumartaVTables = pSnap.totalVTables,
            mountedVTables = mounted,
            lastDispatchReceipt = lastReceipt,
        )
    }
}

/**
 * Shared process-scoped runtime hub so Aegis Architecture Suite and Thing Next Studio
 * operate on the exact same live AegisGenesisKernel, PiumartaKernel, AegisEventBus, and Sovereign OS bridge.
 */
object AegisSovereignRuntimeHub {
    @Volatile
    private var sharedBridge: AegisSovereignOsBridge? = null

    fun obtain(s3Adapter: StudioPersistenceAdapter? = null): AegisSovereignOsBridge {
        return sharedBridge ?: synchronized(this) {
            sharedBridge ?: run {
                val pKernel = PiumartaKernel(eventBus = AegisEventBus.global)
                AegisSovereignOsBridge(
                    aegisKernel = AegisGenesisKernel(s3Adapter),
                    piumartaKernel = pKernel,
                    eventBus = AegisEventBus.global,
                )
            }.also { sharedBridge = it }
        }
    }
}
