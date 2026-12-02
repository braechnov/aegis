package com.example.studio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.runtime.TelemetryBrokerProtocol
import com.example.runtime.TelemetryBrokerState
import com.example.studio.persistence.PersistenceMode
import com.example.studio.viewmodel.StudioUiState
import com.example.studio.viewmodel.StudioViewModel
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.ConsoleCyan
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PanelBg
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.SurfaceBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.ThingNextStudioTheme
import com.example.ui.theme.VTableCyan

/**
 * Embeddable Gemini Copilot pane hosted directly inside the main Aegis UI
 * (either full-pane in the Copilot workspace or docked side-by-side on wide displays).
 */
@Composable
fun EmbeddedCopilotPane(
    state: StudioUiState,
    viewModel: StudioViewModel,
    showDockedHeader: Boolean = false,
    onCloseDock: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    ThingNextStudioTheme(isTvMode = false) {
        Box(
            modifier = modifier
                .background(CanvasBg)
                .imePadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (showDockedHeader) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceBg)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = VTableCyan,
                                modifier = Modifier.size(18.dp),
                            )
                            Column {
                                Text(
                                    text = "Gemini Copilot Dock",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${state.selectedRole.label} · ${state.selectedModel.displayName} · 8 tools",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(
                            onClick = onCloseDock,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("copilot_dock_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close_copilot_dock),
                                tint = TextPrimary,
                            )
                        }
                    }
                    HorizontalDivider(color = BorderSlate)
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    SelfHostedCopilotView(state = state, viewModel = viewModel)
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

/**
 * Embeddable Aegis Studio pane hosting all 9 consolidated operational hubs across 4 pillars
 * directly inside the main Aegis UI without a duplicate outer scaffold or drawer.
 */
@Composable
fun EmbeddedStudioPane(
    state: StudioUiState,
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val s3Color = when (state.persistenceStatus.mode) {
        PersistenceMode.S3_WRITE_THROUGH -> SlotEmerald
        PersistenceMode.LOCAL_FALLBACK_UNCONFIGURED -> AmberWarn
        PersistenceMode.S3_DEGRADED_LOCAL_FALLBACK -> CoralDanger
    }

    ThingNextStudioTheme(isTvMode = false) {
        Box(
            modifier = modifier
                .background(CanvasBg)
                .imePadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Studio inline control strip: category strip + module chips + ADR Export + TV Browser + 10-ft TV
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceBg)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StudioCategory.entries.forEach { category ->
                                val selected = state.activeView.category == category
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) VTableCyan.copy(alpha = 0.18f) else PanelBg)
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) VTableCyan else BorderSlate,
                                            shape = RoundedCornerShape(6.dp),
                                        )
                                        .clickable {
                                            val firstInCat = StudioView.entries.first { it.category == category }
                                            viewModel.selectView(firstInCat)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("studio_cat_${category.name.lowercase()}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = category.label,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) VTableCyan else TextMuted,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { viewModel.selectView(StudioView.STORAGE_MESH, subTabIndex = 0) }
                                .defaultMinSize(minHeight = 48.dp)
                                .padding(horizontal = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            StatusPill(
                                text = if (state.persistenceStatus.credentialsConfigured) "S3 ON" else "S3 CFG",
                                color = s3Color,
                            )
                        }

                        IconButton(
                            onClick = { viewModel.setTvBroadcastModalVisible(true) },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("studio_tv_broadcast_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cast,
                                contentDescription = stringResource(R.string.cd_tv_broadcast_modal),
                                tint = if (state.tvServerStatus.isRunning) SlotEmerald else VTableCyan,
                            )
                        }

                        IconButton(
                            onClick = { viewModel.setAdrExportModalVisible(true) },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("studio_inline_export_adr_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = stringResource(R.string.cd_export_adr),
                                tint = VTableCyan,
                            )
                        }

                        OutlinedButton(
                            onClick = { viewModel.toggleTvMode() },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("studio_inline_tv_toggle_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            border = BorderStroke(1.dp, VTableCyan.copy(alpha = 0.6f)),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tv,
                                contentDescription = stringResource(R.string.cd_toggle_tv_mode),
                                tint = VTableCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("TV", color = VTableCyan, fontSize = 11.sp)
                        }
                    }

                    // Module strip for the active category
                    val categoryViews = StudioView.entries.filter { it.category == state.activeView.category }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        categoryViews.forEach { view ->
                            val selected = view == state.activeView
                            Row(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selected) VTableCyan.copy(alpha = 0.22f) else CanvasDeep)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) VTableCyan else BorderSlate,
                                        shape = RoundedCornerShape(6.dp),
                                    )
                                    .clickable { viewModel.selectView(view) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("studio_mod_${view.routeId}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = view.icon,
                                    contentDescription = null,
                                    tint = if (selected) VTableCyan else TextMuted,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "${view.channel.toString().padStart(2, '0')} · ${view.title}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) TextPrimary else TextMuted,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = BorderSlate)

                // Active Studio module body (non-scrolling Box so LazyColumn screens work cleanly)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    ActiveStudioViewContent(state = state, viewModel = viewModel)
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter),
            )

            if (state.showAdrExportModal) {
                AdrExportModal(
                    markdown = viewModel.exportAdrBundleMarkdown(),
                    onDismiss = { viewModel.setAdrExportModalVisible(false) },
                    onPinToS3 = { md ->
                        viewModel.pinCasObjectToS3("adr-lld-authoritative-bundle", md)
                    },
                )
            }
        }
    }
}

/**
 * Panasonic Smart TV Web Browser Broadcast & Static S3 HTML Publisher modal
 * (implements Option 2: Live LAN HTTP Server & Option 3: Static S3 HTML).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TvBroadcastControlDialog(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val hostView = LocalView.current
    val srv = state.tvServerStatus
    val primaryUrl = srv.lanUrls.firstOrNull() ?: "http://127.0.0.1:${srv.port}/tv"
    var copiedUrl by remember { mutableStateOf(false) }
    var copiedPresigned by remember { mutableStateOf(false) }
    var copiedHtml by remember { mutableStateOf(false) }
    var showLivePreview by remember { mutableStateOf(false) }

    DisposableEffect(srv.isRunning) {
        val prev = hostView.keepScreenOn
        if (srv.isRunning) hostView.keepScreenOn = true
        onDispose { hostView.keepScreenOn = prev }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            shape = RoundedCornerShape(14.dp),
            color = PanelElevated,
            border = BorderStroke(1.dp, VTableCyan.copy(alpha = 0.55f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TV Interface & Panasonic Browser Hub",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "GitHub Pages (Hosted) · 10-ft TV Console · LAN Server · S3 HTTPS",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("tv_hub_close_button"),
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close_modal),
                            tint = TextPrimary,
                        )
                    }
                }

                // Recommended: GitHub Pages Hosted Wallboard (docs/index.html + .github/workflows/deploy-tv-pages.yml)
                run {
                    var copiedGhUrl by remember { mutableStateOf(false) }
                    val owner = state.githubPagesOwner.ifBlank { "<your-github-username>" }
                    val repo = state.githubPagesRepo.ifBlank { "aegis" }
                    val ghPagesUrl = "https://$owner.github.io/$repo/"
                    StudioCard(accentColor = SlotEmerald.copy(alpha = 0.65f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "GitHub Pages · Hosted Panasonic TV URL",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            StatusPill("RECOMMENDED", SlotEmerald)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Serves docs/index.html + docs/snapshot.json directly from branch main /docs (no GitHub Actions workflow needed). Push to GitHub (or Export ZIP & upload docs/), enable Settings -> Pages -> Branch: main /docs, then open this short HTTPS URL on your Panasonic TV:",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = state.githubPagesOwner,
                                onValueChange = { viewModel.updateGitHubPagesConfig(it, state.githubPagesRepo) },
                                label = { Text("GitHub Username", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tv_gh_owner_input"),
                            )
                            OutlinedTextField(
                                value = state.githubPagesRepo,
                                onValueChange = { viewModel.updateGitHubPagesConfig(state.githubPagesOwner, it) },
                                label = { Text("Repo Name", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tv_gh_repo_input"),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(CanvasDeep)
                                .border(1.dp, SlotEmerald.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .padding(10.dp),
                        ) {
                            Text(
                                text = ghPagesUrl,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlotEmerald,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    clipboard.setText(AnnotatedString(ghPagesUrl))
                                    copiedGhUrl = true
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("tv_copy_gh_pages_url_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = SlotEmerald, contentColor = CanvasDeep),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (copiedGhUrl) "Copied GitHub Pages URL!" else "Copy GitHub Pages URL")
                            }
                        }
                    }
                }

                // Live WebSocket Telemetry Broker (@aegis/telemetry-broker)
                run {
                    val broker = state.telemetryBrokerStatus
                    val isBrokerActive = broker.state == TelemetryBrokerState.CONNECTED ||
                        broker.state == TelemetryBrokerState.CONNECTING ||
                        broker.state == TelemetryBrokerState.RECONNECTING
                    val brokerColor = when (broker.state) {
                        TelemetryBrokerState.CONNECTED -> SlotEmerald
                        TelemetryBrokerState.RECONNECTING -> AmberWarn
                        TelemetryBrokerState.CONNECTING -> VTableCyan
                        TelemetryBrokerState.ERROR -> CoralDanger
                        TelemetryBrokerState.DISCONNECTED -> TextMuted
                    }
                    var copiedBrokerTvUrl by remember { mutableStateOf(false) }
                    val owner = state.githubPagesOwner.ifBlank { "<your-github-username>" }
                    val repo = state.githubPagesRepo.ifBlank { "aegis" }
                    val normalizedWs = TelemetryBrokerProtocol.normalizeBrokerUrl(state.telemetryBrokerUrl)
                    val tvWsUrl = "https://$owner.github.io/$repo/?ws=$normalizedWs"

                    StudioCard(accentColor = brokerColor.copy(alpha = 0.65f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Live WebSocket Telemetry Broker (@aegis/telemetry-broker)",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            StatusPill(broker.state.label.uppercase(), brokerColor)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Streams real-time kernel telemetry & bidirectional remote channel switches between this Android console, docs/index.html, and QR-paired mobile remotes (deployable from infra/telemetry-broker).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = state.telemetryBrokerUrl,
                            onValueChange = { viewModel.updateTelemetryBrokerConfig(it, state.telemetryBrokerToken) },
                            label = { Text("Broker WebSocket URL (ws:// or wss://)", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tv_ws_broker_url_input"),
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = state.telemetryBrokerToken,
                            onValueChange = { viewModel.updateTelemetryBrokerConfig(state.telemetryBrokerUrl, it) },
                            label = { Text("Optional Bearer Token (AEGIS_BROKER_TOKEN)", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tv_ws_broker_token_input"),
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { viewModel.toggleTelemetryBrokerConnection() },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("tv_ws_broker_connect_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isBrokerActive) CoralDanger else VTableCyan,
                                    contentColor = CanvasDeep,
                                ),
                            ) {
                                Text(if (isBrokerActive) "Disconnect Broker" else "Connect Broker")
                            }
                            OutlinedButton(
                                onClick = { viewModel.pushTelemetrySnapshotToBroker() },
                                enabled = broker.state == TelemetryBrokerState.CONNECTED,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("tv_ws_broker_push_button"),
                            ) {
                                Text("Push Live Frame")
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(tvWsUrl))
                                    copiedBrokerTvUrl = true
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("tv_ws_broker_copy_url_button"),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (copiedBrokerTvUrl) "Copied!" else "Copy ?ws= TV URL")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "TX: ${broker.framesSent} · RX: ${broker.framesReceived} · Sync: ${broker.lastSyncedAt} · ${broker.lastEvent}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = if (broker.lastError != null) CoralDanger else TextMuted,
                        )
                    }
                }

                // Option 1: On-Device 10-ft TV Console Mode
                StudioCard(accentColor = if (state.isTvMode) SlotEmerald else VTableCyan.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Option 1 · On-Device 10-ft TV Console",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Full-screen overscan-safe 9-channel Studio console (1-to-1 with TV remote keys 1–9), D-Pad, Prev/Next, and Exit TV controls.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onDismiss()
                                viewModel.toggleTvMode()
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("tv_hub_toggle_10ft_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isTvMode) CoralDanger else VTableCyan,
                                contentColor = CanvasDeep,
                            ),
                        ) {
                            Icon(Icons.Rounded.Tv, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.isTvMode) "Exit 10-ft TV" else "Open 10-ft TV")
                        }
                    }
                }

                // Option 2: Live Embedded LAN HTTP Server
                StudioCard(accentColor = if (srv.isRunning) SlotEmerald else VTableCyan.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Option 2 · Live LAN TV Server (Panasonic Browser)",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        StatusPill(
                            text = if (srv.isRunning) "LIVE :${srv.port}" else "STOPPED",
                            color = if (srv.isRunning) SlotEmerald else AmberWarn,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Serves a server-rendered zero-CDN ES5 wallboard over your home Wi-Fi for Panasonic My Home Screen browsers. Polls /api/snapshot every 3s and syncs remote keys via /api/channel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CanvasDeep)
                            .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (srv.isRunning) primaryUrl else "Start server to reveal local Wi-Fi URL",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    srv.isRunning && srv.isEmulatorOrIsolatedNat -> AmberWarn
                                    srv.isRunning -> SlotEmerald
                                    else -> ConsoleCyan
                                },
                            )
                            if (srv.isRunning) {
                                Text(
                                    text = srv.networkDiagnostic,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (srv.isEmulatorOrIsolatedNat) AmberWarn else SlotEmerald,
                                )
                            }
                            if (srv.detectedInterfaces.isNotEmpty()) {
                                Text(
                                    text = "Interfaces: ${srv.detectedInterfaces.joinToString(" | ")}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = TextMuted,
                                )
                            }
                            if (srv.lanUrls.size > 1) {
                                Text(
                                    text = "Alt URLs: ${srv.lanUrls.drop(1).joinToString(", ")}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = TextMuted,
                                )
                            }
                            Text(
                                text = "Requests: ${srv.requestCount} · Last TV IP: ${srv.lastClientIp} · Last served: ${srv.lastServedAt}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = TextMuted,
                            )
                            if (!state.tvSelfTestResult.isNullOrBlank()) {
                                Text(
                                    text = "Self-test: ${state.tvSelfTestResult}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = if (state.tvSelfTestResult.startsWith("PASS")) SlotEmerald else CoralDanger,
                                )
                            }
                            if (srv.lastError != null) {
                                Text(
                                    text = "Error: ${srv.lastError}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = CoralDanger,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { viewModel.toggleLanTvServer() },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("tv_server_toggle_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (srv.isRunning) CoralDanger else SlotEmerald,
                                contentColor = CanvasDeep,
                            ),
                        ) {
                            Text(if (srv.isRunning) "Stop LAN Server" else "Start LAN Server")
                        }
                        OutlinedButton(
                            onClick = { viewModel.runLanTvSelfTest() },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("tv_server_selftest_button"),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = SlotEmerald)
                            Spacer(Modifier.width(6.dp))
                            Text("Test HTTP")
                        }
                        OutlinedButton(
                            onClick = { showLivePreview = !showLivePreview },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("tv_preview_toggle_button"),
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp), tint = VTableCyan)
                            Spacer(Modifier.width(6.dp))
                            Text(if (showLivePreview) "Hide Preview" else "Preview TV Page")
                        }
                        if (srv.isRunning) {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(primaryUrl))
                                    copiedUrl = true
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("tv_copy_url_button"),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (copiedUrl) "Copied URL!" else "Copy URL")
                            }
                        }
                    }

                    if (showLivePreview) {
                        Spacer(Modifier.height(10.dp))
                        val previewUrl = if (srv.isRunning) "http://127.0.0.1:${srv.port}/tv" else null
                        val staticFallbackHtml = remember(state.activeView, state.kernelSnapshot.epoch) {
                            viewModel.generateStaticTvHtml()
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(340.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, VTableCyan.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .testTag("tv_webview_preview"),
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        settings.javaScriptEnabled = true
                                        settings.useWideViewPort = true
                                        settings.loadWithOverviewMode = true
                                        settings.builtInZoomControls = false
                                        webViewClient = WebViewClient()
                                        if (previewUrl != null) {
                                            loadUrl(previewUrl)
                                        } else {
                                            loadDataWithBaseURL(null, staticFallbackHtml, "text/html", "utf-8", null)
                                        }
                                    }
                                },
                                update = { webView ->
                                    if (previewUrl != null && webView.url != previewUrl) {
                                        webView.loadUrl(previewUrl)
                                    } else if (previewUrl == null) {
                                        webView.loadDataWithBaseURL(null, staticFallbackHtml, "text/html", "utf-8", null)
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                // Option 3: Cloud S3 HTTPS TV Relay (works from Cloud Emulator & private buckets!)
                StudioCard(accentColor = if (state.tvPresignedUrl != null) SlotEmerald else VTableCyan.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Option 3 · Cloud S3 HTTPS TV Link (Works Anywhere)",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        StatusPill(
                            text = if (state.persistenceStatus.credentialsConfigured) "S3 READY" else "NEEDS S3",
                            color = if (state.persistenceStatus.credentialsConfigured) SlotEmerald else AmberWarn,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Uploads tv/index.html + tv/snapshot.json to your eu-north-1 S3 bucket and generates a 7-day AWS SigV4 Pre-Signed HTTPS URL. Works on your Panasonic TV even when running in the Cloud Emulator or behind router client isolation — no public bucket policy needed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { viewModel.publishStaticTvWallboardToS3() },
                            enabled = !state.isPublishingTvStatic,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("tv_publish_static_s3_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = VTableCyan, contentColor = CanvasDeep),
                        ) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.isPublishingTvStatic) "Publishing..." else "Publish & Mint HTTPS Link")
                        }
                        if (!state.tvPresignedUrl.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(state.tvPresignedUrl))
                                    copiedPresigned = true
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("tv_copy_presigned_url_button"),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = SlotEmerald)
                                Spacer(Modifier.width(6.dp))
                                Text(if (copiedPresigned) "Copied HTTPS URL!" else "Copy HTTPS TV URL")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(viewModel.generateStaticTvHtml()))
                                copiedHtml = true
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("tv_copy_static_html_button"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (copiedHtml) "Copied HTML!" else "Copy HTML")
                        }
                    }
                    if (!state.tvPresignedUrl.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(CanvasDeep)
                                .border(1.dp, SlotEmerald.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .padding(10.dp),
                        ) {
                            Text(
                                text = state.tvPresignedUrl,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = SlotEmerald,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (!state.tvStaticPublishReceipt.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(CanvasDeep)
                                .border(1.dp, BorderSlate, RoundedCornerShape(8.dp))
                                .padding(10.dp),
                        ) {
                            Text(
                                text = state.tvStaticPublishReceipt,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = ConsoleCyan,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen 10-foot TV Console overlay activated from the integrated Studio toolbar or TV Hub.
 */
@Composable
fun FullScreenTvStudioOverlay(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val tvChannelBarFocus = remember { FocusRequester() }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    BackHandler {
        when {
            state.showTvKernelDeck -> viewModel.setTvKernelDeckVisible(false)
            state.showTvBroadcastModal -> viewModel.setTvBroadcastModalVisible(false)
            else -> viewModel.toggleTvMode()
        }
    }

    ThingNextStudioTheme(isTvMode = true) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                modifier = Modifier.onPreviewKeyEvent { ev ->
                    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val directView = studioViewForDigitKey(ev.key)
                    if (directView != null && !state.showTvKernelDeck) {
                        viewModel.selectView(directView)
                        return@onPreviewKeyEvent true
                    }
                    when (ev.key) {
                        Key.K -> {
                            viewModel.setTvKernelDeckVisible(!state.showTvKernelDeck)
                            true
                        }
                        Key.PageUp, Key.LeftBracket -> {
                            viewModel.cycleView(forward = false)
                            true
                        }
                        Key.PageDown, Key.RightBracket -> {
                            viewModel.cycleView(forward = true)
                            true
                        }
                        Key.Escape -> {
                            if (state.showTvKernelDeck) {
                                viewModel.setTvKernelDeckVisible(false)
                            } else {
                                viewModel.toggleTvMode()
                            }
                            true
                        }
                        else -> false
                    }
                },
                containerColor = CanvasDeep,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    Column {
                        TvChannelBar(
                            state = state,
                            focusRequester = tvChannelBarFocus,
                            onSelectView = { viewModel.selectView(it) },
                            onPrevChannel = { viewModel.cycleView(forward = false) },
                            onNextChannel = { viewModel.cycleView(forward = true) },
                            onOpenBroadcast = { viewModel.setTvBroadcastModalVisible(true) },
                            onOpenKernelDeck = { viewModel.setTvKernelDeckVisible(true) },
                            onExitTvMode = { viewModel.toggleTvMode() },
                        )
                        TvQuickKernelRibbon(state = state, viewModel = viewModel)
                    }
                },
                bottomBar = {
                    TvKeyLegendBar(activeView = state.activeView)
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    ActiveStudioViewContent(state = state, viewModel = viewModel)
                }
            }

            if (state.showTvKernelDeck) {
                TvKernelCommandDeckDialog(
                    state = state,
                    viewModel = viewModel,
                    onDismiss = { viewModel.setTvKernelDeckVisible(false) },
                )
            }

            if (state.showTvBroadcastModal) {
                TvBroadcastControlDialog(
                    state = state,
                    viewModel = viewModel,
                    onDismiss = { viewModel.setTvBroadcastModalVisible(false) },
                )
            }
        }
    }
}
