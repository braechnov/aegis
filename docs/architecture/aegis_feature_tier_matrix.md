# Aegis Architecture Suite & Sovereign OS — Feature Tier Matrix

**Project:** `aegis` (`@aegis/*` 12-package monorepo + edge/cloud infrastructure)  
**Baseline:** `M3→M0 × L1→L3 × T1→T3` · P0–P11 Complete & Verified  

---

## 1. Operational & Deployment Tier Matrix

This matrix maps every implemented capability across the five operational runtime tiers in which Aegis can run—from a single air-gapped Android device up to a federated bare-metal UKI fleet with 10-ft TV observability.

**Legend:** `Full` = native live execution · `Local` = on-device/offline mode · `Relay` = synced via S3/WS/Mesh · `Read` = live telemetry/inspection view · `—` = outside tier scope

| Feature Domain | Specific Capability | Tier 1: Local / Air-Gapped Edge | Tier 2: BYOC Cloud (`eu-north-1` S3) | Tier 3: Federated Mesh & Fleet | Tier 4: Bare-Metal / KVM UKI Appliance | Tier 5: 10-ft TV Wallboard & Remote |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: |
| **Meta-Circular Kernel (`M3`)** | 21-object Epoch 0 circular knot (`O00_Nil..O20_Boolean_False`, zero host nulls) | Full | Relay (signed seed) | Relay | Full (cold-boot) | Read (Ch 1, 5) |
| | 3-stage canonical image compiler & `fnv1a64` fixpoint (`stage1===stage2===stage3`) | Full | Full (S3 archive) | Relay | Full (init verify) | Read (Ch 1, 5) |
| | Piumarta `_vt` linked-cell kernel (5-point knot + 42 domain vtables) | Full | Relay | Full (replicated) | Full | Read + Interactive SVG (Ch 5) |
| | Freddie 4-state epistemic ternary slots (`+1`, `0`, `-1`, `U`) | Full | Relay | Full (CRDT join) | Full | Read (epistemic pips, Ch 5) |
| | 5 coexisting `LOOKUP-001` lookup mechanisms (`s_lookup`, `getSlot`, `s_ns`, `composes`, `s_memoLookup`) | Full | — | — | Full | Read (Ch 5) |
| | `/obj/aegis` VFS runtime bridge (`AegisBridge_vt` selectors) | Full | — | — | Full | Read (Ch 1, 5) |
| **Metacompiler & Languages** | Packrat (top-down) & Pika (bottom-up left-recursive) PEG parsers + parity comparator | Full | — | — | Full | — |
| | Bayfront META II / Tree-Meta workshop & `c21js -> c_interim -> c_genesis` fixpoint | Full | — | — | Full | — |
| | Unified polyglot `addMethod` (`aegis-dsl`, `es6`, `python`, `rust-wasm`, `sql`) & lowering (`Truffle`, `WASM`, `ES6`, `SQL`) | Full | — | — | Full | — |
| | Homoiconic `s_toAST` round-trip verifier with W3C PROV-O records | Full | Relay | — | Full | — |
| **Cryptographic Boot & Packaging** | Declarative single-file OS manifest (`aegis.system/v1`) & artifact generator (`mkosi.conf`, `/init`, `vm-config.json`) | Full | Full (S3 bundle) | — | Full (build input) | Read (Ch 6) |
| | Verify-before-hydrate remote-seed cold-boot (`Ed25519` / `SHA256withECDSA` + `SHA-256` + `fnv1a64`) | Full | Full (seed host) | Relay | Full (early-boot) | Read (Ch 6) |
| | `<=80 MB` XZ SquashFS + `dm-verity` Merkle tree + `.efi` UKI + headless QEMU cold-boot (`infra/uki-pipeline`) | — | Full (artifact store) | — | Full (Linux/KVM CI) | Read (Ch 6) |
| | Hardware-backed Keystore attestation (`StrongBox` / `TEE`), key rotation & CRL revocation | Full | Full (`.aegis-security-fleet.json`) | Full (CRL sync) | Full (verify) | Read (`tel-fleet`) |
| **Persistence & Edge Mesh** | Dual-ledger W3C PROV-O persistence (PostgreSQL, SQLite, LMDB, GemStone/S dialects) | Full (in-process) | Full (write-through) | — | Full | Read (Ch 7) |
| | Real AWS SigV4 S3 write-through storage (`PUT`/`GET`/`LIST` for S3, MinIO, R2) | Local fallback | Full | Full | Full (seed fetch) | Read (`tel-s3`, Ch 7) |
| | IPFS Kubo HTTP RPC pinning (`/api/v0/add`, deterministic local CIDv1 multihash) | Local CIDv1 | Relay | Full | Full | Read (Ch 7) |
| | Zero-IP Tor Onion v3 Kademlia mesh (56-char `.onion` validation, XOR distance, Orbot/Arti SOCKS5) | Local identity | — | Full | Full | Read (Ch 7) |
| | Multi-node `/obj/aegis` epistemic federation (`U < 0 < +1 < -1 veto` CRDT join + WS `federation.delta` relay) | Local | Relay (peer registry) | Full | Full | Read (`tel-fleet`, Ch 7) |
| **Workflows, Approvals & Interop** | Executable BPMN 2.0 approval engine (`k-of-n` quorums, XOR/AND gateways, Freddie slot binding) | Full | Full (S3 store) | Relay | — | Read (`pendingBpmnApprovals`, Ch 3) |
| | Visual BPMN 2.0 approval designer (drag/pan/zoom Compose canvas, deadlock & Maude verification) | Full | Full | — | — | Read (Ch 3) |
| | BPMN 2.0 XML export & external Camunda/bpmn.io XML importer with auto-layout | Full | Full | — | — | — |
| | Mastra DAG runtime & P0–P5 SDLC feature workflows (`.sdlc-workflows.json`, `.sdlc-model-sync.json`) | Full | Full | — | — | Read (Ch 3) |
| | Open-standards bidirectional interop (JSON-LD 1.1 / PROV-O / BFO, ServiceNow Table JSON, Foundry ObjectSet JSON) | Full | Full | Relay | — | — |
| **AI Copilot & Governance** | Gemini Copilot via Firebase AI Logic (`Firebase.ai`) + App Check + 4 personas + 11 live kernel/SDLC tools | — (needs network) | Full | Full | — | Read (`tel-copilot`, Ch 2) |
| | Living Doc Store (137 docs), Standards Library (72 standards), ADR Registry (29 Aegis + 39 Studio ADRs, 36 LLDs) | Full | Full | — | — | Read (Ch 4) |
| | WIP-limited Kanban board, ISO Spec Gap Matrix & AST Mutation Gate Simulator (`>=85%` kill threshold) | Full | Full | — | — | Read (Ch 1–4, 8) |
| | Ripple Audit Log (`RIP-001..005`) & CI-enforced Ripple Audit PR gate (`scripts/ripple-audit-check.mjs`) | Full | — | — | Full (GitHub CI) | Read (Ch 8) |
| | `@aegis-itsm/*` Plugin Marketplace, live Piumarta VTable hot-swap / rollback & offline Ed25519 BYOC licensing | Full | Full (S3 registry) | Relay | Full | Read (Ch 9) |
| **Observability & 10-ft TV Ops** | Zero-CDN ES5 10-ft TV Wallboard + legacy Panasonic TV polyfill/XHR proxy + QR mobile remote | Local LAN server | Full (S3/Pages) | Full (WS broker) | — | Full (Ch 1–9) |
| | RFC 6455 WebSocket Telemetry Broker (`infra/telemetry-broker/server.mjs`) with channel sync & replay | Local LAN | Full | Full | — | Full |
| | Channel 5 Interactive VTable Inspector SVG graph (5-knot loop, delegation highlight, domain filters, zoom) | Local LAN | Full | Full | — | Full (Ch 5) |
| | Channel 5 D3 v7 `sendCount` history trend chart (rolling 24-pt history, epoch axes, ES5 SVG offline fallback) | Local LAN | Full | Full | — | Full (Ch 5) |

---

## 2. Software Stack & Monorepo Package Tier Matrix

Aegis structures 100% of its Kotlin sources across 12 scoped `@aegis/*` packages plus external edge/CI tooling, grouped into five architectural stack tiers.

| Stack Tier | Package / Directory | Primary Responsibilities | Key Implementations & Artifacts | Verification Suites |
| :--- | :--- | :--- | :--- | :--- |
| **Tier A · Core Runtime & Boot** | `@aegis/kernel` | Self-hosting M3→M0 genesis, Piumarta `_vt` linked-cell model, `/obj/aegis` VFS bridge, CRDT federation | `AegisGenesisKernel`, `PiumartaKernel`, `AegisSovereignOsBridge`, `AegisEpistemicFederationEngine` | `AegisSealedBddSpecTest` (84 VTS), `AegisSovereignOsBridgeSpecTest`, `AegisP9ToP11Test` |
| | `@aegis/metacompiler` | Packrat/Pika PEG engines, Bayfront META II / Tree-Meta compiler, `s_toAST` round-trip | `AegisPegAndMetaCompiler`, `ColaWorkshopEngine` | `AegisSealedBddSpecTest`, `AegisExtendedVerificationSpecTest`, `ColaWorkshopUnitTest` |
| | `@aegis/boot` | Declarative `aegis.system/v1` packager, cryptographic verify-before-hydrate cold-boot, hardware attestation & CRL | `AegisRemoteSeedBootloader`, `AegisSystemPackager`, `AegisHardwareAttestationManager` | `AegisRemoteSeedBootSpecTest`, `AegisP9ToP11Test` |
| **Tier B · Data, Policy & Workflows** | `@aegis/persistence` | AWS SigV4 S3 write-through adapter, IPFS Kubo RPC + CIDv1, Tor Onion v3 Kademlia mesh | `CompositeS3PersistenceAdapter`, `S3SigV4Client`, `IpfsHttpRpcClient`, `TorOnionMeshClient` | `AegisP9ToP11Test` |
| | `@aegis/governance` | Living doc corpus (137 docs), 72 standards, 29+39 ADRs, 36 LLDs, Ripple Audit ledger | `AegisCorpus`, `LldCatalog`, `StudioStandardsAndSpecs` | `AegisSealedBddSpecTest` |
| | `@aegis/workflows` | Mastra DAGs, P0–P5 SDLC state machine, BPMN 2.0 approval engine & XML codec, Open Interop adapter | `WorkspaceAndMastraEngine`, `BpmnApprovalEngine`, `AegisOpenInteropAdapter` | `BpmnApprovalEngineTest`, `AegisP9ToP11Test` |
| **Tier C · Intelligence & Telemetry** | `@aegis/copilot` | Firebase AI Logic Gemini Copilot, App Check gating, 4 personas, 11 function-calling kernel/SDLC tools | `GeminiCopilotService`, `AegisAppCheck` | Runtime tool-call receipts |
| | `@aegis/runtime` | Unified runtime hub, LAN HTTP server, Panasonic TV HTML/JSON wallboard renderer, OkHttp WS broker client | `AegisSovereignRuntimeHub`, `AegisTvWallboardRenderer`, `AegisTelemetryBrokerClient` | `AegisP9ToP11Test` |
| **Tier D · Client UI Surfaces** | `@aegis/app` | Android entry point, `MainActivity` (App Check first), adaptive Material 3 navigation shell | `MainActivity`, `Theme.kt` | `compile_applet` |
| | `@aegis/workbench-ui` | 6 Aegis Workbench views, interactive Compose Canvas Ontology Graph (tree/force), Docs/Standards/ADR/Ripple UI | `AegisOntologyGraph`, `AegisWorkshopViews`, `AegisDocsAndStandardsViews`, `AegisGovernanceViews` | UI `testTag` semantics |
| | `@aegis/studio-ui` | 9-hub Studio UI (Channels 1–9), Visual BPMN Approval Designer canvas, Kanban, S3/Mesh, Quality & BYOC views | `StudioViewModel`, `StudioNavigation`, `BpmnApprovalDesignerView`, `BpmnCanvasComponent`, `AuditAndExecutiveViews` | `compile_applet` |
| | `@aegis/workshop-ui` | Interactive COLA / META II workshop editors & live AST output panes | `ColaWorkshopView` | `ColaWorkshopUnitTest` |
| **Tier E · External Infra & Edge** | `docs/` | GitHub Pages 10-ft TV Wallboard, legacy Panasonic TV polyfill, Channel 5 SVG VTable Inspector + D3 trend chart | `docs/index.html`, `docs/tv-wallboard.html`, `docs/roadmap.md`, `docs/endpoints.md` | ES5 script parser check |
| | `infra/` | Zero-dependency RFC 6455 WS Telemetry Broker, Plugin Registry Broker, Linux/KVM UKI build & QEMU boot script | `infra/telemetry-broker/server.mjs`, `infra/registry-broker/`, `infra/uki-pipeline/build-and-verify-uki.sh` | `broker.test.mjs` |
| | `.github/workflows/` & `scripts/` | Automated GitHub Pages deploy, UKI cold-boot CI, CI Ripple Audit Gate | `deploy.yml`, `sovereign-uki-boot.yml`, `ripple-audit-gate.yml`, `scripts/ripple-audit-check.mjs` | `ripple-audit-check.test.mjs` |

---

## 3. 3-Axis Metamodel Tier Mapping (`M3 → M0`) vs. Operational Channels (1–9)

| Metamodel Tier | Formal Scope | Core Objects / VTables | Primary Workbench / Studio Views | Mapped TV Wallboard Channels |
| :--- | :--- | :--- | :--- | :--- |
| **M3 · Meta-Metamodel** | Self-describing circular knot, PEG/META II grammars, Freddie 4-state logic | `O00_Nil..O20_Boolean_False`, `object_vt`, `vtable_vt`, `symbol_vt`, `closure_vt`, `ternary_vt`, `MetaCompiler_vt` | META II Genesis Workshop, Kernel & Clean-Room | **CH 05** (Kernel & Clean-Room · VTable Inspector + D3 Trend) |
| **M2 · Upper Ontology & Infra** | BFO / gUFO / W3C PROV-O categories, OS appliance, CAS/S3/IPFS/Tor primitives | `bfo:Entity`, `bfo:Role`, `gufo:EventType`, `ObjVfs_vt`, `LfsAppliance_vt`, `DmVerityUki_vt`, `CasStorage_vt`, `TorOnionV3_vt`, `Federation_vt` | Ontology Hierarchy Graph, OS & Runtime Host, Storage & Mesh | **CH 06** (OS & Runtime Host), **CH 07** (Storage & Mesh) |
| **M1 · Domain SPOTs & Governance** | ITSM/CMDB schemas, BPMN 2.0 approval definitions, SDLC phases, ADRs/LLDs, plugins | `cmdb:ConfigurationItemRole`, `itsm:Incident`, `SdlcKernel_vt`, `DualWorkflow_vt`, `BpmnEngine_vt`, `MaudeRewriter_vt`, `Ed25519License_vt`, `SpecMatrix_vt` | Doc Store, Standards, ADRs, Workflow Studio, Delivery & Specs, Quality & Security, Plugins | **CH 03** (Workflow Studio), **CH 04** (Delivery & Specs), **CH 08** (Quality & Security), **CH 09** (Plugins & Licensing) |
| **M0 · Ground Runtime Instances** | Live tickets, approval tokens, copilot threads, federated peers, live telemetry frames | `inst:INC-2026-0042`, `inst:CI-CORE-DB-01`, active BPMN instances, live `TvWallboardSnapshot`, `sendCount` history stream | Command Overview, AI Copilot, Live Telemetry & TV Console | **CH 01** (Command Overview), **CH 02** (AI Copilot), plus live telemetry sidebar across **CH 01–09** |

---

## 4. Commercial / BYOC Entitlement Tier Model (`Ed25519License_vt`)

Based on the BYOC licensing engine implemented in `AuditAndExecutiveViews.kt` (`ADR-026` / `LLD-31`, priced at `$49/mo` per bare-metal node + `$19/mo` per operator seat + optional `$0.85/hr` cloud burst compute, verified offline in `0.2ms` by `Ed25519License_vt`):

| Capability / Quota | Edge Standalone (Local BYOC) | Team Sovereign BYOC | Enterprise Federated Fleet |
| :--- | :--- | :--- | :--- |
| **Target Footprint** | 1 device / air-gapped workstation | 1–8 bare-metal nodes · 1–15 seats | Up to 64+ bare-metal nodes · 100+ seats |
| **Core Kernel, Workbench & BPMN Designer** | Included (offline) | Included | Included |
| **Offline `Ed25519` Entitlement Verification** | Local dev key | Signed org entitlement (`0.2ms` offline) | Multi-org signed entitlements + Keystore StrongBox/TEE CRL |
| **Persistence Backend** | Local `filesDir` + local CIDv1 | Write-through `eu-north-1` S3 / R2 / MinIO | Multi-region S3 + IPFS Kubo pinning + dual-ledger PROV archive |
| **Observability & TV Wallboard** | Local LAN TV wallboard | GitHub Pages / S3 relay + WS Telemetry Broker | Multi-room 10-ft TV fleet + live `federation.delta` WS relay |
| **Multi-Node Federation & Tor Mesh** | Single node | Optional Tor v3 `.onion` gossip | Full Kademlia Tor v3 mesh + Freddie 4-state CRDT veto convergence |
| **Plugin Ecosystem & Hot-Swap** | Built-in vtables | Signed `@aegis-itsm/*` plugin packs on BYOC S3 | Custom enterprise plugin registry + live VTable hot-swap/rollback |
| **Bare-Metal UKI & Cloud Burst** | Manual manifest export | Automated QEMU/UKI pipeline (`<=80 MB` `dm-verity`) | Automated UKI fleet rollout + optional metered GCP burst compute |
