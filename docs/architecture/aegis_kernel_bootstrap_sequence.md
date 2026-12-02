# Aegis Kernel Bootstrap — Sequence Diagram

This sequence diagram traces the exact runtime handoffs that bootstrap the **Aegis Sovereign OS Kernel** across both **Cold Local Genesis** and **Cryptographic Remote-Seed Cold-Boot** (`@aegis/boot` -> `@aegis/kernel` -> `@aegis/metacompiler` -> `/obj/aegis` VFS).

---

## 1. End-to-End Kernel Bootstrap Sequence

```mermaid
sequenceDiagram
    autonumber
    actor Host as Boot Host<br/>(Android MainActivity /<br/>Linux UKI /init)
    participant Hub as AegisSovereignRuntimeHub<br/>(@aegis/kernel)
    participant Genesis as AegisGenesisKernel<br/>(M3->M0 · 21 Epoch 0 Objs)
    participant Meta as AegisPegAndMetaCompiler<br/>(@aegis/metacompiler)
    participant Piumarta as PiumartaKernel<br/>(5-Point _vt · AssocCells)
    participant Bridge as AegisSovereignOsBridge<br/>(/obj/aegis VFS)
    participant Boot as AegisRemoteSeedBooter<br/>(@aegis/boot)
    participant Crypto as HardwareAttestation & CRL<br/>(Ed25519 / StrongBox TEE)
    participant Remote as Remote Seed Endpoint<br/>(eu-north-1 S3 / IPFS / Tor)

    %% ===== STAGE 1: COLD LOCAL GENESIS & KNOT CLOSURE =====
    rect rgb(14, 23, 38)
        Note over Host,Genesis: Phase 1 · Cold Epoch 0 Allocation & Circular Knot Closure (Zero Host Nulls)
        Host->>Hub: initialize runtime hub
        Hub->>Genesis: bootstrapEpoch0AndOntology()
        activate Genesis
        Genesis->>Genesis: Pass 1: Allocate O00_Nil..O20_Boolean_False (21 M3 objects)
        Genesis->>Genesis: Pass 2: Close knot — O03_Type.vt = O03_Type,<br/>O03_Type.parent = O02_Behavior -> O01_Object -> O00_Nil
        Genesis->>Genesis: Pin reflexive sentinel: O00_Nil.s_parent = O00_Nil (sys:Nil)
        Genesis->>Genesis: Mount M2 BFO/gUFO, M1 ITSM/CMDB SPOTs & M0 instances
        Genesis->>Genesis: s_compileToImage() -> Stage 1 JSON -> fnv1a64 (H1)
        Genesis->>Genesis: Cold re-hydrate -> Stage 2 JSON (H2) -> Stage 3 JSON (H3)
        Note right of Genesis: Assert H1 === H2 === H3<br/>(bit-identical fixpoint)
        Genesis-->>Hub: Epoch 0 Authoritative (21 objs · fnv1a64 verified)
        deactivate Genesis
    end

    %% ===== STAGE 2: METACOMPILER SELF-COMPILATION =====
    rect rgb(11, 27, 36)
        Note over Hub,Meta: Phase 2 · Bayfront META II & PEG Metacompiler Self-Hosting
        Hub->>Meta: verifySelfHostingFixpoint()
        activate Meta
        Meta->>Meta: Compile .meta grammar with seed c21js.js -> c_interim.js
        Meta->>Meta: Self-compile .meta grammar with c_interim.js -> c_genesis.js
        Meta->>Meta: Assert fnv1a64(c_interim.js) === fnv1a64(c_genesis.js)
        Meta->>Meta: Verify s_toAST(source) === s_toAST(liveNamespace) + W3C PROV-O
        Meta-->>Hub: Metacompiler Fixpoint VERIFIED (+1)
        deactivate Meta
    end

    %% ===== STAGE 3: PIUMARTA 5-POINT KNOT & /obj/aegis VFS BRIDGE =====
    rect rgb(18, 18, 42)
        Note over Hub,Bridge: Phase 3 · Piumarta 5-Point _vt Cyclic Knot & /obj/aegis VFS Mount
        Hub->>Piumarta: bootstrap()
        activate Piumarta
        Piumarta->>Piumarta: Pass 1: Allocate vtable_vt, object_vt, symbol_vt, closure_vt, ternary_vt
        Piumarta->>Piumarta: Pass 2: Close cyclic _vt — vtable_vt._vt = vtable_vt,<br/>vtable_vt.parent = object_vt, all _vt = vtable_vt (0 host Maps)
        Piumarta->>Piumarta: Bind #lookup, #delegated, #inspect, #status, #verify, #evaluateTernary
        Piumarta->>Piumarta: Spawn 42 domain vtables (ADR-001..039 / LLD-01..36)<br/>with Freddie 4-state ternary slots (+1, 0, -1, U)
        Piumarta-->>Hub: PiumartaKernel Ready (Epoch #1)
        deactivate Piumarta

        Hub->>Bridge: mountOntoSovereignVfs(genesis, piumarta)
        activate Bridge
        Bridge->>Piumarta: mountExternalVTable("AegisBridge_vt", parent = ObjVfs_vt)
        Bridge->>Piumarta: Mount Aegis_SysNil_vt, Aegis_Namespace_vt,<br/>Aegis_TreeMeta_vt, Aegis_CiRole_vt, Aegis_Incident_vt at /obj/aegis
        Bridge->>Piumarta: Bind selectors: #s_compileToImage, #s_toAST, #trace_lookups, #verify_adapters
        Bridge-->>Hub: /obj/aegis VFS Bridge Live
        deactivate Bridge
    end

    %% ===== STAGE 4: CRYPTOGRAPHIC REMOTE-SEED COLD-BOOT (OPTIONAL / UKI) =====
    rect rgb(28, 22, 12)
        Note over Host,Remote: Phase 4 · Verify-Before-Hydrate Remote-Seed Cold-Boot (S3 / IPFS / UKI)
        Host->>Boot: bootFromRemoteEndpoint(endpointUrl, trustedKey)
        activate Boot
        Boot->>Remote: GET seed-epoch0.signed.json (HTTPS / AWS SigV4)
        Remote-->>Boot: SignedSeedEnvelope (canonicalJson + signature + keyId + sha256 + fnv1a64)

        Boot->>Crypto: verifyEnvelopeWithRevocation(envelope)
        activate Crypto
        Crypto->>Crypto: 1. Check keyId not in Hardware CRL (revokedKeyIds)
        Crypto->>Crypto: 2. Verify Ed25519 / SHA256withECDSA signature
        Crypto->>Crypto: 3. Verify payload SHA-256 & canonical fnv1a64 digest
        alt Verification Fails (Revoked Key / Signature Mismatch / Digest Tamper)
            Crypto-->>Boot: SeedVerificationResult(verified = false, state = REJECTED -1)
            Boot-->>Host: Abort Cold-Boot (ZERO kernel state mutated)
        else Verification Succeeds
            Crypto-->>Boot: SeedVerificationResult(verified = true, state = RESOLVED +1)
            deactivate Crypto
            Boot->>Genesis: bootFromEnvelopeJson(verifiedEnvelope) -> atomic hydrate
            Genesis->>Genesis: Re-verify 3-stage fnv1a64 fixpoint (stage1 === stage2 === stage3)
            Genesis-->>Boot: Hydrated Kernel Graph (verified)
            Boot->>Piumarta: Promote kernel epoch & update AuthSeed_vt = RESOLVED (+1)
            Boot-->>Host: Sovereign OS Cold-Boot Complete (Live Telemetry & VFS Active)
        end
        deactivate Boot
    end
```

---

## 2. Step-by-Step Breakdown

| Sequence Steps | Mechanism | Safety / Correctness Guarantee |
| :--- | :--- | :--- |
| **1 – 8** | Two-pass allocation and knot closure in `AegisGenesisKernel` | Eliminates host `null` pointers via reflexive `O00_Nil` (`sys:Nil`) and proves `stage1 === stage2 === stage3` via 64-bit `fnv1a64`. |
| **9 – 13** | Self-compiling Bayfront META II & Packrat/Pika verification | Proves `c_interim.js === c_genesis.js` and homoiconic `s_toAST` equivalence with W3C PROV-O records. |
| **14 – 22** | Piumarta 5-point `_vt` knot & `/obj/aegis` VFS mount | Zero host `Map`/`Set` inside the object model; pure `AssocCell` chains with Freddie 4-state ternary slots and live bridge selectors. |
| **23 – 33** | Verify-before-hydrate remote-seed cold-boot (`@aegis/boot`) | Enforces hardware CRL + `Ed25519`/`ECDSA-P256` + `SHA-256` + `fnv1a64` checks strictly **before** any kernel mutation occurs. |
