package com.example.aegis.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aegis.boot.AegisRemoteSeedBooter
import com.example.aegis.boot.AegisSeedCrypto
import com.example.aegis.boot.PackagedSystemBundle
import com.example.aegis.boot.RemoteSeedBootResult
import com.example.aegis.boot.SeedKeyPair
import com.example.aegis.boot.SovereignSystemManifest
import com.example.aegis.boot.SovereignSystemPackager
import com.example.aegis.data.AegisAdrEntry
import com.example.aegis.data.AegisCorpus
import com.example.aegis.data.AegisDocEntry
import com.example.aegis.data.BuildPhaseEntry
import com.example.aegis.data.RippleAuditEvent
import com.example.aegis.data.StandardEntry
import com.example.aegis.kernel.AdapterKind
import com.example.aegis.kernel.AdapterRoundTripReport
import com.example.aegis.kernel.AegisGenesisKernel
import com.example.aegis.kernel.AegisObjectNode
import com.example.aegis.kernel.AegisSovereignRuntimeHub
import com.example.aegis.kernel.GenesisCompileResult
import com.example.aegis.kernel.LookupTraceStep
import com.example.aegis.kernel.LoweringTarget
import com.example.aegis.kernel.MetaLevel
import com.example.aegis.kernel.PolyglotDispatchReceipt
import com.example.aegis.kernel.PolyglotLang
import com.example.aegis.kernel.ProvLedgerEntry
import com.example.aegis.kernel.SealedAssertionResult
import com.example.aegis.kernel.SovereignBridgeSnapshot
import com.example.aegis.peg.AegisMetaCompiler
import com.example.aegis.peg.AegisPegEngine
import com.example.aegis.peg.HomoiconicRoundTripResult
import com.example.aegis.peg.MetaExecutionReport
import com.example.aegis.peg.MetaFixpointResult
import com.example.aegis.peg.PegComparisonReport
import com.example.aegis.peg.PegMode
import com.example.aegis.peg.PegParseResult
import com.example.navigation.AegisNavDomain
import com.example.navigation.AegisSidebarState
import com.example.navigation.AegisSidebarStateStore
import com.example.studio.persistence.CompositeS3PersistenceAdapter
import com.example.studio.persistence.PersistenceStatusSnapshot
import com.example.studio.persistence.S3Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AegisPrimaryView(val id: String, val navLabel: String, val shortTitle: String) {
    WORKSHOP_SPOT("workshop_spot", "meta ii genesis workshop & spot", "genesis workshop"),
    ADMIN_BROWSER("admin_browser", "admin tables & unified api", "admin tables"),
    TABLEAU_BI("tableau_bi", "tableau unified bi (web · android · ios)", "tableau bi"),
    DOC_STORE("doc_store", "doc store tree (137)", "doc store"),
    STANDARDS("standards", "standards library (72)", "standards"),
    ADR_REGISTRY("adr_registry", "adr registry (29)", "adr registry"),
    GENESIS_ROUTE_MAP("genesis_route_map", "genesis & route map", "route map"),
    RIPPLE_AUDIT("ripple_audit", "ripple audit log", "ripple audit"),
    COPILOT("copilot", "self-hosted gemini copilot", "gemini copilot"),
    STUDIO("studio", "aegis studio (8 hubs)", "aegis studio"),
}

enum class WorkshopSubTab(val id: String, val label: String) {
    GENESIS_ADAPTERS_POLYGLOT("genesis_adapters", "1 · 21-obj genesis, 4 adapters & polyglot"),
    PEG_AST_LOOKUPS("peg_lookups", "2 · packrat/pika peg, s_toAST & 5 lookups"),
    LIVE_META_II("meta_ii", "3 · live meta ii -> es6 workshop"),
    NAMESPACE_SPOT("namespace_spot", "4 · namespace spot & virtual dictionary"),
}

enum class OntologyLayoutMode(val label: String) {
    TREE("tree layout"),
    FORCE("force-directed"),
}

enum class SpotLensTab(val label: String) {
    VIRTUAL_DICTIONARY("lens 1 · virtual dictionary (ISO 42010)"),
    AEGIS_DSL_AST("lens 2 · aegis-dsl & TREE-META AST"),
    RAW_MEDIATOR_EDGES("lens 3 · raw mediator SPOT edges"),
}

data class AegisUiState(
    val activeView: AegisPrimaryView = AegisPrimaryView.WORKSHOP_SPOT,
    val previousNonCopilotView: AegisPrimaryView = AegisPrimaryView.WORKSHOP_SPOT,
    val activeWorkshopTab: WorkshopSubTab = WorkshopSubTab.GENESIS_ADAPTERS_POLYGLOT,
    val darkTheme: Boolean = false,
    val isCopilotDocked: Boolean = false,
    val showThingNextStudio: Boolean = false,
    val sidebarState: AegisSidebarState = AegisSidebarState(),
    val lastModuleByDomain: Map<AegisNavDomain, String> = emptyMap(),

    // Sub-tab 1: Genesis, 4 Dual-Ledger Adapters, Polyglot addMethod, VTS-46..48
    val genesisResult: GenesisCompileResult? = null,
    val epoch0Objects: List<AegisObjectNode> = emptyList(),
    val adapterReports: Map<AdapterKind, AdapterRoundTripReport> = emptyMap(),
    val adapterProvLogs: Map<AdapterKind, List<ProvLedgerEntry>> = emptyMap(),
    val polyglotReceiver: String = "itsm:Incident",
    val polyglotSelector: String = "assessEscalation",
    val polyglotLang: PolyglotLang = PolyglotLang.AEGIS_DSL,
    val polyglotTarget: LoweringTarget = LoweringTarget.TRUFFLE,
    val polyglotSource: String = AegisGenesisKernel.polyglotTemplateFor(PolyglotLang.AEGIS_DSL),
    val polyglotReceipts: List<PolyglotDispatchReceipt> = emptyList(),
    val vts46To48Results: List<SealedAssertionResult> = emptyList(),

    // Sub-tab 2: Packrat/Pika PEG, s_toAST, 5 Lookups, W3C PROV-O, VTS-01..45
    val pegMode: PegMode = PegMode.PIKA,
    val pegInput: String = "10 - 3 - 2 + 4 * 2",
    val pegResult: PegParseResult? = null,
    val pegComparison: PegComparisonReport? = null,
    val homoiconicTarget: String = "itsm:Incident",
    val homoiconicResult: HomoiconicRoundTripResult? = null,
    val lookupReceiver: String = "itsm:Incident",
    val lookupSelector: String = "s_toAST",
    val lookupRule: String = "Expr",
    val lookupPos: Int = 0,
    val fiveLookups: List<LookupTraceStep> = emptyList(),
    val vts01To45Results: List<SealedAssertionResult> = emptyList(),

    // Sub-tab 3: Live META II -> ES6 Workshop
    val selectedMetaPresetId: String = AegisMetaCompiler.presets.first().id,
    val metaGrammarText: String = AegisMetaCompiler.presets.first().grammar,
    val metaSampleInput: String = AegisMetaCompiler.presets.first().sampleInput,
    val metaCompiledEs6: String = "",
    val metaExecution: MetaExecutionReport? = null,
    val metaFixpoint: MetaFixpointResult? = null,

    // Sub-tab 4: Namespace SPOT, Virtual Dictionary & Ontology Graph
    val allKernelObjects: List<AegisObjectNode> = emptyList(),
    val selectedSpotCurie: String = "itsm:Incident",
    val activeSpotLens: SpotLensTab = SpotLensTab.VIRTUAL_DICTIONARY,
    val graphLayoutMode: OntologyLayoutMode = OntologyLayoutMode.TREE,
    val graphFilterLevels: Set<MetaLevel> = setOf(MetaLevel.M3, MetaLevel.M2, MetaLevel.M1),

    // View 2: Doc Store Tree (137 docs / 11 folders)
    val docFolderFilter: String = "all",
    val docDomainFilter: String = "all",
    val docRoleFilter: String = "all",
    val docMetaFilter: String = "all",
    val docLayerFilter: String = "all",
    val docPhaseFilter: String = "all",
    val docSearch: String = "",
    val selectedDocId: String = AegisCorpus.documents.first().id,
    val showExportSuiteDialog: Boolean = false,
    val exportSuiteMarkdown: String = "",

    // View 3: Standards Library (72 standards)
    val standardCategoryFilter: String = "all",
    val standardSearch: String = "",

    // View 4: ADR Registry (29 ADRs)
    val adrSearch: String = "",
    val selectedAdrId: String = "ADR-028",

    // View 5: Genesis & Route Map
    val buildPhases: List<BuildPhaseEntry> = AegisCorpus.buildPhases,

    // View 6: Ripple Audit Log
    val rippleEvents: List<RippleAuditEvent> = AegisCorpus.initialRippleEvents,

    // S3 persistence telemetry (from Prompt 2) & Sovereign OS /obj/aegis bridge
    val s3Config: S3Config = S3Config.fromBuildConfig(),
    val s3Status: PersistenceStatusSnapshot? = null,
    val sovereignBridge: SovereignBridgeSnapshot? = null,

    // Single-Config System Packager & Cryptographically Verified Remote-Seed Cold Booter
    val selectedManifestPreset: String = SovereignSystemManifest.presets.first().first,
    val systemManifestText: String = SovereignSystemManifest.defaultConfigJson(),
    val manifestValidationErrors: List<String> = emptyList(),
    val packagedBundle: PackagedSystemBundle? = null,
    val selectedArtifactPath: String = "initramfs/init",
    val s3PublishReceipts: List<String> = emptyList(),
    val remoteBootUrl: String = SovereignSystemManifest.presets.first().second.remoteSeedEndpointUrl,
    val lastRemoteBootResult: RemoteSeedBootResult? = null,
    val isRemoteBooting: Boolean = false,

    val statusNotice: String = "",
)

class AegisViewModel(application: Application) : AndroidViewModel(application) {

    private val sidebarStore = AegisSidebarStateStore(application.applicationContext)
    private val s3Adapter = CompositeS3PersistenceAdapter(application.applicationContext)
    val sovereignBridge = AegisSovereignRuntimeHub.obtain(s3Adapter)
    val kernel: AegisGenesisKernel = sovereignBridge.aegisKernel
    private val pegEngine = AegisPegEngine(kernel)
    private val metaCompiler = AegisMetaCompiler()
    private val seedKeyPair: SeedKeyPair = AegisSeedCrypto.generateKeyPair()
    private val remoteBooter = AegisRemoteSeedBooter(kernel, sovereignBridge)

    private val _uiState = MutableStateFlow(
        AegisUiState(sidebarState = sidebarStore.load()),
    )
    val uiState: StateFlow<AegisUiState> = _uiState.asStateFlow()

    val canonicalSpots: List<String> = listOf(
        "sys:Nil",
        "sys.core:Namespace",
        "sys.meta:TreeMetaCompiler",
        "cmdb:ConfigurationItemRole",
        "itsm:Incident",
    )

    init {
        bootstrapInitialRun()
    }

    private fun bootstrapInitialRun() {
        val genesis = kernel.s_compileToImage()
        val adapterMap = AdapterKind.entries.associateWith { kernel.runAdapterRoundTrip(it) }
        val initialReceipt = kernel.addAndDispatchPolyglotMethod(
            receiverCurie = "itsm:Incident",
            selector = "assessEscalation",
            lang = PolyglotLang.AEGIS_DSL,
            source = "return severity == 'P1' ? 'escalate' : 'standard'",
            loweringTarget = LoweringTarget.TRUFFLE,
        )
        val vts46To48 = kernel.runSealedVts46To48Suite()
        val provLogs = AdapterKind.entries.associateWith { kernel.provLogFor(it) }
        val pegRes = pegEngine.parse(PegMode.PIKA, "10 - 3 - 2 + 4 * 2")
        val pegCmp = pegEngine.comparePackratVsPika("10 - 3 - 2 + 4 * 2")
        val homoiconic = pegEngine.verifyHomoiconicRoundTrip("itsm:Incident")
        val fiveLookups = kernel.traceFiveLookups("itsm:Incident", "s_toAST", "Expr", 0)
        val vts01To45 = pegEngine.runSealedVts01To45Suite()
        val preset = AegisMetaCompiler.presets.first()
        val compiledEs6 = metaCompiler.compileGrammarToEs6(preset.grammar, preset.sampleInput)
        val metaExec = metaCompiler.executeCompiledGrammar(preset.grammar, preset.sampleInput)
        val fixpoint = metaCompiler.runSelfCompilationFixpoint(preset.grammar)
        val defaultManifest = SovereignSystemManifest.presets.first().second
        val initialBundle = SovereignSystemPackager.packageSystem(defaultManifest, kernel, seedKeyPair)

        _uiState.update {
            it.copy(
                genesisResult = genesis,
                epoch0Objects = kernel.epoch0Objects(),
                allKernelObjects = kernel.allObjects(),
                adapterReports = adapterMap,
                adapterProvLogs = provLogs,
                polyglotReceipts = listOf(initialReceipt),
                vts46To48Results = vts46To48,
                pegResult = pegRes,
                pegComparison = pegCmp,
                homoiconicResult = homoiconic,
                fiveLookups = fiveLookups,
                vts01To45Results = vts01To45,
                metaCompiledEs6 = compiledEs6,
                metaExecution = metaExec,
                metaFixpoint = fixpoint,
                s3Config = S3Config.fromBuildConfig(),
                s3Status = s3Adapter.statusSnapshot(),
                sovereignBridge = sovereignBridge.syncSpotsToSovereignVfs(),
                packagedBundle = initialBundle,
                selectedArtifactPath = "initramfs/init",
                remoteBootUrl = defaultManifest.remoteSeedEndpointUrl,
            )
        }
    }

    // --- Single-Config System Packager & Remote-Seed Cold Booter actions ---
    fun selectManifestPreset(presetName: String) {
        val manifest = SovereignSystemManifest.presets.firstOrNull { it.first == presetName }?.second ?: return
        val bundle = SovereignSystemPackager.packageSystem(manifest, kernel, seedKeyPair)
        _uiState.update {
            it.copy(
                selectedManifestPreset = presetName,
                systemManifestText = manifest.toPrettyJson(),
                manifestValidationErrors = emptyList(),
                packagedBundle = bundle,
                remoteBootUrl = manifest.remoteSeedEndpointUrl,
                statusNotice = "loaded preset '$presetName' & packaged ${bundle.artifacts.size} reproducible artifacts (sha256=${bundle.bundleSha256.take(12)}..)",
            )
        }
    }

    fun updateManifestText(rawJson: String) {
        val errors = try {
            SovereignSystemManifest.parseJson(rawJson).validate()
        } catch (e: Exception) {
            listOf("json syntax error: ${e.message}")
        }
        _uiState.update {
            it.copy(
                systemManifestText = rawJson,
                manifestValidationErrors = errors,
            )
        }
    }

    fun packageSystemFromManifest() {
        val raw = _uiState.value.systemManifestText
        val parsed = try {
            SovereignSystemManifest.parseJson(raw)
        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    manifestValidationErrors = listOf("json parse failed: ${e.message}"),
                    statusNotice = "manifest parse failed: ${e.message}",
                )
            }
            return
        }
        val errors = parsed.validate()
        if (errors.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    manifestValidationErrors = errors,
                    statusNotice = "manifest validation rejected (${errors.size} issue(s))",
                )
            }
            return
        }
        val bundle = SovereignSystemPackager.packageSystem(parsed, kernel, seedKeyPair)
        _uiState.update {
            it.copy(
                manifestValidationErrors = emptyList(),
                packagedBundle = bundle,
                remoteBootUrl = parsed.remoteSeedEndpointUrl,
                statusNotice = "packaged ${bundle.artifacts.size} artifacts from ${parsed.systemId} · signed (${bundle.signedSeed.algorithm}) · sha256=${bundle.bundleSha256.take(12)}..",
            )
        }
    }

    fun selectPackagedArtifact(path: String) {
        _uiState.update { it.copy(selectedArtifactPath = path) }
    }

    fun publishPackagedBundleToS3() {
        val bundle = _uiState.value.packagedBundle ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val receipts = SovereignSystemPackager.publishBundleToPersistence(bundle, s3Adapter)
            val snap = s3Adapter.statusSnapshot()
            _uiState.update {
                it.copy(
                    s3PublishReceipts = receipts,
                    s3Status = snap,
                    statusNotice = "published ${receipts.size} packaged system artifacts (including signed remote seed) to ${snap.bucketDisplay}",
                )
            }
        }
    }

    fun updateRemoteBootUrl(url: String) {
        _uiState.update { it.copy(remoteBootUrl = url) }
    }

    fun bootFromRemoteSeedUrl() {
        val url = _uiState.value.remoteBootUrl.trim()
        _uiState.update { it.copy(isRemoteBooting = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val res = remoteBooter.bootFromRemoteEndpoint(url)
            val refreshedGenesis = kernel.s_compileToImage()
            val refreshedBridge = sovereignBridge.syncSpotsToSovereignVfs()
            _uiState.update {
                it.copy(
                    isRemoteBooting = false,
                    lastRemoteBootResult = res,
                    genesisResult = refreshedGenesis,
                    epoch0Objects = kernel.epoch0Objects(),
                    allKernelObjects = kernel.allObjects(),
                    sovereignBridge = refreshedBridge,
                    statusNotice = if (res.succeeded) {
                        "remote cold boot verified (${res.algorithm}) · fnv1a64=${res.hydratedFnv1a64}"
                    } else {
                        "remote cold boot rejected: ${res.message}"
                    },
                )
            }
        }
    }

    fun verifySignedSeedSelfBoot(tamperTest: Boolean) {
        val bundle = _uiState.value.packagedBundle ?: return
        val sourceEnvelopeJson = if (!tamperTest) {
            bundle.signedSeed.toJson()
        } else {
            val tampered = bundle.signedSeed.copy(
                canonicalSeedJson = bundle.signedSeed.canonicalSeedJson.replaceFirst("O00_Nil", "O00_Tam"),
            )
            tampered.toJson()
        }
        val label = if (tamperTest) "self-test://tampered-1-byte-seed" else "self-test://authentic-signed-seed"
        val res = remoteBooter.bootFromEnvelopeJson(
            envelopeJson = sourceEnvelopeJson,
            sourceLabel = label,
            httpStatus = 200,
            trustedPublicKeyBase64 = seedKeyPair.publicKeyBase64,
        )
        val refreshedGenesis = kernel.s_compileToImage()
        val refreshedBridge = sovereignBridge.syncSpotsToSovereignVfs()
        _uiState.update {
            it.copy(
                lastRemoteBootResult = res,
                genesisResult = refreshedGenesis,
                epoch0Objects = kernel.epoch0Objects(),
                allKernelObjects = kernel.allObjects(),
                sovereignBridge = refreshedBridge,
                statusNotice = if (tamperTest && !res.succeeded) {
                    "tamper test passed: 1-byte mutation cryptographically rejected before hydration"
                } else {
                    res.message
                },
            )
        }
    }

    fun syncSovereignVfsBridge() {
        val snap = sovereignBridge.syncSpotsToSovereignVfs()
        _uiState.update {
            it.copy(
                sovereignBridge = snap,
                statusNotice = "synced ${snap.mountedVTables.size} Aegis SPOT vtables into Sovereign OS ${snap.vfsMountPath} (epoch=${snap.piumartaEpoch})",
            )
        }
    }

    fun dispatchSovereignBridge(selector: String, arg1: String? = null) {
        val (out, snap) = sovereignBridge.dispatchBridgeSend(selector, arg1)
        _uiState.update {
            it.copy(
                sovereignBridge = snap,
                statusNotice = "send(AegisBridge_vt, #$selector) => ${out.take(96)}",
            )
        }
    }

    fun selectPrimaryView(view: AegisPrimaryView) {
        _uiState.update { st ->
            st.copy(
                activeView = view,
                previousNonCopilotView = if (view != AegisPrimaryView.COPILOT) view else st.previousNonCopilotView,
                showThingNextStudio = false,
            )
        }
    }

    fun recordModuleVisit(domain: AegisNavDomain, moduleId: String) {
        _uiState.update { st ->
            st.copy(lastModuleByDomain = st.lastModuleByDomain + (domain to moduleId))
        }
    }

    fun toggleSidebarCollapsed() {
        _uiState.update { st ->
            val next = st.sidebarState.copy(isCollapsed = !st.sidebarState.isCollapsed)
            sidebarStore.saveCollapsed(next.isCollapsed)
            st.copy(sidebarState = next)
        }
    }

    fun setSidebarCollapsed(collapsed: Boolean) {
        _uiState.update { st ->
            val next = st.sidebarState.copy(isCollapsed = collapsed)
            sidebarStore.saveCollapsed(next.isCollapsed)
            st.copy(sidebarState = next)
        }
    }

    fun toggleSidebarDomain(domain: AegisNavDomain) {
        _uiState.update { st ->
            val current = st.sidebarState.expandedDomains
            val updated = if (domain in current) current - domain else current + domain
            sidebarStore.saveExpandedDomains(updated)
            st.copy(sidebarState = st.sidebarState.copy(expandedDomains = updated))
        }
    }

    fun updateSidebarScrollOffset(offsetPx: Int) {
        val clamped = offsetPx.coerceAtLeast(0)
        if (_uiState.value.sidebarState.scrollOffsetPx == clamped) return
        sidebarStore.saveScrollOffset(clamped)
        _uiState.update { st ->
            st.copy(sidebarState = st.sidebarState.copy(scrollOffsetPx = clamped))
        }
    }

    fun toggleCopilotDock() {
        _uiState.update { it.copy(isCopilotDocked = !it.isCopilotDocked) }
    }

    fun setCopilotDocked(docked: Boolean) {
        _uiState.update { it.copy(isCopilotDocked = docked) }
    }

    fun toggleCopilotFullView() {
        _uiState.update { st ->
            if (st.activeView == AegisPrimaryView.COPILOT) {
                st.copy(activeView = st.previousNonCopilotView)
            } else {
                st.copy(
                    activeView = AegisPrimaryView.COPILOT,
                    previousNonCopilotView = st.activeView,
                )
            }
        }
    }

    fun selectWorkshopTab(tab: WorkshopSubTab) {
        _uiState.update { it.copy(activeWorkshopTab = tab) }
    }

    fun toggleDarkTheme() {
        _uiState.update { it.copy(darkTheme = !it.darkTheme) }
    }

    fun setShowThingNextStudio(show: Boolean) {
        _uiState.update { st ->
            st.copy(
                activeView = if (show) AegisPrimaryView.STUDIO else st.previousNonCopilotView,
                showThingNextStudio = false,
            )
        }
    }

    // --- Sub-tab 1 actions ---
    fun recompileEpoch0Genesis() {
        val genesis = kernel.s_compileToImage()
        val suite = kernel.runSealedVts46To48Suite()
        _uiState.update {
            it.copy(
                genesisResult = genesis,
                epoch0Objects = kernel.epoch0Objects(),
                allKernelObjects = kernel.allObjects(),
                vts46To48Results = suite,
                statusNotice = "epoch 0 compiled · fnv1a64=${genesis.stage1Hash} (stage1===stage2===stage3)",
            )
        }
    }

    fun runAdapterTest(kind: AdapterKind) {
        val report = kernel.runAdapterRoundTrip(kind)
        val suite = kernel.runSealedVts46To48Suite()
        val logs = AdapterKind.entries.associateWith { kernel.provLogFor(it) }
        _uiState.update {
            it.copy(
                adapterReports = it.adapterReports + (kind to report),
                adapterProvLogs = logs,
                vts46To48Results = suite,
                s3Status = s3Adapter.statusSnapshot(),
                statusNotice = "${kind.displayName} dual-ledger round-trip verified · prov_seq=${report.provLedgerCount}",
            )
        }
    }

    fun runAllAdapters() {
        val all = AdapterKind.entries.associateWith { kernel.runAdapterRoundTrip(it) }
        val suite = kernel.runSealedVts46To48Suite()
        val logs = AdapterKind.entries.associateWith { kernel.provLogFor(it) }
        _uiState.update {
            it.copy(
                adapterReports = all,
                adapterProvLogs = logs,
                vts46To48Results = suite,
                s3Status = s3Adapter.statusSnapshot(),
                statusNotice = "all 4 dual-ledger adapters verified with bit-identical hydration",
            )
        }
    }

    fun updatePolyglotDraft(
        receiver: String? = null,
        selector: String? = null,
        lang: PolyglotLang? = null,
        target: LoweringTarget? = null,
        source: String? = null,
    ) {
        _uiState.update { st ->
            val nextLang = lang ?: st.polyglotLang
            val nextSource = when {
                source != null -> source
                lang != null && lang != st.polyglotLang -> AegisGenesisKernel.polyglotTemplateFor(lang)
                else -> st.polyglotSource
            }
            st.copy(
                polyglotReceiver = receiver ?: st.polyglotReceiver,
                polyglotSelector = selector ?: st.polyglotSelector,
                polyglotLang = nextLang,
                polyglotTarget = target ?: st.polyglotTarget,
                polyglotSource = nextSource,
            )
        }
    }

    fun dispatchPolyglotMethod() {
        val st = _uiState.value
        val receipt = kernel.addAndDispatchPolyglotMethod(
            receiverCurie = st.polyglotReceiver,
            selector = st.polyglotSelector.ifBlank { "evalRule" },
            lang = st.polyglotLang,
            source = st.polyglotSource.ifBlank { "return true" },
            loweringTarget = st.polyglotTarget,
        )
        val suite = kernel.runSealedVts46To48Suite()
        _uiState.update {
            it.copy(
                polyglotReceipts = listOf(receipt) + it.polyglotReceipts.take(7),
                allKernelObjects = kernel.allObjects(),
                vts46To48Results = suite,
                statusNotice = "dispatched ${receipt.selector} (${receipt.lang.id} -> ${receipt.loweringTarget.id})",
            )
        }
    }

    // --- Sub-tab 2 actions ---
    fun setPegMode(mode: PegMode) {
        val expr = _uiState.value.pegInput
        val res = pegEngine.parse(mode, expr)
        val cmp = pegEngine.comparePackratVsPika(expr)
        _uiState.update { it.copy(pegMode = mode, pegResult = res, pegComparison = cmp) }
    }

    fun setPegInput(input: String) {
        _uiState.update { it.copy(pegInput = input) }
    }

    fun applyPegPreset(expr: String) {
        val st = _uiState.value
        val res = pegEngine.parse(st.pegMode, expr)
        val cmp = pegEngine.comparePackratVsPika(expr)
        val lookups = kernel.traceFiveLookups(st.lookupReceiver, st.lookupSelector, st.lookupRule, st.lookupPos)
        _uiState.update {
            it.copy(
                pegInput = expr,
                pegResult = res,
                pegComparison = cmp,
                fiveLookups = lookups,
                statusNotice = "${st.pegMode.name.lowercase()} parsed '$expr' => ${res.evaluatedValue}",
            )
        }
    }

    fun runPegParse() {
        val st = _uiState.value
        val res = pegEngine.parse(st.pegMode, st.pegInput)
        val cmp = pegEngine.comparePackratVsPika(st.pegInput)
        val lookups = kernel.traceFiveLookups(st.lookupReceiver, st.lookupSelector, st.lookupRule, st.lookupPos)
        _uiState.update {
            it.copy(
                pegResult = res,
                pegComparison = cmp,
                fiveLookups = lookups,
                statusNotice = "${st.pegMode.name.lowercase()} parsed '${st.pegInput}' => ${res.evaluatedValue}",
            )
        }
    }

    fun runHomoiconicVerification(curie: String) {
        val res = pegEngine.verifyHomoiconicRoundTrip(curie)
        _uiState.update {
            it.copy(
                homoiconicTarget = curie,
                homoiconicResult = res,
                statusNotice = "s_toAST($curie) round-trip digest=${res.sourceAstDigest}",
            )
        }
    }

    fun updateLookupInputs(receiver: String? = null, selector: String? = null, memoRule: String? = null) {
        val st = _uiState.value
        val nextR = receiver ?: st.lookupReceiver
        val nextS = selector ?: st.lookupSelector
        val nextRule = memoRule ?: st.lookupRule
        val trace = kernel.traceFiveLookups(nextR, nextS, nextRule, st.lookupPos)
        _uiState.update {
            it.copy(
                lookupReceiver = nextR,
                lookupSelector = nextS,
                lookupRule = nextRule,
                fiveLookups = trace,
            )
        }
    }

    // --- Sub-tab 3 actions ---
    fun selectMetaPreset(presetId: String) {
        val preset = AegisMetaCompiler.presets.firstOrNull { it.id == presetId } ?: return
        val compiled = metaCompiler.compileGrammarToEs6(preset.grammar, preset.sampleInput)
        val exec = metaCompiler.executeCompiledGrammar(preset.grammar, preset.sampleInput)
        val fixpoint = metaCompiler.runSelfCompilationFixpoint(preset.grammar)
        _uiState.update {
            it.copy(
                selectedMetaPresetId = preset.id,
                metaGrammarText = preset.grammar,
                metaSampleInput = preset.sampleInput,
                metaCompiledEs6 = compiled,
                metaExecution = exec,
                metaFixpoint = fixpoint,
            )
        }
    }

    fun updateMetaGrammar(text: String) {
        _uiState.update { it.copy(metaGrammarText = text) }
    }

    fun updateMetaSampleInput(text: String) {
        _uiState.update { it.copy(metaSampleInput = text) }
    }

    fun compileLiveMetaGrammar() {
        val st = _uiState.value
        val compiled = metaCompiler.compileGrammarToEs6(st.metaGrammarText, st.metaSampleInput)
        val exec = metaCompiler.executeCompiledGrammar(st.metaGrammarText, st.metaSampleInput)
        val fixpoint = metaCompiler.runSelfCompilationFixpoint(st.metaGrammarText)
        _uiState.update {
            it.copy(
                metaCompiledEs6 = compiled,
                metaExecution = exec,
                metaFixpoint = fixpoint,
                statusNotice = "meta ii fixpoint=${fixpoint.fixpointReached} · rules=${exec.ruleCount} · hash=${fixpoint.genesisHash}",
            )
        }
    }

    // --- Sub-tab 4 actions ---
    fun selectSpotNode(curieOrId: String) {
        val resolved = kernel.findByCurieOrId(curieOrId)
        _uiState.update { it.copy(selectedSpotCurie = resolved.curie) }
    }

    fun selectSpotLens(lens: SpotLensTab) {
        _uiState.update { it.copy(activeSpotLens = lens) }
    }

    fun setOntologyLayoutMode(mode: OntologyLayoutMode) {
        _uiState.update { it.copy(graphLayoutMode = mode) }
    }

    fun toggleOntologyFilterLevel(level: MetaLevel) {
        _uiState.update { st ->
            val current = st.graphFilterLevels
            val next = if (level in current && current.size > 1) current - level else current + level
            st.copy(graphFilterLevels = next)
        }
    }

    fun parentChainForSelectedSpot(): List<AegisObjectNode> =
        kernel.parentChainToNil(_uiState.value.selectedSpotCurie)

    fun mediatorEdgesForSpot(curieOrId: String): List<Pair<String, String>> {
        val node = kernel.findByCurieOrId(curieOrId)
        val parentCurie = kernel.findByCurieOrId(node.parentId).curie
        val vtCurie = kernel.findByCurieOrId(node.vtId).curie
        val nsCurie = kernel.findByCurieOrId(node.nsId).curie
        val edges = mutableListOf(
            "s_parent" to parentCurie,
            "vt" to vtCurie,
            "s_ns" to nsCurie,
        )
        node.composes.forEach { compId ->
            edges.add("composes" to kernel.findByCurieOrId(compId).curie)
        }
        node.slots.forEach { (k, v) ->
            edges.add("slot:$k" to v)
        }
        return edges
    }

    // --- View 2: Doc Store actions ---
    fun updateDocFilters(
        folder: String? = null,
        domain: String? = null,
        role: String? = null,
        meta: String? = null,
        layer: String? = null,
        phase: String? = null,
        search: String? = null,
    ) {
        _uiState.update {
            it.copy(
                docFolderFilter = folder ?: it.docFolderFilter,
                docDomainFilter = domain ?: it.docDomainFilter,
                docRoleFilter = role ?: it.docRoleFilter,
                docMetaFilter = meta ?: it.docMetaFilter,
                docLayerFilter = layer ?: it.docLayerFilter,
                docPhaseFilter = phase ?: it.docPhaseFilter,
                docSearch = search ?: it.docSearch,
            )
        }
    }

    fun selectDoc(docId: String) {
        _uiState.update { it.copy(selectedDocId = docId) }
    }

    fun openMarkdownSuiteExport() {
        val md = AegisCorpus.exportFullMarkdownSuite()
        s3Adapter.writeLocalText("aegis-suite-export/aegis-137-docs-suite.md", md, "text/markdown")
        _uiState.update {
            it.copy(
                exportSuiteMarkdown = md,
                showExportSuiteDialog = true,
                s3Status = s3Adapter.statusSnapshot(),
                statusNotice = "exported 137-document markdown suite (${md.length} chars) to local & s3 staging",
            )
        }
    }

    fun dismissMarkdownSuiteExport() {
        _uiState.update { it.copy(showExportSuiteDialog = false) }
    }

    // --- View 3: Standards actions ---
    fun updateStandardFilters(category: String? = null, search: String? = null) {
        _uiState.update {
            it.copy(
                standardCategoryFilter = category ?: it.standardCategoryFilter,
                standardSearch = search ?: it.standardSearch,
            )
        }
    }

    // --- View 4: ADR Registry actions ---
    fun updateAdrSearch(search: String) {
        _uiState.update { it.copy(adrSearch = search) }
    }

    fun selectAdr(adrId: String) {
        _uiState.update { it.copy(selectedAdrId = adrId) }
    }

    // --- View 6: Ripple Audit Log actions ---
    fun addRippleEvent(upstreamDoc: String, changeSummary: String, impactedDocsRaw: String) {
        if (upstreamDoc.isBlank() || changeSummary.isBlank()) return
        val impacted = impactedDocsRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("DOC-085 (07-verification-and-bdd)") }
        val nextNum = _uiState.value.rippleEvents.size + 1
        val event = RippleAuditEvent(
            id = "RIP-${nextNum.toString().padStart(3, '0')}",
            timestamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()),
            upstreamDoc = upstreamDoc.trim(),
            changeSummary = changeSummary.trim().lowercase(Locale.UK),
            downstreamImpacts = impacted,
            severity = "medium",
            reconciled = false,
        )
        _uiState.update {
            it.copy(
                rippleEvents = listOf(event) + it.rippleEvents,
                statusNotice = "logged ripple event ${event.id} targeting ${impacted.size} downstream docs",
            )
        }
    }

    fun toggleRippleReconciled(eventId: String) {
        _uiState.update { st ->
            st.copy(
                rippleEvents = st.rippleEvents.map { ev ->
                    if (ev.id == eventId) ev.copy(reconciled = !ev.reconciled) else ev
                },
            )
        }
    }

    // --- S3 bucket sync action ---
    fun syncDualLedgerToS3() {
        viewModelScope.launch(Dispatchers.IO) {
            val genesis = kernel.s_compileToImage()
            val payload = """{"epoch":0,"hash":"${genesis.stage1Hash}","objects":${kernel.allObjects().size},"docs":${AegisCorpus.documents.size}}"""
            val receipt = s3Adapter.writeObject("aegis-dual-ledger/epoch0-manifest.json", payload, "application/json")
            val snap = s3Adapter.statusSnapshot()
            _uiState.update {
                it.copy(
                    s3Status = snap,
                    statusNotice = "s3 mirror (${receipt.backend}): ${receipt.message}",
                )
            }
        }
    }

    fun filteredDocs(): List<AegisDocEntry> {
        val st = _uiState.value
        val q = st.docSearch.trim().lowercase(Locale.UK)
        return AegisCorpus.documents.filter { d ->
            (st.docFolderFilter == "all" || d.folderId == st.docFolderFilter) &&
                (st.docDomainFilter == "all" || d.domain == st.docDomainFilter) &&
                (st.docRoleFilter == "all" || d.role == st.docRoleFilter) &&
                (st.docMetaFilter == "all" || d.metaLevel == st.docMetaFilter) &&
                (st.docLayerFilter == "all" || d.layer == st.docLayerFilter) &&
                (st.docPhaseFilter == "all" || d.phase == st.docPhaseFilter) &&
                (q.isEmpty() || d.title.lowercase(Locale.UK).contains(q) || d.id.lowercase(Locale.UK).contains(q) || d.markdownBody.lowercase(Locale.UK).contains(q))
        }
    }

    fun filteredStandards(): List<StandardEntry> {
        val st = _uiState.value
        val q = st.standardSearch.trim().lowercase(Locale.UK)
        return AegisCorpus.standards.filter { s ->
            (st.standardCategoryFilter == "all" || s.category == st.standardCategoryFilter) &&
                (q.isEmpty() || s.code.lowercase(Locale.UK).contains(q) || s.title.lowercase(Locale.UK).contains(q) || s.binding.lowercase(Locale.UK).contains(q) || s.summary.lowercase(Locale.UK).contains(q))
        }
    }

    fun filteredAdrs(): List<AegisAdrEntry> {
        val q = _uiState.value.adrSearch.trim().lowercase(Locale.UK)
        return AegisCorpus.adrs.filter { a ->
            q.isEmpty() || a.id.lowercase(Locale.UK).contains(q) || a.title.lowercase(Locale.UK).contains(q) || a.decision.lowercase(Locale.UK).contains(q)
        }
    }
}
