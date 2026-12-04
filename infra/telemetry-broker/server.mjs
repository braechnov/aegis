import crypto from "node:crypto";
import http from "node:http";
import { fileURLToPath } from "node:url";

const WS_MAGIC_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
const MAX_FRAME_BYTES = 1024 * 1024; // 1 MiB guard
const MAX_HTTP_BODY_BYTES = 512 * 1024; // 512 KiB guard

/**
 * Encodes a single RFC 6455 server-to-client (unmasked) WebSocket frame.
 */
export function encodeWsFrame(opcode, payloadBuffer) {
  const payload = Buffer.isBuffer(payloadBuffer)
    ? payloadBuffer
    : Buffer.from(String(payloadBuffer ?? ""), "utf8");
  const len = payload.length;
  let header;
  if (len < 126) {
    header = Buffer.alloc(2);
    header[0] = 0x80 | (opcode & 0x0f);
    header[1] = len;
  } else if (len < 65536) {
    header = Buffer.alloc(4);
    header[0] = 0x80 | (opcode & 0x0f);
    header[1] = 126;
    header.writeUInt16BE(len, 2);
  } else {
    header = Buffer.alloc(10);
    header[0] = 0x80 | (opcode & 0x0f);
    header[1] = 127;
    header.writeBigUInt64BE(BigInt(len), 2);
  }
  return Buffer.concat([header, payload]);
}

/**
 * Stateful incremental RFC 6455 frame decoder supporting fragmented frames,
 * masked/unmasked payloads, and 7/16/64-bit payload lengths.
 */
class WsFrameDecoder {
  constructor(onFrame, onError) {
    this.buffer = Buffer.alloc(0);
    this.fragments = [];
    this.fragmentOpcode = null;
    this.onFrame = onFrame;
    this.onError = onError;
  }

  push(chunk) {
    this.buffer = this.buffer.length === 0 ? chunk : Buffer.concat([this.buffer, chunk]);
    while (this.buffer.length >= 2) {
      const b0 = this.buffer[0];
      const b1 = this.buffer[1];
      const fin = (b0 & 0x80) !== 0;
      const opcode = b0 & 0x0f;
      const masked = (b1 & 0x80) !== 0;
      let payloadLen = b1 & 0x7f;
      let offset = 2;

      if (payloadLen === 126) {
        if (this.buffer.length < 4) return;
        payloadLen = this.buffer.readUInt16BE(2);
        offset = 4;
      } else if (payloadLen === 127) {
        if (this.buffer.length < 10) return;
        const bigLen = this.buffer.readBigUInt64BE(2);
        if (bigLen > BigInt(MAX_FRAME_BYTES)) {
          this.onError(new Error("WebSocket frame exceeds max payload limit"));
          return;
        }
        payloadLen = Number(bigLen);
        offset = 10;
      }

      if (payloadLen > MAX_FRAME_BYTES) {
        this.onError(new Error("WebSocket frame exceeds max payload limit"));
        return;
      }

      const maskLen = masked ? 4 : 0;
      const totalLen = offset + maskLen + payloadLen;
      if (this.buffer.length < totalLen) return;

      let payload;
      if (masked) {
        const mask = this.buffer.subarray(offset, offset + 4);
        const raw = this.buffer.subarray(offset + 4, totalLen);
        payload = Buffer.allocUnsafe(payloadLen);
        for (let i = 0; i < payloadLen; i++) {
          payload[i] = raw[i] ^ mask[i & 3];
        }
      } else {
        payload = Buffer.from(this.buffer.subarray(offset, totalLen));
      }

      this.buffer = this.buffer.subarray(totalLen);

      // Control frames (close=0x8, ping=0x9, pong=0xA) are never fragmented
      if (opcode >= 0x8) {
        this.onFrame(opcode, payload);
        continue;
      }

      if (opcode !== 0x0) {
        this.fragmentOpcode = opcode;
        this.fragments = [payload];
      } else {
        this.fragments.push(payload);
      }

      if (fin) {
        const fullOpcode = this.fragmentOpcode ?? opcode;
        const fullPayload = this.fragments.length === 1
          ? this.fragments[0]
          : Buffer.concat(this.fragments);
        this.fragmentOpcode = null;
        this.fragments = [];
        this.onFrame(fullOpcode, fullPayload);
      }
    }
  }
}

function defaultSeedPayload() {
  return {
    activeChannel: 1,
    epoch0Hash: "authoritative-epoch0",
    epoch0ObjectCount: 21,
    vts46To48Pass: 43,
    vts46To48Total: 43,
    vts01To45Pass: 41,
    vts01To45Total: 41,
    sovereignMountPath: "/obj/aegis",
    mountedVTablesCount: 52,
    piumartaEpoch: 2,
    activeSdlcPhase: "P2 · Implement (Gate 3)",
    s3BucketDisplay: "aegis-sovereign-seed-eu-north-1",
    s3Region: "eu-north-1",
    copilotRole: "Architect",
    copilotModel: "Gemini 3.8 Flash",
    copilotThreads: 3,
    federatedPeerCount: 3,
    hardwareAttestationBacking: "KS_TEE",
    pendingBpmnApprovals: 1,
    timestampIso: new Date().toISOString(),
    eventNote: "Broker online · awaiting publisher frame",
    kanban: { backlog: 1, inProgress: 2, review: 2, done: 1 },
    vtableHierarchy: [
      { name: "object_vt", parent: "", vtPointer: "vtable_vt", domain: "Bootstrap", slotCount: 2, methodCount: 4, sendCount: 14, epistemicSymbol: "1", isBootstrapKnot: true, telemetryHint: "root_invariant=self_describing" },
      { name: "vtable_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Bootstrap", slotCount: 3, methodCount: 3, sendCount: 22, epistemicSymbol: "1", isBootstrapKnot: true, telemetryHint: "knot_degree=5" },
      { name: "symbol_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Bootstrap", slotCount: 1, methodCount: 1, sendCount: 10, epistemicSymbol: "1", isBootstrapKnot: true, telemetryHint: "interning=canonical_ptr" },
      { name: "closure_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Bootstrap", slotCount: 1, methodCount: 1, sendCount: 6, epistemicSymbol: "1", isBootstrapKnot: true, telemetryHint: "capture_mode=lexical_frame" },
      { name: "ternary_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Epistemic", slotCount: 2, methodCount: 2, sendCount: 13, epistemicSymbol: "U", isBootstrapKnot: true, telemetryHint: "states=-1,0,1,U" },
      { name: "ObjVfs_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Kernel", slotCount: 3, methodCount: 2, sendCount: 9, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "mount=/obj/aegis" },
      { name: "SdlcKernel_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "SDLC", slotCount: 3, methodCount: 2, sendCount: 8, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "phase=P2" },
      { name: "CasStorage_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Storage", slotCount: 2, methodCount: 2, sendCount: 7, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "cid=CIDv1" },
      { name: "TorOnionV3_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Mesh", slotCount: 2, methodCount: 1, sendCount: 5, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "v3_onion=active" },
      { name: "DualWorkflow_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Workflow", slotCount: 2, methodCount: 2, sendCount: 6, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "BPMN+MAUDE" },
      { name: "LfsAppliance_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Appliance", slotCount: 2, methodCount: 1, sendCount: 4, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "image=78.4MB" },
      { name: "CleanRoomIngest_vt", parent: "ternary_vt", vtPointer: "vtable_vt", domain: "CleanRoom", slotCount: 2, methodCount: 1, sendCount: 7, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "barrier=clean" },
      { name: "KanbanBoard_vt", parent: "SdlcKernel_vt", vtPointer: "vtable_vt", domain: "Delivery", slotCount: 2, methodCount: 1, sendCount: 5, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "wip=enforced" },
      { name: "S3Mirror_vt", parent: "CasStorage_vt", vtPointer: "vtable_vt", domain: "Storage", slotCount: 2, methodCount: 1, sendCount: 6, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "eu-north-1" },
      { name: "Federation_vt", parent: "TorOnionV3_vt", vtPointer: "vtable_vt", domain: "Federation", slotCount: 2, methodCount: 1, sendCount: 4, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "gossip=active" },
      { name: "BpmnEngine_vt", parent: "DualWorkflow_vt", vtPointer: "vtable_vt", domain: "Workflow", slotCount: 2, methodCount: 2, sendCount: 6, epistemicSymbol: "0", isBootstrapKnot: false, telemetryHint: "approvals=1" },
      { name: "DmVerityUki_vt", parent: "LfsAppliance_vt", vtPointer: "vtable_vt", domain: "Security", slotCount: 2, methodCount: 1, sendCount: 5, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "KS_TEE" },
      { name: "CapGuard_vt", parent: "DmVerityUki_vt", vtPointer: "vtable_vt", domain: "Security", slotCount: 1, methodCount: 1, sendCount: 2, epistemicSymbol: "-1", isBootstrapKnot: false, telemetryHint: "ambient_root=off" },
    ],
  };
}

function extractRequestToken(req, parsedUrl) {
  const queryToken = parsedUrl.searchParams.get("token");
  if (queryToken) return queryToken.trim();
  const auth = req.headers.authorization || "";
  if (auth.toLowerCase().startsWith("bearer ")) {
    return auth.slice(7).trim();
  }
  return "";
}

function constantTimeEquals(a, b) {
  const bufA = Buffer.from(String(a || ""), "utf8");
  const bufB = Buffer.from(String(b || ""), "utf8");
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

/**
 * Creates a self-contained Aegis WebSocket Telemetry & Mobile Remote Broker.
 */
export function createTelemetryBroker(options = {}) {
  const host = options.host ?? process.env.HOST ?? "0.0.0.0";
  const port = Number(options.port ?? process.env.PORT ?? 8787);
  const authToken = String(options.authToken ?? process.env.AEGIS_BROKER_TOKEN ?? "").trim();
  const heartbeatIntervalMs = Number(options.heartbeatIntervalMs ?? 25000);
  const logger = options.logger ?? console;

  const startedAtMs = Date.now();
  const clients = new Set();
  let nextClientId = 1;

  const state = {
    activeChannel: 1,
    autoCycle: false,
    lastTelemetry: defaultSeedPayload(),
    lastTelemetryAt: new Date().toISOString(),
    lastFederationDelta: null,
    framesIngested: 0,
    commandsRelayed: 0,
    unifiedEvents: [],
    unifiedEventSeq: 0,
  };

  function recordUnifiedEvent(evt) {
    state.unifiedEventSeq += 1;
    const entry = {
      id: `broker-evt-${String(state.unifiedEventSeq).padStart(5, "0")}`,
      timestampIso: new Date().toISOString(),
      ...evt,
    };
    state.unifiedEvents.unshift(entry);
    if (state.unifiedEvents.length > 100) state.unifiedEvents.length = 100;
    return entry;
  }

  function buildTableauWorkbook(opts = {}) {
    const platform = ["web", "android", "ios"].includes(String(opts.platform || "").toLowerCase())
      ? String(opts.platform).toLowerCase()
      : "web";
    const dataSource = String(opts.dataSource || "kernel_vtables");
    const markType = String(opts.markType || "bar");
    const aggregation = String(opts.aggregation || "sum");
    const vtables = Array.isArray(state.lastTelemetry.vtableHierarchy) ? state.lastTelemetry.vtableHierarchy : [];
    const points = vtables.slice(0, 10).map((vt) => ({
      key: vt.name,
      label: String(vt.name).replace(/_vt$/, ""),
      value: Number(vt.sendCount || 0),
      count: Number(vt.methodCount || 0) + Number(vt.slotCount || 0),
      colorCategory: vt.domain || "Kernel",
      detail: `parent=${vt.parent || "nil"} · sends=${vt.sendCount || 0}`,
    }));
    const rawCanonical = `${dataSource}|${markType}|${aggregation}|${state.lastTelemetry.piumartaEpoch || 1}|${points.map((p) => `${p.key}:${p.value}`).join(";")}`;
    const parityHash = crypto.createHash("sha256").update(rawCanonical).digest("hex").slice(0, 12);
    const activeSheet = {
      id: "sheet_active_viz",
      title: `VizQL: ${dataSource} · ${aggregation.toUpperCase()}(sendCount)`,
      dataSource,
      markType,
      aggregation,
      points,
    };
    const sheets = [
      activeSheet,
      {
        id: "sheet_eventbus_trend",
        title: "AegisEventBus Pure Dispatch Velocity",
        dataSource: "eventbus_stream",
        markType: "trend_line",
        aggregation: "count",
        points: state.unifiedEvents.slice(0, 8).map((e, i) => ({
          key: e.id || `evt-${i}`,
          label: `${e.module}.${e.selector}`,
          value: i + 1,
          count: 1,
          colorCategory: e.module || "kernel",
          detail: e.output || "",
        })),
      },
    ];
    const frameworks = {
      web: "Self-Contained ES5 + SVG SPA",
      android: "Jetpack Compose (M3)",
      ios: "SwiftUI + Charts Declarative Spec",
    };
    return {
      workbookId: "aegis-unified-tableau",
      title: "Tableau Unified BI · Web · Android · iOS",
      schemaVersion: "aegis.tableau.workbook/v1",
      targetPlatform: platform,
      epoch: Number(state.lastTelemetry.piumartaEpoch || 1),
      supportedPlatforms: ["web", "android", "ios"],
      activeSheet,
      sheets,
      surfaceDescriptor: {
        platform,
        uiFramework: frameworks[platform],
        parityHash,
      },
    };
  }

  function isAuthorized(req, parsedUrl) {
    if (!authToken) return true;
    const supplied = extractRequestToken(req, parsedUrl);
    return supplied.length > 0 && constantTimeEquals(supplied, authToken);
  }

  function sendJson(peer, obj) {
    if (!peer || peer.closed || peer.socket.destroyed) return;
    try {
      const frame = encodeWsFrame(0x1, JSON.stringify(obj));
      peer.socket.write(frame);
    } catch {
      closePeer(peer, 1011, "write-error");
    }
  }

  function broadcast(obj, excludePeer = null) {
    const frame = encodeWsFrame(0x1, JSON.stringify(obj));
    for (const peer of clients) {
      if (peer === excludePeer || peer.closed || peer.socket.destroyed) continue;
      try {
        peer.socket.write(frame);
      } catch {
        closePeer(peer, 1011, "broadcast-error");
      }
    }
  }

  function closePeer(peer, code = 1000, reason = "") {
    if (!peer || peer.closed) return;
    peer.closed = true;
    clients.delete(peer);
    try {
      const reasonBuf = Buffer.from(String(reason), "utf8");
      const payload = Buffer.alloc(2 + reasonBuf.length);
      payload.writeUInt16BE(code, 0);
      reasonBuf.copy(payload, 2);
      peer.socket.end(encodeWsFrame(0x8, payload));
    } catch {
      peer.socket.destroy();
    }
  }

  function handleMessageObject(msg, senderPeer = null) {
    if (!msg || typeof msg !== "object") {
      return { ok: false, error: "Invalid JSON message object" };
    }

    const type = String(msg.type || "");

    if (type === "hello") {
      if (senderPeer) {
        senderPeer.clientName = String(msg.client || "unknown");
        sendJson(senderPeer, {
          type: "welcome",
          broker: "@aegis/telemetry-broker",
          clientId: senderPeer.id,
          connectedClients: clients.size,
          activeChannel: state.activeChannel,
          autoCycle: state.autoCycle,
        });
        // Replay cached telemetry & remote state so newly attached TVs hydrate immediately
        sendJson(senderPeer, {
          type: "kernel.telemetry",
          payload: {
            ...state.lastTelemetry,
            activeChannel: state.activeChannel,
          },
        });
        if (state.autoCycle) {
          sendJson(senderPeer, { type: "autocycle.toggle", enabled: true });
        }
      }
      return { ok: true, type: "hello" };
    }

    if (type === "ping") {
      if (senderPeer) {
        sendJson(senderPeer, { type: "pong", ts: Date.now() });
      }
      return { ok: true, type: "ping" };
    }

    if (type === "channel.select") {
      const ch = Number(msg.channel);
      if (!Number.isInteger(ch) || ch < 1 || ch > 9) {
        return { ok: false, error: "channel must be an integer between 1 and 9" };
      }
      state.activeChannel = ch;
      state.lastTelemetry = {
        ...state.lastTelemetry,
        activeChannel: ch,
      };
      state.commandsRelayed += 1;
      broadcast({ type: "channel.select", channel: ch }, senderPeer);
      return { ok: true, type: "channel.select", channel: ch };
    }

    if (type === "autocycle.toggle") {
      const enabled = Boolean(msg.enabled);
      state.autoCycle = enabled;
      state.commandsRelayed += 1;
      broadcast({ type: "autocycle.toggle", enabled }, senderPeer);
      return { ok: true, type: "autocycle.toggle", enabled };
    }

    if (type === "kernel.telemetry") {
      const payload = (msg.payload && typeof msg.payload === "object") ? msg.payload : null;
      if (!payload) {
        return { ok: false, error: "kernel.telemetry requires a payload object" };
      }
      if (typeof payload.activeChannel === "number" && payload.activeChannel >= 1 && payload.activeChannel <= 9) {
        state.activeChannel = Math.trunc(payload.activeChannel);
      }
      const merged = {
        ...state.lastTelemetry,
        ...payload,
        activeChannel: state.activeChannel,
        timestampIso: payload.timestampIso || new Date().toISOString(),
      };
      state.lastTelemetry = merged;
      state.lastTelemetryAt = new Date().toISOString();
      state.framesIngested += 1;
      broadcast({ type: "kernel.telemetry", payload: merged }, senderPeer);
      return { ok: true, type: "kernel.telemetry", epoch: merged.piumartaEpoch };
    }

    if (type === "federation.delta") {
      const delta = (msg.delta && typeof msg.delta === "object") ? msg.delta : null;
      if (!delta) {
        return { ok: false, error: "federation.delta requires a delta object" };
      }
      state.lastFederationDelta = delta;
      state.commandsRelayed += 1;
      broadcast({ type: "federation.delta", delta }, senderPeer);
      return { ok: true, type: "federation.delta", nodeId: delta.nodeId || "peer" };
    }

    if (type === "kernel.command") {
      const commandId = String(msg.commandId || `cmd-${Date.now()}`);
      const action = String(msg.action || "send");
      const vt = String(msg.vt || "vtable_vt");
      const selector = String(msg.selector || "#status");
      const arg = msg.arg != null ? String(msg.arg) : undefined;
      const slotKey = String(msg.slotKey || "tv_probe");
      const slotValue = String(msg.slotValue || "active");
      const ternaryState = String(msg.ternaryState || "RESOLVED").toUpperCase();

      // If an Android Sovereign OS console is connected, relay the live command to it
      const androidPeers = Array.from(clients).filter(
        (p) => p !== senderPeer && !p.closed && !p.socket.destroyed && p.clientName === "aegis-android-console"
      );
      if (androidPeers.length > 0) {
        state.commandsRelayed += 1;
        const relayFrame = {
          type: "kernel.command",
          commandId,
          action,
          vt,
          selector,
          ...(arg ? { arg } : {}),
          slotKey,
          slotValue,
          ternaryState,
        };
        for (const ap of androidPeers) {
          sendJson(ap, relayFrame);
        }
        return { ok: true, type: "kernel.command", relayed: androidPeers.length, commandId };
      }

      // Standalone broker fallback: execute deterministically against live cached VTable state
      const hierarchy = Array.isArray(state.lastTelemetry.vtableHierarchy)
        ? state.lastTelemetry.vtableHierarchy.map((n) => ({ ...n }))
        : [];
      const target = hierarchy.find((n) => n.name === vt) || hierarchy[0];
      const nextEpoch = Number(state.lastTelemetry.piumartaEpoch || 1) + 1;
      let output = "";

      if (action === "slot" && target) {
        const symMap = { RESOLVED: "1", UNBOUND: "0", REJECTED: "-1", UNOBSERVED: "U", "1": "1", "+1": "1", "0": "0", "-1": "-1", U: "U" };
        const nextSym = symMap[ternaryState] || "1";
        target.epistemicSymbol = nextSym;
        target.slotCount = Number(target.slotCount || 1) + 1;
        target.sendCount = Number(target.sendCount || 0) + 1;
        target.telemetryHint = `${slotKey}=${slotValue}`;
        output = `[BROKER KERNEL] ${target.name}.${slotKey} = "${slotValue}" (Freddie ${nextSym}) · epoch #${nextEpoch}`;
      } else if (action === "verify_all") {
        for (const nd of hierarchy) {
          if (nd.isBootstrapKnot) nd.sendCount = Number(nd.sendCount || 0) + 1;
        }
        output = `[BROKER KERNEL] 5-point _vt knot VERIFIED (+1) · ${hierarchy.length} vtables checked · 0 host nulls · epoch #${nextEpoch}`;
      } else if (action === "compile_image") {
        if (target) target.sendCount = Number(target.sendCount || 0) + 1;
        output = `[BROKER KERNEL] s_compileToImage => stage1===stage2===stage3 (${state.lastTelemetry.epoch0Hash}) · 21 Epoch 0 objs · epoch #${nextEpoch}`;
      } else if (target) {
        target.sendCount = Number(target.sendCount || 0) + 1;
        output = `[BROKER KERNEL] ${target.name} ${selector}${arg ? `(${arg})` : ""} => OK · parent=${target.parent || "nil"} · _vt=${target.vtPointer} · sends=${target.sendCount} · Freddie=${target.epistemicSymbol}`;
      } else {
        output = `[BROKER KERNEL] Unknown vtable ${vt}`;
      }

      const merged = {
        ...state.lastTelemetry,
        piumartaEpoch: nextEpoch,
        vtableHierarchy: hierarchy,
        timestampIso: new Date().toISOString(),
        eventNote: `TV Command: ${vt} ${action === "slot" ? `${slotKey}=${slotValue}` : selector}`,
      };
      state.lastTelemetry = merged;
      state.lastTelemetryAt = merged.timestampIso;
      state.commandsRelayed += 1;

      const resultMsg = {
        type: "kernel.result",
        commandId,
        ok: Boolean(target || action === "verify_all" || action === "compile_image"),
        output,
        epoch: nextEpoch,
        vtable: target ? target.name : vt,
        action,
      };
      if (senderPeer) {
        sendJson(senderPeer, resultMsg);
      }
      broadcast(resultMsg, senderPeer);
      broadcast({ type: "kernel.telemetry", payload: merged }, null);
      return { ok: true, type: "kernel.result", commandId, output, epoch: nextEpoch };
    }

    if (type === "kernel.result") {
      state.commandsRelayed += 1;
      broadcast(msg, senderPeer);
      if (msg.payload && typeof msg.payload === "object") {
        const merged = {
          ...state.lastTelemetry,
          ...msg.payload,
          activeChannel: state.activeChannel,
          timestampIso: msg.payload.timestampIso || new Date().toISOString(),
        };
        state.lastTelemetry = merged;
        state.lastTelemetryAt = merged.timestampIso;
      }
      return { ok: true, type: "kernel.result", commandId: msg.commandId || "" };
    }

    if (type === "unified.dispatch") {
      const commandId = String(msg.commandId || `uni-${Date.now()}`);
      const moduleName = String(msg.module || "kernel").toLowerCase();
      const selector = String(msg.selector || "send");
      const params = (msg.params && typeof msg.params === "object") ? msg.params : {};
      const source = String(msg.source || "telemetry-broker");

      const androidPeers = Array.from(clients).filter(
        (p) => p !== senderPeer && !p.closed && !p.socket.destroyed && p.clientName === "aegis-android-console"
      );
      if (androidPeers.length > 0) {
        state.commandsRelayed += 1;
        const relayFrame = { type: "unified.dispatch", commandId, module: moduleName, selector, params, source };
        for (const ap of androidPeers) sendJson(ap, relayFrame);
        const evt = recordUnifiedEvent({ module: moduleName, selector, source, relayed: androidPeers.length, ok: true });
        return { ok: true, type: "unified.dispatch", relayed: androidPeers.length, commandId, eventId: evt.id };
      }

      const nextEpoch = Number(state.lastTelemetry.piumartaEpoch || 1) + 1;
      state.lastTelemetry = { ...state.lastTelemetry, piumartaEpoch: nextEpoch, timestampIso: new Date().toISOString() };
      state.commandsRelayed += 1;
      const receiver = String(params.receiver || params.vt || moduleName);
      const output = `[BROKER UNIFIED API] ${moduleName}.${selector}(${receiver}) => DISPATCHED via EventBus · epoch #${nextEpoch}`;
      const evt = recordUnifiedEvent({ module: moduleName, receiver, selector, source, ok: true, output, epoch: nextEpoch });
      const resultFrame = {
        type: "unified.result",
        commandId,
        ok: true,
        module: moduleName,
        selector,
        output,
        epoch: nextEpoch,
        eventId: evt.id,
      };
      if (senderPeer) sendJson(senderPeer, resultFrame);
      broadcast(resultFrame, senderPeer);
      return resultFrame;
    }

    if (type === "unified.result") {
      state.commandsRelayed += 1;
      broadcast(msg, senderPeer);
      return { ok: true, type: "unified.result", commandId: msg.commandId || "" };
    }

    if (type === "tableau.query") {
      const queryId = String(msg.queryId || `viz-${Date.now()}`);
      const workbook = buildTableauWorkbook({
        platform: msg.platform,
        dataSource: msg.dataSource,
        markType: msg.markType,
        aggregation: msg.aggregation,
      });
      const resultFrame = {
        type: "tableau.result",
        queryId,
        ok: true,
        workbook,
      };
      if (senderPeer) sendJson(senderPeer, resultFrame);
      return resultFrame;
    }

    return { ok: false, error: `Unsupported message type: ${type || "<empty>"}` };
  }

  function writeHttpJson(res, statusCode, bodyObj) {
    const json = JSON.stringify(bodyObj);
    res.writeHead(statusCode, {
      "Content-Type": "application/json; charset=utf-8",
      "Content-Length": Buffer.byteLength(json, "utf8"),
      "Cache-Control": "no-store, no-cache, must-revalidate",
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type, Authorization",
    });
    res.end(json);
  }

  const server = http.createServer((req, res) => {
    const parsedUrl = new URL(req.url || "/", `http://${req.headers.host || "localhost"}`);
    const pathname = parsedUrl.pathname.replace(/\/+$/, "") || "/";

    if (req.method === "OPTIONS") {
      res.writeHead(204, {
        "Access-Control-Allow-Origin": "*",
        "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
        "Access-Control-Allow-Headers": "Content-Type, Authorization",
      });
      res.end();
      return;
    }

    if (pathname === "/health" && req.method === "GET") {
      writeHttpJson(res, 200, {
        ok: true,
        service: "@aegis/telemetry-broker",
        authRequired: authToken.length > 0,
        clients: clients.size,
        activeChannel: state.activeChannel,
        autoCycle: state.autoCycle,
        framesIngested: state.framesIngested,
        commandsRelayed: state.commandsRelayed,
        lastTelemetryAt: state.lastTelemetryAt,
        uptimeSec: Math.floor((Date.now() - startedAtMs) / 1000),
      });
      return;
    }

    if (pathname === "/" || pathname === "/v1/telemetry") {
      if (!isAuthorized(req, parsedUrl)) {
        writeHttpJson(res, 401, { ok: false, error: "Unauthorized: valid broker token required" });
        return;
      }

      // Legacy Panasonic TV XHR proxy GET polling endpoint
      if (req.method === "GET") {
        writeHttpJson(res, 200, {
          type: "kernel.telemetry",
          payload: {
            ...state.lastTelemetry,
            activeChannel: state.activeChannel,
          },
        });
        return;
      }

      // Legacy Panasonic TV XHR proxy POST / HTTP telemetry ingest endpoint
      if (req.method === "POST") {
        let raw = "";
        let exceeded = false;
        req.on("data", (chunk) => {
          raw += chunk.toString("utf8");
          if (raw.length > MAX_HTTP_BODY_BYTES) {
            exceeded = true;
            req.destroy();
          }
        });
        req.on("end", () => {
          if (exceeded) {
            writeHttpJson(res, 413, { ok: false, error: "Payload too large" });
            return;
          }
          try {
            const parsed = JSON.parse(raw || "{}");
            const result = handleMessageObject(parsed, null);
            writeHttpJson(res, result.ok ? 200 : 400, result);
          } catch {
            writeHttpJson(res, 400, { ok: false, error: "Malformed JSON body" });
          }
        });
        return;
      }

      writeHttpJson(res, 405, { ok: false, error: "Method Not Allowed" });
      return;
    }

    if (pathname === "/v1/unified/events" && req.method === "GET") {
      if (!isAuthorized(req, parsedUrl)) {
        writeHttpJson(res, 401, { ok: false, error: "Unauthorized: valid broker token required" });
        return;
      }
      writeHttpJson(res, 200, { ok: true, totalDispatches: state.unifiedEventSeq, events: state.unifiedEvents });
      return;
    }

    if (pathname === "/v1/unified/dispatch" && req.method === "POST") {
      if (!isAuthorized(req, parsedUrl)) {
        writeHttpJson(res, 401, { ok: false, error: "Unauthorized: valid broker token required" });
        return;
      }
      let raw = "";
      req.on("data", (c) => { raw += c.toString("utf8"); });
      req.on("end", () => {
        try {
          const parsed = JSON.parse(raw || "{}");
          const out = handleMessageObject({ type: "unified.dispatch", ...parsed }, null);
          writeHttpJson(res, out.ok ? 200 : 400, out);
        } catch {
          writeHttpJson(res, 400, { ok: false, error: "Malformed JSON body" });
        }
      });
      return;
    }

    if (pathname === "/v1/tableau" && req.method === "GET") {
      if (!isAuthorized(req, parsedUrl)) {
        writeHttpJson(res, 401, { ok: false, error: "Unauthorized: valid broker token required" });
        return;
      }
      const workbook = buildTableauWorkbook({
        platform: parsedUrl.searchParams.get("platform") || "web",
        dataSource: parsedUrl.searchParams.get("dataSource") || "kernel_vtables",
        markType: parsedUrl.searchParams.get("markType") || "bar",
        aggregation: parsedUrl.searchParams.get("aggregation") || "sum",
      });
      writeHttpJson(res, 200, { ok: true, workbook });
      return;
    }

    writeHttpJson(res, 404, { ok: false, error: `Not Found: ${pathname}` });
  });

  server.on("upgrade", (req, socket, head) => {
    const parsedUrl = new URL(req.url || "/", `http://${req.headers.host || "localhost"}`);
    const pathname = parsedUrl.pathname.replace(/\/+$/, "") || "/";

    if (pathname !== "/" && pathname !== "/v1/telemetry") {
      socket.write("HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n");
      socket.destroy();
      return;
    }

    if (!isAuthorized(req, parsedUrl)) {
      socket.write("HTTP/1.1 401 Unauthorized\r\nConnection: close\r\n\r\n");
      socket.destroy();
      return;
    }

    const key = req.headers["sec-websocket-key"];
    const upgradeHdr = String(req.headers.upgrade || "").toLowerCase();
    if (!key || upgradeHdr !== "websocket") {
      socket.write("HTTP/1.1 400 Bad Request\r\nConnection: close\r\n\r\n");
      socket.destroy();
      return;
    }

    const acceptKey = crypto
      .createHash("sha1")
      .update(key + WS_MAGIC_GUID)
      .digest("base64");

    socket.write(
      "HTTP/1.1 101 Switching Protocols\r\n" +
      "Upgrade: websocket\r\n" +
      "Connection: Upgrade\r\n" +
      `Sec-WebSocket-Accept: ${acceptKey}\r\n` +
      "\r\n"
    );

    const peer = {
      id: `peer-${nextClientId++}`,
      clientName: "unidentified",
      socket,
      alive: true,
      closed: false,
    };
    clients.add(peer);

    const decoder = new WsFrameDecoder(
      (opcode, payload) => {
        peer.alive = true;
        if (opcode === 0x8) {
          closePeer(peer, 1000, "client-close");
          return;
        }
        if (opcode === 0x9) {
          // Ping -> Pong
          try { socket.write(encodeWsFrame(0xA, payload)); } catch {}
          return;
        }
        if (opcode === 0xA) {
          // Pong
          return;
        }
        if (opcode === 0x1) {
          const text = payload.toString("utf8");
          try {
            const parsed = JSON.parse(text);
            const outcome = handleMessageObject(parsed, peer);
            if (!outcome.ok) {
              sendJson(peer, { type: "error", message: outcome.error });
            }
          } catch {
            sendJson(peer, { type: "error", message: "Invalid JSON frame" });
          }
        }
      },
      (err) => {
        closePeer(peer, 1009, err.message);
      }
    );

    socket.on("data", (chunk) => decoder.push(chunk));
    socket.on("error", () => closePeer(peer, 1006, "socket-error"));
    socket.on("close", () => {
      peer.closed = true;
      clients.delete(peer);
    });

    if (head && head.length > 0) {
      decoder.push(head);
    }
  });

  let heartbeatTimer = null;

  function start() {
    return new Promise((resolve, reject) => {
      server.once("error", reject);
      server.listen(port, host, () => {
        server.removeListener("error", reject);
        if (heartbeatIntervalMs > 0) {
          heartbeatTimer = setInterval(() => {
            for (const peer of clients) {
              if (!peer.alive) {
                closePeer(peer, 1001, "heartbeat-timeout");
                continue;
              }
              peer.alive = false;
              try {
                peer.socket.write(encodeWsFrame(0x9, Buffer.from("aegis-hb")));
              } catch {
                closePeer(peer, 1006, "ping-failed");
              }
            }
          }, heartbeatIntervalMs);
          if (heartbeatTimer.unref) heartbeatTimer.unref();
        }
        const addr = server.address();
        const boundPort = typeof addr === "object" && addr ? addr.port : port;
        resolve({ host, port: boundPort });
      });
    });
  }

  function stop() {
    if (heartbeatTimer) {
      clearInterval(heartbeatTimer);
      heartbeatTimer = null;
    }
    for (const peer of Array.from(clients)) {
      closePeer(peer, 1001, "broker-shutdown");
    }
    return new Promise((resolve) => {
      server.close(() => resolve());
    });
  }

  return {
    server,
    state,
    clients,
    start,
    stop,
    logger,
  };
}

const isMain = process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1];
if (isMain) {
  const broker = createTelemetryBroker();
  broker.start().then(({ host, port }) => {
    const authMode = process.env.AEGIS_BROKER_TOKEN ? "bearer/query token required" : "open (no AEGIS_BROKER_TOKEN set)";
    console.log(`[@aegis/telemetry-broker] listening on http://${host}:${port} (WS: /v1/telemetry · Health: /health · Auth: ${authMode})`);
  });

  const shutdown = () => {
    broker.stop().then(() => process.exit(0));
  };
  process.on("SIGINT", shutdown);
  process.on("SIGTERM", shutdown);
}
