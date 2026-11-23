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
        val initialStripHtml = snapshot.channels.take(7).joinToString("") { item ->
            val cls = if (item.channel == initialCh.channel) "ch-btn ch-btn-active" else "ch-btn"
            "<span class=\"$cls\" onclick=\"window.__aegisSelectChannel(${item.channel})\">" +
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
          <span class="badge badge-cyan mono" id="badge-cycle" onclick="window.__aegisToggleAutoCycle()">AUTO-CYCLE: OFF</span>
          <span class="badge badge-amber mono" id="badge-clock">${escapeHtml(snapshot.timestampIso)}</span>
        </td>
      </tr>
    </table>
  </div>

  <div class="channel-bar mono">
    <span class="nav-btn" onclick="window.__aegisStepChannel(-1)">&lt; PREV</span>
    <span class="nav-btn" onclick="window.__aegisStepChannel(1)">NEXT &gt;</span>
    <span class="channel-strip" id="channel-strip">$initialStripHtml</span>
  </div>

  <table class="main-table">
    <tr>
      <td class="panel" style="width:55%;">
        <div class="panel-title mono">Active Channel Spotlight</div>
        <div class="hero-ch" id="spot-title">CH $initialChNum &middot; ${escapeHtml(initialCh.title)}</div>
        <div class="hero-cat mono" id="spot-cat">${escapeHtml(initialCh.category.uppercase())} &middot; route://${escapeHtml(initialCh.routeId)}</div>
        <div class="hero-desc" id="spot-desc">${escapeHtml(initialCh.summary)}</div>

        <div class="panel-title mono" style="margin-top:14px;">Kanban &amp; Delivery Board</div>
        <table class="kv-table mono">
          <tr><td class="kv-key">Backlog</td><td class="kv-val" id="kb-backlog">${snapshot.kanban.backlog}</td></tr>
          <tr><td class="kv-key">In Progress (WIP &le; 3)</td><td class="kv-val accent" id="kb-progress">${snapshot.kanban.inProgress}</td></tr>
          <tr><td class="kv-key">Gate Review (WIP &le; 2)</td><td class="kv-val warn" id="kb-review">${snapshot.kanban.review}</td></tr>
          <tr><td class="kv-key">Done / Verified</td><td class="kv-val ok" id="kb-done">${snapshot.kanban.done}</td></tr>
        </table>
      </td>

      <td class="panel" style="width:45%;">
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
        </table>

        <div class="panel-title mono" style="margin-top:14px;">12 Scoped @aegis/* Monorepo Packages</div>
        <div id="pkg-list" class="mono">$initialPkgsHtml</div>
      </td>
    </tr>
  </table>
</div>

<div class="qr-dock mono" id="qr-dock">
  <div class="qr-title">Mobile Remote</div>
  <a class="qr-link" id="qr-link" href="?ws=wss://your-internal-aegis-stream.com" target="_blank" rel="noopener noreferrer" title="Scan to open mobile controller for this TV wallboard">
    <div class="qr-frame" id="qr-svg-wrap" aria-label="QR code to open mobile remote control"></div>
    <div class="qr-caption">Scan to control TV</div>
    <div class="qr-ws-hint" id="qr-ws-hint">?ws=wss://your-internal-aegis-stream.com</div>
  </a>
</div>

<div class="footer mono">
  <span style="color:#38bdf8;font-weight:bold;">REMOTE / KEYBOARD:</span>
  [Left / Right / CH+-] Switch Channel &nbsp;&bull;&nbsp;
  [OK / Enter] Toggle Auto-Cycle (10s) &nbsp;&bull;&nbsp;
  [1-9] Direct Channel &nbsp;&bull;&nbsp;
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

      if (snapshot.kanban) {
        setText("kb-backlog", "" + snapshot.kanban.backlog);
        setText("kb-progress", "" + snapshot.kanban.inProgress);
        setText("kb-review", "" + snapshot.kanban.review);
        setText("kb-done", "" + snapshot.kanban.done);
      }

      setText("badge-clock", snapshot.timestampIso || "SYNCED");
      setText("badge-cycle", "AUTO-CYCLE: " + (autoCycle ? "ON (10s)" : "OFF"));

      var pkgs = snapshot.monorepoPackages || [];
      var pkgHtml = "";
      for (var p = 0; p < pkgs.length; p++) {
        pkgHtml += '<span class="pkg-chip">' + escHtml(pkgs[p]) + '</span>';
      }
      if (byId("pkg-list")) { byId("pkg-list").innerHTML = pkgHtml; }

      var channels = snapshot.channels || [];
      var windowStart = activeChannel - 2;
      if (windowStart < 1) { windowStart = 1; }
      var windowEnd = windowStart + 5;
      if (windowEnd > channels.length) {
        windowEnd = channels.length;
        windowStart = Math.max(1, windowEnd - 5);
      }
      var stripHtml = "";
      for (var i = 0; i < channels.length; i++) {
        var item = channels[i];
        if (item.channel >= windowStart && item.channel <= windowEnd) {
          var cls = item.channel === activeChannel ? "ch-btn ch-btn-active" : "ch-btn";
          stripHtml += '<span class="' + cls + '" onclick="window.__aegisSelectChannel(' + item.channel + ')">'
            + pad2(item.channel) + ' ' + escHtml(item.title) + '</span>';
        }
      }
      if (byId("channel-strip")) { byId("channel-strip").innerHTML = stripHtml; }
    } catch (err) {
      setText("footer-status", "Render warning: " + (err && err.message ? err.message : err));
    }
  }

  function pushChannelToServer(chNum) {
    if (!LIVE_POLL) { return; }
    try {
      var xhr = new XMLHttpRequest();
      xhr.open("GET", "/api/channel?ch=" + chNum, true);
      xhr.onreadystatechange = function () {
        if (xhr.readyState === 4 && xhr.status === 200) {
          try {
            snapshot = JSON.parse(xhr.responseText);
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
    var code = e.keyCode || e.which;
    if (code === 37 || code === 219 || code === 33 || code === 428 || code === 403) {
      selectChannel(activeChannel - 1);
      if (e.preventDefault) { e.preventDefault(); }
      return false;
    } else if (code === 39 || code === 221 || code === 34 || code === 427 || code === 404) {
      selectChannel(activeChannel + 1);
      if (e.preventDefault) { e.preventDefault(); }
      return false;
    } else if (code === 13 || code === 32 || code === 405) {
      toggleAutoCycle();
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
