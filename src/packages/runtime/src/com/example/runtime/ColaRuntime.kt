package com.example.runtime

import java.lang.ref.WeakReference
import java.util.WeakHashMap

enum class NodeKind {
    VTABLE,
    OBJECT,
}

enum class ICState {
    UNINITIALIZED,
    MONOMORPHIC,
    POLYMORPHIC,
    MEGAMORPHIC,
}

enum class ICKind {
    MIC,
    PIC,
}

data class SendSiteTelemetry(
    val id: Int,
    val selector: String,
    val kind: ICKind,
    var state: ICState,
    var hits: Int,
    var misses: Int,
    var transitions: Int,
    var lastVtableId: Int?,
    var lastVtableLabel: String?,
    var lastEpoch: Int,
)

data class GraphMethodInfo(
    val name: String,
    val source: String,
)

data class GraphSlotInfo(
    val key: String,
    val value: Any?,
    val displayValue: String,
    val isObjectRef: Boolean,
    val targetId: Int?,
)

data class GraphNode(
    val id: Int,
    val label: String,
    val kind: NodeKind,
    val vtableId: Int?,
    val parentId: Int?,
    val methods: List<GraphMethodInfo>,
    val slots: List<GraphSlotInfo>,
)

enum class EdgeType {
    VTABLE,
    PARENT,
    SLOT,
}

data class GraphEdge(
    val from: Int,
    val to: Int,
    val type: EdgeType,
    val label: String? = null,
)

data class GraphSnapshot(
    val epoch: Int,
    val nodes: List<GraphNode>,
    val edges: List<GraphEdge>,
)

data class MutationEvent(
    val type: String,
    val epoch: Int,
    val objectId: Int?,
    val detail: String,
)

data class DispatchEvent(
    val selector: String,
    val receiverId: Int?,
    val vtableId: Int?,
    val superSend: Boolean,
)

/**
 * Instrumented COLA (Id) meta-circular object runtime.
 *
 * Preserves all five kernel invariants:
 * 1. Pure closure objects
 * 2. Collision-free META protocol ([MetaKey])
 * 3. `objectVt` / `vtableVt` meta-circular knot
 * 4. Two-tier dispatch with [epoch] invalidation
 * 5. Observable mutation/dispatch hooks, WeakReference object registration,
 *    super sends, graph snapshotting, and MIC/PIC inline cache telemetry.
 */
class ColaRuntime : ColaVTableDispatcher {
    private val dispatcher = EpochVTableDispatcher(
        labelProvider = { obj -> getObjectLabel(obj) },
        onDispatchHook = { selector, receiver, vtable, superSend ->
            emitDispatch(selector, receiver, vtable, superSend)
        },
    )

    private var nextObjectId: Int = 1
    private val objectIds = WeakHashMap<ColaObject, Int>()

    private data class RegistryEntry(
        val id: Int,
        val ref: WeakReference<ColaObject>,
        var label: String,
        val kind: NodeKind,
    )

    private val registry = linkedMapOf<Int, RegistryEntry>()

    private var nextSendSiteId: Int = 1

    private data class SendSiteRecord(
        val telemetry: SendSiteTelemetry,
        val site: (ColaObject, Array<out Any?>) -> Any?,
    )

    private val sendSites = linkedMapOf<Int, SendSiteRecord>()

    private val mutationListeners = linkedSetOf<(MutationEvent) -> Unit>()
    private val dispatchListeners = linkedSetOf<(DispatchEvent) -> Unit>()

    lateinit var objectVt: ColaObject
        private set
    lateinit var vtableVt: ColaObject
        private set

    override val epoch: Int
        get() = dispatcher.epoch

    init {
        bootstrap()
    }

    fun reset() {
        dispatcher.clearCaches()
        nextObjectId = 1
        objectIds.clear()
        registry.clear()
        nextSendSiteId = 1
        sendSites.clear()
        bootstrap()
        emitMutation("reset", null, "Reset COLA runtime kernel (epoch 1)")
    }

    private fun bootstrap() {
        val (objVt, vtVt) = bootstrapKnot()
        objectVt = objVt
        vtableVt = vtVt
        installKernelMethods()
    }

    fun onMutation(listener: (MutationEvent) -> Unit): () -> Unit {
        mutationListeners.add(listener)
        return { mutationListeners.remove(listener) }
    }

    fun onDispatch(listener: (DispatchEvent) -> Unit): () -> Unit {
        dispatchListeners.add(listener)
        return { dispatchListeners.remove(listener) }
    }

    private fun emitMutation(type: String, objectId: Int?, detail: String) {
        if (mutationListeners.isEmpty()) return
        val evt = MutationEvent(type, epoch, objectId, detail)
        mutationListeners.toList().forEach { it(evt) }
    }

    private fun emitDispatch(selector: String, receiver: ColaObject, vtable: ColaObject, superSend: Boolean) {
        if (dispatchListeners.isEmpty()) return
        val evt = DispatchEvent(
            selector = selector,
            receiverId = getObjectId(receiver),
            vtableId = getObjectId(vtable),
            superSend = superSend,
        )
        dispatchListeners.toList().forEach { it(evt) }
    }

    private fun registerObject(obj: ColaObject, kind: NodeKind, label: String?): Int {
        val id = nextObjectId++
        val resolvedLabel = label?.takeIf { it.isNotBlank() }
            ?: "${if (kind == NodeKind.VTABLE) "VTable" else "Obj"}#$id"
        objectIds[obj] = id
        registry[id] = RegistryEntry(
            id = id,
            ref = WeakReference(obj),
            label = resolvedLabel,
            kind = kind,
        )
        return id
    }

    private fun bootstrapKnot(): Pair<ColaObject, ColaObject> {
        var resolvedVtableVt: ColaObject? = null

        val objVt = ColaVTableHeader(
            state = VTableState(methods = linkedMapOf(), parent = null),
            dispatcher = dispatcher,
            vtableProvider = { resolvedVtableVt },
        )
        val vtVt = ColaVTableHeader(
            state = VTableState(methods = linkedMapOf(), parent = objVt),
            dispatcher = dispatcher,
            vtableProvider = { resolvedVtableVt },
        )
        resolvedVtableVt = vtVt

        registerObject(objVt, NodeKind.VTABLE, "Object")
        registerObject(vtVt, NodeKind.VTABLE, "VTable")

        return objVt to vtVt
    }

    private fun installKernelMethods() {
        addMethod(objectVt, "vtable", "(self) => self(META.VTABLE)") { self, _ ->
            self(MetaKey.VTABLE)
        }
        addMethod(objectVt, "getSlot", "(self, key) => runtime.getSlot(self, key)") { self, args ->
            getSlot(self, args.getOrNull(0)?.toString() ?: "")
        }
        addMethod(objectVt, "setSlot", "(self, key, val) => runtime.setSlot(self, key, val)") { self, args ->
            setSlot(self, args.getOrNull(0)?.toString() ?: "", args.getOrNull(1))
        }
        addMethod(objectVt, "toString", "(self) => '<Cola ' + label + '#' + id + ' : ' + vtLabel + '>'") { self, _ ->
            val id = getObjectId(self)
            val label = getObjectLabel(self)
            val vt = self(MetaKey.VTABLE) as? ColaObject
            val vtLabel = vt?.let { getObjectLabel(it) } ?: "null"
            "<Cola $label#$id : $vtLabel>"
        }

        addMethod(vtableVt, "delegated", "(self, label) => runtime.delegated(self, label)") { self, args ->
            delegated(self, args.getOrNull(0) as? String)
        }
        addMethod(vtableVt, "allocate", "(self, label) => runtime.allocate(self, label)") { self, args ->
            allocate(self, args.getOrNull(0) as? String)
        }
        addMethod(vtableVt, "addMethod", "(self, sel, fn) => runtime.addMethod(self, sel, fn)") { self, args ->
            val sel = args.getOrNull(0)?.toString()
                ?: throw IllegalArgumentException("addMethod requires selector")
            val fn = args.getOrNull(1)
            @Suppress("UNCHECKED_CAST")
            val methodEntry = when (fn) {
                is MethodEntry -> fn
                else -> throw IllegalArgumentException("addMethod requires a method closure")
            }
            addMethod(self, sel, methodEntry.source, methodEntry.fn)
        }
        addMethod(vtableVt, "parent", "(self) => self(META.STATE).parent") { self, _ ->
            (self(MetaKey.STATE) as? VTableState)?.parent
        }
    }

    fun isColaObject(value: Any?): Boolean = value is ColaObject && objectIds.containsKey(value)

    fun getObjectId(obj: ColaObject?): Int? = if (obj == null) null else objectIds[obj]

    fun getObjectLabel(obj: ColaObject): String {
        val id = objectIds[obj] ?: return "Unknown"
        return registry[id]?.label ?: "Obj#$id"
    }

    fun setObjectLabel(obj: ColaObject, label: String) {
        val id = objectIds[obj] ?: throw IllegalArgumentException("Cannot relabel unregistered object.")
        val entry = registry[id]
        if (entry != null) {
            entry.label = label
            emitMutation("relabel", id, "Relabeled #$id to \"$label\"")
        }
    }

    fun getObjectById(id: Int): ColaObject? {
        val entry = registry[id] ?: return null
        val target = entry.ref.get()
        if (target == null) {
            registry.remove(id)
        }
        return target
    }

    fun findVTableByLabel(label: String): ColaObject? {
        for (entry in registry.values) {
            if (entry.kind == NodeKind.VTABLE && entry.label == label) {
                val obj = entry.ref.get()
                if (obj != null) return obj
            }
        }
        return null
    }

    fun allocate(vtable: ColaObject, label: String? = null): ColaObject {
        if (!isColaObject(vtable)) {
            throw IllegalArgumentException("allocate() requires a valid COLA vtable.")
        }
        val instance = ColaInstanceHeader(vtable = vtable, dispatcher = dispatcher)
        val vtLabel = getObjectLabel(vtable)
        val defaultLabel = label?.takeIf { it.isNotBlank() } ?: "${vtLabel.lowercase()}#$nextObjectId"
        val id = registerObject(instance, NodeKind.OBJECT, defaultLabel)
        emitMutation("allocate", id, "Allocated ${getObjectLabel(instance)} : $vtLabel")
        return instance
    }

    fun delegated(parentVtable: ColaObject?, label: String? = null): ColaObject {
        if (parentVtable != null && !isColaObject(parentVtable)) {
            throw IllegalArgumentException("delegated() requires a valid parent vtable or null.")
        }
        val newVt = ColaVTableHeader(
            parent = parentVtable,
            vtable = vtableVt,
            dispatcher = dispatcher,
        )
        val id = registerObject(newVt, NodeKind.VTABLE, label)
        val parentLabel = parentVtable?.let { getObjectLabel(it) } ?: "null"
        emitMutation("delegated", id, "Created vtable ${getObjectLabel(newVt)} -> $parentLabel")
        return newVt
    }

    fun addMethod(
        vtable: ColaObject,
        selector: String,
        source: String,
        fn: ColaMethodFn,
    ): ColaObject {
        val state = vtable(MetaKey.STATE) as? VTableState
            ?: throw IllegalArgumentException("addMethod() target is not a vtable.")
        val existed = state.methods.containsKey(selector)
        state.methods[selector] = MethodEntry(source, fn)
        val newEpoch = dispatcher.bumpEpoch()
        val id = getObjectId(vtable)
        emitMutation(
            "addMethod",
            id,
            "${if (existed) "Swizzled" else "Added"} ${getObjectLabel(vtable)}>>$selector (epoch $newEpoch)",
        )
        return vtable
    }

    fun setParent(vtable: ColaObject, newParent: ColaObject?) {
        val state = vtable(MetaKey.STATE) as? VTableState
            ?: throw IllegalArgumentException("setParent() target is not a vtable.")
        if (newParent != null && !isColaObject(newParent)) {
            throw IllegalArgumentException("setParent() requires a valid vtable or null.")
        }
        var cursor: ColaObject? = newParent
        while (cursor != null) {
            if (cursor === vtable) {
                throw IllegalStateException("Cycle detected in vtable parent chain.")
            }
            cursor = (cursor(MetaKey.STATE) as? VTableState)?.parent
        }
        state.parent = newParent
        val newEpoch = dispatcher.bumpEpoch()
        val id = getObjectId(vtable)
        val parentLabel = newParent?.let { getObjectLabel(it) } ?: "null"
        emitMutation(
            "setParent",
            id,
            "Re-parented ${getObjectLabel(vtable)} -> $parentLabel (epoch $newEpoch)",
        )
    }

    @Suppress("UNCHECKED_CAST")
    fun getSlot(obj: ColaObject, key: String): Any? {
        val slots = obj(MetaKey.SLOTS) as MutableMap<String, Any?>
        return slots[key]
    }

    @Suppress("UNCHECKED_CAST")
    fun setSlot(obj: ColaObject, key: String, value: Any?): Any? {
        val slots = obj(MetaKey.SLOTS) as MutableMap<String, Any?>
        slots[key] = value
        val id = getObjectId(obj)
        emitMutation("setSlot", id, "Set ${getObjectLabel(obj)}.$key")
        return value
    }

    override fun lookup(vtable: ColaObject, selector: String): MethodEntry? =
        dispatcher.lookup(vtable, selector)

    override fun bind(vtable: ColaObject, selector: String): MethodEntry? =
        dispatcher.bind(vtable, selector)

    override fun send(receiver: ColaObject, selector: String, vararg args: Any?): Any? =
        dispatcher.send(receiver, selector, *args)

    override fun sendSuper(
        receiver: ColaObject,
        definingVtable: ColaObject,
        selector: String,
        vararg args: Any?,
    ): Any? = dispatcher.sendSuper(receiver, definingVtable, selector, *args)

    /**
     * Creates an instrumented Monomorphic Inline Cache (MIC) send site for [selector].
     */
    fun createSendSite(selector: String): (ColaObject, Array<out Any?>) -> Any? {
        val id = nextSendSiteId++
        var cachedVtable: ColaObject? = null
        var cachedMethod: MethodEntry? = null
        var cachedEpoch = -1
        val seenVtables = linkedSetOf<ColaObject>()

        val telemetry = SendSiteTelemetry(
            id = id,
            selector = selector,
            kind = ICKind.MIC,
            state = ICState.UNINITIALIZED,
            hits = 0,
            misses = 0,
            transitions = 0,
            lastVtableId = null,
            lastVtableLabel = null,
            lastEpoch = 0,
        )

        val site: (ColaObject, Array<out Any?>) -> Any? = { receiver, args ->
            val vt = receiver(MetaKey.VTABLE) as ColaObject
            if (vt === cachedVtable && cachedEpoch == epoch && cachedMethod != null) {
                telemetry.hits++
                emitDispatch(selector, receiver, vt, superSend = false)
                cachedMethod!!.fn(receiver, args)
            } else {
                telemetry.misses++
                val method = bind(vt, selector)
                    ?: throw IllegalStateException("MessageNotUnderstood at SendSite#$id: #$selector")

                if (vt !== cachedVtable) {
                    seenVtables.add(vt)
                    telemetry.transitions++
                    telemetry.state = if (seenVtables.size == 1) ICState.MONOMORPHIC else ICState.MEGAMORPHIC
                }

                cachedVtable = vt
                cachedMethod = method
                cachedEpoch = epoch
                telemetry.lastVtableId = getObjectId(vt)
                telemetry.lastVtableLabel = getObjectLabel(vt)
                telemetry.lastEpoch = cachedEpoch

                emitDispatch(selector, receiver, vt, superSend = false)
                method.fn(receiver, args)
            }
        }

        sendSites[id] = SendSiteRecord(telemetry, site)
        return site
    }

    /**
     * Creates an instrumented Polymorphic Inline Cache (PIC) send site for [selector].
     */
    fun createPicSendSite(selector: String, maxDegree: Int = 4): (ColaObject, Array<out Any?>) -> Any? {
        val id = nextSendSiteId++
        val entries = mutableListOf<Pair<ColaObject, MethodEntry>>()
        var cachedEpoch = -1

        val telemetry = SendSiteTelemetry(
            id = id,
            selector = selector,
            kind = ICKind.PIC,
            state = ICState.UNINITIALIZED,
            hits = 0,
            misses = 0,
            transitions = 0,
            lastVtableId = null,
            lastVtableLabel = null,
            lastEpoch = 0,
        )

        val site: (ColaObject, Array<out Any?>) -> Any? = { receiver, args ->
            val vt = receiver(MetaKey.VTABLE) as ColaObject
            var hitMethod: MethodEntry? = null
            if (cachedEpoch == epoch) {
                for (entry in entries) {
                    if (entry.first === vt) {
                        hitMethod = entry.second
                        break
                    }
                }
            } else {
                entries.clear()
                cachedEpoch = epoch
            }

            if (hitMethod != null) {
                telemetry.hits++
                emitDispatch(selector, receiver, vt, superSend = false)
                hitMethod.fn(receiver, args)
            } else {
                telemetry.misses++
                val method = bind(vt, selector)
                    ?: throw IllegalStateException("MessageNotUnderstood at PIC SendSite#$id: #$selector")

                if (entries.size < maxDegree) {
                    entries.add(vt to method)
                    telemetry.transitions++
                    telemetry.state = if (entries.size == 1) ICState.MONOMORPHIC else ICState.POLYMORPHIC
                } else {
                    telemetry.state = ICState.MEGAMORPHIC
                    telemetry.transitions++
                }

                telemetry.lastVtableId = getObjectId(vt)
                telemetry.lastVtableLabel = getObjectLabel(vt)
                telemetry.lastEpoch = cachedEpoch

                emitDispatch(selector, receiver, vt, superSend = false)
                method.fn(receiver, args)
            }
        }

        sendSites[id] = SendSiteRecord(telemetry, site)
        return site
    }

    fun getSendSiteTelemetry(): List<SendSiteTelemetry> =
        sendSites.values.map { it.telemetry.copy() }

    @Suppress("UNCHECKED_CAST")
    fun snapshotGraph(): GraphSnapshot {
        val nodes = mutableListOf<GraphNode>()
        val edges = mutableListOf<GraphEdge>()
        val deadIds = mutableListOf<Int>()

        for ((id, entry) in registry) {
            val obj = entry.ref.get()
            if (obj == null) {
                deadIds.add(id)
                continue
            }

            val vt = obj(MetaKey.VTABLE) as? ColaObject
            val vtableId = getObjectId(vt)
            val state = obj(MetaKey.STATE) as? VTableState
            val slotsMap = obj(MetaKey.SLOTS) as? Map<String, Any?> ?: emptyMap()

            var parentId: Int? = null
            val methods = mutableListOf<GraphMethodInfo>()
            if (state != null) {
                parentId = getObjectId(state.parent)
                for ((name, mEntry) in state.methods) {
                    methods.add(GraphMethodInfo(name = name, source = mEntry.source))
                }
            }

            val slots = mutableListOf<GraphSlotInfo>()
            for ((key, value) in slotsMap) {
                val isObj = value is ColaObject && isColaObject(value)
                val targetId = if (isObj) getObjectId(value as ColaObject) else null
                val displayValue = when {
                    isObj -> "${getObjectLabel(value as ColaObject)}#$targetId"
                    value is String -> "\"$value\""
                    value == null -> "undefined"
                    else -> formatNumberOrValue(value)
                }
                slots.add(
                    GraphSlotInfo(
                        key = key,
                        value = value,
                        displayValue = displayValue,
                        isObjectRef = isObj,
                        targetId = targetId,
                    )
                )
                if (isObj && targetId != null) {
                    edges.add(GraphEdge(from = id, to = targetId, type = EdgeType.SLOT, label = key))
                }
            }

            nodes.add(
                GraphNode(
                    id = id,
                    label = entry.label,
                    kind = entry.kind,
                    vtableId = vtableId,
                    parentId = parentId,
                    methods = methods,
                    slots = slots,
                )
            )

            if (vtableId != null) {
                edges.add(GraphEdge(from = id, to = vtableId, type = EdgeType.VTABLE))
            }
            if (parentId != null) {
                edges.add(GraphEdge(from = id, to = parentId, type = EdgeType.PARENT))
            }
        }

        for (deadId in deadIds) {
            registry.remove(deadId)
        }

        return GraphSnapshot(epoch = epoch, nodes = nodes, edges = edges)
    }

    private fun formatNumberOrValue(value: Any): String {
        return if (value is Double && value % 1.0 == 0.0 && value >= Int.MIN_VALUE && value <= Int.MAX_VALUE) {
            value.toLong().toString()
        } else {
            value.toString()
        }
    }
}
