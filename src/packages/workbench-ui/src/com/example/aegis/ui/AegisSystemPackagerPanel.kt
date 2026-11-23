package com.example.aegis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.aegis.boot.SovereignSystemManifest
import com.example.aegis.viewmodel.AegisUiState
import com.example.aegis.viewmodel.AegisViewModel

/**
 * Interactive Single-Config OS System Packager (system.aegis.json -> 7 reproducible artifacts)
 * and Cryptographically Verified Remote-Seed Cold Booter panel rendered inside View 5 (Genesis & Route Map).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AegisSystemPackagerPanel(
    state: AegisUiState,
    viewModel: AegisViewModel,
) {
    val palette = LocalAegisPalette.current
    val clipboard = LocalClipboardManager.current
    val bundle = state.packagedBundle

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Panel A: Single-Config System Packager
        AegisHairlinePanel(
            header = "single-config sovereign os packager · system.aegis.json -> 7 artifacts",
            headerRight = bundle?.let { "${it.artifacts.size} files · ${it.signedSeed.algorithm}" } ?: "ready",
        ) {
            Text(
                text = "compile one declarative system.aegis.json configuration into a complete, reproducible remote-seed boot bundle: signed epoch 0 seed, POSIX /initramfs/init fetcher, mkosi UKI + dm-verity spec, Firecracker microVM config, build-and-boot.sh launcher, and SHA256SUMS.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
            )

            // Preset selector tabs
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SovereignSystemManifest.presets.forEach { (presetName, _) ->
                    AegisSelectableTab(
                        label = presetName,
                        selected = state.selectedManifestPreset == presetName,
                        onClick = { viewModel.selectManifestPreset(presetName) },
                        testTag = "packager_preset_$presetName",
                    )
                }
            }

            // Editable single-file configuration
            OutlinedTextField(
                value = state.systemManifestText,
                onValueChange = { viewModel.updateManifestText(it) },
                label = { Text("declarative system.aegis.json manifest", style = AegisMonoSmallStyle) },
                textStyle = AegisMonoStyle,
                minLines = 6,
                maxLines = 12,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("system_manifest_editor"),
            )

            if (state.manifestValidationErrors.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.failSubtle, AegisCardShape)
                        .border(1.dp, palette.fail, AegisCardShape)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "manifest validation errors (${state.manifestValidationErrors.size}):",
                        style = AegisMonoSmallStyle,
                        color = palette.fail,
                    )
                    state.manifestValidationErrors.forEach { err ->
                        Text(
                            text = "- $err",
                            style = AegisMonoSmallStyle,
                            color = palette.fail,
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AegisActionButton(
                    label = "package entire system (7 artifacts)",
                    onClick = { viewModel.packageSystemFromManifest() },
                    testTag = "package_system_button",
                    emphasized = true,
                )
                AegisActionButton(
                    label = "publish bundle & seed to s3",
                    onClick = { viewModel.publishPackagedBundleToS3() },
                    testTag = "publish_bundle_s3_button",
                )
            }

            if (bundle != null) {
                HorizontalDivider(thickness = 1.dp, color = palette.hairline)
                AegisKeyValueRow("bundle sha-256", bundle.bundleSha256.take(32) + "..", palette.pass)
                AegisKeyValueRow("seed signing algorithm", bundle.signedSeed.algorithm, palette.accent)
                AegisKeyValueRow("seed fnv1a64 digest", bundle.signedSeed.fnv1a64Hex, palette.pass)
                AegisKeyValueRow("seed sha-256 digest", bundle.signedSeed.sha256Hex.take(32) + "..", palette.inkPrimary)
                AegisKeyValueRow("public key (base64)", bundle.signedSeed.publicKeyBase64.take(28) + "..", palette.inkMuted)

                // Artifact inspector selector
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    bundle.artifacts.forEach { art ->
                        AegisSelectableTab(
                            label = "${art.relativePath} (${art.bytes}B)",
                            selected = state.selectedArtifactPath == art.relativePath,
                            onClick = { viewModel.selectPackagedArtifact(art.relativePath) },
                            testTag = "artifact_tab_${art.relativePath.replace('/', '_').replace('.', '_')}",
                        )
                    }
                }

                val selectedArt = bundle.artifacts.firstOrNull { it.relativePath == state.selectedArtifactPath }
                    ?: bundle.artifacts.first()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "${selectedArt.relativePath} · ${selectedArt.contentType} · ${selectedArt.bytes} bytes",
                            style = AegisMonoSmallStyle,
                            color = palette.accent,
                        )
                        Text(
                            text = "sha256: ${selectedArt.sha256Hex}",
                            style = AegisMonoSmallStyle,
                            color = palette.inkMuted,
                        )
                    }
                    AegisActionButton(
                        label = "copy artifact",
                        onClick = { clipboard.setText(AnnotatedString(selectedArt.content)) },
                        testTag = "copy_packaged_artifact_button",
                    )
                }

                AegisCodeBlock(selectedArt.content)
            }

            if (state.s3PublishReceipts.isNotEmpty()) {
                HorizontalDivider(thickness = 1.dp, color = palette.hairline)
                Text(
                    text = "s3 & local bundle publish receipts (${state.s3PublishReceipts.size}):",
                    style = AegisMonoSmallStyle,
                    color = palette.pass,
                )
                AegisCodeBlock(state.s3PublishReceipts.joinToString("\n"))
            }
        }

        // Panel B: Cryptographically Verified Remote-Seed Cold Booter
        AegisHairlinePanel(
            header = "remote-seed cold booter · http/https fetch & cryptographic attestation",
            headerRight = if (state.isRemoteBooting) "fetching..." else "verify-before-hydrate",
        ) {
            Text(
                text = "fetches a signed epoch 0 seed envelope from any remote HTTP/HTTPS endpoint over OkHttp, verifies SHA-256, fnv1a64, and asymmetric signature before mutating kernel state, then cold-hydrates AegisGenesisKernel and re-mounts /obj/aegis.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
            )

            OutlinedTextField(
                value = state.remoteBootUrl,
                onValueChange = { viewModel.updateRemoteBootUrl(it) },
                label = { Text("remote seed endpoint url (https:// or http://)", style = AegisMonoSmallStyle) },
                textStyle = AegisMonoStyle,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("remote_seed_url_input"),
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AegisActionButton(
                    label = if (state.isRemoteBooting) "booting from endpoint..." else "cold boot from remote endpoint",
                    onClick = { viewModel.bootFromRemoteSeedUrl() },
                    testTag = "remote_boot_fetch_button",
                    emphasized = true,
                )
                AegisActionButton(
                    label = "verify authentic signed seed",
                    onClick = { viewModel.verifySignedSeedSelfBoot(tamperTest = false) },
                    testTag = "remote_boot_self_verify_button",
                )
                AegisActionButton(
                    label = "test 1-byte tamper rejection",
                    onClick = { viewModel.verifySignedSeedSelfBoot(tamperTest = true) },
                    testTag = "remote_boot_tamper_test_button",
                )
            }

            state.lastRemoteBootResult?.let { boot ->
                val accent = if (boot.succeeded && boot.signatureVerified) palette.pass else palette.fail
                val bg = if (boot.succeeded && boot.signatureVerified) palette.passSubtle else palette.failSubtle
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bg, AegisCardShape)
                        .border(1.dp, accent, AegisCardShape)
                        .padding(10.dp)
                        .testTag("remote_boot_receipt_card"),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (boot.succeeded) "verified cold boot receipt" else "cryptographic rejection receipt",
                            style = AegisMonoSmallStyle,
                            color = accent,
                        )
                        AegisInlineMarker(
                            text = if (boot.signatureVerified) "sig verified" else "sig rejected",
                            accent = accent,
                        )
                    }
                    AegisKeyValueRow("source endpoint", boot.endpointUrl, palette.inkPrimary)
                    AegisKeyValueRow("algorithm", boot.algorithm, palette.accent)
                    if (boot.httpStatus != null) {
                        AegisKeyValueRow("http status", boot.httpStatus.toString(), palette.inkPrimary)
                    }
                    if (boot.hydratedFnv1a64.isNotBlank()) {
                        AegisKeyValueRow("hydrated fnv1a64", boot.hydratedFnv1a64, palette.pass)
                        AegisKeyValueRow("hydrated sha-256", boot.hydratedSha256.take(32) + "..", palette.pass)
                        AegisKeyValueRow("objects hydrated", "${boot.hydratedObjectCount} kernel objects", palette.pass)
                    }
                    AegisKeyValueRow("elapsed", "${boot.elapsedMs} ms", palette.inkMuted)
                    Text(
                        text = boot.message,
                        style = AegisMonoSmallStyle,
                        color = palette.inkPrimary,
                    )
                }
            }
        }
    }
}
