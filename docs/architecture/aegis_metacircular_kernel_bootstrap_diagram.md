# Aegis Metacircular Kernel & Bootstrap Architecture Diagram

This document illustrates the **metacircular object model** of the Aegis Sovereign OS kernel (`GEN-001` / `ADR-001` / `ADR-003`) and the **four-phase bootstrap sequence** that turns a cold host or remote signed seed into a verified, self-hosting runtime.

---

## 1. Metacircular Circular Knots & `/obj/aegis` VFS Bridge

Aegis operates two interlocking self-describing knots with **zero host `null` pointers**:
1. **Aegis Epoch 0 Knot (`M3`, 21 objects `O00_Nil..O20_Boolean_False`)**: `O03_Type` is its own metaclass (`vt = O03_Type`), inherits behaviour from `O02_Behavior -> O01_Object`, and terminates on the reflexive sentinel `O00_Nil` (`sys:Nil`, where `s_parent = O00_Nil`).
2. **Piumarta `_vt` Knot (5-point cyclic knot, pure `AssocCell` linked lists)**: `vtable_vt` is its own vtable (`_vt = vtable_vt`) and delegates to `object_vt`, powering all 42+ domain vtables and Freddie 4-state epistemic slots (`+1`, `0`, `-1`, `U`).

```mermaid
flowchart TB
    subgraph AEGIS_KNOT["Aegis M3 Epoch 0 Circular Knot (21 Objects · Zero Host Nulls)"]
        direction TB
        NIL["O00_Nil (sys:Nil)<br/>Terminal Sentinel<br/>vt = O03_Type"]
        OBJ["O01_Object (sys.core:Object)<br/>Root Kernel Object<br/>vt = O03_Type"]
        BEH["O02_Behavior (sys.core:Behavior)<br/>Method Dictionary Carrier<br/>addMethod · s_lookup · s_compileToImage"]
        TYP["O03_Type (sys.core:Type)<br/>Self-Typing Metaclass Knot<br/>allocate · delegated · s_compileToImage"]
        REST["O04..O20 M3 Primitives<br/>Namespace · Closure · MemoTable<br/>TreeMeta · Boolean · Provenance"]

        NIL -- "s_parent (reflexive)" --> NIL
        OBJ -- "s_parent" --> NIL
        BEH -- "s_parent" --> OBJ
        TYP -- "s_parent" --> BEH
        REST -- "s_parent / s_ns" --> OBJ

        TYP -. "vt (self-loop)" .-> TYP
        BEH -. "vt" .-> TYP
        OBJ -. "vt" .-> TYP
        NIL -. "vt" .-> TYP
    end

    subgraph PIUMARTA_KNOT["Piumarta 5-Point Cyclic _vt Knot (Pure Linked AssocCells)"]
        direction TB
        POBJ["object_vt<br/>parent = nil<br/>#inspect · #status · #verify · #ping"]
        PVT["vtable_vt<br/>knot_degree = 5 · host_maps = 0<br/>#lookup · #delegated"]
        PSYM["symbol_vt<br/>canonical_ptr interning"]
        PCLO["closure_vt<br/>lexical_frame capture"]
        PTER["ternary_vt<br/>Freddie 4-State (-1, 0, 1, U)<br/>#evaluateTernary"]

        PVT -- "parent" --> POBJ
        PSYM -- "parent" --> POBJ
        PCLO -- "parent" --> POBJ
        PTER -- "parent" --> POBJ

        PVT -. "_vt (self-loop)" .-> PVT
        POBJ -. "_vt" .-> PVT
        PSYM -. "_vt" .-> PVT
        PCLO -. "_vt" .-> PVT
        PTER -. "_vt" .-> PVT
    end

    subgraph VFS_BRIDGE["/obj/aegis Sovereign VFS Bridge & Domain VTables"]
        direction LR
        VFS["ObjVfs_vt<br/>mount = /obj/aegis"]
        BRIDGE["AegisBridge_vt<br/>#s_compileToImage · #s_toAST<br/>#trace_lookups · #verify_adapters"]
        DOMAINS["42+ Domain VTables<br/>SdlcKernel_vt · BpmnEngine_vt<br/>CasStorage_vt · TorOnionV3_vt<br/>Federation_vt · DmVerityUki_vt"]

        VFS --> BRIDGE
        BRIDGE --> DOMAINS
    end

    POBJ -- "delegates" --> VFS
    TYP <== "Live Unified Runtime Hub<br/>(AegisSovereignRuntimeHub)" ==> BRIDGE

    style TYP fill:#1e1b4b,stroke:#a78bfa,stroke-width:2px,color:#f8fafc
    style PVT fill:#1e1b4b,stroke:#a78bfa,stroke-width:2px,color:#f8fafc
    style NIL fill:#0f172a,stroke:#38bdf8,stroke-width:2px,color:#e2e8f0
    style POBJ fill:#0f172a,stroke:#38bdf8,stroke-width:2px,color:#e2e8f0
    style PTER fill:#064e3b,stroke:#34d399,stroke-width:2px,color:#ecfdf5
    style BRIDGE fill:#082f49,stroke:#38bdf8,stroke-width:2px,color:#f0f9ff
```

---

## 2. How Bootstrap Is Achieved (4-Phase Cold-Start & Fixpoint Chain)

Because a metacircular system references itself (`O03_Type.vt = O03_Type`, `vtable_vt._vt = vtable_vt`), bootstrap breaks the chicken-and-egg cycle in **four deterministic phases**:

```mermaid
flowchart LR
    subgraph P1["Phase 1 · Two-Pass Knot Closure (Cold Memory)"]
        direction TB
        A1["1a. Raw Allocation<br/>Allocate 5 Piumarta vtables &<br/>21 Epoch 0 records with<br/>deferred pointers"]
        A2["1b. Close Cyclic Pointers<br/>vtable_vt._vt = vtable_vt<br/>O03_Type.vt = O03_Type<br/>O00_Nil.s_parent = O00_Nil"]
        A3["1c. Bind Primitive Methods<br/>#lookup · #delegated · #inspect<br/>addMethod · 5 LOOKUP-001 paths"]
        A1 --> A2 --> A3
    end

    subgraph P2["Phase 2 · 3-Stage Self-Hosting Fixpoint"]
        direction TB
        B1["Stage 1 · Serialize Live Graph<br/>Canonical sorted JSON<br/>fnv1a64 -> H1"]
        B2["Stage 2 · Cold Re-Hydrate & Re-Emit<br/>Fresh kernel from Stage 1 JSON<br/>fnv1a64 -> H2"]
        B3["Stage 3 · Verify Bit-Identical Fixpoint<br/>Re-hydrate & emit Stage 3 JSON<br/>Assert H1 === H2 === H3"]
        B1 --> B2 --> B3
    end

    subgraph P3["Phase 3 · Metacompiler Self-Compilation"]
        direction TB
        C1["Seed Compiler<br/>c21js.js + .meta grammar"]
        C2["Interim Compiler<br/>c_interim.js<br/>(compiles .meta grammar)"]
        C3["Genesis Fixpoint<br/>c_genesis.js<br/>Assert c_interim === c_genesis<br/>+ s_toAST homoiconic parity"]
        C1 --> C2 --> C3
    end

    subgraph P4["Phase 4 · Verify-Before-Hydrate Remote Boot"]
        direction TB
        D1["Fetch Signed Envelope<br/>eu-north-1 S3 / IPFS / Tor<br/>seed-epoch0.signed.json"]
        D2["Cryptographic Gate<br/>1. Check Hardware CRL<br/>2. Verify Ed25519 / ECDSA-P256<br/>3. Verify SHA-256 & fnv1a64"]
        D3["Atomic Hydration & Mount<br/>Hydrate M3->M0 graph<br/>Mount /obj/aegis & 42+ VTables<br/>Promote Kernel Epoch"]
        D1 --> D2 --> D3
    end

    P1 ==> P2 ==> P3 ==> P4

    style A2 fill:#1e1b4b,stroke:#a78bfa,color:#f8fafc
    style B3 fill:#064e3b,stroke:#34d399,color:#ecfdf5
    style C3 fill:#064e3b,stroke:#34d399,color:#ecfdf5
    style D2 fill:#422006,stroke:#fbbf24,color:#fef3c7
    style D3 fill:#082f49,stroke:#38bdf8,color:#f0f9ff
```

---

## 3. Runtime Bootstrap Sequence (Cold Host to Live Sovereign OS)

```mermaid
sequenceDiagram
    autonumber
    participant Boot as Early Boot / @aegis/boot<br/>(UKI /init or Android App)
    participant Seed as Remote Seed Store<br/>(eu-north-1 S3 / IPFS / Tor)
    participant Crypto as Attestation & CRL Gate<br/>(Ed25519 / StrongBox TEE)
    participant Genesis as AegisGenesisKernel<br/>(M3->M0 · 21 Epoch 0 Objs)
    participant Piumarta as PiumartaKernel<br/>(5-Point _vt Knot · AssocCells)
    participant VFS as /obj/aegis VFS & Fleet<br/>(Studio · TV Wallboard · Mesh)

    Boot->>Seed: GET seed-epoch0.signed.json (HTTPS / AWS SigV4)
    Seed-->>Boot: Signed Envelope (payload + sig + keyId + sha256 + fnv1a64)

    Boot->>Crypto: Verify keyId not in CRL + Verify Ed25519/ECDSA + SHA-256
    alt Verification Fails (Tampered or Revoked Key)
        Crypto-->>Boot: REJECTED (-1) · Abort before any kernel mutation
    else Verification Succeeds
        Crypto-->>Boot: VERIFIED (+1) · Authoritative Seed Approved
    end

    Boot->>Genesis: Pass 1: Allocate O00_Nil..O20_Boolean_False (zero host nulls)
    Boot->>Genesis: Pass 2: Close O03_Type.vt=O03_Type & O00_Nil.s_parent=O00_Nil
    Genesis->>Genesis: Run s_compileToImage() -> Prove stage1 === stage2 === stage3 (fnv1a64)

    Boot->>Piumarta: Pass 1: Allocate vtable_vt, object_vt, symbol_vt, closure_vt, ternary_vt
    Boot->>Piumarta: Pass 2: Close vtable_vt._vt=vtable_vt & bind #lookup / #delegated
    Piumarta->>Piumarta: Spawn 42 domain vtables + Freddie 4-state ternary slots

    Genesis->>VFS: Mount AegisBridge_vt & M2/M1/M0 SPOTs at /obj/aegis
    Piumarta->>VFS: Publish live TvWallboardSnapshot (vtableHierarchy + sendCount)
    VFS-->>Boot: Sovereign OS Live (Epoch #1+ · 84/84 VTS Verified)
```

---

## 4. Key Metacircular Invariants Guaranteed After Bootstrap

| Invariant | Exact Pointer / Proof Rule | Where Verified |
| :--- | :--- | :--- |
| **Zero Host Nulls** | Every terminal reference points to `O00_Nil` (`sys:Nil`), where `O00_Nil.parentId == "O00_Nil"` | `AegisSealedBddSpecTest` (`VTS-01..45`) |
| **Self-Typing Metaclass Knot** | `O01_Object.vt = O02_Behavior.vt = O03_Type.vt = O03_Type` and `O03_Type -> O02_Behavior -> O01_Object -> O00_Nil` | `AegisGenesisKernel.bootstrapEpoch0AndOntology()` |
| **Pure Linked-Cell `_vt` Knot** | `vtable_vt._vt === vtable_vt`, `vtable_vt.parent === object_vt`, `object_vt._vt === vtable_vt`, zero host `Map`/`Set` | `PiumartaKernel.bootstrap()` |
| **3-Stage Image Fixpoint** | `fnv1a64(stage1) === fnv1a64(stage2) === fnv1a64(stage3)` across full cold re-hydration | `AegisGenesisKernel.s_compileToImage()` |
| **Metacompiler Self-Hosting** | `c21js.js -> c_interim.js -> c_genesis.js` with `fnv1a64(c_interim) === fnv1a64(c_genesis)` | `AegisPegAndMetaCompiler` |
| **Verify-Before-Hydrate** | Cryptographic signature, CRL, `SHA-256`, and `fnv1a64` must all pass before mutating kernel state | `AegisRemoteSeedBootSpecTest` |
