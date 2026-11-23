# Aegis Application Endpoints Reference

This document enumerates all network, cloud, WebSocket, storage, AI, and internal routing endpoints established across the Aegis Android application and its companion TV wallboard.

---

## 1. Embedded LAN HTTP/1.1 Server (`AegisLanTvServer`)

Runs inside the Android app on `0.0.0.0` using port `8080` (automatically scanning `8080..8090` if occupied) to serve the 10-ft TV Wallboard over local Wi-Fi. All responses include `Access-Control-Allow-Origin: *` and `Cache-Control: no-store, no-cache, must-revalidate`.

| Method | Path | Query Params | Content-Type | Behavior |
| :--- | :--- | :--- | :--- | :--- |
| `GET`, `HEAD` | `/`, `/tv`, `/index.html`, `/wallboard` | — | `text/html; charset=utf-8` | Serves the live, auto-polling (3s) zero-CDN ES5 Panasonic TV wallboard HTML. |
| `GET`, `HEAD` | `/static`, `/tv-wallboard.html` | — | `text/html; charset=utf-8` | Serves a standalone static HTML snapshot of the TV wallboard (no live polling). |
| `GET`, `HEAD` | `/api/snapshot` | — | `application/json; charset=utf-8` | Returns the live `TvWallboardSnapshot` JSON (kernel epoch, VTS pass counts, SDLC phase, Kanban counts, S3 status, Copilot status, and all 9 channel hubs). |
| `GET`, `HEAD` | `/api/channel` | `ch=<1..9>` | `application/json; charset=utf-8` | Syncs the selected TV channel back to `StudioViewModel` and returns the refreshed snapshot JSON. |
| `GET`, `HEAD` | `/api/health` | — | `application/json; charset=utf-8` | Lightweight readiness probe returning `{"ok":true,"port":<port>,"requests":<count>}`. |
| `GET`, `HEAD` | `/favicon.ico` | — | `image/x-icon` | Returns `204 No Content`. |
| `OPTIONS` | `*` | — | `text/plain; charset=utf-8` | CORS preflight handler returning `204 No Content`. |

**Internal Self-Test Loopback Probe** (`runLanTvSelfTest()`):
- Executes live `GET http://127.0.0.1:<port>/tv` and `GET http://127.0.0.1:<port>/api/snapshot`.

---

## 2. Hosted TV Wallboard & WebSocket Telemetry / Mobile Remote

Deployed automatically to the `gh-pages` branch via `.github/workflows/deploy.yml` from `/docs/`.

### Static Hosted Pages (GitHub Pages)
| Endpoint | Description |
| :--- | :--- |
| `https://<owner>.github.io/<repo>/` (`index.html`) | Primary hosted 10-ft TV wallboard with WebSocket telemetry, SVG status icons, smooth `.panel` fade transitions, and bottom-right Mobile Remote QR code. |
| `https://<owner>.github.io/<repo>/snapshot.json` | Static JSON telemetry seed for the 9-hub wallboard. |
| `https://<owner>.github.io/<repo>/tv-wallboard.html` | Legacy standalone wallboard mirror staged alongside `index.html`. |

### Wallboard URL Query Parameters
| Parameter | Example | Behavior |
| :--- | :--- | :--- |
| `?ch=<1..9>` | `?ch=5` | Selects the initial active Studio hub channel on load. |
| `?ws=<url>` | `?ws=wss://your-internal-aegis-stream.com` | Connects the wallboard to a live WebSocket telemetry & remote-control broker (overrides the default placeholder stream). |

### WebSocket Endpoints
| Role | Endpoint URL | Behavior |
| :--- | :--- | :--- |
| Default Placeholder Stream | `wss://stream.aegis-kernel.example/v1/telemetry` | Built-in placeholder endpoint; automatically activates the local simulated Aegis kernel tick stream (every 2.5s) unless overridden via `?ws=`. |
| Production Telemetry Broker (`@aegis/telemetry-broker`) | `wss://<broker-host>/v1/telemetry` (or `ws://<lan-ip>:8787/v1/telemetry`) | Zero-dependency RFC 6455 WebSocket + legacy-TV HTTP/XHR fallback service (`infra/telemetry-broker/server.mjs`). Supports optional `?token=` or `Authorization: Bearer <AEGIS_BROKER_TOKEN>` authentication, late-joiner state replay, and bidirectional fan-out between the Android Console (`AegisTelemetryBrokerClient`), TV Wallboards, and mobile remotes. |
| Broker Legacy-TV HTTP/XHR Fallback | `GET` / `POST` `https://<broker-host>/v1/telemetry` | Serves cached `kernel.telemetry` JSON (`GET`) and ingests control/telemetry commands (`POST`) for Panasonic TV browsers using `AegisWebSocketProxy` XHR polling fallback. |
| Broker Readiness Probe | `GET` `https://<broker-host>/health` | Returns broker status (`ok`, `clients`, `activeChannel`, `autoCycle`, `framesIngested`, `uptimeSec`). |
| Mobile Remote Control Target (QR Code) | `<current-url>?ws=wss://your-internal-aegis-stream.com` | Dynamically encoded into the bottom-right QR code on both `docs/index.html` and `AegisTvWallboardRenderer`. Scanning redirects the mobile browser to the same dashboard attached to the internal WebSocket stream. |

### WebSocket JSON Message Protocol
- **Outbound (Client → Broker)**:
  - `{"type":"hello","client":"aegis-tv-wallboard"|"aegis-android-console","channel":<1..9>}` — Sent on WebSocket open; broker replies with `welcome` + cached snapshot replay.
  - `{"type":"kernel.telemetry","payload":{...}}` — Published by Android Console (`AegisTelemetryBrokerClient`) or CI hooks; cached and broadcast to all connected TVs/remotes.
  - `{"type":"channel.select","channel":<1..9>}` — Sent when switching channels via Android Studio, TV touch/remote keys, or mobile remote.
  - `{"type":"autocycle.toggle","enabled":<true|false>}` — Sent when toggling 10s auto-cycle.
  - `{"type":"ping"}` — Lightweight keepalive eliciting `{"type":"pong","ts":<epochMs>}`.
- **Inbound (Broker → Client)**:
  - `{"type":"welcome","broker":"@aegis/telemetry-broker","clientId":"...","connectedClients":<n>,"activeChannel":<1..9>,"autoCycle":<bool>}` — Sent on `hello`.
  - `{"type":"kernel.telemetry","payload":{...}}` — Applies live telemetry updates (`piumartaEpoch`, `mountedVTablesCount`, `activeSdlcPhase`, `kanban`, `timestampIso`, `eventNote`, optional `activeChannel`).
  - `{"type":"channel.select","channel":<1..9>}` — Remotely switches the TV wallboard / Android channel without echo loops.
  - `{"type":"autocycle.toggle","enabled":<true|false>}` — Remotely toggles TV auto-cycle state without echo loops.

---

## 3. S3-Compatible Cloud Persistence & Pre-Signed HTTPS Endpoints

Implemented in `S3SigV4Client` and `CompositeS3PersistenceAdapter` using AWS Signature Version 4 (`AWS4-HMAC-SHA256`) over OkHttp. Works with AWS S3, Cloudflare R2, MinIO, and GCS S3-interop endpoints.

### Base Configuration (`BuildConfig` / AI Studio Secrets)
| Variable | Default | Purpose |
| :--- | :--- | :--- |
| `S3_ENDPOINT` | `https://s3.eu-north-1.amazonaws.com` | Base S3 API endpoint URL. |
| `S3_REGION` | `eu-north-1` | AWS SigV4 signing region. |
| `S3_BUCKET_NAME` | *(required for cloud sync)* | Target bucket name. |
| `S3_KEY_PREFIX` | `""` | Optional object key prefix. |

### S3 HTTP API Operations
| Method | Endpoint Pattern | Auth | Purpose |
| :--- | :--- | :--- | :--- |
| `PUT` | `{S3_ENDPOINT}/{bucket}/{prefix}{key}` | `Authorization: AWS4-HMAC-SHA256 ...` | Write-through object upload (always mirrored locally to `filesDir/aegis-workspace/{key}`). |
| `GET` | `{S3_ENDPOINT}/{bucket}/{prefix}{key}` | `Authorization: AWS4-HMAC-SHA256 ...` | Read-through object retrieval (falls back to local workspace mirror on `404` or offline). |
| `GET` | `{S3_ENDPOINT}/{bucket}?list-type=2&prefix={prefix}{subPrefix}` | `Authorization: AWS4-HMAC-SHA256 ...` | S3 `ListObjectsV2` bucket key enumeration. |
| `GET` *(Pre-Signed)* | `{S3_ENDPOINT}/{bucket}/{prefix}{key}?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Credential=...&X-Amz-Date=...&X-Amz-Expires=604800&X-Amz-SignedHeaders=host&X-Amz-Signature=...` | Query-string SigV4 (up to 7 days) | Private-bucket HTTPS access for Panasonic TV cloud relay (`tv/index.html` and `tv/snapshot.json`). |

### Established S3 Object Keys
| Relative Object Key | Content-Type | Producer / Consumer |
| :--- | :--- | :--- |
| `tv/index.html` | `text/html; charset=utf-8` | Cloud-hosted Panasonic TV wallboard (with embedded 7-day pre-signed polling URL for `tv/snapshot.json`). |
| `tv/snapshot.json` | `application/json; charset=utf-8` | Live TV telemetry snapshot polled every 10s by the S3 Cloud Relay wallboard. |
| `.copilot-vault.json` | `application/json` | Persistent multi-thread AI Copilot conversation history (`GeminiCopilotService`). |
| `.aegis-workflows.json` | `application/json` | Mastra & P0..P5 SDLC feature workflow instances (`WorkspaceAndMastraEngine`). |
| `.aegis-model-sync.json` | `application/json` | ArchiMate / C4 architecture synchronization record (`WorkspaceAndMastraEngine`). |
| `aegis-dual-ledger/epoch0-manifest.json` | `application/json` | Epoch 0 dual-ledger genesis manifest (`AegisViewModel`). |
| `sovereign-system-packs/{systemId}/{version}/system.aegis.json` | `application/json` | Declarative Sovereign OS manifest. |
| `sovereign-system-packs/{systemId}/{version}/seed-epoch0.signed.json` | `application/json` | Ed25519 / ECDSA-P256 signed Epoch 0 seed envelope. |
| `sovereign-system-packs/{systemId}/{version}/initramfs/init` | `text/x-shellscript` | Early-boot POSIX remote-seed fetcher script. |
| `sovereign-system-packs/{systemId}/{version}/mkosi.conf` | `text/plain` | Reproducible UKI + dm-verity build config. |
| `sovereign-system-packs/{systemId}/{version}/firecracker-vm-config.json` | `application/json` | Firecracker microVM boot configuration. |
| `sovereign-system-packs/{systemId}/{version}/build-and-boot.sh` | `text/x-shellscript` | Host build & Firecracker/QEMU launcher script. |
| `sovereign-system-packs/{systemId}/{version}/SHA256SUMS` | `text/plain` | Cryptographic checksum manifest covering the packaged bundle. |

---

## 4. Remote-Seed Cryptographic Cold-Boot Endpoints (`AegisRemoteSeedBooter`)

Fetches signed Epoch 0 seed envelopes via `GET` (`Accept: application/json`) over OkHttp and verifies SHA-256 + Ed25519/ECDSA-P256 signatures before hydrating `AegisGenesisKernel` and `/obj/aegis`.

| Preset Profile | Default Endpoint URL | Description |
| :--- | :--- | :--- |
| `aegis-microvm` | `https://seeds.aegis.internal/epoch0/seed-epoch0.signed.json` | Default Firecracker microVM remote-seed endpoint. |
| `aegis-baremetal` | `https://s3.eu-north-1.amazonaws.com/aegis-seeds/epoch0/seed-epoch0.signed.json` | Bare-metal LFS 12.4 UKI remote-seed S3 endpoint. |
| `aegis-edge` | `https://seeds.aegis.internal/edge/seed-epoch0.signed.json` | Read-only Tor Onion v3 edge relay remote-seed endpoint. |
| Custom User URL | Any valid `https://` or `http://` URL | Configurable in the System Packager / Remote-Seed Boot panel. |

---

## 5. Firebase AI Logic & App Check Endpoints

Cloud AI inference routes exclusively through the **Firebase AI Logic Android SDK** (`Firebase.ai`) attested by **Firebase App Check** (`DebugAppCheckProviderFactory` in debug builds, `RecaptchaAppCheckProviderFactory` in release builds), requiring no client-side `GEMINI_API_KEY`.

### Configured Model Endpoints
| Service | Model IDs | Mode |
| :--- | :--- | :--- |
| `GeminiCopilotService` (Aegis Studio Copilot) | `gemini-3.8-flash` (default), `gemini-3.5-flash-lite`, `gemini-4-argon` | Multi-turn chat (`startChat` / `sendMessage`) with 11 live function-calling tools and 60s timeout. |
| `AiViewModel` (COLA / META II Workshop) | `gemini-3.8-flash` | Streaming runtime analysis (`generateContentStream`) and strict JSON-schema code generation (`responseMimeType = "application/json"`). |

### Bound Copilot Function-Calling Tool Endpoints (11 Tools)
Invoked locally inside `GeminiCopilotService` when Gemini emits a `FunctionCallPart` and returned via `FunctionResponsePart` (`role = "user"`):

1. `inspect_vtable(vtable_name)` — Inspects Piumarta vtable pointers, methods, Freddie ternary slots, and ADR/LLD refs.
2. `piumarta_send(receiver_vt, selector, arg1?)` — Executes a live Piumarta message send against the kernel.
3. `mutate_ternary_slot(vtable_name, slot_key, value, state)` — Mutates a 4-state epistemic ternary slot (`1`, `0`, `-1`, `U`).
4. `transition_sdlc_phase(phase_id, note?)` — Transitions the active SDLC governance phase (`phase_00_inception` .. `phase_07_release`).
5. `query_adr_and_lld(query)` — Searches the corpus of 39 ADRs and 36 LLDs.
6. `read_project_file(path)` — Reads files/directories in the workspace filesystem.
7. `write_project_file(path, content)` — Writes/updates files in the workspace filesystem.
8. `run_terminal_command(command)` — Executes diagnostic workspace commands (`npm run lint`, `npm test`, `sdlc status`, `mastra list`, etc.).
9. `aegis_compile_genesis()` — Compiles the 21-object Epoch 0 genesis image and checks Stage 1/2/3 FNV1a-64 fixpoint parity.
10. `aegis_inspect_spot(curie)` — Projects `s_toAST` and executes all 5 `TopologyMediator` lookups for a SPOT CURIE.
11. `aegis_run_prov_adapters()` — Runs W3C PROV dual-ledger hydration checks across PostgreSQL, SQLite, LMDB, and GemStone/S.

---

## 6. Internal App Routes & Sovereign VFS Mounts

### Top-Level Workbench Routes (`AegisPrimaryView`)
| Route ID | Group | Screen |
| :--- | :--- | :--- |
| `workshop_spot` | Kernel & Compiler | META II Genesis Workshop & SPOT |
| `genesis_route_map` | Kernel & Compiler | Genesis & Route Map |
| `ripple_audit` | Kernel & Compiler | Ripple Audit Log |
| `doc_store` | Specs & Standards | Doc Store Tree (137) |
| `standards` | Specs & Standards | Standards Library (72) |
| `adr_registry` | Specs & Standards | ADR Registry (29) |
| `copilot` | AI Copilot | Self-Hosted Gemini Copilot |
| `studio` | Aegis Studio | Aegis Studio (8 additional hubs across 4 pillars) |

### Aegis Studio Hub Routes & TV Channels (`StudioView`)
| Channel | Route URI | Hub Title | Pillar | Sub-Tabs |
| :--- | :--- | :--- | :--- | :--- |
| `01` | `route://overview` | Command Overview | 1 · Overview & AI | Executive Health · Hybrid Blueprint |
| `02` | `route://copilot` | AI Copilot | 1 · Overview & AI | *(Single View)* |
| `03` | `route://workflow-studio` | Workflow Studio | 2 · Build & Delivery | Mastra DAGs · SDLC Instances · BPMN & Maude |
| `04` | `route://delivery-specs` | Delivery & Specs | 2 · Build & Delivery | Kanban Board · 36 LLDs Studio · Spec Matrix |
| `05` | `route://kernel-control` | Kernel & Clean-Room | 3 · Kernel & Infra | Control Plane · Clean-Room Ternary |
| `06` | `route://os-runtime` | OS & Runtime Host | 3 · Kernel & Infra | LFS 12.4 Appliance · Thin-Host Mux |
| `07` | `route://storage-mesh` | Storage & Mesh | 3 · Kernel & Infra | S3 + IPFS CAS · Tor Onion v3 Mesh |
| `08` | `route://quality-security` | Quality & Security | 4 · Quality & Plugins | Gate Simulator · Token & Cache Audit |
| `09` | `route://ecosystem` | Plugins & Licensing | 4 · Quality & Plugins | Plugin Marketplace · BYOC Licensing |

### Sovereign VFS Mount & SPOT Namespaces
- **Mount Point**: `/obj/aegis` (backed by `AegisBridge_vt` / `ObjVfs_vt`, 52 mounted vtables)
- **Root SPOT CURIEs**: `sys:Nil`, `sys.core:Namespace`, `sys.meta:TreeMetaCompiler`, `cmdb:ConfigurationItemRole`, `itsm:Incident`
