package com.example.runtime

import java.util.WeakHashMap

/**
 * Collision-free meta-protocol keys for introspecting COLA object headers.
 */
enum class MetaKey {
    VTABLE,
    SLOTS,
    STATE,
}

/**
 * Pure closure or header-backed object callable with a string selector or [MetaKey].
 */
fun interface ColaObject {
    operator fun invoke(msg: Any, vararg args: Any?): Any?
}

/**
 * Method implementation receiving the receiver as its first argument plus arguments.
 */
// TODO(aegis-pure-dispatch): Replace Kotlin host ColaMethodFn lambdas with self-hosted COLA/META-II bytecode thunks dispatched through vtable_vt
typealias ColaMethodFn = (self: ColaObject, args: Array<out Any?>) -> Any?

data class MethodEntry(
    val source: String,
    val fn: ColaMethodFn,
)

data class VTableState(
    val methods: MutableMap<String, MethodEntry>,
    var parent: ColaObject?,
)

/**
 * Abstraction for COLA vtable lookup, epoch-validated binding, and message dispatch.
 */
interface ColaVTableDispatcher {
    val epoch: Int

    fun lookup(vtable: ColaObject, selector: String): MethodEntry?

    fun bind(vtable: ColaObject, selector: String): MethodEntry?

    fun send(receiver: ColaObject, selector: String, vararg args: Any?): Any?

    fun sendSuper(
        receiver: ColaObject,
        definingVtable: ColaObject,
        selector: String,
        vararg args: Any?,
    ): Any?
}

/**
 * Default two-tier vtable dispatcher with per-vtable caching invalidated by [epoch].
 */
open class EpochVTableDispatcher(
    private val labelProvider: (ColaObject) -> String = { "Object" },
    private val onDispatchHook: (selector: String, receiver: ColaObject, vtable: ColaObject, superSend: Boolean) -> Unit = { _, _, _, _ -> },
) : ColaVTableDispatcher {

    private data class CachedMethod(val epoch: Int, val method: MethodEntry?)

    // TODO(aegis-pure-dispatch): Replace host WeakHashMap dispatchCache with kernel-managed inline cache slots in vtable_vt
    private val dispatchCache = WeakHashMap<ColaObject, MutableMap<String, CachedMethod>>()

    var currentEpoch: Int = 1
        protected set

    override val epoch: Int
        get() = currentEpoch

    fun bumpEpoch(): Int {
        currentEpoch++
        return currentEpoch
    }

    fun clearCaches() {
        currentEpoch = 1
        dispatchCache.clear()
    }

    override fun lookup(vtable: ColaObject, selector: String): MethodEntry? {
        var current: ColaObject? = vtable
        while (current != null) {
            val state = current(MetaKey.STATE) as? VTableState
            val method = state?.methods?.get(selector)
            if (method != null) return method
            current = state?.parent
        }
        return null
    }

    override fun bind(vtable: ColaObject, selector: String): MethodEntry? {
        val vtCache = dispatchCache.getOrPut(vtable) { linkedMapOf() }
        val cached = vtCache[selector]
        if (cached != null && cached.epoch == currentEpoch) {
            return cached.method
        }
        val method = lookup(vtable, selector)
        vtCache[selector] = CachedMethod(currentEpoch, method)
        return method
    }

    override fun send(receiver: ColaObject, selector: String, vararg args: Any?): Any? {
        val vtable = receiver(MetaKey.VTABLE) as? ColaObject
            ?: throw IllegalStateException("Receiver has no vtable.")
        val method = bind(vtable, selector)
            ?: throw IllegalStateException(
                "MessageNotUnderstood: ${labelProvider(receiver)} does not understand #$selector"
            )
        onDispatchHook(selector, receiver, vtable, false)
        return method.fn(receiver, args)
    }

    override fun sendSuper(
        receiver: ColaObject,
        definingVtable: ColaObject,
        selector: String,
        vararg args: Any?,
    ): Any? {
        val state = definingVtable(MetaKey.STATE) as? VTableState
        val parent = state?.parent
            ?: throw IllegalStateException(
                "SuperDispatchError: ${labelProvider(definingVtable)} has no parent vtable for #$selector"
            )
        val method = bind(parent, selector)
            ?: throw IllegalStateException(
                "MessageNotUnderstood (super): ${labelProvider(parent)} does not understand #$selector"
            )
        onDispatchHook(selector, receiver, parent, true)
        return method.fn(receiver, args)
    }
}

/**
 * Base Kotlin class representing a COLA object header:
 * - `_vtable` header pointer (resolved via [resolveVTable] to support the meta-circular knot)
 * - instance slot table ([slots])
 * - message dispatch delegation through [dispatcher]
 */
abstract class ColaObjectHeader(
    protected val dispatcher: ColaVTableDispatcher,
    val slots: MutableMap<String, Any?> = linkedMapOf(),
) : ColaObject {

    protected abstract fun resolveVTable(): ColaObject?

    protected open fun resolveState(): VTableState? = null

    val vtableHeader: ColaObject?
        get() = resolveVTable()

    final override operator fun invoke(msg: Any, vararg args: Any?): Any? = when (msg) {
        MetaKey.VTABLE -> resolveVTable()
        MetaKey.SLOTS -> slots
        MetaKey.STATE -> resolveState()
        is String -> dispatcher.send(this, msg, *args)
        else -> throw IllegalArgumentException("Unsupported message protocol: $msg")
    }
}

/**
 * Standard COLA instance header pointing to its governing [vtable].
 */
class ColaInstanceHeader(
    val vtable: ColaObject,
    dispatcher: ColaVTableDispatcher,
    slots: MutableMap<String, Any?> = linkedMapOf(),
) : ColaObjectHeader(dispatcher, slots) {
    override fun resolveVTable(): ColaObject = vtable
}

/**
 * COLA vtable header owning a [VTableState] (method dictionary + delegation parent)
 * and a mutable or deferred [vtableProvider] for bootstrapping the `objectVt`/`vtableVt` knot.
 */
class ColaVTableHeader(
    val state: VTableState,
    dispatcher: ColaVTableDispatcher,
    private var vtableProvider: () -> ColaObject?,
    slots: MutableMap<String, Any?> = linkedMapOf(),
) : ColaObjectHeader(dispatcher, slots) {

    constructor(
        parent: ColaObject?,
        vtable: ColaObject,
        dispatcher: ColaVTableDispatcher,
        methods: MutableMap<String, MethodEntry> = linkedMapOf(),
        slots: MutableMap<String, Any?> = linkedMapOf(),
    ) : this(
        state = VTableState(methods = methods, parent = parent),
        dispatcher = dispatcher,
        vtableProvider = { vtable },
        slots = slots,
    )

    override fun resolveVTable(): ColaObject? = vtableProvider()

    override fun resolveState(): VTableState = state
}
