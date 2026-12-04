package com.example.aegis.kernel

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

/**
 * Canonical EventBus envelope for every pure message dispatch across `@aegis` packages.
 * Replaces ad-hoc per-table/per-module imperative loops with one observable dispatch protocol.
 */
data class AegisDispatchEvent(
    val id: String,
    val timestampIso: String,
    val module: String,
    val receiver: String,
    val selector: String,
    val argsSummary: String,
    val source: String,
    val ok: Boolean,
    val output: String,
    val epoch: Int,
)

/**
 * Tracks codebase locations marked `TODO(aegis-pure-dispatch)` where host JVM / native code
 * still exists outside self-hosted Piumarta message dispatches.
 */
data class AegisNativeTodoRef(
    val id: String,
    val packageScope: String,
    val filePath: String,
    val nativeConstruct: String,
    val targetVTable: String,
    val tag: String = "TODO(aegis-pure-dispatch)",
    val remediationPlan: String,
)

/**
 * Process-scoped & instance-injectable pure message EventBus unifying Piumarta `_vt` sends,
 * Aegis 3-Axis SPOT lookups, metacompiler updates, workflows, persistence adapters, and web/MCP APIs.
 */
class AegisEventBus(
    private val maxHistory: Int = 250,
) {
    private val seq = AtomicLong(0L)
    private val lock = Any()
    private val history = ArrayDeque<AegisDispatchEvent>()
    private val listeners = CopyOnWriteArrayList<(AegisDispatchEvent) -> Unit>()

    private fun nowIso(): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())

    fun recordDispatch(
        module: String,
        receiver: String,
        selector: String,
        argsSummary: String = "",
        source: String = "runtime",
        ok: Boolean = true,
        output: String = "",
        epoch: Int = 1,
    ): AegisDispatchEvent {
        val nextId = seq.incrementAndGet()
        val event = AegisDispatchEvent(
            id = "evt-${nextId.toString().padStart(5, '0')}",
            timestampIso = nowIso(),
            module = module,
            receiver = receiver,
            selector = selector,
            argsSummary = argsSummary.take(180),
            source = source,
            ok = ok,
            output = output.take(360),
            epoch = epoch,
        )
        synchronized(lock) {
            history.addFirst(event)
            while (history.size > maxHistory) {
                history.removeLast()
            }
        }
        for (listener in listeners) {
            runCatching { listener(event) }
        }
        return event
    }

    fun subscribe(listener: (AegisDispatchEvent) -> Unit): () -> Unit {
        listeners.add(listener)
        return { listeners.remove(listener) }
    }

    fun recentEvents(limit: Int = 40): List<AegisDispatchEvent> = synchronized(lock) {
        history.take(limit.coerceIn(1, maxHistory))
    }

    fun totalCount(): Long = seq.get()

    companion object {
        val global: AegisEventBus = AegisEventBus()

        val documentedNativeTodos: List<AegisNativeTodoRef> = listOf(
            AegisNativeTodoRef(
                id = "TODO-NATIVE-01",
                packageScope = "@aegis/kernel",
                filePath = "src/packages/kernel/src/com/example/aegis/kernel/AegisGenesisKernel.kt",
                nativeConstruct = "LinkedHashMap objectStore/curieIndex & Kotlin JSON/FNV-1a serializer",
                targetVTable = "sys.core:Namespace / AegisBridge_vt",
                remediationPlan = "Replace host LinkedHashMap backing with AssocCell linked chains and compile FNV-1a/AST serialization into COLA-DSL methods.",
            ),
            AegisNativeTodoRef(
                id = "TODO-NATIVE-02",
                packageScope = "@aegis/runtime",
                filePath = "src/packages/runtime/src/com/example/runtime/ColaObjectModel.kt",
                nativeConstruct = "WeakHashMap dispatchCache, LinkedHashMap slots & Kotlin ColaMethodFn lambdas",
                targetVTable = "vtable_vt / object_vt",
                remediationPlan = "Move PIC/MIC cache and method bodies from native Kotlin lambdas into META II / COLA-bytecode thunks invoked by PiumartaKernel.send.",
            ),
            AegisNativeTodoRef(
                id = "TODO-NATIVE-03",
                packageScope = "@aegis/runtime",
                filePath = "src/packages/runtime/src/com/example/runtime/AegisLanTvServer.kt",
                nativeConstruct = "java.net.ServerSocket / Socket blocking thread pool",
                targetVTable = "TvConsole_vt / ApiGateway_vt",
                remediationPlan = "Isolate HTTP transport adapter behind pure AegisEventBus I/O channel messages so all routing and DSL endpoints execute inside VTables.",
            ),
            AegisNativeTodoRef(
                id = "TODO-NATIVE-04",
                packageScope = "@aegis/metacompiler",
                filePath = "src/packages/metacompiler/src/com/example/aegis/peg/AegisPegAndMetaCompiler.kt",
                nativeConstruct = "Kotlin Regex grammar rule scanner & string-template ES6 emitter",
                targetVTable = "MetaCompiler_vt",
                remediationPlan = "Execute grammar extraction and ES6/COLA emission solely through self-hosted MetaIICompiler VM instructions dispatched via MetaCompiler_vt.",
            ),
            AegisNativeTodoRef(
                id = "TODO-NATIVE-05",
                packageScope = "@aegis/persistence",
                filePath = "src/packages/persistence/src/com/example/studio/persistence/StudioPersistenceAdapter.kt",
                nativeConstruct = "java.io.File, OkHttpClient & javax.crypto.Mac SigV4 signer",
                targetVTable = "CasStorage_vt / S3Mirror_vt",
                remediationPlan = "Expose storage & cryptographic signing strictly as pure capability-gated message sends on CasStorage_vt and S3Mirror_vt.",
            ),
            AegisNativeTodoRef(
                id = "TODO-NATIVE-06",
                packageScope = "@aegis/workflows",
                filePath = "src/packages/workflows/src/com/example/studio/mastra/WorkspaceAndMastraEngine.kt",
                nativeConstruct = "Direct File/JSONObject workspace mutation & imperative coroutine step loops",
                targetVTable = "MastraRuntime_vt / BpmnEngine_vt",
                remediationPlan = "Compile workflow step transitions into BPMN/Maude token rules dispatched on EventBus instead of imperative Kotlin switches.",
            ),
        )
    }
}
