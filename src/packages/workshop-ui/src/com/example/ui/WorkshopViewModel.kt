package com.example.ui

import androidx.lifecycle.ViewModel
import com.example.metacompiler.COLA_DSL_GRAMMAR
import com.example.metacompiler.MetaIICompiler
import com.example.metacompiler.SELF_HOSTING_META_II_GRAMMAR
import com.example.runtime.ColaObject
import com.example.runtime.ColaRuntime
import com.example.runtime.ColaScriptInterpreter
import com.example.runtime.DispatchEvent
import com.example.runtime.GraphSnapshot
import com.example.runtime.MetaKey
import com.example.runtime.MutationEvent
import com.example.runtime.SendSiteTelemetry
import com.example.runtime.VTableState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

const val DEFAULT_SCRATCHPAD = """// COLA / Id Reflective Kernel Scratchpad
// Available globals: runtime, log(...args)

const PointVt = runtime.delegated(runtime.objectVt, 'Point');

runtime.addMethod(PointVt, 'init', (self, x, y) => {
  runtime.setSlot(self, 'x', x);
  runtime.setSlot(self, 'y', y);
  return self;
});

runtime.addMethod(PointVt, 'normSq', (self) => {
  const x = runtime.getSlot(self, 'x');
  const y = runtime.getSlot(self, 'y');
  return x * x + y * y;
});

// Derived vtable demonstrating super dispatch
const Point3DVt = runtime.delegated(PointVt, 'Point3D');
runtime.addMethod(Point3DVt, 'init', (self, x, y, z) => {
  runtime.sendSuper(self, Point3DVt, 'init', x, y);
  runtime.setSlot(self, 'z', z);
  return self;
});

runtime.addMethod(Point3DVt, 'normSq', (self) => {
  const base = runtime.sendSuper(self, Point3DVt, 'normSq');
  const z = runtime.getSlot(self, 'z');
  return base + z * z;
});

const p2 = PointVt('allocate', 'p2')('init', 3, 4);
const p3 = Point3DVt('allocate', 'p3')('init', 3, 4, 12);

// Exercise Monomorphic & Polymorphic Inline Caches
const normSite = runtime.createPicSendSite('normSq');
for (let i = 0; i < 4; i++) {
  log('p2 normSq =', normSite(p2));
  log('p3 normSq =', normSite(p3));
}"""

const val MIC_VS_PIC_SCRATCHPAD = """// Compare Monomorphic (MIC) vs Polymorphic (PIC) Inline Caches
const CircleVt = runtime.delegated(runtime.objectVt, 'Circle');
const RectVt = runtime.delegated(runtime.objectVt, 'Rect');
const TriVt = runtime.delegated(runtime.objectVt, 'Triangle');

runtime.addMethod(CircleVt, 'area', (self) => 3.14 * runtime.getSlot(self, 'r') * runtime.getSlot(self, 'r'));
runtime.addMethod(RectVt, 'area', (self) => runtime.getSlot(self, 'w') * runtime.getSlot(self, 'h'));
runtime.addMethod(TriVt, 'area', (self) => 0.5 * runtime.getSlot(self, 'b') * runtime.getSlot(self, 'h'));

const c = runtime.allocate(CircleVt, 'c1');
runtime.setSlot(c, 'r', 5);
const r = runtime.allocate(RectVt, 'r1');
runtime.setSlot(r, 'w', 4);
runtime.setSlot(r, 'h', 6);
const t = runtime.allocate(TriVt, 't1');
runtime.setSlot(t, 'b', 8);
runtime.setSlot(t, 'h', 3);

const micSite = runtime.createSendSite('area');
const picSite = runtime.createPicSendSite('area', 4);

for (let i = 0; i < 3; i++) {
  log('MIC ->', micSite(c), micSite(r), micSite(t));
  log('PIC ->', picSite(c), picSite(r), picSite(t));
}"""

const val REPARENT_SCRATCHPAD = """// Dynamic Delegation & Slot Reference Graph
const BaseVt = runtime.delegated(runtime.objectVt, 'Base');
runtime.addMethod(BaseVt, 'greet', (self) => 'Hello from Base: ' + runtime.getSlot(self, 'name'));

const AltVt = runtime.delegated(runtime.objectVt, 'Alt');
runtime.addMethod(AltVt, 'greet', (self) => 'Aloha from Alt: ' + runtime.getSlot(self, 'name'));

const ChildVt = runtime.delegated(BaseVt, 'Child');
const a = runtime.allocate(ChildVt, 'alice');
const b = runtime.allocate(ChildVt, 'bob');
runtime.setSlot(a, 'name', 'Alice');
runtime.setSlot(b, 'name', 'Bob');
runtime.setSlot(a, 'friend', b);

const greetSite = runtime.createSendSite('greet');
log('Before reparent:', greetSite(a));
runtime.setParent(ChildVt, AltVt);
log('After reparent (epoch bumped):', greetSite(a));"""

const val DEFAULT_COLA_DSL_INPUT = """.COLA
vtable Counter : Object [
  method init '(self, start) => { runtime.setSlot(self, "count", start); return self; }'
  method inc '(self, step) => { const n = runtime.getSlot(self, "count") + step; runtime.setSlot(self, "count", n); return n; }'
]
instance c1 : Counter
send c1 init ( 10 )
send c1 inc ( 5 )
.END"""

enum class WorkshopTab {
    GRAPH,
    INSPECT,
    CACHES,
    CODE,
    META_II,
}

data class InspectorTargetDetails(
    val id: Int,
    val label: String,
    val isVTable: Boolean,
    val vtableId: Int?,
    val vtableLabel: String,
    val parentId: Int?,
    val delegationChain: List<String>,
    val slots: List<com.example.runtime.GraphSlotInfo>,
    val methods: List<com.example.runtime.GraphMethodInfo>,
    val availableVTables: List<Pair<Int, String>>,
)

data class WorkshopUiState(
    val activeTab: WorkshopTab = WorkshopTab.GRAPH,
    val snapshot: GraphSnapshot,
    val epoch: Int = 1,
    val selectedObjectId: Int? = 1,
    val selectedDetails: InspectorTargetDetails? = null,
    val sendSiteTelemetry: List<SendSiteTelemetry> = emptyList(),
    val mutationLog: List<MutationEvent> = emptyList(),
    val dispatchLog: List<DispatchEvent> = emptyList(),
    val scratchpadCode: String = DEFAULT_SCRATCHPAD,
    val consoleOutput: String = "Kernel bootstrapped: Object#1 <-> VTable#2 (meta-circular knot).\nTap 'Run Point3D' or open the Code tab to execute COLA scripts.",
    val metaGrammar: String = COLA_DSL_GRAMMAR,
    val metaInput: String = DEFAULT_COLA_DSL_INPUT,
    val metaOutput: String = "",
    val metaAssembly: String = "",
    val metaStatus: String = "Ready to compile COLA-DSL or self-hosting META II.",
    val metaSuccess: Boolean = true,
    val metaFixedPointVerified: Boolean = false,
    val metaSteps: Int = 0,
    val statusBanner: String? = null,
)

class WorkshopViewModel : ViewModel() {
    val runtime = ColaRuntime()

    private val _uiState = MutableStateFlow(
        WorkshopUiState(
            snapshot = runtime.snapshotGraph(),
            epoch = runtime.epoch,
            selectedObjectId = 1,
        )
    )
    val uiState: StateFlow<WorkshopUiState> = _uiState.asStateFlow()

    private val recentMutations = ArrayDeque<MutationEvent>()
    private val recentDispatches = ArrayDeque<DispatchEvent>()

    init {
        runtime.onMutation { evt ->
            recentMutations.addFirst(evt)
            while (recentMutations.size > 40) recentMutations.removeLast()
            refreshRuntimeState()
        }
        runtime.onDispatch { evt ->
            recentDispatches.addFirst(evt)
            while (recentDispatches.size > 40) recentDispatches.removeLast()
            _uiState.update {
                it.copy(
                    sendSiteTelemetry = runtime.getSendSiteTelemetry(),
                    dispatchLog = recentDispatches.toList(),
                )
            }
        }
        refreshRuntimeState()
        compileMetaII()
    }

    fun selectTab(tab: WorkshopTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectObject(id: Int?) {
        _uiState.update { state ->
            state.copy(
                selectedObjectId = id,
                selectedDetails = buildInspectorDetails(id, state.snapshot),
            )
        }
    }

    fun openInspectorFor(id: Int) {
        _uiState.update { state ->
            state.copy(
                selectedObjectId = id,
                selectedDetails = buildInspectorDetails(id, state.snapshot),
                activeTab = WorkshopTab.INSPECT,
            )
        }
    }

    fun updateScratchpadCode(code: String) {
        _uiState.update { it.copy(scratchpadCode = code) }
    }

    fun loadScratchpadPreset(code: String) {
        _uiState.update { it.copy(scratchpadCode = code) }
    }

    fun runScratchpad() {
        val code = _uiState.value.scratchpadCode
        val logLines = mutableListOf<String>()
        try {
            val interpreter = ColaScriptInterpreter(runtime) { line ->
                logLines.add(line)
            }
            interpreter.execute(code)
            if (logLines.isEmpty()) {
                logLines.add("Executed successfully (epoch ${runtime.epoch}).")
            }
        } catch (err: Throwable) {
            logLines.add("Error: ${err.message ?: err::class.simpleName}")
        }
        _uiState.update {
            it.copy(
                consoleOutput = logLines.joinToString("\n"),
                statusBanner = "Executed scratchpad (Epoch ${runtime.epoch})",
            )
        }
        refreshRuntimeState()
    }

    fun runPoint3DDemo() {
        _uiState.update { it.copy(scratchpadCode = DEFAULT_SCRATCHPAD) }
        runScratchpad()
    }

    fun resetRuntime() {
        recentMutations.clear()
        recentDispatches.clear()
        runtime.reset()
        _uiState.update {
            it.copy(
                selectedObjectId = 1,
                consoleOutput = "Runtime reset to meta-circular knot: Object#1 <-> VTable#2 (Epoch 1).",
                dispatchLog = emptyList(),
                statusBanner = "Runtime kernel reset",
            )
        }
        refreshRuntimeState()
    }

    fun updateSlot(objectId: Int, key: String, rawValue: String) {
        val obj = runtime.getObjectById(objectId) ?: return
        val parsed = parseSlotValue(rawValue)
        runtime.setSlot(obj, key, parsed)
        _uiState.update { it.copy(statusBanner = "Updated slot '$key' on #$objectId") }
        refreshRuntimeState()
    }

    fun swizzleMethod(vtableId: Int, selector: String, code: String) {
        val vt = runtime.getObjectById(vtableId) ?: return
        val trimmedSelector = selector.trim()
        val trimmedCode = code.trim()
        if (trimmedSelector.isEmpty() || trimmedCode.isEmpty()) return

        try {
            val interpreter = ColaScriptInterpreter(runtime)
            val entry = interpreter.compileMethodEntry(trimmedCode)
            runtime.addMethod(vt, trimmedSelector, entry.source, entry.fn)
            _uiState.update {
                it.copy(statusBanner = "Swizzled #$trimmedSelector (Epoch ${runtime.epoch})")
            }
        } catch (err: Throwable) {
            _uiState.update {
                it.copy(statusBanner = "Method compile error: ${err.message}")
            }
        }
        refreshRuntimeState()
    }

    fun reparentVTable(vtableId: Int, newParentId: Int?) {
        val vt = runtime.getObjectById(vtableId) ?: return
        val newParent = newParentId?.let { runtime.getObjectById(it) }
        try {
            runtime.setParent(vt, newParent)
            _uiState.update {
                it.copy(statusBanner = "Re-parented #$vtableId (Epoch ${runtime.epoch})")
            }
        } catch (err: Throwable) {
            _uiState.update {
                it.copy(statusBanner = "Reparent error: ${err.message}")
            }
        }
        refreshRuntimeState()
    }

    fun allocateInstance(vtableId: Int, label: String) {
        val vt = runtime.getObjectById(vtableId) ?: return
        val instance = runtime.allocate(vt, label.trim().takeIf { it.isNotEmpty() })
        val newId = runtime.getObjectId(instance)
        _uiState.update {
            it.copy(
                selectedObjectId = newId,
                statusBanner = "Allocated ${runtime.getObjectLabel(instance)}#$newId",
            )
        }
        refreshRuntimeState()
    }

    fun sendInspectMessage(receiverId: Int, selector: String, rawArgs: String) {
        val receiver = runtime.getObjectById(receiverId) ?: return
        val sel = selector.trim()
        if (sel.isEmpty()) return
        val args = if (rawArgs.isBlank()) {
            emptyArray()
        } else {
            rawArgs.split(",").map { parseSlotValue(it.trim()) }.toTypedArray()
        }
        try {
            val result = runtime.send(receiver, sel, *args)
            val display = if (result is ColaObject) {
                "${runtime.getObjectLabel(result)}#${runtime.getObjectId(result)}"
            } else {
                result?.toString() ?: "undefined"
            }
            _uiState.update {
                it.copy(
                    consoleOutput = "${it.consoleOutput}\n> send(#$receiverId, \"$sel\") => $display",
                    statusBanner = "#$sel => $display",
                )
            }
        } catch (err: Throwable) {
            _uiState.update {
                it.copy(statusBanner = "Send error: ${err.message}")
            }
        }
        refreshRuntimeState()
    }

    fun updateMetaGrammar(grammar: String) {
        _uiState.update { it.copy(metaGrammar = grammar) }
    }

    fun updateMetaInput(input: String) {
        _uiState.update { it.copy(metaInput = input) }
    }

    fun loadColaDslPreset() {
        _uiState.update {
            it.copy(
                metaGrammar = COLA_DSL_GRAMMAR,
                metaInput = DEFAULT_COLA_DSL_INPUT,
            )
        }
        compileMetaII()
    }

    fun loadSelfHostingPreset() {
        _uiState.update {
            it.copy(
                metaGrammar = SELF_HOSTING_META_II_GRAMMAR,
                metaInput = SELF_HOSTING_META_II_GRAMMAR,
            )
        }
        compileMetaII()
    }

    fun compileMetaII() {
        val grammar = _uiState.value.metaGrammar
        val input = _uiState.value.metaInput
        val result = MetaIICompiler.compileWithGrammar(grammar, input)

        if (!result.success) {
            _uiState.update {
                it.copy(
                    metaSuccess = false,
                    metaFixedPointVerified = false,
                    metaOutput = result.output.ifBlank { result.assembly },
                    metaAssembly = result.assembly,
                    metaSteps = result.steps,
                    metaStatus = "Compilation failed: ${result.error}",
                )
            }
            return
        }

        val isSelfHost = grammar.trim() == input.trim()
        val fixedPoint = isSelfHost && MetaIICompiler.compileGrammar(grammar).output == result.output

        _uiState.update {
            it.copy(
                metaSuccess = true,
                metaFixedPointVerified = fixedPoint,
                metaOutput = result.output,
                metaAssembly = result.assembly,
                metaSteps = result.steps,
                metaStatus = if (fixedPoint) {
                    "Self-hosting fixed point verified in ${result.steps} VM steps."
                } else {
                    "Compiled successfully in ${result.steps} VM steps."
                },
            )
        }
    }

    fun injectMetaOutputIntoRuntime() {
        compileMetaII()
        val state = _uiState.value
        if (!state.metaSuccess || state.metaOutput.isBlank()) return
        if (state.metaFixedPointVerified || state.metaGrammar.trim() == SELF_HOSTING_META_II_GRAMMAR.trim()) {
            _uiState.update {
                it.copy(statusBanner = "Self-hosting output is META II assembly; switch to COLA-DSL to inject objects.")
            }
            return
        }

        val logs = mutableListOf<String>()
        try {
            val interpreter = ColaScriptInterpreter(runtime) { logs.add(it) }
            val result = interpreter.execute(state.metaOutput)
            val summary = buildString {
                append("Injected META II COLA-DSL into live runtime (Epoch ${runtime.epoch}).")
                if (result != null) append(" Last value: $result")
                if (logs.isNotEmpty()) append("\n" + logs.joinToString("\n"))
            }
            _uiState.update {
                it.copy(
                    consoleOutput = "${it.consoleOutput}\n$summary",
                    statusBanner = "Injected META II definitions (Epoch ${runtime.epoch})",
                )
            }
        } catch (err: Throwable) {
            _uiState.update {
                it.copy(
                    consoleOutput = "${it.consoleOutput}\nInjection error: ${err.message}",
                    statusBanner = "Injection error: ${err.message}",
                )
            }
        }
        refreshRuntimeState()
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private fun refreshRuntimeState() {
        val snap = runtime.snapshotGraph()
        val selectedId = _uiState.value.selectedObjectId
        val resolvedId = if (selectedId != null && snap.nodes.any { it.id == selectedId }) {
            selectedId
        } else {
            snap.nodes.firstOrNull()?.id
        }
        _uiState.update { state ->
            state.copy(
                snapshot = snap,
                epoch = snap.epoch,
                selectedObjectId = resolvedId,
                selectedDetails = buildInspectorDetails(resolvedId, snap),
                sendSiteTelemetry = runtime.getSendSiteTelemetry(),
                mutationLog = recentMutations.toList(),
            )
        }
    }

    private fun buildInspectorDetails(id: Int?, snapshot: GraphSnapshot): InspectorTargetDetails? {
        if (id == null) return null
        val obj = runtime.getObjectById(id) ?: return null
        val node = snapshot.nodes.firstOrNull { it.id == id } ?: return null

        val vt = obj(MetaKey.VTABLE) as? ColaObject
        val vtId = runtime.getObjectId(vt)
        val vtLabel = vt?.let { runtime.getObjectLabel(it) } ?: "null"
        val state = obj(MetaKey.STATE) as? VTableState

        val chain = mutableListOf<String>()
        var cursor: ColaObject? = if (state != null) state.parent else vt
        while (cursor != null) {
            chain.add("${runtime.getObjectLabel(cursor)}#${runtime.getObjectId(cursor)}")
            cursor = (cursor(MetaKey.STATE) as? VTableState)?.parent
        }

        val vtables = snapshot.nodes
            .filter { it.kind == com.example.runtime.NodeKind.VTABLE }
            .map { it.id to it.label }

        return InspectorTargetDetails(
            id = id,
            label = node.label,
            isVTable = state != null,
            vtableId = vtId,
            vtableLabel = vtLabel,
            parentId = node.parentId,
            delegationChain = chain,
            slots = node.slots,
            methods = node.methods,
            availableVTables = vtables,
        )
    }

    private fun parseSlotValue(raw: String): Any? {
        val trimmed = raw.trim()
        if (trimmed == "null" || trimmed == "undefined") return null
        if (trimmed == "true") return true
        if (trimmed == "false") return false
        trimmed.toDoubleOrNull()?.let { return it }
        if ((trimmed.startsWith("\"") && trimmed.endsWith("\"")) ||
            (trimmed.startsWith("'") && trimmed.endsWith("'"))
        ) {
            if (trimmed.length >= 2) return trimmed.substring(1, trimmed.length - 1)
        }
        // Check if referencing an object by #id (e.g. "#3")
        if (trimmed.startsWith("#")) {
            val id = trimmed.substring(1).toIntOrNull()
            if (id != null) {
                runtime.getObjectById(id)?.let { return it }
            }
        }
        return trimmed
    }
}
