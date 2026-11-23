package com.example.studio.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aegis.boot.ItsmPluginTier
import com.example.studio.viewmodel.StudioUiState
import com.example.studio.viewmodel.StudioViewModel
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CanvasDeep
import com.example.ui.theme.ConsoleCyan
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ParentViolet
import com.example.ui.theme.SlotEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VTableCyan

/**
 * Founder Control Plane UI for the ServiceNow-rival `@aegis-itsm` hosted plugin repository:
 * 1) Ed25519-signed Plugin Packager & `eu-north-1` S3 Registry Publisher
 * 2) Offline-verifiable B2B Customer Org Licence Minter (`aegis_lic_v1.<payload>.<sig>`)
 */
@Composable
fun ItsmPluginRegistryFounderPanel(
    state: StudioUiState,
    viewModel: StudioViewModel,
) {
    val clipboard = LocalClipboardManager.current
    var orgNameInput by rememberSaveable { mutableStateOf("Nordic Enterprise Ops") }
    var selectedTier by remember { mutableStateOf(ItsmPluginTier.PRO) }
    var selectedDays by remember { mutableIntStateOf(365) }
    var airGappedChecked by rememberSaveable { mutableStateOf(false) }
    var copiedToken by remember { mutableStateOf(false) }
    var copiedPubKey by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Founder Plugin Repository & S3 Publisher Card
        StudioCard(accentColor = VTableCyan.copy(alpha = 0.55f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ServiceNow-Rival Plugin Repository (@aegis-itsm/*)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Founder control plane · sign & publish 6 ITSM/CMDB packs to S3 (${state.persistenceStatus.region})",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
                StatusPill(state.publisherAlgorithm, SlotEmerald)
            }

            Spacer(Modifier.height(8.dp))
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
                        text = "Publisher Public Key (paste into eu-north-1 Lambda AEGIS_PUBLISHER_PUBLIC_KEY_B64):",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                    Text(
                        text = state.publisherPublicKeyBase64.take(64) + "...",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = ConsoleCyan,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { viewModel.publishItsmRegistryToS3() },
                    enabled = !state.isPublishingRegistry,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("itsm_publish_registry_s3_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = VTableCyan, contentColor = CanvasDeep),
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.isPublishingRegistry) "Signing & Publishing..." else "Sign & Publish Registry to S3")
                }
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(state.publisherPublicKeyBase64))
                        copiedPubKey = true
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("itsm_copy_pubkey_button"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (copiedPubKey) "Copied PubKey!" else "Copy Publisher PubKey")
                }
            }

            if (!state.registryPublishReceipt.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                MonoCodeBlock(state.registryPublishReceipt)
            }

            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.itsmPlugins.forEach { plugin ->
                    val installed = state.installedItsmPlugins.contains(plugin.pluginId)
                    val tierColor = when (plugin.tier) {
                        ItsmPluginTier.COMMUNITY -> SlotEmerald
                        ItsmPluginTier.PRO -> VTableCyan
                        ItsmPluginTier.ENTERPRISE -> ParentViolet
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CanvasDeep)
                            .border(1.dp, if (installed) SlotEmerald.copy(alpha = 0.5f) else BorderSlate, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${plugin.pluginId}@${plugin.version}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                )
                                StatusPill(
                                    text = if (plugin.annualUsd == 0) "FREE" else "$${plugin.annualUsd}/yr",
                                    color = tierColor,
                                )
                            }
                            Text(
                                text = plugin.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = tierColor,
                            )
                            Text(
                                text = plugin.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                            )
                            Text(
                                text = "S3: ${plugin.s3ObjectKey} · SPOTs: ${plugin.spotNamespaces.joinToString(", ")}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = ConsoleCyan,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusPill(
                                    text = if (installed) "INSTALLED IN KERNEL" else plugin.tier.label.uppercase(),
                                    color = if (installed) SlotEmerald else AmberWarn,
                                )
                                OutlinedButton(
                                    onClick = { viewModel.verifyAndTestInstallPlugin(plugin.pluginId) },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("itsm_install_${plugin.slug}"),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    border = BorderStroke(1.dp, tierColor.copy(alpha = 0.7f)),
                                ) {
                                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = tierColor, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (installed) "Re-Verify Sig" else "Verify & Test Install", color = tierColor, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Customer Ed25519 Licence Minter Card
        StudioCard(accentColor = SlotEmerald.copy(alpha = 0.5f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Customer Org Licence Minter (aegis_lic_v1)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Mint offline-verifiable tokens for the eu-north-1 Lambda Entitlement Broker (infra/registry-broker/)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
                StatusPill("${state.mintedLicences.size} Minted", ParentViolet)
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = orgNameInput,
                onValueChange = { orgNameInput = it },
                label = { Text("Customer Organisation Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("itsm_licence_org_input"),
            )

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ItsmPluginTier.entries.forEach { tier ->
                    FilterChip(
                        selected = selectedTier == tier,
                        onClick = { selectedTier = tier },
                        label = { Text(tier.label, fontSize = 11.sp) },
                        modifier = Modifier.testTag("itsm_tier_${tier.id}"),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(30 to "30d Trial", 365 to "365d Annual", 730 to "2-Yr Enterprise").forEach { (days, label) ->
                    FilterChip(
                        selected = selectedDays == days,
                        onClick = { selectedDays = days },
                        label = { Text(label, fontSize = 11.sp) },
                    )
                }
                if (selectedTier == ItsmPluginTier.ENTERPRISE) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = airGappedChecked, onCheckedChange = { airGappedChecked = it })
                        Text("Air-Gapped Bundle", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    viewModel.mintCustomerLicence(
                        orgName = orgNameInput,
                        tier = selectedTier,
                        validDays = selectedDays,
                        airGappedAllowed = airGappedChecked,
                    )
                    copiedToken = false
                },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("itsm_mint_licence_button"),
                colors = ButtonDefaults.buttonColors(containerColor = SlotEmerald, contentColor = CanvasDeep),
            ) {
                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Mint Signed ${selectedTier.label} Licence")
            }

            if (!state.lastLicenceCheckDetail.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                MonoCodeBlock(state.lastLicenceCheckDetail)
            }

            val activeLic = state.activeCustomerLicence
            if (activeLic != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Active Customer Licence: ${activeLic.licenceId} (${activeLic.orgName} · ${activeLic.tier.label})",
                    style = MaterialTheme.typography.titleSmall,
                    color = SlotEmerald,
                )
                Spacer(Modifier.height(4.dp))
                MonoCodeBlock(
                    "Bearer Token:\n${activeLic.bearerToken.take(120)}...\n\nEntitled (${activeLic.entitledPlugins.size}): ${activeLic.entitledPlugins.joinToString(", ")}",
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(activeLic.bearerToken))
                        copiedToken = true
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("itsm_copy_bearer_token_button"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (copiedToken) "Copied Bearer Token!" else "Copy aegis_lic_v1 Token")
                }
            }
        }
    }
}
