package com.example.studio.data

data class AdrRecord(
    val id: String,
    val number: Int,
    val title: String,
    val domain: String,
    val status: String,
    val vtableRef: String,
    val summary: String,
    val decision: String,
)

data class LldSpec(
    val id: String,
    val number: Int,
    val title: String,
    val subsystem: String,
    val adrRefs: List<String>,
    val vtableRef: String,
    val readiness: String,
    val specSummary: String,
    val verificationGate: String,
)

object LldCatalog {

    val adrs: List<AdrRecord> = listOf(
        AdrRecord("ADR-001", 1, "Pure Meta-Circular Piumarta Object Kernel", "Kernel", "Accepted", "vtable_vt", "Bootstrap sovereign OS on 5-point cyclic vtable knot.", "All kernel entities inherit from object_vt with explicit _vt pointers and zero host Map/Set structures."),
        AdrRecord("ADR-002", 2, "Freddie 4-State Epistemic Ternary Logic", "Logic", "Accepted", "ternary_vt", "Extend boolean predicates to {+1 RESOLVED, 0 UNBOUND, -1 REJECTED, U UNOBSERVED}.", "Every kernel slot tracks epistemic certainty alongside value to prevent silent null coercion."),
        AdrRecord("ADR-003", 3, "Uniform /obj Virtual File System Projection", "Kernel", "Accepted", "ObjVfs_vt", "Project live vtables and ternary slots as POSIX /obj paths.", "Expose /obj/<vtable>/<slot> via FUSE/9P bridge with capability-scoped read/write guards."),
        AdrRecord("ADR-004", 4, "Clean-Room META II & TreeMeta Metacompiler", "Compiler", "Accepted", "MetaCompiler_vt", "Self-hosting grammar compiler with zero external parser runtime.", "Compile declarative grammar contracts directly to bytecode and GraalVM Truffle AST nodes."),
        AdrRecord("ADR-005", 5, "GraalVM Truffle Polyglot AST Specialization", "Compiler", "Accepted", "TruffleAst_vt", "Inline-cached polymorphic message sends inside Truffle AST.", "Specialize monomorphic/polymorphic send sites with epoch invalidation on vtable mutation."),
        AdrRecord("ADR-006", 6, "Sovereign LFS 12.4 Minimal Appliance Base", "Appliance", "Accepted", "LfsAppliance_vt", "Reproducible 80MB read-only Linux From Scratch rootfs.", "Build deterministic SquashFS/EROFS appliance images under 80MB with zero telemetry daemons."),
        AdrRecord("ADR-007", 7, "Unified Kernel Image (UKI) & dm-verity Root", "Security", "Accepted", "DmVerityUki_vt", "Cryptographic boot-to-userspace integrity chain.", "Sign UKI with Ed25519/SecureBoot keys and enforce dm-verity Merkle hash verification."),
        AdrRecord("ADR-008", 8, "OpenNebula + Firecracker MicroVM Control Plane", "Orchestration", "Accepted", "OpenNebulaCtrl_vt", "Hardware-isolated microVM scheduling across bare-metal nodes.", "Pair OpenNebula cluster orchestration with 125ms Firecracker microVM cold boot."),
        AdrRecord("ADR-009", 9, "Firecracker Virtio-Vsock & Snapshot Resume", "Orchestration", "Accepted", "FirecrackerVm_vt", "Sub-20ms warm microVM resume from verified snapshots.", "Use vsock channels for host-guest control plane RPC without host IP exposure."),
        AdrRecord("ADR-010", 10, "Tor Onion v3 Zero-IP Sovereign Discovery", "Mesh", "Accepted", "TorOnionV3_vt", "Eliminate static public IPs and DNS dependencies for cluster ingress.", "Address every sovereign node by its Ed25519 Onion v3 .onion identity."),
        AdrRecord("ADR-011", 11, "Kademlia DHT Over Onion v3 Gossip Overlay", "Mesh", "Accepted", "KademliaDht_vt", "Decentralized peer routing and service discovery across NATs.", "Run XOR-metric Kademlia routing tables encapsulated over authenticated Tor circuits."),
        AdrRecord("ADR-012", 12, "Content-Addressed Storage (S3 + IPFS Hybrid)", "Storage", "Accepted", "CasStorage_vt", "Immutable SHA-256/CIDv1 artifact addressing across local and cloud.", "Write-once CAS layer replicating Merkle DAG chunks across S3-compatible buckets and IPFS."),
        AdrRecord("ADR-013", 13, "Thin-Host Multi-VM Display Server & Compositor", "Runtime", "Accepted", "ThinHostMux_vt", "Zero-trust GUI isolation for multiple microVMs on one display.", "Multiplex Wayland surfaces and virtual framebuffers across isolated guest domains."),
        AdrRecord("ADR-014", 14, "systemd-nspawn & PTY Multiplexer Plane", "Runtime", "Accepted", "NspawnPty_vt", "Lightweight namespace sandboxing for build and test containers.", "Route isolated PTY streams into unified Studio terminal multiplexing sessions."),
        AdrRecord("ADR-015", 15, "Dual Workflow Engine: BPMN 2.0 + Maude Rewriting", "Workflow", "Accepted", "DualWorkflow_vt", "Combine operational BPMN orchestration with formal deadlock proofs.", "Verify every BPMN transition graph in Maude rewriting logic before production activation."),
        AdrRecord("ADR-016", 16, "Embedded Mastra TypeScript/Kotlin Workflow Runtime", "Workflow", "Accepted", "MastraRuntime_vt", "First-class agentic workflow orchestration with durable step receipts.", "Execute modular SDLC workflows with typed Zod/Kotlin schemas and replayable checkpoints."),
        AdrRecord("ADR-017", 17, "9-Phase Gated SDLC Governance State Machine", "SDLC", "Accepted", "SdlcKernel_vt", "Enforce sequential Gates 0..5 from Inception to Sovereign Release.", "Block downstream phase execution until explicit gate sign-off and test invariants pass."),
        AdrRecord("ADR-018", 18, "TDD Red-First Contract Enforcement (Gate 3a)", "SDLC", "Accepted", "TddGate_vt", "Require failing specification test before implementation commits.", "Gate 3a validates at least one deterministic failing test case prior to Gate 3 Green."),
        AdrRecord("ADR-019", 19, "Deterministic Verification Probe Protocol", "SDLC", "Accepted", "ProbeKernel_vt", "Instant zero-latency control plane liveness invariant.", "Reserve canonical probe 'helloworld' -> '42' with cryptographic SDLC execution receipt."),
        AdrRecord("ADR-020", 20, "ArchiMate C4 Model-Driven Workflow Sync", "Architecture", "Accepted", "ArchiSync_vt", "Single source of truth between ArchiMate XML and runtime workflows.", "Parse agile_sdlc_c4_models.archimate and arc-* specs into .sdlc-model-sync.json."),
        AdrRecord("ADR-021", 21, "Per-Feature Isolated SDLC Workflow Instances", "SDLC", "Accepted", "FeatureFlow_vt", "Track each epic/branch independently across SDLC phases.", "Persist per-feature state, branch, gate status, and test counts to .sdlc-workflows.json."),
        AdrRecord("ADR-022", 22, "Self-Hosted Multi-Role AI Copilot Architecture", "AI", "Accepted", "CopilotHub_vt", "Four specialized personas: General, Architect, Orchestrator, Compiler.", "Route role-specific system instructions and suppress strict SDLC banner in General mode."),
        AdrRecord("ADR-023", 23, "8-Tool Live Agentic Function Calling Loop", "AI", "Accepted", "ToolLoop_vt", "Bind Gemini function calls directly to live kernel & workspace tools.", "Execute multi-turn tool calls with inspectable, collapsible execution receipts."),
        AdrRecord("ADR-024", 24, "Gemini 4-Hour TTL Context Cache Audit", "AI", "Accepted", "GeminiCacheTtl_vt", "Prevent token bleed on large ADR/LLD corpus prompts.", "Audit token footprints and enforce 4-hour TTL context caching with zero secret leakage."),
        AdrRecord("ADR-025", 25, "Token Leak Guard & Secret Redaction Pipeline", "Security", "Accepted", "TokenAudit_vt", "Block accidental credential emission in prompts and logs.", "Scan outbound payloads and telemetry streams for API keys, PEM blocks, and bearer tokens."),
        AdrRecord("ADR-026", 26, "Zero-Capital SaaS & BYOC Ed25519 Licensing", "Economics", "Accepted", "Ed25519License_vt", "Offline-verifiable sovereign customer licensing without license servers.", "Sign BYOC entitlement tokens with offline Ed25519 keys verified locally in the kernel."),
        AdrRecord("ADR-027", 27, "Clean-Room Contract Ingestion & Provenance", "CleanRoom", "Accepted", "CleanRoomIngest_vt", "Two-room legal/technical barrier for re-implementing legacy specs.", "Ingest behavioral contracts into ternary-checked assertions without source contamination."),
        AdrRecord("ADR-028", 28, "Kanban Delivery Flow with Strict WIP Limits", "Delivery", "Accepted", "KanbanBoard_vt", "Prevent work-in-progress thrashing across engineering columns.", "Enforce per-column WIP ceilings and mandatory Definition-of-Done checklist items."),
        AdrRecord("ADR-029", 29, "Mutation Testing & Multi-Stage Quality Gate", "QA", "Accepted", "MutationSim_vt", "Measure test suite kill ratio beyond naive line coverage.", "Require >=85% mutation kill score and zero critical static findings at Gate 3.5."),
        AdrRecord("ADR-030", 30, "Hybrid Google Cloud + Bare-Metal Sovereign Topology", "Topology", "Accepted", "HybridTopo_vt", "Burst stateless AI/CI to GCP while anchoring keys on bare metal.", "Keep root signing keys and /obj state sovereign on-prem with encrypted GCP burst workers."),
        AdrRecord("ADR-031", 31, "10-Foot TV Spatial D-Pad Console Interface", "UX", "Accepted", "TvConsole_vt", "Operate sovereign control plane from wallboards and living-room displays.", "Provide overscan-safe TV layout, channel bar, spatial arrow navigation, and cyan focus rings."),
        AdrRecord("ADR-032", 32, "Deterministic Replay & Event-Sourced Audit Log", "Replay", "Accepted", "ReplayLog_vt", "Reconstruct exact kernel and SDLC state at any historical epoch.", "Append immutable transition and message-send envelopes to deterministic replay store."),
        AdrRecord("ADR-033", 33, "Capability-Based Security & Least-Privilege VTables", "Security", "Accepted", "CapGuard_vt", "Replace ambient root privileges with unforgeable object capabilities.", "Require explicit capability slot (+1 RESOLVED) before sensitive host or mesh operations."),
        AdrRecord("ADR-034", 34, "Zero-Dependency Workspace Package Topology", "Workspace", "Accepted", "PkgRegistry_vt", "Verify @aegis/* monorepo package bindings under src/packages/ at boot.", "Resolve @aegis/kernel, @aegis/governance, @aegis/workflows, @aegis/boot, and UI packages deterministically."),
        AdrRecord("ADR-035", 35, "Content-Addressed Merkle Receipt Chain", "Replay", "Accepted", "MerkleReceipt_vt", "Tamper-evident linkage across tool calls and gate approvals.", "Hash every SDLC receipt against its predecessor digest for offline compliance audits."),
        AdrRecord("ADR-036", 36, "Spec Gap Matrix & Traceability Enforcement", "Governance", "Accepted", "SpecMatrix_vt", "Continuous bidirectional mapping between ADRs, LLDs, and tests.", "Flag any ADR lacking an active LLD binding or failing Gate 4 QA verification."),
        AdrRecord("ADR-037", 37, "App Check Attestation for Sovereign Mobile Clients", "Security", "Accepted", "AppCheck_vt", "Protect Firebase AI Logic endpoints without shipping static API keys.", "Bind debug/release App Check attestation in MainActivity before any model invocation."),
        AdrRecord("ADR-038", 38, "Structured JSON Schema Contracts for Agentic Output", "AI", "Accepted", "SchemaContract_vt", "Eliminate brittle markdown scraping from automated agent runs.", "Enforce typed schemas on workflow outputs and structured diagnostics."),
        AdrRecord("ADR-039", 39, "Authoritative Seed Snapshot & Sovereign Recovery", "Recovery", "Accepted", "AuthSeed_vt", "Cold-start entire aegis studio from single authoritative seed.", "Bundle canonical ADR-001..039 architecture thread and kernel seed for instant recovery."),
    )

    val llds: List<LldSpec> = listOf(
        LldSpec("LLD-01", 1, "5-Point Cyclic Bootstrap Knot & Allocator", "Kernel", listOf("ADR-001"), "vtable_vt", "Verified", "Cyclic initialization of vtable_vt, object_vt, symbol_vt, closure_vt, ternary_vt.", "Gate 3"),
        LldSpec("LLD-02", 2, "Associative Cell Method Dictionary & Lookup", "Kernel", listOf("ADR-001"), "object_vt", "Verified", "Lock-free AssocCell linked pairs replacing host HashMaps inside kernel.", "Gate 3"),
        LldSpec("LLD-03", 3, "Symbol Interning Pool & Selector Dispatch", "Kernel", listOf("ADR-001"), "symbol_vt", "Verified", "Canonical selector interning with pointer-equality fast-path send().", "Gate 3"),
        LldSpec("LLD-04", 4, "Closure Capture Frame & Super Dispatch", "Kernel", listOf("ADR-001"), "closure_vt", "Verified", "Lexical environment frames and parent-chain sendSuper resolution.", "Gate 3"),
        LldSpec("LLD-05", 5, "Freddie Ternary Slot Truth Table & Algebra", "Logic", listOf("ADR-002"), "ternary_vt", "Verified", "Kleene/Freddie 4-state conjunction, disjunction, and epistemic promotion.", "Gate 3.5"),
        LldSpec("LLD-06", 6, "/obj VFS Inode Mapper & FUSE Adapter", "Kernel", listOf("ADR-003"), "ObjVfs_vt", "Verified", "Bidirectional POSIX path resolution to vtable slots and ternary metadata.", "Gate 3"),
        LldSpec("LLD-07", 7, "META II Peg/Recursive-Descent Grammar VM", "Compiler", listOf("ADR-004"), "MetaCompiler_vt", "Verified", "Self-hosting META II opcode emitter and backtracking rule interpreter.", "Gate 3.5"),
        LldSpec("LLD-08", 8, "TreeMeta AST Rewrite & Lowering Pass", "Compiler", listOf("ADR-004", "ADR-005"), "TruffleAst_vt", "Verified", "Pattern-directed tree transformations into GraalVM Truffle AST nodes.", "Gate 3"),
        LldSpec("LLD-09", 9, "Polymorphic Inline Cache (PIC) & Epoch Counter", "Compiler", listOf("ADR-005"), "TruffleAst_vt", "Verified", "4-way PIC with global mutation epoch invalidation on addMethod.", "Gate 3.5"),
        LldSpec("LLD-10", 10, "LFS 12.4 Cross-Toolchain & 80MB Rootfs Packager", "Appliance", listOf("ADR-006"), "LfsAppliance_vt", "Verified", "Deterministic strip + zstd SquashFS image pipeline targeting <=80MB.", "Gate 4"),
        LldSpec("LLD-11", 11, "UKI Stub Assembly & dm-verity Hash Tree Builder", "Security", listOf("ADR-007"), "DmVerityUki_vt", "Verified", "Combines kernel, initramfs, cmdline, and roothash into signed EFI UKI.", "Gate 4"),
        LldSpec("LLD-12", 12, "OpenNebula XML-RPC Scheduler Bridge", "Orchestration", listOf("ADR-008"), "OpenNebulaCtrl_vt", "Verified", "Host pool telemetry, template instantiation, and affinity placement.", "Gate 3"),
        LldSpec("LLD-13", 13, "Firecracker Jailer & MicroVM Snapshot Manager", "Orchestration", listOf("ADR-009"), "FirecrackerVm_vt", "Verified", "Seccomp-filtered jailer launch, memory diff snapshots, vsock multiplexer.", "Gate 3.5"),
        LldSpec("LLD-14", 14, "Tor Onion v3 Keygen & ControlPort Circuit Driver", "Mesh", listOf("ADR-010"), "TorOnionV3_vt", "Verified", "Ed25519 v3 hidden service descriptor rotation and zero-IP ingress.", "Gate 3.5"),
        LldSpec("LLD-15", 15, "Kademlia k-Bucket Routing & Gossip Anti-Entropy", "Mesh", listOf("ADR-011"), "KademliaDht_vt", "Verified", "256-bit NodeID XOR routing with periodic gossip digest reconciliation.", "Gate 3"),
        LldSpec("LLD-16", 16, "CAS Chunking, CIDv1 Digest & S3/IPFS Pinning", "Storage", listOf("ADR-012"), "CasStorage_vt", "Verified", "FastCDC content chunking with dual-write S3 multipart and IPFS Kubo pin.", "Gate 4"),
        LldSpec("LLD-17", 17, "Thin-Host Wayland Compositor & Framebuffer Mux", "Runtime", listOf("ADR-013"), "ThinHostMux_vt", "In Review", "Hardware-accelerated multi-VM window borders with security domain labels.", "Gate 3"),
        LldSpec("LLD-18", 18, "systemd-nspawn Container Pool & PTY Broker", "Runtime", listOf("ADR-014"), "NspawnPty_vt", "Verified", "Ephemeral overlayfs container spawning with non-blocking PTY streams.", "Gate 3"),
        LldSpec("LLD-19", 19, "BPMN 2.0 XML Parser & Token Execution Engine", "Workflow", listOf("ADR-015"), "BpmnEngine_vt", "Verified", "Gateway fork/join semantics, boundary timers, and compensation handlers.", "Gate 3.5"),
        LldSpec("LLD-20", 20, "Maude Rewriting Logic LTL Deadlock Verifier", "Workflow", listOf("ADR-015"), "MaudeRewriter_vt", "Verified", "State-space search proving absence of livelock and orphan tokens.", "Gate 4"),
        LldSpec("LLD-21", 21, "Mastra Workflow Step Runner & Checkpoint Store", "Workflow", listOf("ADR-016"), "MastraRuntime_vt", "Verified", "Suspend/resume step graph execution with typed Zod/Kotlin validation.", "Gate 4"),
        LldSpec("LLD-22", 22, "SDLC 9-Phase Transition Guard & Gate Ledger", "SDLC", listOf("ADR-017"), "SdlcKernel_vt", "Verified", "Enforces Gate 0..5 approvals and records immutable transition history.", "Gate 4"),
        LldSpec("LLD-23", 23, "TDD Red/Green Assertion Harness (Gate 3a/3)", "SDLC", listOf("ADR-018"), "TddGate_vt", "Verified", "Captures red baseline hash before authorizing green code integration.", "Gate 3a"),
        LldSpec("LLD-24", 24, "Deterministic Probe Interceptor ('helloworld'->42)", "SDLC", listOf("ADR-019"), "ProbeKernel_vt", "Verified", "Short-circuit probe returning 42 with signed SDLC receipt and counter.", "Gate 4"),
        LldSpec("LLD-25", 25, "ArchiMate XML & Markdown Recursive Model Scanner", "Architecture", listOf("ADR-020"), "ArchiSync_vt", "Verified", "Extracts phases, gates, transitions, and C4 elements to .sdlc-model-sync.json.", "Gate 3.5"),
        LldSpec("LLD-26", 26, "Per-Feature Workflow Instance Persistence Store", "SDLC", listOf("ADR-021"), "FeatureFlow_vt", "Verified", "Atomic .sdlc-workflows.json persistence with branch and artifact tracking.", "Gate 3.5"),
        LldSpec("LLD-27", 27, "Copilot Multi-Thread Vault & Persona Router", "AI", listOf("ADR-022"), "CopilotHub_vt", "Verified", "Persistent thread storage and dynamic persona system prompts.", "Gate 4"),
        LldSpec("LLD-28", 28, "8-Tool Gemini Function Calling Execution Loop", "AI", listOf("ADR-023"), "ToolLoop_vt", "Verified", "Multi-turn tool dispatch across kernel, SDLC, catalog, and workspace.", "Gate 4"),
        LldSpec("LLD-29", 29, "Gemini 4h TTL Context Cache & Token Budgeter", "AI", listOf("ADR-024"), "GeminiCacheTtl_vt", "Verified", "Monitors prompt/cache hit ratio and enforces 4-hour cache refresh.", "Gate 3.5"),
        LldSpec("LLD-30", 30, "Outbound Secret Redactor & DLP Scanner", "Security", listOf("ADR-025"), "TokenAudit_vt", "Verified", "Regex + entropy detector scrubbing keys before telemetry or LLM egress.", "Gate 4"),
        LldSpec("LLD-31", 31, "Ed25519 Offline License Token Mint & Verifier", "Economics", listOf("ADR-026"), "Ed25519License_vt", "Verified", "Zero-capital BYOC seat/node entitlement verification in 0.2ms.", "Gate 4"),
        LldSpec("LLD-32", 32, "Clean-Room Contract Specifier & Ternary Evaluator", "CleanRoom", listOf("ADR-027"), "CleanRoomIngest_vt", "Verified", "Maps specification clauses to Freddie 4-state verification vectors.", "Gate 3.5"),
        LldSpec("LLD-33", 33, "Kanban WIP Limit Enforcer & DoD Gatekeeper", "Delivery", listOf("ADR-028"), "KanbanBoard_vt", "Verified", "Blocks column overflow and validates DoD completion before Done.", "Gate 3"),
        LldSpec("LLD-34", 34, "Mutation Test Orchestrator & Gate Simulator", "QA", listOf("ADR-029"), "MutationSim_vt", "Verified", "Simulates AST mutant survival across Gate 3.5 CI and Gate 4 QA.", "Gate 3.5"),
        LldSpec("LLD-35", 35, "Hybrid GCP + Bare-Metal WireGuard/Tor Mesh Topology", "Topology", listOf("ADR-030"), "HybridTopo_vt", "In Review", "Split-horizon telemetry and stateless GCP burst worker orchestration.", "Gate 4"),
        LldSpec("LLD-36", 36, "10-Foot TV Spatial Focus Navigator & Channel Bar", "UX", listOf("ADR-031"), "TvConsole_vt", "Verified", "Spatial D-Pad navigation, overscan padding, and high-contrast focus rings.", "Gate 4"),
    )

    fun query(keyword: String): String {
        val q = keyword.trim().lowercase()
        val matchedAdrs = if (q.isEmpty() || q == "all") adrs.take(12) else adrs.filter {
            it.id.lowercase().contains(q) ||
                it.title.lowercase().contains(q) ||
                it.domain.lowercase().contains(q) ||
                it.summary.lowercase().contains(q) ||
                it.vtableRef.lowercase().contains(q)
        }
        val matchedLlds = if (q.isEmpty() || q == "all") llds.take(12) else llds.filter {
            it.id.lowercase().contains(q) ||
                it.title.lowercase().contains(q) ||
                it.subsystem.lowercase().contains(q) ||
                it.specSummary.lowercase().contains(q) ||
                it.vtableRef.lowercase().contains(q)
        }
        return buildString {
            appendLine("Catalog Query: \"$keyword\" -> ${matchedAdrs.size} ADRs, ${matchedLlds.size} LLDs (Corpus: ${adrs.size} ADRs / ${llds.size} LLDs)")
            if (matchedAdrs.isNotEmpty()) {
                appendLine("--- ADRs ---")
                matchedAdrs.take(10).forEach {
                    appendLine("${it.id} [${it.domain}/${it.status}] ${it.title} (vt=${it.vtableRef}) :: ${it.decision}")
                }
            }
            if (matchedLlds.isNotEmpty()) {
                appendLine("--- LLDs ---")
                matchedLlds.take(10).forEach {
                    appendLine("${it.id} [${it.subsystem}/${it.readiness}] ${it.title} (vt=${it.vtableRef}, gate=${it.verificationGate}) :: ${it.specSummary}")
                }
            }
            if (matchedAdrs.isEmpty() && matchedLlds.isEmpty()) {
                appendLine("No direct matches found. Try keywords like kernel, ternary, mastra, tor, firecracker, meta, cas, or an ID like ADR-001 / LLD-21.")
            }
        }
    }

    fun exportMarkdownBundle(): String = buildString {
        appendLine("# Aegis — Authoritative ADR & LLD Specification Bundle")
        appendLine("Project: `aegis / authoritative-seed` (@aegis/* monorepo)")
        appendLine("Corpus: ${adrs.size} Architecture Decision Records + ${llds.size} Low-Level Designs")
        appendLine()
        appendLine("## Architecture Decision Records (ADR-001..ADR-039)")
        adrs.forEach { adr ->
            appendLine("- **${adr.id} — ${adr.title}** (`${adr.domain}`, `${adr.status}`, vtable: `${adr.vtableRef}`): ${adr.decision}")
        }
        appendLine()
        appendLine("## Low-Level Design Specifications (LLD-01..LLD-36)")
        llds.forEach { lld ->
            appendLine("- **${lld.id} — ${lld.title}** (`${lld.subsystem}`, `${lld.readiness}`, gate: `${lld.verificationGate}`, refs: `${lld.adrRefs.joinToString(",")}`): ${lld.specSummary}")
        }
    }
}
