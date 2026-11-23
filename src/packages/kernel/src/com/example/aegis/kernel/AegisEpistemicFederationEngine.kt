package com.example.aegis.kernel

import com.example.studio.kernel.PiumartaKernel
import com.example.studio.kernel.TernaryState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FederatedEpistemicSlot(
    val vtableName: String,
    val slotKey: String,
    val value: String,
    val state: TernaryState,
    val epoch: Int,
    val originNodeId: String,
)

data class FederationNodeSummary(
    val nodeId: String,
    val onionOrUrl: String,
    val epoch: Int,
    val slotCount: Int,
    val convergedState: TernaryState,
    val lastSyncedAt: String,
)

data class FederationMergeReport(
    val sourceNodeId: String,
    val incomingSlots: Int,
    val mergedSlots: Int,
    val vetoConflicts: Int,
    val convergedEpoch: Int,
    val summary: String,
)

/**
 * P11 Multi-Node `/obj/aegis` Epistemic Federation Engine.
 * Replicates Piumarta epochs and Freddie 4-state ternary slots (`1 RESOLVED`, `0 UNBOUND`,
 * `-1 REJECTED`, `U UNOBSERVED`) across nodes using a deterministic, commutative, associative,
 * idempotent (ACID/CRDT) epistemic join-semilattice:
 *
 * Lattice join order (same epoch):
 *   UNOBSERVED (U) < UNBOUND (0) < RESOLVED (+1) < REJECTED (-1, safety veto)
 * Higher-epoch signed observations advance state deterministically; equal-epoch conflicts
 * are resolved cleanly via lattice rank and lexicographical tie-breaker so all peers
 * converge to identical `/obj/aegis` state regardless of packet arrival order.
 */
class AegisEpistemicFederationEngine(
    val localNodeId: String,
    private val kernel: PiumartaKernel,
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private val knownPeers = linkedMapOf<String, FederationNodeSummary>()

    init {
        kernel.mountExternalVTable("Federation_vt", "TorOnionV3_vt", "Mesh", "ADR-011", "LLD-15")
    }

    private fun nowTime(): String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

    /**
     * Formal CRDT join over Freddie 4-state epistemic logic.
     * Commutative: join(a, b) == join(b, a)
     * Associative: join(join(a, b), c) == join(a, join(b, c))
     * Idempotent:  join(a, a) == a
     */
    fun joinEpistemicSlots(a: FederatedEpistemicSlot, b: FederatedEpistemicSlot): FederatedEpistemicSlot {
        if (a.epoch != b.epoch) {
            return if (a.epoch > b.epoch) a else b
        }
        val rankA = latticeRank(a.state)
        val rankB = latticeRank(b.state)
        if (rankA != rankB) {
            return if (rankA > rankB) a else b
        }
        // Deterministic lexicographical tie-breaker when epoch and epistemic rank match
        val cmp = "${a.originNodeId}|${a.value}".compareTo("${b.originNodeId}|${b.value}")
        return if (cmp >= 0) a else b
    }

    fun exportLocalDeltaJson(vtableFilter: Set<String>? = null): String {
        val snap = kernel.snapshot()
        val slots = snap.vtables
            .filter { vtableFilter == null || it.name in vtableFilter }
            .flatMap { vt ->
                vt.slots.map { s ->
                    FederatedEpistemicSlot(
                        vtableName = vt.name,
                        slotKey = s.key,
                        value = s.value,
                        state = s.state,
                        epoch = snap.epoch,
                        originNodeId = localNodeId,
                    )
                }
            }
        return encodeDeltaJson(localNodeId, snap.epoch, slots)
    }

    fun encodeDeltaJson(nodeId: String, epoch: Int, slots: List<FederatedEpistemicSlot>): String {
        val root = buildJsonObject {
            put("schema", "aegis.federation.delta/v1")
            put("nodeId", nodeId)
            put("epoch", epoch)
            put("emittedAt", nowTime())
            put("slots", buildJsonArray {
                slots.forEach { s ->
                    add(buildJsonObject {
                        put("vtable", s.vtableName)
                        put("key", s.slotKey)
                        put("value", s.value)
                        put("state", s.state.name)
                        put("epoch", s.epoch)
                        put("originNodeId", s.originNodeId)
                    })
                }
            })
        }
        return json.encodeToString(JsonObject.serializer(), root)
    }

    fun mergeRemoteDeltaJson(rawJson: String, peerAddress: String = "mesh-peer"): FederationMergeReport {
        val obj = json.parseToJsonElement(rawJson).jsonObject
        val sourceNodeId = obj["nodeId"]?.jsonPrimitive?.content ?: "remote-node"
        val remoteEpoch = obj["epoch"]?.jsonPrimitive?.intOrNull ?: 0
        val incoming = obj["slots"]?.jsonArray.orEmpty().mapNotNull { elem ->
            val s = elem.jsonObject
            val vt = s["vtable"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val key = s["key"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val value = s["value"]?.jsonPrimitive?.content ?: ""
            val state = runCatching {
                TernaryState.valueOf(s["state"]?.jsonPrimitive?.content ?: "UNOBSERVED")
            }.getOrDefault(TernaryState.UNOBSERVED)
            val ep = s["epoch"]?.jsonPrimitive?.intOrNull ?: remoteEpoch
            val origin = s["originNodeId"]?.jsonPrimitive?.content ?: sourceNodeId
            FederatedEpistemicSlot(vt, key, value, state, ep, origin)
        }

        val localSnap = kernel.snapshot()
        var mergedCount = 0
        var vetoes = 0

        incoming.forEach { remoteSlot ->
            kernel.mountExternalVTable(remoteSlot.vtableName, "Federation_vt", "Mesh", "ADR-011", "LLD-15")
            val existing = kernel.getTernarySlot(remoteSlot.vtableName, remoteSlot.slotKey)
            val winner = if (existing == null) {
                remoteSlot
            } else {
                val localSlot = FederatedEpistemicSlot(
                    vtableName = remoteSlot.vtableName,
                    slotKey = remoteSlot.slotKey,
                    value = existing.value,
                    state = existing.state,
                    epoch = localSnap.epoch,
                    originNodeId = localNodeId,
                )
                if (localSlot.state == TernaryState.RESOLVED && remoteSlot.state == TernaryState.REJECTED) {
                    vetoes++
                }
                joinEpistemicSlots(localSlot, remoteSlot)
            }
            kernel.setTernarySlot(winner.vtableName, winner.slotKey, winner.value, winner.state)
            mergedCount++
        }

        val convergedEpoch = maxOf(localSnap.epoch, remoteEpoch)
        val convergedState = if (vetoes > 0) TernaryState.REJECTED else TernaryState.RESOLVED
        kernel.setTernarySlot("Federation_vt", "peer_$sourceNodeId", "ep=$convergedEpoch/$mergedCount", convergedState)
        knownPeers[sourceNodeId] = FederationNodeSummary(
            nodeId = sourceNodeId,
            onionOrUrl = peerAddress,
            epoch = convergedEpoch,
            slotCount = incoming.size,
            convergedState = convergedState,
            lastSyncedAt = nowTime(),
        )

        return FederationMergeReport(
            sourceNodeId = sourceNodeId,
            incomingSlots = incoming.size,
            mergedSlots = mergedCount,
            vetoConflicts = vetoes,
            convergedEpoch = convergedEpoch,
            summary = "Converged $mergedCount slot(s) from $sourceNodeId (epoch $convergedEpoch · $vetoes safety veto(es))",
        )
    }

    fun peerSummaries(): List<FederationNodeSummary> = knownPeers.values.toList()

    private fun latticeRank(state: TernaryState): Int = when (state) {
        TernaryState.UNOBSERVED -> 0
        TernaryState.UNBOUND -> 1
        TernaryState.RESOLVED -> 2
        TernaryState.REJECTED -> 3 // Safety veto dominates within same epoch
    }
}
