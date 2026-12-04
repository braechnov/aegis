import assert from "node:assert/strict";
import crypto from "node:crypto";
import net from "node:net";
import test from "node:test";
import { createTelemetryBroker } from "./server.mjs";

/**
 * Minimal RFC 6455 test client (masked client-to-server frames) built purely on node:net.
 */
function connectRawWs(port, path = "/v1/telemetry", extraHeaders = {}) {
  return new Promise((resolve, reject) => {
    const socket = net.createConnection({ host: "127.0.0.1", port }, () => {
      const key = crypto.randomBytes(16).toString("base64");
      const headers = [
        `GET ${path} HTTP/1.1`,
        `Host: 127.0.0.1:${port}`,
        "Upgrade: websocket",
        "Connection: Upgrade",
        `Sec-WebSocket-Key: ${key}`,
        "Sec-WebSocket-Version: 13",
        ...Object.entries(extraHeaders).map(([k, v]) => `${k}: ${v}`),
        "",
        "",
      ].join("\r\n");
      socket.write(headers);
    });

    let handshakeDone = false;
    let buf = Buffer.alloc(0);
    const messages = [];
    const waiters = [];

    function pushMsg(obj) {
      if (waiters.length > 0) {
        const w = waiters.shift();
        w(obj);
      } else {
        messages.push(obj);
      }
    }

    function drainFrames() {
      while (buf.length >= 2) {
        const opcode = buf[0] & 0x0f;
        let len = buf[1] & 0x7f;
        let offset = 2;
        if (len === 126) {
          if (buf.length < 4) return;
          len = buf.readUInt16BE(2);
          offset = 4;
        } else if (len === 127) {
          if (buf.length < 10) return;
          len = Number(buf.readBigUInt64BE(2));
          offset = 10;
        }
        if (buf.length < offset + len) return;
        const payload = buf.subarray(offset, offset + len);
        buf = buf.subarray(offset + len);
        if (opcode === 0x1) {
          pushMsg(JSON.parse(payload.toString("utf8")));
        }
      }
    }

    socket.on("data", (chunk) => {
      buf = Buffer.concat([buf, chunk]);
      if (!handshakeDone) {
        const sep = buf.indexOf("\r\n\r\n");
        if (sep === -1) return;
        const headerText = buf.subarray(0, sep).toString("utf8");
        buf = buf.subarray(sep + 4);
        if (!headerText.startsWith("HTTP/1.1 101")) {
          const statusLine = headerText.split("\r\n")[0];
          socket.destroy();
          reject(new Error(`Handshake rejected: ${statusLine}`));
          return;
        }
        handshakeDone = true;
        resolve({
          sendJson(obj) {
            const data = Buffer.from(JSON.stringify(obj), "utf8");
            const mask = crypto.randomBytes(4);
            const masked = Buffer.alloc(data.length);
            for (let i = 0; i < data.length; i++) masked[i] = data[i] ^ mask[i & 3];
            let hdr;
            if (data.length < 126) {
              hdr = Buffer.alloc(2);
              hdr[0] = 0x81;
              hdr[1] = 0x80 | data.length;
            } else {
              hdr = Buffer.alloc(4);
              hdr[0] = 0x81;
              hdr[1] = 0x80 | 126;
              hdr.writeUInt16BE(data.length, 2);
            }
            socket.write(Buffer.concat([hdr, mask, masked]));
          },
          nextMessage(timeoutMs = 2000) {
            if (messages.length > 0) return Promise.resolve(messages.shift());
            return new Promise((res, rej) => {
              const timer = setTimeout(() => rej(new Error("Timed out waiting for WS message")), timeoutMs);
              waiters.push((msg) => {
                clearTimeout(timer);
                res(msg);
              });
            });
          },
          close() {
            socket.destroy();
          },
        });
      }
      drainFrames();
    });

    socket.on("error", reject);
  });
}

test("WebSocket broker fans out telemetry, remote channel switches, and replays cached state", async () => {
  const broker = createTelemetryBroker({ host: "127.0.0.1", port: 0, heartbeatIntervalMs: 0 });
  const { port } = await broker.start();

  try {
    const tvClient = await connectRawWs(port);
    const mobileClient = await connectRawWs(port);

    tvClient.sendJson({ type: "hello", client: "aegis-tv-wallboard", channel: 1 });
    const tvWelcome = await tvClient.nextMessage();
    assert.equal(tvWelcome.type, "welcome");
    const tvSeed = await tvClient.nextMessage();
    assert.equal(tvSeed.type, "kernel.telemetry");

    // Mobile remote switches TV to Channel 5
    mobileClient.sendJson({ type: "channel.select", channel: 5 });
    const tvSwitch = await tvClient.nextMessage();
    assert.deepEqual(tvSwitch, { type: "channel.select", channel: 5 });

    // Mobile remote toggles Auto-Cycle ON
    mobileClient.sendJson({ type: "autocycle.toggle", enabled: true });
    const tvCycle = await tvClient.nextMessage();
    assert.deepEqual(tvCycle, { type: "autocycle.toggle", enabled: true });

    // Android publisher pushes live kernel telemetry
    mobileClient.sendJson({
      type: "kernel.telemetry",
      payload: { piumartaEpoch: 42, mountedVTablesCount: 54, eventNote: "Live Android push" },
    });
    const tvTelemetry = await tvClient.nextMessage();
    assert.equal(tvTelemetry.type, "kernel.telemetry");
    assert.equal(tvTelemetry.payload.piumartaEpoch, 42);
    assert.equal(tvTelemetry.payload.activeChannel, 5);

    // Multi-device epistemic federation delta relay
    mobileClient.sendJson({
      type: "federation.delta",
      delta: { schema: "aegis.federation.delta/v1", nodeId: "node-alpha", epoch: 42, slots: [] },
    });
    const tvFed = await tvClient.nextMessage();
    assert.equal(tvFed.type, "federation.delta");
    assert.equal(tvFed.delta.nodeId, "node-alpha");

    // Late-joining TV immediately receives cached epoch 42 + channel 5 + autoCycle=true
    const lateTv = await connectRawWs(port);
    lateTv.sendJson({ type: "hello", client: "late-tv", channel: 1 });
    const lateWelcome = await lateTv.nextMessage();
    assert.equal(lateWelcome.activeChannel, 5);
    assert.equal(lateWelcome.autoCycle, true);
    const lateReplay = await lateTv.nextMessage();
    assert.equal(lateReplay.payload.piumartaEpoch, 42);
    const lateCycle = await lateTv.nextMessage();
    assert.deepEqual(lateCycle, { type: "autocycle.toggle", enabled: true });

    tvClient.close();
    mobileClient.close();
    lateTv.close();
  } finally {
    await broker.stop();
  }
});

test("Broker enforces token auth and supports legacy Panasonic TV HTTP/XHR proxy", async () => {
  const broker = createTelemetryBroker({
    host: "127.0.0.1",
    port: 0,
    authToken: "secret-aegis-token",
    heartbeatIntervalMs: 0,
  });
  const { port } = await broker.start();

  try {
    // Reject unauthorized WebSocket upgrade
    await assert.rejects(() => connectRawWs(port, "/v1/telemetry"), /401 Unauthorized/);

    // Accept authorized WebSocket via query token
    const tv = await connectRawWs(port, "/v1/telemetry?token=secret-aegis-token");

    // Legacy Panasonic XHR POST pushes channel 7 with Bearer token -> TV receives WS broadcast
    const postRes = await fetch(`http://127.0.0.1:${port}/v1/telemetry`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: "Bearer secret-aegis-token",
      },
      body: JSON.stringify({ type: "channel.select", channel: 7 }),
    });
    assert.equal(postRes.status, 200);
    const tvMsg = await tv.nextMessage();
    assert.deepEqual(tvMsg, { type: "channel.select", channel: 7 });

    // Legacy Panasonic XHR GET retrieves cached snapshot with activeChannel=7
    const getRes = await fetch(`http://127.0.0.1:${port}/v1/telemetry?token=secret-aegis-token`);
    assert.equal(getRes.status, 200);
    const body = await getRes.json();
    assert.equal(body.type, "kernel.telemetry");
    assert.equal(body.payload.activeChannel, 7);

    // Health probe works without token and reports active state
    const healthRes = await fetch(`http://127.0.0.1:${port}/health`);
    assert.equal(healthRes.status, 200);
    const health = await healthRes.json();
    assert.equal(health.ok, true);
    assert.equal(health.authRequired, true);
    assert.equal(health.activeChannel, 7);

    tv.close();
  } finally {
    await broker.stop();
  }
});

test("Broker executes standalone kernel.command and relays live kernel.command/result with Android console", async () => {
  const broker = createTelemetryBroker({ host: "127.0.0.1", port: 0, heartbeatIntervalMs: 0 });
  const { port } = await broker.start();

  try {
    // 1. Standalone TV wallboard sends kernel.command with no Android host -> broker responds locally
    const tv = await connectRawWs(port);
    tv.sendJson({ type: "hello", client: "aegis-tv-wallboard", channel: 5 });
    await tv.nextMessage(); // welcome
    await tv.nextMessage(); // initial telemetry

    tv.sendJson({
      type: "kernel.command",
      commandId: "tv-cmd-1",
      action: "send",
      vt: "vtable_vt",
      selector: "#status",
    });
    const res1 = await tv.nextMessage();
    assert.equal(res1.type, "kernel.result");
    assert.equal(res1.commandId, "tv-cmd-1");
    assert.equal(res1.ok, true);
    assert.equal(res1.vtable, "vtable_vt");
    const tel1 = await tv.nextMessage();
    assert.equal(tel1.type, "kernel.telemetry");
    const vtNode = tel1.payload.vtableHierarchy.find((n) => n.name === "vtable_vt");
    assert.ok(vtNode.sendCount > 22, "sendCount should increment after kernel.command");

    // 2. When Android console attaches, kernel.command relays to Android and kernel.result returns to TV
    const android = await connectRawWs(port);
    android.sendJson({ type: "hello", client: "aegis-android-console", channel: 5 });
    await android.nextMessage(); // welcome
    await android.nextMessage(); // cached telemetry

    tv.sendJson({
      type: "kernel.command",
      commandId: "tv-cmd-2",
      action: "slot",
      vt: "ternary_vt",
      slotKey: "probe",
      slotValue: "green",
      ternaryState: "RESOLVED",
    });
    const relayedCmd = await android.nextMessage();
    assert.equal(relayedCmd.type, "kernel.command");
    assert.equal(relayedCmd.commandId, "tv-cmd-2");
    assert.equal(relayedCmd.vt, "ternary_vt");

    android.sendJson({
      type: "kernel.result",
      commandId: "tv-cmd-2",
      ok: true,
      output: "LIVE ANDROID: ternary_vt.probe = green (+1)",
      epoch: 99,
      vtable: "ternary_vt",
      action: "slot",
    });
    const tvRes2 = await tv.nextMessage();
    assert.equal(tvRes2.type, "kernel.result");
    assert.equal(tvRes2.commandId, "tv-cmd-2");
    assert.equal(tvRes2.epoch, 99);

    tv.close();
    android.close();
  } finally {
    await broker.stop();
  }
});

test("Broker supports unified.dispatch over HTTP and WebSocket EventBus frames", async () => {
  const broker = createTelemetryBroker({ host: "127.0.0.1", port: 0, heartbeatIntervalMs: 0 });
  const { port } = await broker.start();

  try {
    const httpRes = await fetch(`http://127.0.0.1:${port}/v1/unified/dispatch`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        module: "metacompiler",
        selector: "update_grammar",
        params: { receiver: "MetaCompiler_vt", id: "dsl-1" },
      }),
    });
    assert.equal(httpRes.status, 200);
    const body = await httpRes.json();
    assert.equal(body.ok, true);
    assert.equal(body.module, "metacompiler");

    const evtsRes = await fetch(`http://127.0.0.1:${port}/v1/unified/events`);
    const evtsJson = await evtsRes.json();
    assert.equal(evtsJson.ok, true);
    assert.ok(evtsJson.events.length >= 1);
  } finally {
    await broker.stop();
  }
});

test("Broker exposes unified cross-platform Tableau workbook over HTTP and WebSocket", async () => {
  const broker = createTelemetryBroker({ host: "127.0.0.1", port: 0, heartbeatIntervalMs: 0 });
  const { port } = await broker.start();

  try {
    const webRes = await fetch(`http://127.0.0.1:${port}/v1/tableau?platform=web`);
    assert.equal(webRes.status, 200);
    const webBody = await webRes.json();
    assert.equal(webBody.ok, true);
    assert.equal(webBody.workbook.targetPlatform, "web");
    assert.equal(webBody.workbook.activeSheet.dataSource, "kernel_vtables");
    assert.equal(webBody.workbook.workbookId, "aegis-unified-tableau");
    assert.ok(Array.isArray(webBody.workbook.sheets) && webBody.workbook.sheets.length >= 2);

    const iosRes = await fetch(`http://127.0.0.1:${port}/v1/tableau?platform=ios&dataSource=kernel_vtables`);
    const iosBody = await iosRes.json();
    assert.equal(iosBody.workbook.targetPlatform, "ios");
    assert.equal(iosBody.workbook.surfaceDescriptor.parityHash, webBody.workbook.surfaceDescriptor.parityHash);

    const client = await connectRawWs(port);
    client.sendJson({ type: "hello", client: "tableau-web-spa" });
    await client.nextMessage();
    await client.nextMessage();

    client.sendJson({
      type: "tableau.query",
      queryId: "viz-q-1",
      platform: "android",
      dataSource: "kernel_vtables",
      markType: "trend_line",
    });
    const vizRes = await client.nextMessage();
    assert.equal(vizRes.type, "tableau.result");
    assert.equal(vizRes.queryId, "viz-q-1");
    assert.equal(vizRes.workbook.targetPlatform, "android");
    assert.equal(vizRes.workbook.activeSheet.markType, "trend_line");
    client.close();
  } finally {
    await broker.stop();
  }
});

