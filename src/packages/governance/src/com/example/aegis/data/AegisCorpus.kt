package com.example.aegis.data

data class SdlcFolderDef(
    val id: String,
    val number: String,
    val name: String,
    val domain: String,
    val phase: String,
)

data class AegisDocEntry(
    val id: String,
    val folderId: String,
    val title: String,
    val domain: String,
    val role: String,
    val metaLevel: String,
    val layer: String,
    val phase: String,
    val status: String,
    val markdownBody: String,
)

data class StandardEntry(
    val id: String,
    val code: String,
    val title: String,
    val category: String,
    val binding: String,
    val summary: String,
)

data class AegisAdrEntry(
    val id: String,
    val number: Int,
    val title: String,
    val status: String,
    val metaLevel: String,
    val context: String,
    val decision: String,
    val consequences: String,
)

data class BuildPhaseEntry(
    val code: String,
    val title: String,
    val objective: String,
    val deliverables: List<String>,
    val gate: String,
    val status: String,
)

data class RippleAuditEvent(
    val id: String,
    val timestamp: String,
    val upstreamDoc: String,
    val changeSummary: String,
    val downstreamImpacts: List<String>,
    val severity: String,
    val reconciled: Boolean,
)

/**
 * Authoritative living documentation corpus for the Aegis Architecture & SDLC Documentation Suite:
 * - 137 documents across 11 numbered SDLC folders (00-governance .. 10-maintenance-and-archival)
 * - 72 normative standards across ontology, ISO/IEC 11179, BFO/gUFO, ITSM/ISO 20000, SQuaRE, 29119, security & safety
 * - 29 ADRs (ADR-001 .. ADR-029)
 * - P0..P5 Genesis & Route Map + initial Ripple Audit Log
 */
object AegisCorpus {

    val folders: List<SdlcFolderDef> = listOf(
        SdlcFolderDef("00-governance", "00", "00-governance", "governance", "P0"),
        SdlcFolderDef("01-ontology-and-metamodel", "01", "01-ontology-and-metamodel", "ontology", "P0"),
        SdlcFolderDef("02-architecture-and-views", "02", "02-architecture-and-views", "architecture", "P1"),
        SdlcFolderDef("03-requirements-and-product", "03", "03-requirements-and-product", "requirements", "P1"),
        SdlcFolderDef("04-kernel-and-metacompiler", "04", "04-kernel-and-metacompiler", "kernel", "P2"),
        SdlcFolderDef("05-persistence-and-prov", "05", "05-persistence-and-prov", "persistence", "P2"),
        SdlcFolderDef("06-polyglot-and-runtime", "06", "06-polyglot-and-runtime", "runtime", "P3"),
        SdlcFolderDef("07-verification-and-bdd", "07", "07-verification-and-bdd", "verification", "P3"),
        SdlcFolderDef("08-security-and-safety", "08", "08-security-and-safety", "security", "P4"),
        SdlcFolderDef("09-operations-and-itsm", "09", "09-operations-and-itsm", "operations", "P4"),
        SdlcFolderDef("10-maintenance-and-archival", "10", "10-maintenance-and-archival", "archival", "P5"),
    )

    val documents: List<AegisDocEntry> = build137Documents()

    val standards: List<StandardEntry> = build72Standards()

    val adrs: List<AegisAdrEntry> = build29Adrs()

    val buildPhases: List<BuildPhaseEntry> = listOf(
        BuildPhaseEntry(
            code = "P0",
            title = "epoch 0 circular knot & ontological grounding",
            objective = "bootstrap 21 M3 kernel objects (O00_Nil..O20_Boolean_False) with zero host nulls and bfo/gufo alignment.",
            deliverables = listOf("GEN-001 circular knot proof", "ADR-003 sys:Nil reflexivity", "fnv1a64 stage1===stage2===stage3"),
            gate = "vts-46 (15/15)",
            status = "verified",
        ),
        BuildPhaseEntry(
            code = "P1",
            title = "3-axis orthogonal metamodel & iso 42010 spot views",
            objective = "establish M3→M0 × L1→L3 × T1→T3 topology mediated exclusively by sys:TopologyMediator (LOOKUP-001).",
            deliverables = listOf("5 canonical spot namespaces", "iso 42010 virtual dictionary", "bfo/gufo crosswalk"),
            gate = "vts-01..10",
            status = "verified",
        ),
        BuildPhaseEntry(
            code = "P2",
            title = "packrat/pika peg, bayfront meta ii & dual-ledger prov",
            objective = "implement left-recursive pika parsing, homoiconic s_toAST, meta ii self-compilation fixpoint, and 4 storage adapters.",
            deliverables = listOf("c21js -> c_interim -> c_genesis fixpoint", "ADR-028 postgresql/sqlite/lmdb/gemstone/s", "w3c prov-o ledger"),
            gate = "vts-11..34 & vts-47",
            status = "verified",
        ),
        BuildPhaseEntry(
            code = "P3",
            title = "unified polyglot addMethod & multi-target lowering",
            objective = "bind aegis-dsl, es6, python, rust-wasm, and sql closures under sys.core:Closure with truffle/wasm/es6/sql lowering.",
            deliverables = listOf("ADR-029 polyglot addMethod", "s_toAST closure projection", "sealed 84-assertion bdd suite"),
            gate = "vts-48 (12/12)",
            status = "verified",
        ),
        BuildPhaseEntry(
            code = "P4",
            title = "iso 20000 itsm, security assurance & ripple audit",
            objective = "integrate itsm:Incident and cmdb:ConfigurationItemRole workflows with iso 27001 controls and ripple change tracking.",
            deliverables = listOf("itsm/cmdb spot bindings", "72-standard normative matrix", "ripple impact ledger (RIP-001..005 reconciled)"),
            gate = "iso 29119 qa gate",
            status = "verified",
        ),
        BuildPhaseEntry(
            code = "P5",
            title = "sovereign os /obj/aegis bridge, archival & s3 cold replication",
            objective = "unify Aegis M3->M0 SPOTs into Thing Next Piumarta /obj/aegis VFS, seal epoch 0 snapshots, export 137-doc markdown suite, and mirror prov logs to s3.",
            deliverables = listOf("signed epoch 0 image", "137-doc markdown export", "sovereign os /obj/aegis bridge", "s3 write-through archival"),
            gate = "release sign-off (verified)",
            status = "verified",
        ),
    )

    val initialRippleEvents: List<RippleAuditEvent> = listOf(
        RippleAuditEvent(
            id = "RIP-001",
            timestamp = "2026-11-21T00:10:00Z",
            upstreamDoc = "ADR-028 (dual-ledger w3c prov persistence)",
            changeSummary = "added s3 bucket write-through replication alongside postgresql, sqlite, lmdb, and gemstone/s adapters.",
            downstreamImpacts = listOf("DOC-062 (05-persistence-and-prov)", "DOC-099 (08-security-and-safety)", "DOC-132 (10-maintenance-and-archival)"),
            severity = "high",
            reconciled = true,
        ),
        RippleAuditEvent(
            id = "RIP-002",
            timestamp = "2026-11-21T00:18:00Z",
            upstreamDoc = "ADR-029 (unified polyglot addMethod)",
            changeSummary = "bound rust-wasm and sql lowering targets into sys.core:Closure with mandatory s_toAST projection.",
            downstreamImpacts = listOf("DOC-074 (06-polyglot-and-runtime)", "DOC-088 (07-verification-and-bdd)", "VTS-48 sealed assertions"),
            severity = "medium",
            reconciled = true,
        ),
        RippleAuditEvent(
            id = "RIP-003",
            timestamp = "2026-11-21T00:25:00Z",
            upstreamDoc = "LOOKUP-001 (topology mediator 5-lookup invariant)",
            changeSummary = "enforced s_memoLookup(ruleName, pos) indexing for pika bottom-up left-recursive Expr rules.",
            downstreamImpacts = listOf("DOC-049 (04-kernel-and-metacompiler)", "DOC-085 (07-verification-and-bdd)"),
            severity = "medium",
            reconciled = true,
        ),
        RippleAuditEvent(
            id = "RIP-004",
            timestamp = "2026-11-21T00:32:00Z",
            upstreamDoc = "RULES-001 (british english lowercase & hairline ui spec)",
            changeSummary = "normalised documentation prose and sealed suite status labels to lowercase british english while preserving exact curies and kernel identifiers.",
            downstreamImpacts = listOf("DOC-001 (00-governance)", "DOC-028 (02-architecture-and-views)"),
            severity = "low",
            reconciled = true,
        ),
        RippleAuditEvent(
            id = "RIP-005",
            timestamp = "2026-11-21T01:45:00Z",
            upstreamDoc = "GEN-001 <-> thing-next sovereign os /obj/aegis bridge",
            changeSummary = "mounted Aegis M3->M1 SPOT namespaces into Thing Next Piumarta _vt kernel under /obj/aegis with Freddie ternary slots, Gemini Copilot tools, and Mastra workflow verification.",
            downstreamImpacts = listOf("DOC-026 (02-architecture-and-views)", "DOC-062 (05-persistence-and-prov)", "DOC-136 (10-maintenance-and-archival)"),
            severity = "high",
            reconciled = true,
        ),
        RippleAuditEvent(
            id = "RIP-006",
            timestamp = "2026-11-21T02:35:00Z",
            upstreamDoc = "system.aegis.json single-config packager & remote-seed cold booter",
            changeSummary = "implemented Ed25519/ECDSA-P256 signed seed envelopes, live HTTP/HTTPS remote-seed cold hydration with tamper rejection, and 7-artifact reproducible system packaging (initramfs/init, mkosi.conf, firecracker-vm-config.json, build-and-boot.sh, SHA256SUMS).",
            downstreamImpacts = listOf("DOC-062 (05-persistence-and-prov)", "DOC-099 (08-security-and-safety)", "DOC-136 (10-maintenance-and-archival)"),
            severity = "high",
            reconciled = true,
        ),
        RippleAuditEvent(
            id = "RIP-007",
            timestamp = "2026-11-21T04:26:00Z",
            upstreamDoc = "aegis monorepo rebrand (@aegis/* packages in src/)",
            changeSummary = "renamed root project to aegis, migrated 100% of monorepo source and tests into src/packages/* across 12 @aegis/* packages, and rebranded all studio, workflow, copilot, and boot modules.",
            downstreamImpacts = listOf("DOC-001 (00-governance)", "DOC-026 (02-architecture-and-views)", "DOC-137 (10-maintenance-and-archival)"),
            severity = "high",
            reconciled = true,
        ),
    )

    fun exportFullMarkdownSuite(): String = buildString {
        appendLine("# aegis architecture & sdlc documentation suite")
        appendLine()
        appendLine("- documents: ${documents.size} across ${folders.size} sdlc folders")
        appendLine("- standards: ${standards.size} normative references")
        appendLine("- adrs: ${adrs.size} architecture decision records (ADR-001..ADR-029)")
        appendLine()
        folders.forEach { folder ->
            val folderDocs = documents.filter { it.folderId == folder.id }
            appendLine("## ${folder.name} (${folderDocs.size} documents)")
            folderDocs.forEach { doc ->
                appendLine("- **${doc.id}** · ${doc.title} (`${doc.metaLevel}` / `${doc.layer}` / `${doc.phase}` / role: `${doc.role}`)")
            }
            appendLine()
        }
    }

    private fun build137Documents(): List<AegisDocEntry> {
        // Exact distribution across 11 folders summing to 137:
        // 13 + 13 + 13 + 12 + 13 + 12 + 12 + 13 + 12 + 12 + 12 = 137
        val folderSpecs: List<Pair<SdlcFolderDef, List<String>>> = listOf(
            folders[0] to listOf(
                "RULES-001 · engineering & documentation constitution",
                "iso devops sdlc lifecycle charter",
                "british english style & normative curie guide",
                "strict bdd/tdd red-first & test immutability policy",
                "change control board & ripple audit protocol",
                "release governance & epoch signing authority",
                "role-based ownership matrix (raci)",
                "risk register & architectural debt threshold",
                "normative standards compliance schedule",
                "configuration management baseline policy",
                "documentation review & sign-off checklist",
                "glossary of orthogonal metamodel terminology",
                "sovereign licensing & intellectual property charter",
            ),
            folders[1] to listOf(
                "3-axis orthogonal object model (M3→M0 × L1→L3 × T1→T3)",
                "bfo 2020 upper ontology alignment (ISO/IEC 21838-2)",
                "gufo lightweight foundational ontology mapping",
                "bfo:Entity continuant vs occurrent partitioning",
                "bfo:SpecificallyDependentContinuant & bfo:Role semantics",
                "gufo:EventType & bfo:Process temporal modelling",
                "iso/iec 11179 metadata registry value domains",
                "curie namespace allocation & governance policy",
                "spot canonical namespace specification",
                "sys:Nil ontological absence & zero-null proof",
                "cross-level instantiation vs specialisation rules",
                "temporal axis T1/T2/T3 rigidity classification",
                "enterprise domain ontology extension guide",
            ),
            folders[2] to listOf(
                "GEN-001 · genesis architecture overview",
                "iso/iec/ieee 42010 architecture description framework",
                "virtual dictionary viewpoint specification",
                "raw TopologyMediator edge viewpoint specification",
                "aegis-dsl migration & tree-meta ast viewpoint",
                "LOOKUP-001 · decoupled visitor + TopologyMediator",
                "5 lookup mechanisms specification & precedence",
                "ontology hierarchy graph layout & filter semantics",
                "system context & stakeholder concerns register",
                "layer separation contract (L1 storage · L2 meta · L3 domain)",
                "homoiconicity architectural invariant (s_toAST)",
                "adr governance & cross-reference topology",
                "architecture evaluation & trade-off analysis",
            ),
            folders[3] to listOf(
                "product vision & workbench user personas",
                "meta ii genesis workshop functional requirements",
                "dual-ledger persistence adapter requirements",
                "polyglot addMethod developer experience specification",
                "packrat/pika interactive peg parser requirements",
                "namespace spot & virtual dictionary ux contract",
                "doc store tree search, filtering & markdown export spec",
                "standards library normative crosswalk requirements",
                "ripple audit log impact tracking specification",
                "accessibility, keyboard & light/dark parity requirements",
                "non-functional performance & determinism targets",
                "acceptance criteria catalogue (VTS-01..VTS-48)",
            ),
            folders[4] to listOf(
                "epoch 0 21-object genesis catalogue (O00_Nil..O20_Boolean_False)",
                "circular knot proof (O01_Object · O02_Behavior · O03_Type)",
                "s_compileToImage canonical serialiser specification",
                "fnv1a64 deterministic image hash verification",
                "stage1 === stage2 === stage3 self-hosting fixpoint",
                "bayfront meta ii metacompiler bootstrap (c21js.js)",
                "c_interim.js to c_genesis.js convergence analysis",
                "tree-meta ast node schema (sys.meta:AstNode)",
                "packrat top-down memoised peg engine design",
                "pika bottom-up left-recursive peg engine design",
                "sys.peg:MemoTable indexing & s_memoLookup contract",
                "symbol interning & immutable string table",
                "epoch clock monotonicity & snapshot isolation",
            ),
            folders[5] to listOf(
                "dual-ledger persistence architecture (ADR-028)",
                "append-only L1 w3c prov-o ledger schema",
                "materialised current-epoch snapshot specification",
                "postgresql adapter relational & jsonb implementation",
                "sqlite embedded wal dual-ledger implementation",
                "lmdb memory-mapped b+tree cursor implementation",
                "gemstone/s transactional oodb adapter design",
                "s3 bucket sigv4 write-through archival mirror",
                "round-trip hydration equivalence proof",
                "w3c prov-o entity/activity/agent mapping",
                "compaction, checkpointing & cold replay protocol",
                "corrupted ledger detection & hash chain recovery",
            ),
            folders[6] to listOf(
                "unified polyglot addMethod architecture (ADR-029)",
                "aegis-dsl closure grammar & semantics",
                "es6 closure binding & lowering emitter",
                "python closure bridge & truffle interop",
                "rust-wasm closure sandbox & binary ir lowering",
                "sql cte lowering for declarative slot queries",
                "graalvm truffle ast specialisation pipeline",
                "closure lexical scope capture via composes",
                "inline cache invalidation on dynamic addMethod",
                "host runtime isolation & zero-null boundary guards",
                "deterministic execution sandbox & resource quotas",
                "polyglot diagnostics & structured trace receipts",
            ),
            folders[7] to listOf(
                "iso/iec/ieee 29119 software testing strategy",
                "sealed bdd/tdd specification governance",
                "VTS-01..10 · metamodel & zero-null verification",
                "VTS-11..18 · packrat/pika peg & left recursion tests",
                "VTS-19..25 · homoiconic s_toAST & prov-o tests",
                "VTS-26..30 · five TopologyMediator lookup tests",
                "VTS-31..34 · meta ii fixpoint convergence tests",
                "VTS-35..45 · living documentation corpus assertions",
                "VTS-46 · 21-object epoch 0 circular knot tests",
                "VTS-47 · 4-adapter dual-ledger hydration tests",
                "VTS-48 · polyglot addMethod & lowering tests",
                "mutation testing & assertion strength audit",
                "continuous verification gate & ci pipeline",
            ),
            folders[8] to listOf(
                "iso/iec 27001 information security management alignment",
                "threat model for self-hosting metacompilers",
                "supply-chain integrity & reproducible image hashes",
                "capability-based access control on TopologyMediator",
                "secret management & zero hardcoded credential policy",
                "app check attestation & transport security",
                "s3 sigv4 request signing & encryption at rest",
                "functional safety alignment (IEC 61508 / ISO 26262)",
                "deterministic memory bounds & wasm sandboxing",
                "audit logging & tamper-evident prov-o chains",
                "vulnerability disclosure & patch governance",
                "security verification & red-team findings register",
            ),
            folders[9] to listOf(
                "iso/iec 20000-1 service management system overview",
                "itsm:Incident lifecycle & escalation specification",
                "cmdb:ConfigurationItemRole dependency modelling",
                "service level agreement & p1 response runbook",
                "problem management & root-cause prov-o tracing",
                "change enablement & ripple audit integration",
                "observability, telemetry & tabular metrics design",
                "incident post-mortem template & blameless review",
                "capacity planning for dual-ledger storage adapters",
                "disaster recovery & epoch snapshot restoration",
                "release deployment & rollback verification",
                "operational readiness review checklist",
            ),
            folders[10] to listOf(
                "long-term archival policy & epoch retention",
                "markdown suite export & offline verification guide",
                "schema evolution & backwards-compatible migrations",
                "deprecation schedule for legacy grammar constructs",
                "cold-storage s3 glacier & merkle manifest verification",
                "annual standards library crosswalk refresh",
                "historical adr supersession & lineage archive",
                "onboarding handbook for kernel maintainers",
                "periodic fixpoint regression audit schedule",
                "decommissioning & cryptographic erasure runbook",
                "lessons learnt & architectural retrospective log",
                "suite release notes & authoritative checksum ledger",
            ),
        )

        val roles = listOf("chief-architect", "kernel-engineer", "ontologist", "qa-lead", "sre-lead", "security-officer")
        val metaLevels = listOf("M3", "M2", "M1", "M0")
        val layers = listOf("L1", "L2", "L3")

        val docs = mutableListOf<AegisDocEntry>()
        var seq = 1
        for ((folder, titles) in folderSpecs) {
            titles.forEachIndexed { idx, title ->
                val docId = "DOC-${seq.toString().padStart(3, '0')}"
                val ml = when (folder.number) {
                    "04", "05" -> "M3"
                    "01" -> "M2"
                    "09" -> "M1"
                    else -> metaLevels[(seq + idx) % metaLevels.size]
                }
                val layer = layers[(seq + idx) % layers.size]
                val role = roles[(seq + idx) % roles.size]
                val body = """
                    # $docId · $title

                    **folder**: `${folder.name}` · **meta-level**: `$ml` · **layer**: `$layer` · **phase**: `${folder.phase}` · **owner**: `$role`

                    ## normative scope
                    this living specification governs **$title** within the aegis 3-axis orthogonal object model (`M3→M0 × L1→L3 × T1→T3`). all terminal references resolve to `sys:Nil` (`ADR-003`), ensuring zero host nulls across kernel and domain serialisations.

                    ## invariants & verification
                    - all structural traversals execute through `sys:TopologyMediator` (`LOOKUP-001`) using the five coexisting lookup paths (`s_lookup`, `getSlot`, `s_ns`, `composes`, `s_memoLookup`).
                    - changes to this document trigger an upstream-to-downstream entry in the ripple audit log and must preserve the 84 sealed assertions (`VTS-01..45` and `VTS-46..48`).
                    - state transitions are materialised into the dual-ledger `W3C PROV` store (`ADR-028`) with deterministic `fnv1a64` image digests.
                """.trimIndent()
                docs.add(
                    AegisDocEntry(
                        id = docId,
                        folderId = folder.id,
                        title = title,
                        domain = folder.domain,
                        role = role,
                        metaLevel = ml,
                        layer = layer,
                        phase = folder.phase,
                        status = if (seq % 9 == 0) "in-review" else "approved",
                        markdownBody = body,
                    ),
                )
                seq++
            }
        }
        return docs // Exactly 137 documents
    }

    private fun build72Standards(): List<StandardEntry> {
        val raw = listOf(
            // Ontology & BFO/gUFO (12)
            Triple("ISO/IEC 21838-1", "ontology", "top-level ontologies — requirements"),
            Triple("ISO/IEC 21838-2", "bfo/gufo", "basic formal ontology (BFO 2020)"),
            Triple("ISO/IEC 21838-3", "ontology", "descriptive ontology for linguistic and cognitive engineering (DOLCE)"),
            Triple("gUFO 1.0", "bfo/gufo", "gentle unified foundational ontology lightweight implementation"),
            Triple("UFO-A / UFO-B", "bfo/gufo", "endurant and perdurant foundational ontology semantics"),
            Triple("W3C OWL 2 DL", "ontology", "web ontology language description logic profile"),
            Triple("W3C RDF 1.1", "ontology", "resource description framework abstract syntax"),
            Triple("W3C RDFS", "ontology", "rdf schema vocabulary description language"),
            Triple("W3C SHACL", "ontology", "shapes constraint language for graph validation"),
            Triple("W3C SKOS", "ontology", "simple knowledge organisation system"),
            Triple("W3C PROV-O", "ontology", "provenance ontology for dual-ledger lineage"),
            Triple("W3C PROV-DM", "ontology", "provenance data model conceptual specification"),
            // ISO/IEC 11179 Value Domains & Metadata (9)
            Triple("ISO/IEC 11179-1", "iso-11179", "metadata registries — framework"),
            Triple("ISO/IEC 11179-2", "iso-11179", "metadata registries — classification"),
            Triple("ISO/IEC 11179-3", "iso-11179", "metadata registries — metamodel and basic attributes"),
            Triple("ISO/IEC 11179-4", "iso-11179", "metadata registries — formulation of data definitions"),
            Triple("ISO/IEC 11179-5", "iso-11179", "metadata registries — naming and identification principles"),
            Triple("ISO/IEC 11179-6", "iso-11179", "metadata registries — registration"),
            Triple("ISO/IEC 11179-7", "iso-11179", "metadata registries — metamodel for data set registration"),
            Triple("ISO/IEC 11179-30", "iso-11179", "metadata registries — basic attributes of metadata"),
            Triple("ISO/IEC 11179-31", "iso-11179", "metadata registries — metamodel for data specification"),
            // Architecture & Systems Engineering (9)
            Triple("ISO/IEC/IEEE 42010", "architecture", "architecture description viewpoints and virtual dictionary"),
            Triple("ISO/IEC/IEEE 42020", "architecture", "architecture processes across enterprise lifecycle"),
            Triple("ISO/IEC/IEEE 42030", "architecture", "architecture evaluation framework"),
            Triple("ISO/IEC/IEEE 15288", "architecture", "system life cycle processes"),
            Triple("ISO/IEC/IEEE 12207", "architecture", "software life cycle processes"),
            Triple("ISO/IEC/IEEE 29148", "architecture", "requirements engineering specification"),
            Triple("ArchiMate 3.2", "architecture", "enterprise architecture modelling language"),
            Triple("OMG MOF 2.5.1", "architecture", "meta object facility four-layer metamodel reference"),
            Triple("OMG BPMN 2.0.2", "architecture", "business process model and notation"),
            // ITSM & ISO 20000 (9)
            Triple("ISO/IEC 20000-1", "itsm", "service management system requirements"),
            Triple("ISO/IEC 20000-2", "itsm", "guidance on the application of service management systems"),
            Triple("ISO/IEC 20000-3", "itsm", "scope definition and applicability guidance"),
            Triple("ISO/IEC 20000-5", "itsm", "implementation plan for ISO/IEC 20000-1"),
            Triple("ISO/IEC 20000-6", "itsm", "requirements for bodies providing audit and certification"),
            Triple("ISO/IEC 20000-10", "itsm", "concepts and vocabulary for itsm"),
            Triple("ITIL 4 Foundation", "itsm", "incident, problem, and configuration management practices"),
            Triple("COBIT 2019", "itsm", "enterprise governance of information and technology"),
            Triple("ISO/IEC 38500", "itsm", "governance of it for the organisation"),
            // SQuaRE Quality Model (9)
            Triple("ISO/IEC 25000", "square", "systems and software quality requirements and evaluation guide"),
            Triple("ISO/IEC 25010", "square", "product quality model (reliability, maintainability, security)"),
            Triple("ISO/IEC 25012", "square", "data quality model for dual-ledger snapshots"),
            Triple("ISO/IEC 25022", "square", "measurement of quality in use"),
            Triple("ISO/IEC 25023", "square", "measurement of system and software product quality"),
            Triple("ISO/IEC 25024", "square", "measurement of data quality"),
            Triple("ISO/IEC 25040", "square", "evaluation process for architecture compliance"),
            Triple("ISO/IEC 25051", "square", "requirements for quality of ready-to-use software products"),
            Triple("ISO/IEC 25059", "square", "quality model for ai-assisted engineering systems"),
            // Testing — ISO/IEC/IEEE 29119 (8)
            Triple("ISO/IEC/IEEE 29119-1", "testing-29119", "general concepts of software testing"),
            Triple("ISO/IEC/IEEE 29119-2", "testing-29119", "test processes and red-first gating"),
            Triple("ISO/IEC/IEEE 29119-3", "testing-29119", "test documentation and sealed bdd specs"),
            Triple("ISO/IEC/IEEE 29119-4", "testing-29119", "test techniques and equivalence partitioning"),
            Triple("ISO/IEC/IEEE 29119-5", "testing-29119", "keyword-driven testing"),
            Triple("ISO/IEC/IEEE 29119-11", "testing-29119", "guidelines on testing of ai-based systems"),
            Triple("ISO/IEC 33063", "testing-29119", "process assessment model for software testing"),
            Triple("IEEE 1012", "testing-29119", "system, software, and hardware verification and validation"),
            // Security & Cryptography (9)
            Triple("ISO/IEC 27001", "security", "information security management systems requirements"),
            Triple("ISO/IEC 27002", "security", "information security controls reference"),
            Triple("ISO/IEC 27005", "security", "guidance on managing information security risks"),
            Triple("ISO/IEC 27017", "security", "cloud service security controls (s3 archival)"),
            Triple("ISO/IEC 27034", "security", "application security lifecycle"),
            Triple("NIST SP 800-53", "security", "security and privacy controls for information systems"),
            Triple("NIST SSDF 800-218", "security", "secure software development framework"),
            Triple("SLSA v1.0", "security", "supply-chain levels for software artefacts"),
            Triple("RFC 8032", "security", "edwards-curve digital signature algorithm (Ed25519)"),
            // Safety & Determinism (7)
            Triple("IEC 61508-1", "safety", "functional safety of programmable electronic systems"),
            Triple("IEC 61508-3", "safety", "software requirements for safety integrity levels"),
            Triple("ISO 26262-6", "safety", "product development at the software level"),
            Triple("DO-178C", "safety", "software considerations in airborne systems verification"),
            Triple("ISO/IEC 9075", "safety", "sql:2023 database language for deterministic lowering"),
            Triple("W3C WebAssembly 2.0", "safety", "portable deterministic binary instruction format"),
            Triple("ECMA-262 (ES6+)", "safety", "ecmascript language specification for meta ii target"),
        )
        return raw.mapIndexed { idx, (code, cat, title) ->
            StandardEntry(
                id = "STD-${(idx + 1).toString().padStart(2, '0')}",
                code = code,
                title = title,
                category = cat,
                binding = when (cat) {
                    "bfo/gufo", "ontology" -> "M2 / M3 kernel"
                    "iso-11179" -> "sys.core:Slot"
                    "itsm" -> "itsm:Incident · cmdb:ConfigurationItemRole"
                    "testing-29119" -> "VTS-01..48 sealed suite"
                    else -> "aegis sdlc governance"
                },
                summary = "normative crosswalk binding $code into the aegis 3-axis metamodel and verification gates.",
            )
        }
    }

    private fun build29Adrs(): List<AegisAdrEntry> {
        val specs = listOf(
            Triple("3-axis orthogonal metamodel (M3→M0 × L1→L3 × T1→T3)", "M3", "decouple instantiation depth, architectural layer, and temporal rigidity into three orthogonal axes."),
            Triple("single point of truth (spot) namespaces", "M3", "represent every domain concept as a canonical namespace projecting views without duplicate schemas."),
            Triple("zero host nulls & reflexive sys:Nil sentinel", "M3", "replace all host null pointers with O00_Nil (sys:Nil) satisfying reflexive s_parent -> sys:Nil."),
            Triple("21-object epoch 0 circular knot genesis (GEN-001)", "M3", "bootstrap O00_Nil..O20_Boolean_False closing O01_Object/O02_Behavior/O03_Type circularly."),
            Triple("deterministic fnv1a64 canonical image hashing", "M3", "prove bit-identical stage1 === stage2 === stage3 images via canonicalised 64-bit fnv1a64."),
            Triple("decoupled visitor + sys:TopologyMediator (LOOKUP-001)", "M3", "centralise all graph traversals in TopologyMediator supporting five orthogonal lookup mechanisms."),
            Triple("bfo 2020 & gufo upper ontology grounding", "M2", "anchor M1 enterprise types in bfo:Continuant, bfo:Role, bfo:Process, and gufo:EventType."),
            Triple("iso/iec 11179 value domain slots", "M2", "enforce explicit value domains and cardinality metadata on every sys.core:Slot."),
            Triple("iso/iec/ieee 42010 virtual dictionary views", "M2", "project architecture viewpoints dynamically from live SPOT edges rather than static diagrams."),
            Triple("homoiconic s_toAST equivalence invariant", "M3", "guarantee s_toAST(source) === s_toAST(liveNamespace) with verifiable ast digests."),
            Triple("bayfront meta ii self-hosting metacompiler", "M3", "bootstrap es6 compiler targets via c21js.js -> c_interim.js -> c_genesis.js fixpoint."),
            Triple("tree-meta declarative ast rewriting", "M3", "separate grammar recognition from tree-meta ast construction and lowering passes."),
            Triple("packrat top-down memoised peg engine", "M3", "provide linear-time backtracking peg parsing backed by sys.peg:MemoTable."),
            Triple("pika bottom-up left-recursive peg engine", "M3", "sweep right-to-left to resolve direct and indirect left recursion natively without grammar rewrites."),
            Triple("w3c prov-o functional lineage recording", "M2", "attach prov:Entity, prov:Activity, and prov:wasDerivedFrom records to every compilation and projection."),
            Triple("itsm:Incident modelling as gufo:EventType", "M1", "classify operational incidents as temporal occurrent event types with explicit sla slots."),
            Triple("cmdb:ConfigurationItemRole as anti-rigid bfo:Role", "M1", "model configuration items as relational roles rather than rigid asset subclasses."),
            Triple("11-folder iso devops sdlc doc store topology", "M1", "organise all 137 living specifications across numbered folders 00-governance..10-maintenance-and-archival."),
            Triple("ripple audit log change-impact propagation", "M1", "trace upstream adr or metamodel mutations to downstream specifications before release sign-off."),
            Triple("strict bdd/tdd red-first & test immutability (RULES-001)", "M1", "seal verification tests prior to implementation and forbid weakening assertions to force green."),
            Triple("british english lowercase prose & curie preservation", "M1", "standardise user-facing documentation in lowercase british english while preserving exact curies."),
            Triple("light/dark hairline visual parity without static pills", "M1", "use Plus Jakarta Sans, Public Sans, JetBrains Mono tabular-nums, and 1px hairline borders."),
            Triple("interactive ontology hierarchy graph (tree & force)", "M1", "visualise M3/M2/M1 s_parent chains back to sys:Nil with pan/zoom, filters, and breadcrumbs."),
            Triple("72-standard normative compliance crosswalk", "M1", "maintain bidirectional traceability from iso/w3c/ieee standards to kernel and domain artefacts."),
            Triple("s3 sigv4 write-through archival mirror", "M2", "replicate dual-ledger snapshots and markdown exports to configured s3 buckets without hardcoded keys."),
            Triple("capability-scoped mediator mutation guards", "M3", "require explicit capability assertions before mutating live M3 or M2 namespace edges."),
            Triple("deterministic replay & cold epoch hydration", "M3", "reconstruct any historical epoch strictly from the append-only L1 PROV log."),
            Triple("dual-ledger w3c prov persistence across 4 adapters", "M3", "pair append-only L1 PROV logs with materialised snapshots across PostgreSQL, SQLite, LMDB, and GemStone/S."),
            Triple("unified polyglot addMethod closures & multi-target lowering", "M3", "dispatch aegis-dsl, es6, python, rust-wasm, and sql closures with s_toAST projection and Truffle/WASM/ES6/SQL lowering."),
        )
        return specs.mapIndexed { idx, (title, ml, decision) ->
            val num = idx + 1
            AegisAdrEntry(
                id = "ADR-${num.toString().padStart(3, '0')}",
                number = num,
                title = title,
                status = "accepted",
                metaLevel = ml,
                context = "required to uphold 3-axis metamodel determinism, zero host nulls, and iso devops sdlc traceability.",
                decision = decision,
                consequences = "enforced continuously by sealed assertions (VTS-01..48) and tracked in the ripple audit log.",
            )
        }
    }
}
