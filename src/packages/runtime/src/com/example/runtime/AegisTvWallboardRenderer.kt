package com.example.runtime

data class TvChannelSummary(
    val channel: Int,
    val routeId: String,
    val title: String,
    val category: String,
    val summary: String,
)

data class TvKanbanSummary(
    val backlog: Int,
    val inProgress: Int,
    val review: Int,
    val done: Int,
)

data class TvVTableNode(
    val name: String,
    val parent: String,
    val vtPointer: String = "vtable_vt",
    val domain: String,
    val slotCount: Int,
    val methodCount: Int,
    val sendCount: Long = 0L,
    val epistemicSymbol: String = "1",
    val isBootstrapKnot: Boolean = false,
    val telemetryHint: String = "",
)

data class TvWallboardSnapshot(
    val projectName: String,
    val epoch0Hash: String,
    val epoch0ObjectCount: Int,
    val vts46To48Pass: Int,
    val vts46To48Total: Int,
    val vts01To45Pass: Int,
    val vts01To45Total: Int,
    val sovereignMountPath: String,
    val mountedVTablesCount: Int,
    val piumartaEpoch: Int,
    val monorepoPackages: List<String>,
    val activeChannel: Int,
    val activeSdlcPhase: String,
    val s3Mode: String,
    val s3BucketDisplay: String,
    val s3Region: String,
    val copilotRole: String,
    val copilotModel: String,
    val copilotThreads: Int,
    val kanban: TvKanbanSummary,
    val channels: List<TvChannelSummary>,
    val timestampIso: String,
    val federatedPeerCount: Int = 0,
    val hardwareAttestationBacking: String = "KS_TEE",
    val pendingBpmnApprovals: Int = 0,
    val vtableHierarchy: List<TvVTableNode> = emptyList(),
)

/**
 * Renders both JSON telemetry and a zero-dependency, ES5-safe 10-ft TV HTML wallboard
 * designed for Panasonic TV inbuilt web browsers (My Home Screen / legacy WebKit & Gecko).
 *
 * Initial values are server-side rendered directly into HTML so the wallboard renders
 * immediately even before JavaScript executes, with progressive ES5 enhancement for
 * live polling and remote-control channel switching.
 */
object AegisTvWallboardRenderer {

    fun escapeJson(raw: String): String = buildString(raw.length + 8) {
        for (ch in raw) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '<' -> append("\\u003c")
                '>' -> append("\\u003e")
                '&' -> append("\\u0026")
                else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
            }
        }
    }

    fun escapeHtml(raw: String): String = buildString(raw.length + 8) {
        for (ch in raw) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(ch)
            }
        }
    }

    fun renderJsonSnapshot(s: TvWallboardSnapshot): String = buildString {
        append("{")
        append("\"projectName\":\"").append(escapeJson(s.projectName)).append("\",")
        append("\"epoch0Hash\":\"").append(escapeJson(s.epoch0Hash)).append("\",")
        append("\"epoch0ObjectCount\":").append(s.epoch0ObjectCount).append(",")
        append("\"vts46To48Pass\":").append(s.vts46To48Pass).append(",")
        append("\"vts46To48Total\":").append(s.vts46To48Total).append(",")
        append("\"vts01To45Pass\":").append(s.vts01To45Pass).append(",")
        append("\"vts01To45Total\":").append(s.vts01To45Total).append(",")
        append("\"sovereignMountPath\":\"").append(escapeJson(s.sovereignMountPath)).append("\",")
        append("\"mountedVTablesCount\":").append(s.mountedVTablesCount).append(",")
        append("\"piumartaEpoch\":").append(s.piumartaEpoch).append(",")
        append("\"activeChannel\":").append(s.activeChannel).append(",")
        append("\"activeSdlcPhase\":\"").append(escapeJson(s.activeSdlcPhase)).append("\",")
        append("\"s3Mode\":\"").append(escapeJson(s.s3Mode)).append("\",")
        append("\"s3BucketDisplay\":\"").append(escapeJson(s.s3BucketDisplay)).append("\",")
        append("\"s3Region\":\"").append(escapeJson(s.s3Region)).append("\",")
        append("\"copilotRole\":\"").append(escapeJson(s.copilotRole)).append("\",")
        append("\"copilotModel\":\"").append(escapeJson(s.copilotModel)).append("\",")
        append("\"federatedPeerCount\":").append(s.federatedPeerCount).append(",")
        append("\"hardwareAttestationBacking\":\"").append(escapeJson(s.hardwareAttestationBacking)).append("\",")
        append("\"pendingBpmnApprovals\":").append(s.pendingBpmnApprovals).append(",")
        append("\"copilotThreads\":").append(s.copilotThreads).append(",")
        append("\"timestampIso\":\"").append(escapeJson(s.timestampIso)).append("\",")
        append("\"kanban\":{")
        append("\"backlog\":").append(s.kanban.backlog).append(",")
        append("\"inProgress\":").append(s.kanban.inProgress).append(",")
        append("\"review\":").append(s.kanban.review).append(",")
        append("\"done\":").append(s.kanban.done)
        append("},")
        append("\"monorepoPackages\":[")
        s.monorepoPackages.forEachIndexed { idx, pkg ->
            if (idx > 0) append(",")
            append("\"").append(escapeJson(pkg)).append("\"")
        }
        append("],")
        append("\"channels\":[")
        s.channels.forEachIndexed { idx, ch ->
            if (idx > 0) append(",")
            append("{")
            append("\"channel\":").append(ch.channel).append(",")
            append("\"routeId\":\"").append(escapeJson(ch.routeId)).append("\",")
            append("\"title\":\"").append(escapeJson(ch.title)).append("\",")
            append("\"category\":\"").append(escapeJson(ch.category)).append("\",")
            append("\"summary\":\"").append(escapeJson(ch.summary)).append("\"")
            append("}")
        }
        append("],")
        append("\"vtableHierarchy\":[")
        s.vtableHierarchy.forEachIndexed { idx, node ->
            if (idx > 0) append(",")
            append("{")
            append("\"name\":\"").append(escapeJson(node.name)).append("\",")
            append("\"parent\":\"").append(escapeJson(node.parent)).append("\",")
            append("\"vtPointer\":\"").append(escapeJson(node.vtPointer)).append("\",")
            append("\"domain\":\"").append(escapeJson(node.domain)).append("\",")
            append("\"slotCount\":").append(node.slotCount).append(",")
            append("\"methodCount\":").append(node.methodCount).append(",")
            append("\"sendCount\":").append(node.sendCount).append(",")
            append("\"epistemicSymbol\":\"").append(escapeJson(node.epistemicSymbol)).append("\",")
            append("\"isBootstrapKnot\":").append(node.isBootstrapKnot).append(",")
            append("\"telemetryHint\":\"").append(escapeJson(node.telemetryHint)).append("\"")
            append("}")
        }
        append("]")
        append("}")
    }

    /**
     * Generates a self-contained HTML5/ES5 page with zero external assets.
     * - When [livePollEnabled] is true, polls `/api/snapshot` every 3s via XMLHttpRequest
     *   and notifies `/api/channel?ch=N` on remote-control navigation.
     * - When [livePollEnabled] is false, operates 100% standalone using the embedded snapshot.
     */
    fun renderPanasonicHtml(
        snapshot: TvWallboardSnapshot,
        livePollEnabled: Boolean,
        remotePollUrl: String? = null,
    ): String {
        val embeddedJson = renderJsonSnapshot(snapshot)
        val hasRemotePoll = !remotePollUrl.isNullOrBlank()
        val modeLabel = when {
            livePollEnabled -> "LIVE LAN STREAM"
            hasRemotePoll -> "CLOUD S3 RELAY"
            else -> "STATIC S3 SNAPSHOT"
        }
        val liveFlag = if (livePollEnabled) "true" else "false"
        val remotePollLiteral = if (hasRemotePoll) "\"${escapeJson(remotePollUrl!!)}\"" else "null"
        val initialCh = snapshot.channels.firstOrNull { it.channel == snapshot.activeChannel }
            ?: snapshot.channels.firstOrNull()
            ?: TvChannelSummary(1, "copilot", "Aegis Studio", "Kernel", "Live Aegis Sovereign OS Telemetry")
        val initialChNum = initialCh.channel.toString().padStart(2, '0')
        val initialPkgsHtml = snapshot.monorepoPackages.joinToString("") { pkg ->
            "<span class=\"pkg-chip\">${escapeHtml(pkg)}</span>"
        }
        val initialStripHtml = snapshot.channels.joinToString("") { item ->
            val cls = if (item.channel == initialCh.channel) "ch-btn ch-btn-active" else "ch-btn"
            "<span class=\"$cls\" tabindex=\"0\" onclick=\"window.__aegisSelectChannel(${item.channel})\">" +
                "${item.channel.toString().padStart(2, '0')} ${escapeHtml(item.title)}</span>"
        }

        return """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>aegis · 10-ft TV Wallboard</title>
<style>
  html, body {
    margin: 0;
    padding: 0;
    width: 100%;
    min-height: 100%;
    background-color: #090d12;
    color: #f1f5f9;
    font-family: "DejaVu Sans", Arial, Helvetica, sans-serif;
    overflow-x: hidden;
    overflow-y: auto;
  }
  .tv-safe {
    box-sizing: border-box;
    padding: 20px 28px 230px 28px;
    width: 100%;
  }
  .mono {
    font-family: "DejaVu Sans Mono", "Courier New", Courier, monospace;
  }
  .header {
    background-color: #0e141d;
    border: 2px solid #233044;
    padding: 14px 18px;
    margin-bottom: 14px;
  }
  .header-row {
    width: 100%;
    border-collapse: collapse;
  }
  .brand {
    font-size: 24px;
    font-weight: bold;
    color: #38bdf8;
    letter-spacing: 1px;
  }
  .subtitle {
    font-size: 13px;
    color: #94a3b8;
    margin-top: 4px;
  }
  .badge {
    display: inline-block;
    padding: 5px 10px;
    border: 2px solid #34d399;
    color: #34d399;
    background-color: #06281e;
    font-size: 12px;
    font-weight: bold;
    margin: 3px 0 3px 6px;
  }
  .badge-cyan {
    border-color: #38bdf8;
    color: #38bdf8;
    background-color: #082032;
    cursor: pointer;
  }
  .badge-amber {
    border-color: #fbbf24;
    color: #fbbf24;
    background-color: #2c1d05;
  }
  .channel-bar {
    background-color: #0e141d;
    border: 2px solid #233044;
    padding: 10px 12px;
    margin-bottom: 14px;
  }
  .channel-strip {
    display: inline;
  }
  .nav-btn {
    display: inline-block;
    padding: 8px 12px;
    margin: 2px 6px 2px 0;
    border: 2px solid #38bdf8;
    background-color: #082032;
    color: #38bdf8;
    font-size: 13px;
    font-weight: bold;
    cursor: pointer;
  }
  .ch-btn {
    display: inline-block;
    padding: 8px 12px;
    margin: 2px 6px 2px 0;
    border: 2px solid #263449;
    background-color: #131b27;
    color: #cbd5e1;
    font-size: 13px;
    font-weight: bold;
    cursor: pointer;
    text-decoration: none;
  }
  .ch-btn-active {
    border-color: #38bdf8;
    background-color: #0e3a59;
    color: #ffffff;
  }
  .main-table {
    width: 100%;
    border-collapse: separate;
    border-spacing: 12px 0;
    margin-left: -12px;
    margin-right: -12px;
  }
  .panel {
    background-color: #111824;
    border: 2px solid #233044;
    padding: 16px 18px;
    vertical-align: top;
  }
  .panel-title {
    font-size: 14px;
    font-weight: bold;
    color: #38bdf8;
    text-transform: uppercase;
    letter-spacing: 1px;
    border-bottom: 1px solid #233044;
    padding-bottom: 6px;
    margin-bottom: 10px;
  }
  .hero-ch {
    font-size: 28px;
    font-weight: bold;
    color: #ffffff;
    margin-bottom: 6px;
  }
  .hero-cat {
    font-size: 14px;
    color: #38bdf8;
    margin-bottom: 12px;
  }
  .hero-desc {
    font-size: 17px;
    line-height: 1.45;
    color: #e2e8f0;
    margin-bottom: 16px;
  }
  .kv-table {
    width: 100%;
    border-collapse: collapse;
  }
  .kv-table td {
    padding: 6px 4px;
    border-bottom: 1px solid #1e293b;
    font-size: 14px;
  }
  .kv-key { color: #94a3b8; }
  .kv-val { color: #f8fafc; text-align: right; font-weight: bold; }
  .ok { color: #34d399; }
  .warn { color: #fbbf24; }
  .accent { color: #38bdf8; }
  .pkg-chip {
    display: inline-block;
    padding: 4px 8px;
    margin: 3px 5px 3px 0;
    border: 1px solid #2c3e58;
    background-color: #0b111a;
    color: #7dd3fc;
    font-size: 12px;
  }
  .vt-toolbar {
    margin: 8px 0 8px 0;
    line-height: 1.9;
  }
  .vt-chip {
    display: inline-block;
    padding: 4px 8px;
    margin: 2px 4px 2px 0;
    border: 1px solid #263449;
    background-color: #0b1220;
    color: #94a3b8;
    font-size: 11px;
    font-weight: bold;
    cursor: pointer;
  }
  .vt-chip-active {
    border-color: #38bdf8;
    background-color: #082f49;
    color: #ffffff;
  }
  .vt-ctrl {
    display: inline-block;
    padding: 4px 8px;
    margin: 2px 4px 2px 0;
    border: 1px solid #334155;
    background-color: #131c2b;
    color: #38bdf8;
    font-size: 11px;
    font-weight: bold;
    cursor: pointer;
  }
  .vt-svg-wrap {
    background-color: #070d16;
    border: 1px solid #233044;
    padding: 4px;
    overflow: hidden;
  }
  .vt-svg-wrap svg {
    display: block;
    width: 100%;
    height: auto;
  }
  .vt-detail-bar {
    margin-top: 8px;
    padding: 8px 10px;
    background-color: #0b1220;
    border: 1px solid #233044;
    font-size: 12px;
    color: #cbd5e1;
    line-height: 1.45;
  }
  .vt-trend-box {
    margin-top: 8px;
    padding: 8px 10px 6px 10px;
    background-color: #070d16;
    border: 1px solid #233044;
  }
  .vt-trend-hdr {
    font-size: 11px;
    font-weight: bold;
    color: #38bdf8;
    margin-bottom: 4px;
    overflow: hidden;
  }
  .vt-trend-stats {
    float: right;
    color: #94a3b8;
    font-weight: normal;
  }
  .vt-trend-chart svg {
    display: block;
    width: 100%;
    height: auto;
  }
  .ch-btn:focus, .nav-btn:focus, .k-btn:focus, .k-input:focus, .k-select:focus, .vt-chip:focus, .vt-ctrl:focus {
    outline: 3px solid #38bdf8;
    outline-offset: 2px;
  }
  .kernel-panel {
    margin-top: 12px;
    padding: 12px 14px;
    background-color: #0b1320;
    border: 2px solid #1e3a5f;
  }
  .k-row {
    margin-bottom: 8px;
    line-height: 2.1;
  }
  .k-label {
    display: inline-block;
    font-size: 11px;
    font-weight: bold;
    color: #94a3b8;
    text-transform: uppercase;
    margin-right: 6px;
  }
  .k-select, .k-input {
    background-color: #070d16;
    color: #f8fafc;
    border: 2px solid #2c4360;
    padding: 6px 8px;
    font-family: "DejaVu Sans Mono", "Courier New", Courier, monospace;
    font-size: 12px;
    margin-right: 6px;
  }
  .k-btn {
    display: inline-block;
    padding: 6px 11px;
    margin: 2px 5px 2px 0;
    border: 2px solid #38bdf8;
    background-color: #08263d;
    color: #e0f2fe;
    font-family: "DejaVu Sans Mono", "Courier New", Courier, monospace;
    font-size: 12px;
    font-weight: bold;
    cursor: pointer;
  }
  .k-btn-ok { border-color: #34d399; background-color: #063226; color: #a7f3d0; }
  .k-btn-warn { border-color: #fbbf24; background-color: #382506; color: #fde68a; }
  .k-btn-err { border-color: #f87171; background-color: #3f0e14; color: #fecaca; }
  .k-btn-muted { border-color: #64748b; background-color: #162030; color: #cbd5e1; }
  .k-log {
    margin-top: 8px;
    padding: 8px 10px;
    background-color: #050a12;
    border: 1px solid #1e293b;
    min-height: 64px;
    max-height: 150px;
    overflow-y: auto;
    font-size: 12px;
    line-height: 1.5;
    color: #cbd5e1;
  }
  .k-log-line { border-bottom: 1px solid #0f1b2d; padding: 3px 0; }
  .k-log-ok { color: #34d399; }
  .k-log-err { color: #f87171; }
  .qr-close {
    float: right;
    color: #94a3b8;
    cursor: pointer;
    font-weight: bold;
    padding: 0 4px;
  }
  .footer {
    position: fixed;
    left: 28px;
    right: 28px;
    bottom: 14px;
    z-index: 30;
    background-color: #0e141d;
    border: 2px solid #233044;
    padding: 9px 14px;
    font-size: 13px;
    color: #94a3b8;
  }
  .qr-dock {
    position: fixed;
    right: 28px;
    bottom: 64px;
    z-index: 40;
    width: 158px;
    background-color: #0e141d;
    border: 2px solid #38bdf8;
    padding: 10px 10px 8px 10px;
    text-align: center;
    box-shadow: 0 8px 24px rgba(0, 0, 0, 0.68);
  }
  .qr-title {
    font-size: 11px;
    font-weight: bold;
    color: #38bdf8;
    letter-spacing: 1px;
    text-transform: uppercase;
    margin-bottom: 6px;
  }
  .qr-frame {
    display: inline-block;
    background-color: #ffffff;
    padding: 4px;
    line-height: 0;
    border: 1px solid #38bdf8;
  }
  .qr-frame svg {
    display: block;
    width: 128px;
    height: 128px;
  }
  .qr-caption {
    font-size: 11px;
    color: #e2e8f0;
    margin-top: 6px;
    line-height: 1.3;
  }
  .qr-ws-hint {
    font-size: 9px;
    color: #7dd3fc;
    margin-top: 3px;
    word-break: break-all;
    line-height: 1.25;
  }
  .qr-link {
    text-decoration: none;
    color: inherit;
    display: block;
  }
  @media (max-width: 820px) {
    .tv-safe { padding: 12px 12px 96px 12px; }
    .main-table, .main-table tbody, .main-table tr, .main-table td {
      display: block;
      width: 100% !important;
      box-sizing: border-box;
      margin: 0;
    }
    .main-table td.panel { margin-bottom: 12px; }
    .nav-btn, .ch-btn { padding: 12px 14px; font-size: 14px; margin: 4px 6px 4px 0; }
    .qr-dock { display: none; }
    .footer { left: 10px; right: 10px; bottom: 8px; font-size: 11px; }
  }
</style>
<script type="text/javascript" src="/assets/d3.min.js" defer></script>
</head>
<body>
<div class="tv-safe">
  <div class="header">
    <table class="header-row">
      <tr>
        <td>
          <div class="brand mono">AEGIS · 10-FT TV WALLBOARD</div>
          <div class="subtitle mono" id="hdr-sub">M3&rarr;M0 &times; L1&rarr;L3 &times; T1&rarr;T3 &middot; @aegis/* Monorepo &middot; Panasonic TV Browser Edition</div>
        </td>
        <td style="text-align:right; vertical-align:middle;">
          <span class="badge mono" id="badge-mode">$modeLabel</span>
          <span class="badge badge-cyan mono" id="badge-kernel-toggle" tabindex="0" onclick="window.__aegisToggleKernelConsole()">KERNEL CONSOLE [K]</span>
          <span class="badge badge-cyan mono" id="badge-qr-toggle" tabindex="0" onclick="window.__aegisToggleQrDock()">QR: ON</span>
          <span class="badge badge-cyan mono" id="badge-cycle" tabindex="0" onclick="window.__aegisToggleAutoCycle()">AUTO-CYCLE: OFF</span>
          <span class="badge badge-amber mono" id="badge-clock">${escapeHtml(snapshot.timestampIso)}</span>
        </td>
      </tr>
    </table>
  </div>

  <div class="channel-bar mono">
    <span class="nav-btn" tabindex="0" onclick="window.__aegisStepChannel(-1)">&lt; PREV</span>
    <span class="nav-btn" tabindex="0" onclick="window.__aegisStepChannel(1)">NEXT &gt;</span>
    <span class="channel-strip" id="channel-strip">$initialStripHtml</span>
  </div>

  <table class="main-table">
    <tr>
      <td class="panel" style="width:57%;">
        <div class="panel-title mono">Active Channel Spotlight <span id="spot-cat" style="float:right; color:#94a3b8; font-weight:normal;">${escapeHtml(initialCh.category.uppercase())} &middot; route://${escapeHtml(initialCh.routeId)}</span></div>
        <div class="hero-ch" id="spot-title">CH $initialChNum &middot; ${escapeHtml(initialCh.title)}</div>
        <div class="hero-desc" id="spot-desc">${escapeHtml(initialCh.summary)}</div>

        <div id="kernel-console-panel" class="kernel-panel mono">
          <div class="panel-title mono" style="margin-bottom:8px;">Interactive Kernel Command Deck <span id="k-transport-pill" style="float:right; color:#34d399;">READY</span></div>
          <div class="k-row">
            <span class="k-label">1. VTable</span>
            <select id="k-vt-select" class="k-select" onchange="window.__aegisSelectVTable(this.value)"></select>
            <span class="k-btn k-btn-muted" tabindex="0" onclick="window.__aegisVTableCycle(-1)">&lt; VT</span>
            <span class="k-btn k-btn-muted" tabindex="0" onclick="window.__aegisVTableCycle(1)">VT &gt;</span>
          </div>
          <div class="k-row">
            <span class="k-label">2. Message</span>
            <span class="k-btn" tabindex="0" onclick="window.__aegisKernelSend('#status')">#status</span>
            <span class="k-btn" tabindex="0" onclick="window.__aegisKernelSend('#inspect')">#inspect</span>
            <span class="k-btn k-btn-ok" tabindex="0" onclick="window.__aegisKernelSend('#verify')">#verify</span>
            <span class="k-btn" tabindex="0" onclick="window.__aegisKernelSend('#ping')">#ping</span>
            <span class="k-btn k-btn-warn" tabindex="0" onclick="window.__aegisKernelSend('#evaluateTernary')">#evaluateTernary</span>
            <span class="k-btn k-btn-ok" tabindex="0" onclick="window.__aegisKernelAction('verify_all')">Verify 5-Knot</span>
            <span class="k-btn" tabindex="0" onclick="window.__aegisKernelAction('compile_image')">Compile Image</span>
          </div>
          <div class="k-row">
            <input id="k-sel-input" class="k-input" type="text" value="#lookup" placeholder="#selector" style="width:130px;">
            <input id="k-arg-input" class="k-input" type="text" value="" placeholder="optional arg" style="width:150px;">
            <span class="k-btn" tabindex="0" onclick="window.__aegisKernelCustomSend()">SEND</span>
          </div>
          <div class="k-row">
            <span class="k-label">3. Freddie Slot</span>
            <input id="k-slot-key" class="k-input" type="text" value="tv_probe" placeholder="slot key" style="width:105px;">
            <input id="k-slot-val" class="k-input" type="text" value="verified" placeholder="value" style="width:105px;">
            <span class="k-btn k-btn-ok" tabindex="0" onclick="window.__aegisKernelSetSlot('RESOLVED')">+1</span>
            <span class="k-btn k-btn-warn" tabindex="0" onclick="window.__aegisKernelSetSlot('UNBOUND')">0</span>
            <span class="k-btn k-btn-err" tabindex="0" onclick="window.__aegisKernelSetSlot('REJECTED')">-1</span>
            <span class="k-btn k-btn-muted" tabindex="0" onclick="window.__aegisKernelSetSlot('UNOBSERVED')">U</span>
          </div>
          <div class="k-log" id="kernel-log"><div class="k-log-line">Select a VTable and click any command above to interact directly with the Aegis kernel.</div></div>
        </div>

        <div id="kanban-section">
          <div class="panel-title mono" style="margin-top:14px;">Kanban &amp; Delivery Board</div>
          <table class="kv-table mono">
            <tr><td class="kv-key">Backlog</td><td class="kv-val" id="kb-backlog">${snapshot.kanban.backlog}</td></tr>
            <tr><td class="kv-key">In Progress (WIP &le; 3)</td><td class="kv-val accent" id="kb-progress">${snapshot.kanban.inProgress}</td></tr>
            <tr><td class="kv-key">Gate Review (WIP &le; 2)</td><td class="kv-val warn" id="kb-review">${snapshot.kanban.review}</td></tr>
            <tr><td class="kv-key">Done / Verified</td><td class="kv-val ok" id="kb-done">${snapshot.kanban.done}</td></tr>
          </table>
        </div>

        <div id="vtable-inspector-panel" style="display:none; margin-top:12px;">
          <div class="panel-title mono">VTable Inspector &middot; Piumarta Object Hierarchy <span id="vt-summary-pill" style="float:right; color:#a78bfa;"></span></div>
          <div class="vt-toolbar mono" id="vt-toolbar"></div>
          <div class="vt-svg-wrap" id="vtable-svg-wrap"></div>
          <div class="vt-detail-bar mono" id="vtable-detail-bar">Select any VTable node to inspect its delegation chain and send commands.</div>
          <div class="vt-trend-box">
            <div class="vt-trend-hdr mono">
              <span id="vt-trend-title">SendCount History &middot; vtable_vt</span>
              <span id="vt-trend-stats" class="vt-trend-stats"></span>
            </div>
            <div class="vt-trend-chart" id="vtable-trend-chart"></div>
          </div>
        </div>
      </td>

      <td class="panel" style="width:43%;">
        <div class="panel-title mono">Live Kernel &amp; Sovereign OS Telemetry</div>
        <table class="kv-table mono">
          <tr><td class="kv-key">Epoch 0 FNV1a-64</td><td class="kv-val accent" id="tel-hash">${escapeHtml(snapshot.epoch0Hash)} (${snapshot.epoch0ObjectCount} objs)</td></tr>
          <tr><td class="kv-key">VTS-46..48 Sealed</td><td class="kv-val ok" id="tel-vts46">${snapshot.vts46To48Pass}/${snapshot.vts46To48Total} PASS</td></tr>
          <tr><td class="kv-key">VTS-01..45 Sealed</td><td class="kv-val ok" id="tel-vts01">${snapshot.vts01To45Pass}/${snapshot.vts01To45Total} PASS</td></tr>
          <tr><td class="kv-key">Sovereign VFS Mount</td><td class="kv-val ok" id="tel-vfs">${escapeHtml(snapshot.sovereignMountPath)} (${snapshot.mountedVTablesCount} vts)</td></tr>
          <tr><td class="kv-key">Piumarta Kernel Epoch</td><td class="kv-val accent" id="tel-epoch">#${snapshot.piumartaEpoch}</td></tr>
          <tr><td class="kv-key">Active SDLC Phase</td><td class="kv-val warn" id="tel-sdlc">${escapeHtml(snapshot.activeSdlcPhase)}</td></tr>
          <tr><td class="kv-key">S3 Persistence</td><td class="kv-val accent" id="tel-s3">${escapeHtml(snapshot.s3BucketDisplay)} [${escapeHtml(snapshot.s3Region)}]</td></tr>
          <tr><td class="kv-key">Gemini Copilot</td><td class="kv-val" id="tel-copilot">${escapeHtml(snapshot.copilotRole)} &middot; ${escapeHtml(snapshot.copilotModel)} (${snapshot.copilotThreads} thr)</td></tr>
          <tr><td class="kv-key">Fleet &amp; Approvals</td><td class="kv-val ok" id="tel-fleet">${snapshot.federatedPeerCount} peers &middot; ${escapeHtml(snapshot.hardwareAttestationBacking)} &middot; ${snapshot.pendingBpmnApprovals} pending</td></tr>
        </table>

        <div class="panel-title mono" style="margin-top:14px;">12 Scoped @aegis/* Monorepo Packages</div>
        <div id="pkg-list" class="mono">$initialPkgsHtml</div>
      </td>
    </tr>
  </table>
</div>

<div class="qr-dock mono" id="qr-dock">
  <div class="qr-title">Mobile Remote <span class="qr-close" onclick="window.__aegisToggleQrDock()" title="Hide QR code">&times;</span></div>
  <a class="qr-link" id="qr-link" href="?ws=wss://your-internal-aegis-stream.com" target="_blank" rel="noopener noreferrer" title="Scan to open mobile controller for this TV wallboard">
    <div class="qr-frame" id="qr-svg-wrap" aria-label="QR code to open mobile remote control"></div>
    <div class="qr-caption">Scan to control TV</div>
    <div class="qr-ws-hint" id="qr-ws-hint">?ws=wss://your-internal-aegis-stream.com</div>
  </a>
</div>

<div class="footer mono">
  <span style="color:#38bdf8;font-weight:bold;">CONTROLS:</span>
  [1-9] Channel &nbsp;&bull;&nbsp;
  [&larr;/&rarr;] Prev/Next &nbsp;&bull;&nbsp;
  [K] Kernel Deck &nbsp;&bull;&nbsp;
  [V] Verify VT &nbsp;&bull;&nbsp;
  [Space] Auto-Cycle &nbsp;&bull;&nbsp;
  <span id="footer-status" style="color:#34d399;">Ready</span>
</div>

<script type="text/javascript">
(function () {
  var LIVE_POLL = $liveFlag;
  var REMOTE_POLL_URL = $remotePollLiteral;
  var snapshot = $embeddedJson;
  var activeChannel = snapshot.activeChannel || 1;
  var autoCycle = false;
  var cycleTimer = null;

  function byId(id) { return document.getElementById(id); }

  function pad2(n) { return n < 10 ? "0" + n : "" + n; }

  function escHtml(s) {
    var str = (s === null || typeof s === "undefined") ? "" : "" + s;
    return str
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  function setText(id, text) {
    var el = byId(id);
    if (!el) { return; }
    if (typeof el.textContent !== "undefined") {
      el.textContent = text;
    } else {
      el.innerText = text;
    }
  }

  function findChannel(chNum) {
    var list = snapshot.channels || [];
    for (var i = 0; i < list.length; i++) {
      if (list[i].channel === chNum) { return list[i]; }
    }
    return list.length > 0 ? list[0] : { channel: 1, routeId: "copilot", title: "Aegis", category: "Kernel", summary: "" };
  }

  function render() {
    try {
      var ch = findChannel(activeChannel);
      setText("spot-title", "CH " + pad2(ch.channel) + " · " + ch.title);
      setText("spot-cat", (ch.category || "").toUpperCase() + " · route://" + ch.routeId);
      setText("spot-desc", ch.summary || "");

      setText("tel-hash", snapshot.epoch0Hash + " (" + snapshot.epoch0ObjectCount + " objs)");
      setText("tel-vts46", snapshot.vts46To48Pass + "/" + snapshot.vts46To48Total + " PASS");
      setText("tel-vts01", snapshot.vts01To45Pass + "/" + snapshot.vts01To45Total + " PASS");
      setText("tel-vfs", snapshot.sovereignMountPath + " (" + snapshot.mountedVTablesCount + " vts)");
      setText("tel-epoch", "#" + (snapshot.piumartaEpoch || 1));
      setText("tel-sdlc", snapshot.activeSdlcPhase || "");
      setText("tel-s3", snapshot.s3BucketDisplay + " [" + snapshot.s3Region + "]");
      setText("tel-copilot", snapshot.copilotRole + " · " + snapshot.copilotModel + " (" + snapshot.copilotThreads + " thr)");
      var fp = (typeof snapshot.federatedPeerCount === "number") ? snapshot.federatedPeerCount : 0;
      var hw = snapshot.hardwareAttestationBacking || "KS_TEE";
      var pa = (typeof snapshot.pendingBpmnApprovals === "number") ? snapshot.pendingBpmnApprovals : 0;
      setText("tel-fleet", fp + " peers · " + hw + " · " + pa + " pending");

      if (snapshot.kanban) {
        setText("kb-backlog", "" + snapshot.kanban.backlog);
        setText("kb-progress", "" + snapshot.kanban.inProgress);
        setText("kb-review", "" + snapshot.kanban.review);
        setText("kb-done", "" + snapshot.kanban.done);
      }

      var kbSec = byId("kanban-section");
      var vtPanel = byId("vtable-inspector-panel");
      var kPanel = byId("kernel-console-panel");
      if (kbSec && vtPanel) {
        if (activeChannel === 5) {
          kbSec.style.display = "none";
          vtPanel.style.display = "block";
          renderVTableInspector();
        } else {
          kbSec.style.display = (activeChannel === 1 || activeChannel === 4) ? "block" : "none";
          vtPanel.style.display = "none";
        }
      }
      if (kPanel) {
        kPanel.style.display = (activeChannel === 5 || kernelConsolePinned) ? "block" : "none";
        syncKernelVTableSelect();
        setText("k-transport-pill", LIVE_POLL ? "LIVE LAN KERNEL" : "LOCAL TV SANDBOX");
      }

      setText("badge-clock", snapshot.timestampIso || "SYNCED");
      setText("badge-cycle", "AUTO-CYCLE: " + (autoCycle ? "ON (10s)" : "OFF"));
      setText("badge-kernel-toggle", (activeChannel === 5 || kernelConsolePinned) ? "KERNEL CONSOLE: ON" : "KERNEL CONSOLE [K]");
      setText("badge-qr-toggle", qrDockVisible ? "QR: ON" : "QR: OFF");

      var pkgs = snapshot.monorepoPackages || [];
      var pkgHtml = "";
      for (var p = 0; p < pkgs.length; p++) {
        pkgHtml += '<span class="pkg-chip">' + escHtml(pkgs[p]) + '</span>';
      }
      if (byId("pkg-list")) { byId("pkg-list").innerHTML = pkgHtml; }

      var channels = snapshot.channels || [];
      var stripHtml = "";
      for (var i = 0; i < channels.length; i++) {
        var item = channels[i];
        var cls = item.channel === activeChannel ? "ch-btn ch-btn-active" : "ch-btn";
        stripHtml += '<span class="' + cls + '" tabindex="0" onclick="window.__aegisSelectChannel(' + item.channel + ')">'
          + pad2(item.channel) + ' ' + escHtml(item.title) + '</span>';
      }
      if (byId("channel-strip")) { byId("channel-strip").innerHTML = stripHtml; }
    } catch (err) {
      setText("footer-status", "Render warning: " + (err && err.message ? err.message : err));
    }
  }

  /* ---- Interactive Kernel Console & Channel 5 VTable Inspector (ES5) ---- */
  var selectedVTableName = "vtable_vt";
  var vtableDomainFilter = "ALL";
  var vtableZoom = 1.0;
  var kernelConsolePinned = true;
  var qrDockVisible = true;
  var kernelLogEntries = [];

  function syncKernelVTableSelect() {
    var sel = byId("k-vt-select");
    if (!sel) { return; }
    var nodes = getVTableNodes();
    var html = "";
    for (var i = 0; i < nodes.length; i++) {
      var n = nodes[i];
      var sAttr = (n.name === selectedVTableName) ? ' selected="selected"' : "";
      html += '<option value="' + escHtml(n.name) + '"' + sAttr + '>' + escHtml(n.name) + ' (' + (n.sendCount || 0) + ' sends)</option>';
    }
    sel.innerHTML = html;
  }

  function appendKernelLog(ok, text) {
    var d = new Date();
    var clk = pad2(d.getHours()) + ":" + pad2(d.getMinutes()) + ":" + pad2(d.getSeconds());
    kernelLogEntries.unshift({ ok: ok, text: "[" + clk + "] " + text });
    if (kernelLogEntries.length > 10) { kernelLogEntries.pop(); }
    var box = byId("kernel-log");
    if (!box) { return; }
    var html = "";
    for (var i = 0; i < kernelLogEntries.length; i++) {
      var cls = kernelLogEntries[i].ok ? "k-log-line k-log-ok" : "k-log-line k-log-err";
      html += '<div class="' + cls + '">' + escHtml(kernelLogEntries[i].text) + '</div>';
    }
    box.innerHTML = html;
  }

  function runLocalSandboxKernelCommand(params) {
    var nodes = getVTableNodes();
    if (!snapshot.vtableHierarchy || !snapshot.vtableHierarchy.length) {
      snapshot.vtableHierarchy = nodes;
    }
    var target = null;
    for (var i = 0; i < snapshot.vtableHierarchy.length; i++) {
      if (snapshot.vtableHierarchy[i].name === params.vt) { target = snapshot.vtableHierarchy[i]; break; }
    }
    if (!target && snapshot.vtableHierarchy.length > 0) { target = snapshot.vtableHierarchy[0]; }
    snapshot.piumartaEpoch = (snapshot.piumartaEpoch || 1) + 1;
    var out = "";
    if (params.action === "slot" && target) {
      var symMap = { RESOLVED: "1", UNBOUND: "0", REJECTED: "-1", UNOBSERVED: "U" };
      var sym = symMap[params.ternaryState] || "1";
      target.epistemicSymbol = sym;
      target.slotCount = (target.slotCount || 1) + 1;
      target.sendCount = (target.sendCount || 0) + 1;
      target.telemetryHint = params.slotKey + "=" + params.slotValue;
      out = "[SANDBOX] " + target.name + "." + params.slotKey + " = " + params.slotValue + " (Freddie " + sym + ") · ep#" + snapshot.piumartaEpoch;
    } else if (params.action === "verify_all") {
      for (var k = 0; k < snapshot.vtableHierarchy.length; k++) {
        if (snapshot.vtableHierarchy[k].isBootstrapKnot) {
          snapshot.vtableHierarchy[k].sendCount = (snapshot.vtableHierarchy[k].sendCount || 0) + 1;
        }
      }
      out = "[SANDBOX] 5-point _vt knot VERIFIED (+1) · 0 host nulls · ep#" + snapshot.piumartaEpoch;
    } else if (params.action === "compile_image") {
      if (target) { target.sendCount = (target.sendCount || 0) + 1; }
      out = "[SANDBOX] s_compileToImage => stage1===stage2===stage3 (" + (snapshot.epoch0Hash || "fnv1a64") + ") · ep#" + snapshot.piumartaEpoch;
    } else if (target) {
      target.sendCount = (target.sendCount || 0) + 1;
      out = "[SANDBOX] " + target.name + " " + params.selector + (params.arg ? "(" + params.arg + ")" : "") + " => OK · sends=" + target.sendCount + " · Freddie=" + target.epistemicSymbol;
    }
    recordVTableSendHistory(snapshot);
    appendKernelLog(true, out);
    setText("footer-status", out);
    render();
  }

  function dispatchKernelCommand(params) {
    if (!LIVE_POLL) {
      runLocalSandboxKernelCommand(params);
      return;
    }
    try {
      var qs = "action=" + encodeURIComponent(params.action || "send")
        + "&vt=" + encodeURIComponent(params.vt || selectedVTableName)
        + "&selector=" + encodeURIComponent(params.selector || "#status");
      if (params.arg) { qs += "&arg=" + encodeURIComponent(params.arg); }
      if (params.slotKey) { qs += "&slotKey=" + encodeURIComponent(params.slotKey); }
      if (params.slotValue) { qs += "&slotValue=" + encodeURIComponent(params.slotValue); }
      if (params.ternaryState) { qs += "&ternaryState=" + encodeURIComponent(params.ternaryState); }
      var xhr = new XMLHttpRequest();
      xhr.open("GET", "/api/kernel?" + qs + "&t=" + new Date().getTime(), true);
      xhr.onreadystatechange = function () {
        if (xhr.readyState === 4) {
          if (xhr.status === 200) {
            try {
              var res = JSON.parse(xhr.responseText);
              if (res.snapshot) { snapshot = res.snapshot; }
              recordVTableSendHistory(snapshot);
              appendKernelLog(res.ok !== false, "[LIVE LAN] " + (res.output || "OK"));
              setText("footer-status", "LAN Kernel: " + (res.output || "OK"));
              render();
              return;
            } catch (e) {}
          }
          runLocalSandboxKernelCommand(params);
        }
      };
      xhr.send(null);
    } catch (e) {
      runLocalSandboxKernelCommand(params);
    }
  }

  window.__aegisKernelSend = function (selector, arg) {
    dispatchKernelCommand({ action: "send", vt: selectedVTableName, selector: selector || "#status", arg: arg || "" });
  };
  window.__aegisKernelAction = function (action) {
    dispatchKernelCommand({ action: action, vt: selectedVTableName, selector: action === "compile_image" ? "#s_compileToImage" : "#verify" });
  };
  window.__aegisKernelCustomSend = function () {
    var selEl = byId("k-sel-input");
    var argEl = byId("k-arg-input");
    var sel = (selEl && selEl.value) ? selEl.value : "#status";
    var arg = (argEl && argEl.value) ? argEl.value : "";
    if (sel.charAt(0) !== "#") { sel = "#" + sel; }
    dispatchKernelCommand({ action: "send", vt: selectedVTableName, selector: sel, arg: arg });
  };
  window.__aegisKernelSetSlot = function (tState) {
    var kEl = byId("k-slot-key");
    var vEl = byId("k-slot-val");
    dispatchKernelCommand({
      action: "slot",
      vt: selectedVTableName,
      slotKey: (kEl && kEl.value) ? kEl.value : "tv_probe",
      slotValue: (vEl && vEl.value) ? vEl.value : "verified",
      ternaryState: tState || "RESOLVED"
    });
  };
  window.__aegisToggleKernelConsole = function () {
    kernelConsolePinned = !kernelConsolePinned;
    render();
  };
  window.__aegisToggleQrDock = function () {
    qrDockVisible = !qrDockVisible;
    var dock = byId("qr-dock");
    if (dock) { dock.style.display = qrDockVisible ? "block" : "none"; }
    setText("badge-qr-toggle", qrDockVisible ? "QR: ON" : "QR: OFF");
  };

  function vtTrim(s, maxLen) {
    var str = (s === null || typeof s === "undefined") ? "" : "" + s;
    return str.length > maxLen ? (str.substring(0, maxLen - 1) + "..") : str;
  }

  function vtDynamicHint(name, fallbackHint) {
    var vtsPass = (snapshot.vts46To48Pass || 0) + (snapshot.vts01To45Pass || 0);
    var vtsTot = (snapshot.vts46To48Total || 43) + (snapshot.vts01To45Total || 41);
    if (name === "object_vt") { return (snapshot.epoch0ObjectCount || 21) + " epoch0 objs"; }
    if (name === "vtable_vt") { return "ep #" + (snapshot.piumartaEpoch || 1) + " · " + (snapshot.mountedVTablesCount || 52) + " vts"; }
    if (name === "ternary_vt") { return "Freddie 4-state"; }
    if (name === "ObjVfs_vt") { return vtTrim(snapshot.sovereignMountPath || "/obj/aegis", 16); }
    if (name === "SdlcKernel_vt") { return vtTrim(snapshot.activeSdlcPhase || "P2 · Gate 3", 16); }
    if (name === "CleanRoomIngest_vt") { return vtsPass + "/" + vtsTot + " VTS"; }
    if (name === "CasStorage_vt" || name === "S3Mirror_vt") { return vtTrim(snapshot.s3Region || "eu-north-1", 16); }
    if (name === "TorOnionV3_vt" || name === "Federation_vt") { return (snapshot.federatedPeerCount || 0) + " peers"; }
    if (name === "BpmnEngine_vt") { return (snapshot.pendingBpmnApprovals || 0) + " pending"; }
    if (name === "CopilotHub_vt") { return vtTrim((snapshot.copilotRole || "Arch") + " · " + (snapshot.copilotThreads || 0) + "t", 16); }
    if (name === "DmVerityUki_vt" || name === "AuthSeed_vt") { return vtTrim(snapshot.hardwareAttestationBacking || "KS_TEE", 16); }
    if (name === "KanbanBoard_vt" && snapshot.kanban) { return "WIP:" + snapshot.kanban.inProgress + " D:" + snapshot.kanban.done; }
    return vtTrim(fallbackHint || "", 16);
  }

  function vtDomainBucket(dom) {
    var d = (dom || "").toLowerCase();
    if (d === "bootstrap" || d === "epistemic") { return "KNOT"; }
    if (d === "kernel" || d === "compiler" || d === "cleanroom" || d === "appliance" || d === "runtime") { return "KERNEL"; }
    if (d === "storage" || d === "mesh" || d === "federation") { return "STORAGE"; }
    if (d === "workflow" || d === "sdlc" || d === "delivery" || d === "ai" || d === "governance") { return "WORKFLOW"; }
    if (d === "security" || d === "recovery" || d === "economics") { return "SECURITY"; }
    return "KERNEL";
  }

  function vtDomainColor(bucket) {
    if (bucket === "KNOT") { return "#a78bfa"; }
    if (bucket === "KERNEL") { return "#38bdf8"; }
    if (bucket === "STORAGE") { return "#34d399"; }
    if (bucket === "WORKFLOW") { return "#fbbf24"; }
    if (bucket === "SECURITY") { return "#f87171"; }
    return "#38bdf8";
  }

  function vtEpistemicMeta(sym) {
    var s = (sym || "1").toUpperCase();
    if (s === "-1" || s === "REJECTED") { return { label: "-1", color: "#f87171", bg: "#450a0a", title: "REJECTED (-1)" }; }
    if (s === "0" || s === "UNBOUND") { return { label: "0", color: "#fbbf24", bg: "#422006", title: "UNBOUND (0)" }; }
    if (s === "U" || s === "UNOBSERVED") { return { label: "U", color: "#94a3b8", bg: "#1e293b", title: "UNOBSERVED (U)" }; }
    return { label: "+1", color: "#34d399", bg: "#064e3b", title: "RESOLVED (+1)" };
  }

  function getVTableNodes() {
    if (snapshot.vtableHierarchy && snapshot.vtableHierarchy.length > 0) {
      return snapshot.vtableHierarchy;
    }
    return [
      { name: "object_vt", parent: "", vtPointer: "vtable_vt", domain: "Bootstrap", slotCount: 2, methodCount: 4, sendCount: 12, epistemicSymbol: "1", isBootstrapKnot: true, telemetryHint: "" },
      { name: "vtable_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Bootstrap", slotCount: 3, methodCount: 3, sendCount: 18, epistemicSymbol: "1", isBootstrapKnot: true, telemetryHint: "" },
      { name: "symbol_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Bootstrap", slotCount: 1, methodCount: 1, sendCount: 9, epistemicSymbol: "1", isBootstrapKnot: true, telemetryHint: "" },
      { name: "closure_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Bootstrap", slotCount: 1, methodCount: 1, sendCount: 5, epistemicSymbol: "1", isBootstrapKnot: true, telemetryHint: "" },
      { name: "ternary_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Epistemic", slotCount: 2, methodCount: 2, sendCount: 11, epistemicSymbol: "U", isBootstrapKnot: true, telemetryHint: "" },
      { name: "ObjVfs_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Kernel", slotCount: 3, methodCount: 2, sendCount: 8, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "" },
      { name: "SdlcKernel_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "SDLC", slotCount: 3, methodCount: 2, sendCount: 7, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "" },
      { name: "CasStorage_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Storage", slotCount: 2, methodCount: 2, sendCount: 6, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "" },
      { name: "TorOnionV3_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Mesh", slotCount: 2, methodCount: 1, sendCount: 4, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "" },
      { name: "DualWorkflow_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Workflow", slotCount: 2, methodCount: 2, sendCount: 5, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "" },
      { name: "LfsAppliance_vt", parent: "object_vt", vtPointer: "vtable_vt", domain: "Appliance", slotCount: 2, methodCount: 1, sendCount: 3, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "" },
      { name: "CleanRoomIngest_vt", parent: "ternary_vt", vtPointer: "vtable_vt", domain: "CleanRoom", slotCount: 2, methodCount: 1, sendCount: 6, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "" },
      { name: "KanbanBoard_vt", parent: "SdlcKernel_vt", vtPointer: "vtable_vt", domain: "Delivery", slotCount: 2, methodCount: 1, sendCount: 4, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "" },
      { name: "S3Mirror_vt", parent: "CasStorage_vt", vtPointer: "vtable_vt", domain: "Storage", slotCount: 2, methodCount: 1, sendCount: 5, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "" },
      { name: "Federation_vt", parent: "TorOnionV3_vt", vtPointer: "vtable_vt", domain: "Federation", slotCount: 2, methodCount: 1, sendCount: 3, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "" },
      { name: "BpmnEngine_vt", parent: "DualWorkflow_vt", vtPointer: "vtable_vt", domain: "Workflow", slotCount: 2, methodCount: 2, sendCount: 5, epistemicSymbol: "0", isBootstrapKnot: false, telemetryHint: "" },
      { name: "DmVerityUki_vt", parent: "LfsAppliance_vt", vtPointer: "vtable_vt", domain: "Security", slotCount: 2, methodCount: 1, sendCount: 4, epistemicSymbol: "1", isBootstrapKnot: false, telemetryHint: "" },
      { name: "CapGuard_vt", parent: "DmVerityUki_vt", vtPointer: "vtable_vt", domain: "Security", slotCount: 1, methodCount: 1, sendCount: 2, epistemicSymbol: "-1", isBootstrapKnot: false, telemetryHint: "ambient_root=off" }
    ];
  }

  function renderVTableInspector() {
    var allNodes = getVTableNodes();
    var byName = {};
    for (var i = 0; i < allNodes.length; i++) {
      byName[allNodes[i].name] = allNodes[i];
    }

    var visible = [];
    for (var j = 0; j < allNodes.length; j++) {
      var n = allNodes[j];
      var b = vtDomainBucket(n.domain);
      if (vtableDomainFilter === "ALL" || b === vtableDomainFilter || n.name === "object_vt" || n.name === "vtable_vt") {
        visible.push(n);
      }
    }
    if (visible.length === 0) { visible = allNodes; }

    var visMap = {};
    var hasSelected = false;
    for (var v = 0; v < visible.length; v++) {
      visMap[visible[v].name] = visible[v];
      if (visible[v].name === selectedVTableName) { hasSelected = true; }
    }
    if (!hasSelected && visible.length > 0) {
      selectedVTableName = visible[0].name;
    }

    var totalMounted = snapshot.mountedVTablesCount || allNodes.length;
    setText("vt-summary-pill", "EP #" + (snapshot.piumartaEpoch || 1) + " · " + visible.length + "/" + totalMounted + " VTS");

    var filters = [
      { id: "ALL", label: "ALL" },
      { id: "KNOT", label: "5-KNOT" },
      { id: "KERNEL", label: "KERNEL" },
      { id: "STORAGE", label: "STORAGE/MESH" },
      { id: "WORKFLOW", label: "WORKFLOW/AI" },
      { id: "SECURITY", label: "SECURITY" }
    ];
    var tbHtml = "";
    for (var f = 0; f < filters.length; f++) {
      var fCls = (filters[f].id === vtableDomainFilter) ? "vt-chip vt-chip-active" : "vt-chip";
      tbHtml += '<span class="' + fCls + '" onclick="window.__aegisVTableFilter(\'' + filters[f].id + '\')">' + filters[f].label + '</span>';
    }
    tbHtml += '<span class="vt-ctrl" onclick="window.__aegisVTableCycle(-1)">&lt; NODE</span>';
    tbHtml += '<span class="vt-ctrl" onclick="window.__aegisVTableCycle(1)">NODE &gt;</span>';
    tbHtml += '<span class="vt-ctrl" onclick="window.__aegisVTableZoom(-0.15)">-</span>';
    tbHtml += '<span class="vt-ctrl" onclick="window.__aegisVTableZoom(0)">FIT</span>';
    tbHtml += '<span class="vt-ctrl" onclick="window.__aegisVTableZoom(0.15)">+</span>';
    if (byId("vt-toolbar")) { byId("vt-toolbar").innerHTML = tbHtml; }

    // Compute ancestor highlight chain for selected node
    var chainMap = {};
    var chainList = [];
    var curName = selectedVTableName;
    var guard = 0;
    while (curName && byName[curName] && guard < 12) {
      chainMap[curName] = true;
      chainList.push(curName);
      curName = byName[curName].parent || "";
      guard++;
    }

    // Assign topological tier (0=root object_vt, 1=knot siblings, 2=primary domains, 3+=children)
    var tiers = [[], [], [], []];
    for (var t = 0; t < visible.length; t++) {
      var nd = visible[t];
      var tier = 2;
      if (nd.name === "object_vt" || !nd.parent) {
        tier = 0;
      } else if (nd.isBootstrapKnot) {
        tier = 1;
      } else if (nd.parent === "object_vt") {
        tier = 2;
      } else {
        tier = 3;
      }
      tiers[tier].push(nd);
    }

    var baseW = 760;
    var nodeW = 118;
    var nodeH = 48;
    var tierYs = [24, 114, 212, 310];
    var pos = {};

    for (var r = 0; r < tiers.length; r++) {
      var row = tiers[r];
      if (row.length === 0) { continue; }
      var gap = 10;
      var totalRowW = row.length * nodeW + (row.length - 1) * gap;
      var scaleW = totalRowW > (baseW - 24) ? (baseW - 24) / totalRowW : 1;
      var effW = Math.floor(nodeW * scaleW);
      var effGap = Math.max(6, Math.floor(gap * scaleW));
      var usedW = row.length * effW + (row.length - 1) * effGap;
      var startX = Math.floor((baseW - usedW) / 2);
      for (var c = 0; c < row.length; c++) {
        pos[row[c].name] = {
          x: startX + c * (effW + effGap),
          y: tierYs[r],
          w: effW,
          h: nodeH,
          cx: startX + c * (effW + effGap) + Math.floor(effW / 2),
          cy: tierYs[r] + Math.floor(nodeH / 2)
        };
      }
    }

    var baseH = 382;
    var vbW = Math.round(baseW / vtableZoom);
    var vbH = Math.round(baseH / vtableZoom);
    var vbX = Math.round((baseW - vbW) / 2);
    var vbY = Math.round((baseH - vbH) / 2);

    var svg = [];
    svg.push('<svg viewBox="' + vbX + ' ' + vbY + ' ' + vbW + ' ' + vbH + '" xmlns="http://www.w3.org/2000/svg" role="img" aria-label="Interactive Piumarta VTable Object Hierarchy">');
    svg.push('<defs>');
    svg.push('<marker id="vtArr" viewBox="0 0 8 8" refX="7" refY="4" markerWidth="6" markerHeight="6" orient="auto"><path d="M0,1 L7,4 L0,7 Z" fill="#334f6e"/></marker>');
    svg.push('<marker id="vtArrHi" viewBox="0 0 8 8" refX="7" refY="4" markerWidth="6" markerHeight="6" orient="auto"><path d="M0,1 L7,4 L0,7 Z" fill="#38bdf8"/></marker>');
    svg.push('<marker id="vtArrKnot" viewBox="0 0 8 8" refX="7" refY="4" markerWidth="6" markerHeight="6" orient="auto"><path d="M0,1 L7,4 L0,7 Z" fill="#a78bfa"/></marker>');
    svg.push('</defs>');

    // Subtle blueprint grid & tier labels
    for (var gx = 38; gx < baseW; gx += 38) {
      svg.push('<line x1="' + gx + '" y1="0" x2="' + gx + '" y2="' + baseH + '" stroke="#101b2c" stroke-width="1"/>');
    }
    var tierNames = ["M3 ROOT", "5-KNOT", "DOMAINS", "SUBSYSTEMS"];
    for (var tl = 0; tl < tierYs.length; tl++) {
      svg.push('<line x1="0" y1="' + (tierYs[tl] - 8) + '" x2="' + baseW + '" y2="' + (tierYs[tl] - 8) + '" stroke="#122033" stroke-width="1" stroke-dasharray="3,4"/>');
      svg.push('<text x="6" y="' + (tierYs[tl] + 6) + '" fill="#475569" font-size="8" font-family="DejaVu Sans Mono, monospace" font-weight="bold">' + tierNames[tl] + '</text>');
    }

    // Cyclic _vt self-loop on vtable_vt + meta-pointer from object_vt -> vtable_vt
    if (pos["vtable_vt"]) {
      var vp = pos["vtable_vt"];
      var loopPath = "M " + (vp.x + 8) + " " + vp.y + " C " + (vp.x - 36) + " " + (vp.y - 34) + ", " + (vp.x - 42) + " " + (vp.y + vp.h + 26) + ", " + (vp.x + 4) + " " + (vp.y + vp.h - 6);
      svg.push('<path d="' + loopPath + '" fill="none" stroke="#a78bfa" stroke-width="1.8" stroke-dasharray="4,2" marker-end="url(#vtArrKnot)"/>');
      svg.push('<text x="' + Math.max(4, vp.x - 54) + '" y="' + (vp.y + 22) + '" fill="#c4b5fd" font-size="8" font-family="DejaVu Sans Mono, monospace">_vt=self</text>');
      if (pos["object_vt"]) {
        var op = pos["object_vt"];
        svg.push('<path d="M ' + op.x + ' ' + op.cy + ' Q ' + (vp.cx - 48) + ' ' + (op.cy + 14) + ', ' + (vp.cx - 18) + ' ' + vp.y + '" fill="none" stroke="#7c3aed" stroke-width="1.3" stroke-dasharray="3,3" marker-end="url(#vtArrKnot)"/>');
      }
    }

    // Delegation inheritance edges (parent -> child)
    for (var e = 0; e < visible.length; e++) {
      var child = visible[e];
      if (!child.parent || !pos[child.name] || !pos[child.parent]) { continue; }
      var pBox = pos[child.parent];
      var cBox = pos[child.name];
      var isHi = !!(chainMap[child.name] && chainMap[child.parent]);
      var stroke = isHi ? "#38bdf8" : "#2b435e";
      var sw = isHi ? "2.2" : "1.2";
      var mk = isHi ? "url(#vtArrHi)" : "url(#vtArr)";
      var midY = Math.round((pBox.y + pBox.h + cBox.y) / 2);
      var pathD = "M " + pBox.cx + " " + (pBox.y + pBox.h) + " C " + pBox.cx + " " + midY + ", " + cBox.cx + " " + midY + ", " + cBox.cx + " " + (cBox.y - 2);
      svg.push('<path d="' + pathD + '" fill="none" stroke="' + stroke + '" stroke-width="' + sw + '" marker-end="' + mk + '"/>');
    }

    // Interactive VTable nodes
    for (var k = 0; k < visible.length; k++) {
      var node = visible[k];
      var box = pos[node.name];
      if (!box) { continue; }
      var isSel = (node.name === selectedVTableName);
      var isAncestor = !!chainMap[node.name];
      var bucket = vtDomainBucket(node.domain);
      var accent = vtDomainColor(bucket);
      var epi = vtEpistemicMeta(node.epistemicSymbol);
      var fill = isSel ? "#0f2e48" : (isAncestor ? "#0d1f35" : "#0b1322");
      var border = isSel ? "#38bdf8" : (isAncestor ? accent : "#24344c");
      var bw = isSel ? "2.2" : (node.isBootstrapKnot ? "1.6" : "1.1");
      var hint = vtDynamicHint(node.name, node.telemetryHint);
      var shortName = vtTrim(node.name, box.w < 96 ? 11 : 15);
      var safeNameAttr = escHtml(node.name).replace(/'/g, "\\'");

      svg.push('<g style="cursor:pointer;" onclick="window.__aegisSelectVTable(\'' + safeNameAttr + '\')">');
      svg.push('<rect x="' + box.x + '" y="' + box.y + '" width="' + box.w + '" height="' + box.h + '" rx="5" ry="5" fill="' + fill + '" stroke="' + border + '" stroke-width="' + bw + '"/>');
      svg.push('<rect x="' + box.x + '" y="' + box.y + '" width="4" height="' + box.h + '" rx="2" fill="' + accent + '"/>');
      // Epistemic pip
      svg.push('<rect x="' + (box.x + box.w - 22) + '" y="' + (box.y + 4) + '" width="18" height="12" rx="3" fill="' + epi.bg + '" stroke="' + epi.color + '" stroke-width="0.9"/>');
      svg.push('<text x="' + (box.x + box.w - 13) + '" y="' + (box.y + 13) + '" text-anchor="middle" fill="' + epi.color + '" font-size="8" font-family="DejaVu Sans Mono, monospace" font-weight="bold">' + escHtml(epi.label) + '</text>');
      // Node title
      svg.push('<text x="' + (box.x + 8) + '" y="' + (box.y + 16) + '" fill="' + (isSel ? "#ffffff" : "#e2e8f0") + '" font-size="9.5" font-family="DejaVu Sans Mono, monospace" font-weight="bold">' + escHtml(shortName) + '</text>');
      // Telemetry binding subtitle
      svg.push('<text x="' + (box.x + 8) + '" y="' + (box.y + 30) + '" fill="#7dd3fc" font-size="8" font-family="DejaVu Sans Mono, monospace">' + escHtml(vtTrim(hint, box.w < 96 ? 13 : 18)) + '</text>');
      // Slots / methods counter
      svg.push('<text x="' + (box.x + 8) + '" y="' + (box.y + 42) + '" fill="#94a3b8" font-size="7.5" font-family="DejaVu Sans Mono, monospace">' + (node.slotCount || 0) + 's · ' + (node.methodCount || 0) + 'm · ' + escHtml(vtTrim(node.domain, 8)) + '</text>');
      svg.push('</g>');
    }

    svg.push('</svg>');
    if (byId("vtable-svg-wrap")) { byId("vtable-svg-wrap").innerHTML = svg.join(""); }

    var selNode = byName[selectedVTableName] || visible[0];
    if (selNode && byId("vtable-detail-bar")) {
      var selEpi = vtEpistemicMeta(selNode.epistemicSymbol);
      var chainStr = chainList.join(" -> ") + " -> nil";
      var selHint = vtDynamicHint(selNode.name, selNode.telemetryHint);
      byId("vtable-detail-bar").innerHTML =
        '<span style="color:#38bdf8;font-weight:bold;">' + escHtml(selNode.name) + '</span>'
        + ' &nbsp;|&nbsp; <span style="color:#a78bfa;">_vt=' + escHtml(selNode.vtPointer || "vtable_vt") + '</span>'
        + ' &nbsp;|&nbsp; <span style="color:' + selEpi.color + ';">Freddie ' + escHtml(selEpi.title) + '</span>'
        + ' &nbsp;|&nbsp; ' + (selNode.slotCount || 0) + ' slots &middot; ' + (selNode.methodCount || 0) + ' methods &middot; ' + (selNode.sendCount || 0) + ' sends'
        + '<br><span style="color:#94a3b8;">Delegation:</span> ' + escHtml(chainStr)
        + ' &nbsp;|&nbsp; <span style="color:#34d399;">Telemetry:</span> ' + escHtml(selHint || selNode.domain);
      renderVTableSendTrend(selNode);
    }
  }

  /* ---- D3 v7 SendCount History Trend Chart (with ES5 offline fallback) ---- */
  var MAX_VT_HISTORY = 24;
  var vtableSendHistory = {};

  function recordVTableSendHistory(snap) {
    var nodes = getVTableNodes();
    var ep = (snap && typeof snap.piumartaEpoch === "number") ? snap.piumartaEpoch : (snapshot.piumartaEpoch || 1);
    var ts = (snap && snap.timestampIso) ? snap.timestampIso : "SYNC";
    for (var i = 0; i < nodes.length; i++) {
      var nd = nodes[i];
      var list = vtableSendHistory[nd.name];
      if (!list) {
        list = [];
        vtableSendHistory[nd.name] = list;
      }
      var sends = (typeof nd.sendCount === "number") ? nd.sendCount : 0;
      var prev = list.length > 0 ? list[list.length - 1] : null;
      if (prev && prev.epoch === ep && prev.sends === sends && list.length > 0) {
        continue;
      }
      var delta = prev ? (sends - prev.sends) : 0;
      list.push({ epoch: ep, ts: ts, sends: sends, delta: delta });
      if (list.length > MAX_VT_HISTORY) {
        list.shift();
      }
    }
  }

  function renderVTableSendTrend(selNode) {
    if (!selNode) {
      var all = getVTableNodes();
      for (var i = 0; i < all.length; i++) {
        if (all[i].name === selectedVTableName) { selNode = all[i]; break; }
      }
      if (!selNode && all.length > 0) { selNode = all[0]; }
    }
    if (!selNode) { return; }

    var container = byId("vtable-trend-chart");
    if (!container) { return; }

    var series = vtableSendHistory[selNode.name];
    if (!series || series.length === 0) {
      recordVTableSendHistory(snapshot);
      series = vtableSendHistory[selNode.name] || [{ epoch: snapshot.piumartaEpoch || 1, ts: snapshot.timestampIso || "INIT", sends: selNode.sendCount || 0, delta: 0 }];
    }

    var accent = vtDomainColor(vtDomainBucket(selNode.domain));
    var minS = series[0].sends;
    var maxS = series[0].sends;
    for (var m = 1; m < series.length; m++) {
      if (series[m].sends < minS) { minS = series[m].sends; }
      if (series[m].sends > maxS) { maxS = series[m].sends; }
    }
    var latest = series[series.length - 1];
    var deltaStr = (latest.delta >= 0 ? "+" : "") + latest.delta;
    var hasD3 = !!(window.d3 && typeof window.d3.select === "function" && typeof window.d3.scaleLinear === "function");

    setText("vt-trend-title", "SendCount History · " + selNode.name);
    setText(
      "vt-trend-stats",
      "now " + latest.sends + " (" + deltaStr + ") · range " + minS + ".." + maxS + " · " + series.length + " pts · " + (hasD3 ? "D3 v7" : "SVG")
    );

    var W = 760;
    var H = 136;
    var margin = { top: 14, right: 26, bottom: 24, left: 42 };
    var innerW = W - margin.left - margin.right;
    var innerH = H - margin.top - margin.bottom;
    var yLow = Math.max(0, minS - Math.max(2, Math.ceil((maxS - minS) * 0.15)));
    var yHigh = maxS + Math.max(2, Math.ceil((maxS - minS) * 0.2));
    if (yHigh <= yLow) { yHigh = yLow + 5; }

    if (hasD3) {
      var d3 = window.d3;
      d3.select(container).html("");
      var svgEl = d3.select(container)
        .append("svg")
        .attr("viewBox", "0 0 " + W + " " + H)
        .attr("role", "img")
        .attr("aria-label", "D3 sendCount history trend chart for " + selNode.name);

      var defs = svgEl.append("defs");
      var grad = defs.append("linearGradient")
        .attr("id", "vtTrendGrad")
        .attr("x1", "0%").attr("y1", "0%")
        .attr("x2", "0%").attr("y2", "100%");
      grad.append("stop").attr("offset", "0%").attr("stop-color", accent).attr("stop-opacity", 0.38);
      grad.append("stop").attr("offset", "100%").attr("stop-color", accent).attr("stop-opacity", 0.02);

      var g = svgEl.append("g")
        .attr("transform", "translate(" + margin.left + "," + margin.top + ")");

      var xDomainMax = series.length > 1 ? (series.length - 1) : 1;
      var xScale = d3.scaleLinear().domain([0, xDomainMax]).range([0, innerW]);
      var yScale = d3.scaleLinear().domain([yLow, yHigh]).nice(4).range([innerH, 0]);

      var gridAxis = d3.axisLeft(yScale).ticks(4).tickSize(-innerW).tickFormat("");
      var gridG = g.append("g").call(gridAxis);
      gridG.selectAll("line").attr("stroke", "#152336").attr("stroke-dasharray", "3,3");
      gridG.select(".domain").remove();

      var yAxisG = g.append("g").call(d3.axisLeft(yScale).ticks(4).tickFormat(d3.format("d")));
      yAxisG.selectAll("text").attr("fill", "#64748b").attr("font-size", "9px").attr("font-family", "DejaVu Sans Mono, monospace");
      yAxisG.selectAll("line").attr("stroke", "#233044");
      yAxisG.select(".domain").attr("stroke", "#233044");

      var tickCount = Math.min(series.length, 6);
      var xAxis = d3.axisBottom(xScale)
        .ticks(tickCount)
        .tickFormat(function (idx) {
          var ri = Math.round(idx);
          if (ri >= 0 && ri < series.length) { return "ep#" + series[ri].epoch; }
          return "";
        });
      var xAxisG = g.append("g")
        .attr("transform", "translate(0," + innerH + ")")
        .call(xAxis);
      xAxisG.selectAll("text").attr("fill", "#64748b").attr("font-size", "9px").attr("font-family", "DejaVu Sans Mono, monospace");
      xAxisG.selectAll("line").attr("stroke", "#233044");
      xAxisG.select(".domain").attr("stroke", "#233044");

      if (series.length > 1) {
        var areaGen = d3.area()
          .x(function (d, idx) { return xScale(idx); })
          .y0(innerH)
          .y1(function (d) { return yScale(d.sends); })
          .curve(d3.curveMonotoneX);

        var lineGen = d3.line()
          .x(function (d, idx) { return xScale(idx); })
          .y(function (d) { return yScale(d.sends); })
          .curve(d3.curveMonotoneX);

        g.append("path")
          .datum(series)
          .attr("fill", "url(#vtTrendGrad)")
          .attr("d", areaGen);

        g.append("path")
          .datum(series)
          .attr("fill", "none")
          .attr("stroke", accent)
          .attr("stroke-width", 2.2)
          .attr("d", lineGen);
      } else {
        var y0 = yScale(series[0].sends);
        g.append("line")
          .attr("x1", 0).attr("x2", innerW)
          .attr("y1", y0).attr("y2", y0)
          .attr("stroke", accent).attr("stroke-width", 1.4).attr("stroke-dasharray", "4,4");
        g.append("text")
          .attr("x", innerW - 4).attr("y", Math.max(10, y0 - 6))
          .attr("text-anchor", "end")
          .attr("fill", "#64748b")
          .attr("font-size", "9px")
          .attr("font-family", "DejaVu Sans Mono, monospace")
          .text("awaiting next telemetry tick...");
      }

      var pts = g.selectAll("circle.vt-pt")
        .data(series)
        .enter()
        .append("circle")
        .attr("class", "vt-pt")
        .attr("cx", function (d, idx) { return series.length === 1 ? 0 : xScale(idx); })
        .attr("cy", function (d) { return yScale(d.sends); })
        .attr("r", function (d, idx) { return idx === series.length - 1 ? 4.2 : 2.6; })
        .attr("fill", function (d, idx) { return idx === series.length - 1 ? "#ffffff" : accent; })
        .attr("stroke", accent)
        .attr("stroke-width", function (d, idx) { return idx === series.length - 1 ? 2 : 1; });

      pts.append("title").text(function (d) {
        var dl = (d.delta >= 0 ? "+" : "") + d.delta;
        return selNode.name + " · ep#" + d.epoch + " (" + d.ts + ") · " + d.sends + " sends (" + dl + ")";
      });

      var lastX = series.length === 1 ? 0 : xScale(series.length - 1);
      var lastY = yScale(latest.sends);
      g.append("circle")
        .attr("cx", lastX).attr("cy", lastY).attr("r", 8)
        .attr("fill", "none").attr("stroke", accent).attr("stroke-opacity", 0.45).attr("stroke-width", 1.4);
      g.append("text")
        .attr("x", Math.min(innerW - 2, lastX + (series.length === 1 ? 12 : -8)))
        .attr("y", Math.max(10, lastY - 8))
        .attr("text-anchor", series.length === 1 ? "start" : "end")
        .attr("fill", "#f8fafc")
        .attr("font-size", "10px")
        .attr("font-weight", "bold")
        .attr("font-family", "DejaVu Sans Mono, monospace")
        .text("" + latest.sends);
      return;
    }

    var fb = [];
    fb.push('<svg viewBox="0 0 ' + W + ' ' + H + '" xmlns="http://www.w3.org/2000/svg" role="img" aria-label="SendCount history trend chart">');
    fb.push('<line x1="' + margin.left + '" y1="' + (margin.top + innerH) + '" x2="' + (margin.left + innerW) + '" y2="' + (margin.top + innerH) + '" stroke="#233044" stroke-width="1"/>');
    fb.push('<line x1="' + margin.left + '" y1="' + margin.top + '" x2="' + margin.left + '" y2="' + (margin.top + innerH) + '" stroke="#233044" stroke-width="1"/>');
    var ptsStr = [];
    for (var s = 0; s < series.length; s++) {
      var sx = margin.left + (series.length > 1 ? Math.round((s / (series.length - 1)) * innerW) : 0);
      var sy = margin.top + Math.round((1 - (series[s].sends - yLow) / (yHigh - yLow)) * innerH);
      ptsStr.push(sx + "," + sy);
    }
    if (series.length > 1) {
      fb.push('<polyline fill="none" stroke="' + accent + '" stroke-width="2" points="' + ptsStr.join(" ") + '"/>');
    }
    for (var c = 0; c < series.length; c++) {
      var cx = margin.left + (series.length > 1 ? Math.round((c / (series.length - 1)) * innerW) : 0);
      var cy = margin.top + Math.round((1 - (series[c].sends - yLow) / (yHigh - yLow)) * innerH);
      fb.push('<circle cx="' + cx + '" cy="' + cy + '" r="' + (c === series.length - 1 ? 4 : 2.5) + '" fill="' + accent + '"/>');
    }
    fb.push('<text x="' + (margin.left - 4) + '" y="' + (margin.top + 8) + '" text-anchor="end" fill="#64748b" font-size="9" font-family="DejaVu Sans Mono, monospace">' + yHigh + '</text>');
    fb.push('<text x="' + (margin.left - 4) + '" y="' + (margin.top + innerH) + '" text-anchor="end" fill="#64748b" font-size="9" font-family="DejaVu Sans Mono, monospace">' + yLow + '</text>');
    fb.push('</svg>');
    container.innerHTML = fb.join("");
  }

  window.__aegisRenderVTableTrend = function () {
    if (activeChannel === 5) {
      renderVTableSendTrend(null);
    }
  };

  window.__aegisSelectVTable = function (name) {
    selectedVTableName = name;
    syncKernelVTableSelect();
    if (activeChannel === 5) { renderVTableInspector(); }
  };
  window.__aegisVTableFilter = function (dom) {
    vtableDomainFilter = dom;
    renderVTableInspector();
  };
  window.__aegisVTableZoom = function (delta) {
    if (delta === 0) { vtableZoom = 1.0; }
    else { vtableZoom = Math.max(0.75, Math.min(1.6, Math.round((vtableZoom + delta) * 100) / 100)); }
    renderVTableInspector();
  };
  window.__aegisVTableCycle = function (step) {
    var nodes = getVTableNodes();
    var vis = [];
    for (var i = 0; i < nodes.length; i++) {
      var b = vtDomainBucket(nodes[i].domain);
      if (vtableDomainFilter === "ALL" || b === vtableDomainFilter || nodes[i].name === "object_vt" || nodes[i].name === "vtable_vt") {
        vis.push(nodes[i]);
      }
    }
    if (vis.length === 0) { return; }
    var idx = 0;
    for (var j = 0; j < vis.length; j++) {
      if (vis[j].name === selectedVTableName) { idx = j; break; }
    }
    idx = (idx + step + vis.length) % vis.length;
    selectedVTableName = vis[idx].name;
    syncKernelVTableSelect();
    if (activeChannel === 5) { renderVTableInspector(); }
  };

  function pushChannelToServer(chNum) {
    if (!LIVE_POLL) { return; }
    try {
      var xhr = new XMLHttpRequest();
      xhr.open("GET", "/api/channel?ch=" + chNum, true);
      xhr.onreadystatechange = function () {
        if (xhr.readyState === 4 && xhr.status === 200) {
          try {
            snapshot = JSON.parse(xhr.responseText);
            recordVTableSendHistory(snapshot);
            render();
          } catch (e) {}
        }
      };
      xhr.send(null);
    } catch (e) {}
  }

  function selectChannel(chNum) {
    var total = (snapshot.channels && snapshot.channels.length) ? snapshot.channels.length : 9;
    if (chNum < 1) { chNum = total; }
    if (chNum > total) { chNum = 1; }
    activeChannel = chNum;
    render();
    pushChannelToServer(chNum);
  }
  window.__aegisSelectChannel = selectChannel;
  window.__aegisStepChannel = function (delta) { selectChannel(activeChannel + delta); };

  function toggleAutoCycle() {
    autoCycle = !autoCycle;
    if (cycleTimer) {
      clearInterval(cycleTimer);
      cycleTimer = null;
    }
    if (autoCycle) {
      cycleTimer = setInterval(function () {
        selectChannel(activeChannel + 1);
      }, 10000);
    }
    render();
  }
  window.__aegisToggleAutoCycle = toggleAutoCycle;

  function pollSnapshot() {
    if (!LIVE_POLL && !REMOTE_POLL_URL) { return; }
    try {
      var xhr = new XMLHttpRequest();
      var pollTarget = REMOTE_POLL_URL ? REMOTE_POLL_URL : ("/api/snapshot?t=" + new Date().getTime());
      xhr.open("GET", pollTarget, true);
      xhr.onreadystatechange = function () {
        if (xhr.readyState === 4) {
          if (xhr.status === 200) {
            try {
              var next = JSON.parse(xhr.responseText);
              snapshot = next;
              recordVTableSendHistory(snapshot);
              if (!autoCycle && next.activeChannel) {
                activeChannel = next.activeChannel;
              }
              var syncSrc = REMOTE_POLL_URL ? "Cloud S3 sync OK" : "Live LAN sync OK";
              setText("footer-status", syncSrc + " (" + (next.timestampIso || "") + ")");
              render();
            } catch (e) {}
          } else {
            setText("footer-status", REMOTE_POLL_URL ? "Waiting for S3 snapshot..." : "Waiting for phone LAN server...");
          }
        }
      };
      xhr.send(null);
    } catch (e) {}
  }

  function handleKey(ev) {
    var e = ev || window.event;
    var target = e.target || e.srcElement;
    var tag = target && target.tagName ? target.tagName.toUpperCase() : "";
    if (tag === "INPUT" || tag === "TEXTAREA" || tag === "SELECT") {
      if ((e.keyCode || e.which) === 13 && (target.id === "k-sel-input" || target.id === "k-arg-input")) {
        window.__aegisKernelCustomSend();
        if (e.preventDefault) { e.preventDefault(); }
        return false;
      }
      return true;
    }
    var code = e.keyCode || e.which;
    if (code === 37 || code === 219 || code === 33 || code === 428 || code === 403) {
      selectChannel(activeChannel - 1);
      if (e.preventDefault) { e.preventDefault(); }
      return false;
    } else if (code === 39 || code === 221 || code === 34 || code === 427 || code === 404) {
      selectChannel(activeChannel + 1);
      if (e.preventDefault) { e.preventDefault(); }
      return false;
    } else if (code === 32 || code === 405) {
      toggleAutoCycle();
      if (e.preventDefault) { e.preventDefault(); }
      return false;
    } else if (code === 75) {
      window.__aegisToggleKernelConsole();
      if (e.preventDefault) { e.preventDefault(); }
      return false;
    } else if (code === 86) {
      window.__aegisKernelSend("#verify");
      if (e.preventDefault) { e.preventDefault(); }
      return false;
    } else if (code === 38 && (activeChannel === 5 || kernelConsolePinned)) {
      window.__aegisVTableCycle(-1);
      if (e.preventDefault) { e.preventDefault(); }
      return false;
    } else if (code === 40 && (activeChannel === 5 || kernelConsolePinned)) {
      window.__aegisVTableCycle(1);
      if (e.preventDefault) { e.preventDefault(); }
      return false;
    } else if (code >= 49 && code <= 57) {
      selectChannel(code - 48);
      if (e.preventDefault) { e.preventDefault(); }
      return false;
    }
    return true;
  }

  if (document.addEventListener) {
    document.addEventListener("keydown", handleKey, false);
  } else {
    document.onkeydown = handleKey;
  }

  /* ---- Pure ES5 ISO/IEC 18004 QR Code Generator (Byte Mode, ECC L, V1..V10) ---- */
  var MOBILE_REMOTE_WS_ENDPOINT = "wss://your-internal-aegis-stream.com";
  var QR_GF_EXP = [];
  var QR_GF_LOG = [];
  (function () {
    var x = 1;
    for (var i = 0; i < 255; i++) {
      QR_GF_EXP[i] = x;
      QR_GF_LOG[x] = i;
      x = x * 2;
      if (x >= 256) { x = x ^ 0x11D; }
    }
    QR_GF_EXP[255] = 1;
  })();

  function qrGfMul(a, b) {
    if (a === 0 || b === 0) { return 0; }
    return QR_GF_EXP[(QR_GF_LOG[a] + QR_GF_LOG[b]) % 255];
  }

  function qrRsGenerator(ecLen) {
    var poly = [1];
    for (var i = 0; i < ecLen; i++) {
      var next = [];
      for (var k = 0; k < poly.length + 1; k++) { next[k] = 0; }
      var root = QR_GF_EXP[i];
      for (var j = 0; j < poly.length; j++) {
        next[j] = next[j] ^ poly[j];
        next[j + 1] = next[j + 1] ^ qrGfMul(poly[j], root);
      }
      poly = next;
    }
    return poly;
  }

  function qrRsCompute(data, ecLen) {
    var gen = qrRsGenerator(ecLen);
    var rem = [];
    for (var i = 0; i < ecLen; i++) { rem[i] = 0; }
    for (var d = 0; d < data.length; d++) {
      var factor = data[d] ^ rem[0];
      for (var k = 0; k < ecLen - 1; k++) { rem[k] = rem[k + 1]; }
      rem[ecLen - 1] = 0;
      for (var j = 0; j < ecLen; j++) {
        rem[j] = rem[j] ^ qrGfMul(gen[j + 1], factor);
      }
    }
    return rem;
  }

  var QR_V_SPECS = [
    [1, 19, 7, 1, 19, 0, 0, []],
    [2, 34, 10, 1, 34, 0, 0, [6, 18]],
    [3, 55, 15, 1, 55, 0, 0, [6, 22]],
    [4, 80, 20, 1, 80, 0, 0, [6, 26]],
    [5, 108, 26, 1, 108, 0, 0, [6, 30]],
    [6, 136, 18, 2, 68, 0, 0, [6, 34]],
    [7, 156, 20, 2, 78, 0, 0, [6, 22, 38]],
    [8, 194, 24, 2, 97, 0, 0, [6, 24, 42]],
    [9, 232, 30, 2, 116, 0, 0, [6, 26, 46]],
    [10, 274, 18, 2, 68, 2, 69, [6, 28, 50]]
  ];

  function qrUtf8Bytes(str) {
    var encoded = str;
    try { encoded = unescape(encodeURIComponent(str)); } catch (e) {}
    var out = [];
    for (var i = 0; i < encoded.length; i++) {
      out.push(encoded.charCodeAt(i) & 0xFF);
    }
    return out;
  }

  function qrDrawFormatBits(modules, isFunc, size, mask) {
    var data = (1 << 3) | mask;
    var rem = data;
    for (var i = 0; i < 10; i++) {
      rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
    }
    var bits = ((data << 10) | rem) ^ 0x5412;
    for (var b = 0; b <= 5; b++) {
      isFunc[b][8] = true;
      modules[b][8] = (bits >>> b) & 1;
    }
    isFunc[7][8] = true; modules[7][8] = (bits >>> 6) & 1;
    isFunc[8][8] = true; modules[8][8] = (bits >>> 7) & 1;
    isFunc[8][7] = true; modules[8][7] = (bits >>> 8) & 1;
    for (var c = 9; c < 15; c++) {
      isFunc[8][14 - c] = true;
      modules[8][14 - c] = (bits >>> c) & 1;
    }
    for (var k = 0; k < 8; k++) {
      isFunc[8][size - 1 - k] = true;
      modules[8][size - 1 - k] = (bits >>> k) & 1;
    }
    for (var m = 8; m < 15; m++) {
      isFunc[size - 15 + m][8] = true;
      modules[size - 15 + m][8] = (bits >>> m) & 1;
    }
    isFunc[size - 8][8] = true;
    modules[size - 8][8] = 1;
  }

  function qrMaskMatch(mask, r, c) {
    if (mask === 0) { return (r + c) % 2 === 0; }
    if (mask === 1) { return r % 2 === 0; }
    if (mask === 2) { return c % 3 === 0; }
    if (mask === 3) { return (r + c) % 3 === 0; }
    if (mask === 4) { return (Math.floor(r / 2) + Math.floor(c / 3)) % 2 === 0; }
    if (mask === 5) { return ((r * c) % 2) + ((r * c) % 3) === 0; }
    if (mask === 6) { return (((r * c) % 2) + ((r * c) % 3)) % 2 === 0; }
    return (((r + c) % 2) + ((r * c) % 3)) % 2 === 0;
  }

  function generateQrSvg(text) {
    var bytes = qrUtf8Bytes(text);
    var spec = null;
    for (var sIdx = 0; sIdx < QR_V_SPECS.length; sIdx++) {
      var cand = QR_V_SPECS[sIdx];
      var ccBitsCand = cand[0] <= 9 ? 8 : 16;
      var maxBytes = Math.floor((cand[1] * 8 - 4 - ccBitsCand) / 8);
      if (bytes.length <= maxBytes) { spec = cand; break; }
    }
    if (!spec) { spec = QR_V_SPECS[QR_V_SPECS.length - 1]; bytes = bytes.slice(0, 271); }

    var ver = spec[0], totalDataCw = spec[1], ecPerBlock = spec[2];
    var g1Blocks = spec[3], g1DataCw = spec[4], g2Blocks = spec[5], g2DataCw = spec[6];
    var alignCoords = spec[7], ccBits = ver <= 9 ? 8 : 16, size = 17 + ver * 4;

    var bits = [];
    function pushBits(val, len) {
      for (var i = len - 1; i >= 0; i--) { bits.push((val >>> i) & 1); }
    }
    pushBits(4, 4);
    pushBits(bytes.length, ccBits);
    for (var bi = 0; bi < bytes.length; bi++) { pushBits(bytes[bi], 8); }
    var term = Math.min(4, totalDataCw * 8 - bits.length);
    for (var ti = 0; ti < term; ti++) { bits.push(0); }
    while (bits.length % 8 !== 0) { bits.push(0); }

    var dataCw = [];
    for (var idx = 0; idx < bits.length; idx += 8) {
      var bVal = 0;
      for (var k = 0; k < 8; k++) { bVal = (bVal << 1) | bits[idx + k]; }
      dataCw.push(bVal);
    }
    var padToggle = 0;
    while (dataCw.length < totalDataCw) {
      dataCw.push(padToggle === 0 ? 0xEC : 0x11);
      padToggle = padToggle ^ 1;
    }

    var blocks = [], ecBlocks = [], offset = 0, bNum;
    for (bNum = 0; bNum < g1Blocks; bNum++) {
      var b1 = dataCw.slice(offset, offset + g1DataCw);
      offset += g1DataCw; blocks.push(b1); ecBlocks.push(qrRsCompute(b1, ecPerBlock));
    }
    for (bNum = 0; bNum < g2Blocks; bNum++) {
      var b2 = dataCw.slice(offset, offset + g2DataCw);
      offset += g2DataCw; blocks.push(b2); ecBlocks.push(qrRsCompute(b2, ecPerBlock));
    }

    var allCw = [], maxDataLen = Math.max(g1DataCw, g2DataCw);
    for (var di = 0; di < maxDataLen; di++) {
      for (bNum = 0; bNum < blocks.length; bNum++) {
        if (di < blocks[bNum].length) { allCw.push(blocks[bNum][di]); }
      }
    }
    for (var ei = 0; ei < ecPerBlock; ei++) {
      for (bNum = 0; bNum < ecBlocks.length; bNum++) { allCw.push(ecBlocks[bNum][ei]); }
    }

    var modules = [], isFunc = [], r, c;
    for (r = 0; r < size; r++) {
      modules[r] = []; isFunc[r] = [];
      for (c = 0; c < size; c++) { modules[r][c] = 0; isFunc[r][c] = false; }
    }
    var finders = [[0, 0], [0, size - 7], [size - 7, 0]];
    for (var f = 0; f < finders.length; f++) {
      var fr = finders[f][0], fc = finders[f][1];
      for (var dr = -1; dr <= 7; dr++) {
        for (var dc = -1; dc <= 7; dc++) {
          var rr = fr + dr, cc = fc + dc;
          if (rr >= 0 && rr < size && cc >= 0 && cc < size) {
            isFunc[rr][cc] = true;
            var dark = (dr >= 0 && dr <= 6 && dc >= 0 && dc <= 6) &&
              (dr === 0 || dr === 6 || dc === 0 || dc === 6 || (dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4));
            modules[rr][cc] = dark ? 1 : 0;
          }
        }
      }
    }
    for (var t = 8; t < size - 8; t++) {
      isFunc[6][t] = true; modules[6][t] = (t % 2 === 0) ? 1 : 0;
      isFunc[t][6] = true; modules[t][6] = (t % 2 === 0) ? 1 : 0;
    }
    if (alignCoords.length > 0) {
      var lastCoord = alignCoords[alignCoords.length - 1];
      for (var ar = 0; ar < alignCoords.length; ar++) {
        for (var ac = 0; ac < alignCoords.length; ac++) {
          var cr = alignCoords[ar], cc2 = alignCoords[ac];
          if ((cr === 6 && cc2 === 6) || (cr === 6 && cc2 === lastCoord) || (cr === lastCoord && cc2 === 6)) { continue; }
          for (var adr = -2; adr <= 2; adr++) {
            for (var adc = -2; adc <= 2; adc++) {
              isFunc[cr + adr][cc2 + adc] = true;
              modules[cr + adr][cc2 + adc] = (Math.max(Math.abs(adr), Math.abs(adc)) !== 1) ? 1 : 0;
            }
          }
        }
      }
    }
    if (ver >= 7) {
      var vRem = ver;
      for (var vi = 0; vi < 12; vi++) { vRem = (vRem << 1) ^ ((vRem >>> 11) * 0x1F25); }
      var vBits = (ver << 12) | vRem;
      for (var vk = 0; vk < 18; vk++) {
        var vb = (vBits >>> vk) & 1;
        var va = size - 11 + (vk % 3), vbPos = Math.floor(vk / 3);
        isFunc[vbPos][va] = true; modules[vbPos][va] = vb;
        isFunc[va][vbPos] = true; modules[va][vbPos] = vb;
      }
    }
    qrDrawFormatBits(modules, isFunc, size, 0);

    var bitIdx = 0, totalBits = allCw.length * 8, dir = -1, col = size - 1;
    while (col > 0) {
      if (col === 6) { col -= 1; }
      for (var step = 0; step < size; step++) {
        var row = dir === -1 ? (size - 1 - step) : step;
        for (var dx = 0; dx < 2; dx++) {
          var cx = col - dx;
          if (!isFunc[row][cx]) {
            var bitVal = 0;
            if (bitIdx < totalBits) {
              bitVal = (allCw[bitIdx >>> 3] >>> (7 - (bitIdx & 7))) & 1;
              bitIdx++;
            }
            modules[row][cx] = qrMaskMatch(0, row, cx) ? (bitVal ^ 1) : bitVal;
          }
        }
      }
      dir = -dir; col -= 2;
    }

    var quiet = 4, viewSize = size + quiet * 2, pathParts = [];
    for (r = 0; r < size; r++) {
      for (c = 0; c < size; c++) {
        if (modules[r][c]) { pathParts.push("M" + (c + quiet) + "," + (r + quiet) + "h1v1h-1z"); }
      }
    }
    return '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ' + viewSize + ' ' + viewSize + '" width="128" height="128" shape-rendering="crispEdges">'
      + '<rect width="' + viewSize + '" height="' + viewSize + '" fill="#ffffff"/>'
      + '<path fill="#090d12" d="' + pathParts.join("") + '"/>'
      + '</svg>';
  }

  function renderMobileRemoteQr() {
    var base = "";
    if (window.location && window.location.protocol && window.location.protocol.indexOf("http") === 0) {
      base = window.location.protocol + "//" + window.location.host + window.location.pathname;
    } else if (window.location && window.location.href) {
      base = window.location.href.split("?")[0].split("#")[0];
    } else {
      base = "https://aegis-wallboard.local/";
    }
    var remoteUrl = base + "?ws=" + MOBILE_REMOTE_WS_ENDPOINT;
    var wrap = byId("qr-svg-wrap");
    if (wrap) { wrap.innerHTML = generateQrSvg(remoteUrl); }
    var link = byId("qr-link");
    if (link) { link.href = remoteUrl; link.title = "Open mobile controller: " + remoteUrl; }
    setText("qr-ws-hint", "?ws=" + MOBILE_REMOTE_WS_ENDPOINT);
  }

  recordVTableSendHistory(snapshot);
  render();
  renderMobileRemoteQr();
  if (LIVE_POLL) {
    setInterval(pollSnapshot, 3000);
  } else if (REMOTE_POLL_URL) {
    setInterval(pollSnapshot, 10000);
  }
})();
</script>
</body>
</html>
"""
    }
}
