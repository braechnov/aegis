package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.runtime.GraphSnapshot
import com.example.runtime.NodeKind
import com.example.runtime.SendSiteTelemetry
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiViewModel"
private const val MODEL_NAME = "gemini-3.8-flash"

enum class AiTargetMode {
    EXPLAIN,
    SCRATCHPAD,
    COLA_DSL,
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String, val mode: AiTargetMode) : AiUiState
    data class Success(
        val text: String,
        val generatedCode: String? = null,
        val mode: AiTargetMode = AiTargetMode.EXPLAIN,
    ) : AiUiState
    data class Error(val message: String) : AiUiState
}

class AiViewModel : ViewModel() {

    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            systemInstruction = content {
                text(
                    """
                    You are an expert systems programming assistant embedded inside the COLA / META II Reflective Workshop Android app.
                    COLA (Combined Lambda Architecture / Id object model) uses pure closure objects, META keys (VTABLE, SLOTS, STATE),
                    the objectVt/vtableVt meta-circular knot, two-tier dispatch with epoch invalidation, sendSuper, and MIC/PIC inline caches.
                    META II is Val Schorre's 1964 metacompiler supporting COLA-DSL (.COLA ... .END) and self-hosting grammars (.SYNTAX ... .END).
                    Keep explanations crisp, technical, and grounded in the user's live runtime snapshot.
                    """.trimIndent()
                )
            },
        )
    }

    private val codeGenSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Brief explanation of what the generated code demonstrates"),
            "code" to Schema.string(description = "Valid executable COLA Scratchpad JS or COLA-DSL source code"),
        ),
    )

    private val structuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = codeGenSchema
            },
        )
    }

    private val _uiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()

    fun clearState() {
        _uiState.value = AiUiState.Idle
    }

    fun explainRuntime(
        snapshot: GraphSnapshot,
        telemetry: List<SendSiteTelemetry>,
        userQuestion: String? = null,
    ) {
        val contextSummary = buildRuntimeContext(snapshot, telemetry)
        val prompt = buildString {
            appendLine("Live COLA Runtime Snapshot:")
            appendLine(contextSummary)
            appendLine()
            if (userQuestion.isNullOrBlank()) {
                appendLine("Analyze the current vtable hierarchy, delegation chains, slots, and inline cache (MIC/PIC) telemetry. Highlight any stale caches or polymorphic transitions.")
            } else {
                appendLine("User question: $userQuestion")
            }
        }

        viewModelScope.launch {
            _uiState.value = AiUiState.Loading
            val accumulated = StringBuilder()
            try {
                withTimeout(60_000L) {
                    chatModel.generateContentStream(prompt).collect { chunk ->
                        val part = chunk.text.orEmpty()
                        if (part.isNotEmpty()) {
                            accumulated.append(part)
                            _uiState.value = AiUiState.Streaming(accumulated.toString(), AiTargetMode.EXPLAIN)
                        }
                    }
                }
                if (accumulated.isNotBlank()) {
                    _uiState.value = AiUiState.Success(
                        text = accumulated.toString(),
                        generatedCode = null,
                        mode = AiTargetMode.EXPLAIN,
                    )
                } else {
                    _uiState.value = AiUiState.Error("Gemini returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Streaming timed out", e)
                _uiState.value = AiUiState.Error("Gemini request timed out after 60 seconds. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI generation failed", e)
                _uiState.value = AiUiState.Error(e.localizedMessage ?: "Failed to reach Gemini API.")
            }
        }
    }

    fun generateStructuredArtifact(
        mode: AiTargetMode,
        userRequest: String,
    ) {
        val prompt = when (mode) {
            AiTargetMode.SCRATCHPAD -> """
                Generate a complete, valid COLA Scratchpad script for this request: "$userRequest".
                Use ONLY the supported runtime API:
                - const MyVt = runtime.delegated(runtime.objectVt, 'Label');
                - runtime.addMethod(MyVt, 'selector', (self, arg) => { ... });
                - runtime.setSlot(self, 'key', val); / runtime.getSlot(self, 'key');
                - runtime.sendSuper(self, DefiningVt, 'selector', ...args);
                - const obj = runtime.allocate(MyVt, 'label');
                - const site = runtime.createPicSendSite('selector', 4); or runtime.createSendSite('selector');
                - log('text', value);
                Do NOT use classes, arrays, or unsupported JS built-ins like Math.*. Use simple arithmetic and arrow functions.
            """.trimIndent()

            AiTargetMode.COLA_DSL -> """
                Generate a valid COLA-DSL program for META II matching this exact syntax for the request: "$userRequest".
                Syntax rules:
                .COLA
                vtable Name : Object [
                  method selector '(self, arg) => { runtime.setSlot(self, "key", arg); return self; }'
                ]
                instance objName : Name
                send objName selector ( 10 )
                .END
                Note: parent after ':' must be an existing vtable name like Object or a previously defined vtable Name, methods must be single-quoted arrow functions, and send arguments go in parentheses separated by commas.
            """.trimIndent()

            AiTargetMode.EXPLAIN -> return
        }

        viewModelScope.launch {
            _uiState.value = AiUiState.Loading
            try {
                val response = withTimeout(60_000L) {
                    structuredModel.generateContent(prompt)
                }
                val rawJson = response.text
                    ?: throw IllegalStateException("Gemini returned an empty response.")
                val json = JSONObject(rawJson)
                val summary = json.optString("summary", "Generated code ready.")
                val code = json.getString("code")

                _uiState.value = AiUiState.Success(
                    text = summary,
                    generatedCode = code,
                    mode = mode,
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Structured generation timed out", e)
                _uiState.value = AiUiState.Error("Generation timed out after 60 seconds. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Structured generation failed", e)
                _uiState.value = AiUiState.Error(e.localizedMessage ?: "Failed to generate code.")
            }
        }
    }

    private fun buildRuntimeContext(
        snapshot: GraphSnapshot,
        telemetry: List<SendSiteTelemetry>,
    ): String = buildString {
        appendLine("Epoch: ${snapshot.epoch}, Nodes: ${snapshot.nodes.size}, Edges: ${snapshot.edges.size}")
        for (node in snapshot.nodes) {
            if (node.kind == NodeKind.VTABLE) {
                val methods = node.methods.joinToString(", ") { "#${it.name}" }
                appendLine("- VTable ${node.label}#${node.id} (parent=${node.parentId}, methods=[$methods])")
            } else {
                val slots = node.slots.joinToString(", ") { "${it.key}=${it.displayValue}" }
                appendLine("- Instance ${node.label}#${node.id} (vtable=#${node.vtableId}, slots={$slots})")
            }
        }
        if (telemetry.isNotEmpty()) {
            appendLine("Inline Caches:")
            for (ic in telemetry) {
                appendLine("- Site#${ic.id} (${ic.kind}) #${ic.selector}: state=${ic.state}, hits=${ic.hits}, misses=${ic.misses}, lastVt=${ic.lastVtableLabel}#${ic.lastVtableId}, lastEpoch=${ic.lastEpoch}")
            }
        }
    }
}
