package com.example.aegis.boot

import com.example.aegis.kernel.AegisGenesisKernel
import com.example.aegis.kernel.AegisSovereignOsBridge
import com.example.studio.kernel.TernaryState
import com.example.studio.persistence.StudioPersistenceAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class RemoteSeedBootResult(
    val succeeded: Boolean,
    val endpointUrl: String,
    val httpStatus: Int?,
    val signatureVerified: Boolean,
    val algorithm: String,
    val hydratedFnv1a64: String,
    val hydratedSha256: String,
    val hydratedObjectCount: Int,
    val elapsedMs: Long,
    val message: String,
)

/**
 * Cryptographically verified remote-seed cold booter.
 * Fetches a SignedSeedEnvelope from a live HTTP/HTTPS endpoint over OkHttp, verifies SHA-256 +
 * Ed25519/ECDSA-P256 signature before touching kernel state, hydrates AegisGenesisKernel,
 * and re-mounts the Sovereign OS `/obj/aegis` Piumarta VFS bridge.
 */
class AegisRemoteSeedBooter(
    private val kernel: AegisGenesisKernel,
    private val bridge: AegisSovereignOsBridge? = null,
) {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun bootFromRemoteEndpoint(
        endpointUrl: String,
        trustedPublicKeyBase64: String? = null,
    ): RemoteSeedBootResult = withContext(Dispatchers.IO) {
        val t0 = System.currentTimeMillis()
        val cleanUrl = endpointUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            return@withContext RemoteSeedBootResult(
                succeeded = false,
                endpointUrl = cleanUrl,
                httpStatus = null,
                signatureVerified = false,
                algorithm = "none",
                hydratedFnv1a64 = "",
                hydratedSha256 = "",
                hydratedObjectCount = 0,
                elapsedMs = 1L,
                message = "rejected: endpoint url must start with https:// or http://",
            )
        }

        try {
            val req = Request.Builder()
                .url(cleanUrl)
                .get()
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful || body.isBlank()) {
                    return@withContext RemoteSeedBootResult(
                        succeeded = false,
                        endpointUrl = cleanUrl,
                        httpStatus = resp.code,
                        signatureVerified = false,
                        algorithm = "none",
                        hydratedFnv1a64 = "",
                        hydratedSha256 = "",
                        hydratedObjectCount = 0,
                        elapsedMs = (System.currentTimeMillis() - t0).coerceAtLeast(1L),
                        message = "http fetch failed (${resp.code}) from $cleanUrl",
                    )
                }
                bootFromEnvelopeJson(
                    envelopeJson = body,
                    sourceLabel = cleanUrl,
                    httpStatus = resp.code,
                    trustedPublicKeyBase64 = trustedPublicKeyBase64,
                    startedAtMs = t0,
                )
            }
        } catch (e: Exception) {
            RemoteSeedBootResult(
                succeeded = false,
                endpointUrl = cleanUrl,
                httpStatus = null,
                signatureVerified = false,
                algorithm = "none",
                hydratedFnv1a64 = "",
                hydratedSha256 = "",
                hydratedObjectCount = 0,
                elapsedMs = (System.currentTimeMillis() - t0).coerceAtLeast(1L),
                message = "network error fetching remote seed: ${e.message}",
            )
        }
    }

    fun bootFromEnvelopeJson(
        envelopeJson: String,
        sourceLabel: String,
        httpStatus: Int? = null,
        trustedPublicKeyBase64: String? = null,
        startedAtMs: Long = System.currentTimeMillis(),
    ): RemoteSeedBootResult {
        return try {
            val envelope = SignedSeedEnvelope.parseJson(envelopeJson)
            val check = AegisSeedCrypto.verifyEnvelope(envelope, trustedPublicKeyBase64)
            if (!check.verified) {
                bridge?.piumartaKernel?.setTernarySlot("AuthSeed_vt", "remote_boot_status", "REJECTED_TAMPER", TernaryState.REJECTED)
                return RemoteSeedBootResult(
                    succeeded = false,
                    endpointUrl = sourceLabel,
                    httpStatus = httpStatus,
                    signatureVerified = false,
                    algorithm = envelope.algorithm,
                    hydratedFnv1a64 = "",
                    hydratedSha256 = "",
                    hydratedObjectCount = 0,
                    elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L),
                    message = "cryptographic attestation failed: ${check.detail}",
                )
            }

            // Cold-hydrate the kernel directly from the verified remote seed
            val compileRes = kernel.hydrateFromVerifiedSeed(envelope.canonicalSeedJson)
            bridge?.syncSpotsToSovereignVfs()
            bridge?.piumartaKernel?.setTernarySlot("AuthSeed_vt", "remote_seed_url", sourceLabel, TernaryState.RESOLVED)
            bridge?.piumartaKernel?.setTernarySlot("AuthSeed_vt", "remote_boot_status", "VERIFIED_${envelope.algorithm}", TernaryState.RESOLVED)
            bridge?.piumartaKernel?.setTernarySlot("Ed25519License_vt", "seed_signature", "verified_${envelope.sha256Hex.take(12)}", TernaryState.RESOLVED)

            RemoteSeedBootResult(
                succeeded = compileRes.fixpointVerified,
                endpointUrl = sourceLabel,
                httpStatus = httpStatus,
                signatureVerified = true,
                algorithm = envelope.algorithm,
                hydratedFnv1a64 = compileRes.stage1Hash,
                hydratedSha256 = envelope.sha256Hex,
                hydratedObjectCount = kernel.allObjects().size,
                elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L),
                message = "cold-booted ${kernel.allObjects().size} objects from $sourceLabel · ${check.detail}",
            )
        } catch (e: Exception) {
            RemoteSeedBootResult(
                succeeded = false,
                endpointUrl = sourceLabel,
                httpStatus = httpStatus,
                signatureVerified = false,
                algorithm = "invalid",
                hydratedFnv1a64 = "",
                hydratedSha256 = "",
                hydratedObjectCount = 0,
                elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L),
                message = "malformed seed envelope: ${e.message}",
            )
        }
    }
}

data class PackagedSystemArtifact(
    val relativePath: String,
    val contentType: String,
    val sha256Hex: String,
    val bytes: Int,
    val content: String,
)

data class PackagedSystemBundle(
    val manifest: SovereignSystemManifest,
    val signedSeed: SignedSeedEnvelope,
    val artifacts: List<PackagedSystemArtifact>,
    val bundleSha256: String,
)

/**
 * Single-configuration reproducible OS system packager.
 * Compiles one declarative `system.aegis.json` file + live kernel into 7 deterministic artifacts:
 * 1. system.aegis.json
 * 2. seed-epoch0.signed.json
 * 3. initramfs/init (POSIX early-boot remote seed fetcher + SHA-256 verifier)
 * 4. mkosi.conf (reproducible Linux UKI + dm-verity image spec)
 * 5. firecracker-vm-config.json (Firecracker microVM boot spec)
 * 6. build-and-boot.sh (single-command Linux/KVM host build & QEMU/Firecracker launcher)
 * 7. SHA256SUMS (cryptographic checksum manifest covering all emitted artifacts)
 */
object SovereignSystemPackager {

    fun packageSystem(
        manifest: SovereignSystemManifest,
        kernel: AegisGenesisKernel,
        keyPair: SeedKeyPair,
    ): PackagedSystemBundle {
        val errors = manifest.validate()
        require(errors.isEmpty()) { "invalid system manifest: ${errors.joinToString("; ")}" }

        val canonicalSeed = kernel.exportCanonicalSeedJson()
        val signedSeed = AegisSeedCrypto.signSeed(canonicalSeed, keyPair, epoch = 0)

        val manifestJson = manifest.toPrettyJson()
        val signedSeedJson = signedSeed.toJson()
        val initScript = generatePosixRemoteSeedInit(manifest, signedSeed)
        val mkosiConf = generateMkosiConf(manifest, signedSeed)
        val firecrackerJson = generateFirecrackerConfig(manifest)
        val buildScript = generateBuildAndBootScript(manifest, signedSeed)

        val coreFiles = listOf(
            artifact("system.aegis.json", "application/json", manifestJson),
            artifact("seed-epoch0.signed.json", "application/json", signedSeedJson),
            artifact("initramfs/init", "text/x-shellscript", initScript),
            artifact("mkosi.conf", "text/plain", mkosiConf),
            artifact("firecracker-vm-config.json", "application/json", firecrackerJson),
            artifact("build-and-boot.sh", "text/x-shellscript", buildScript),
        )

        val sumsContent = buildString {
            coreFiles.forEach { a ->
                appendLine("${a.sha256Hex}  ${a.relativePath}")
            }
        }
        val allArtifacts = coreFiles + artifact("SHA256SUMS", "text/plain", sumsContent)
        val bundleSha = AegisSeedCrypto.sha256Hex(sumsContent)

        return PackagedSystemBundle(
            manifest = manifest,
            signedSeed = signedSeed,
            artifacts = allArtifacts,
            bundleSha256 = bundleSha,
        )
    }

    suspend fun publishBundleToPersistence(
        bundle: PackagedSystemBundle,
        persistence: StudioPersistenceAdapter,
    ): List<String> {
        val prefix = "sovereign-system-packs/${bundle.manifest.systemId}/${bundle.manifest.version}"
        val receipts = mutableListOf<String>()
        for (art in bundle.artifacts) {
            val rec = persistence.writeObject("$prefix/${art.relativePath}", art.content, art.contentType)
            receipts.add("${art.relativePath} -> ${rec.backend} (${rec.bytes}B)")
        }
        return receipts
    }

    private fun artifact(path: String, mime: String, content: String): PackagedSystemArtifact {
        val bytes = content.toByteArray(Charsets.UTF_8)
        return PackagedSystemArtifact(
            relativePath = path,
            contentType = mime,
            sha256Hex = AegisSeedCrypto.sha256Hex(bytes),
            bytes = bytes.size,
            content = content,
        )
    }

    private fun generatePosixRemoteSeedInit(
        m: SovereignSystemManifest,
        seed: SignedSeedEnvelope,
    ): String = """
        |#!/bin/sh
        |# aegis / thing-next early-boot remote-seed initramfs (/init)
        |# generated from single config: ${m.systemId} (${m.version})
        |set -eu
        |
        |mount -t proc proc /proc
        |mount -t sysfs sysfs /sys
        |mount -t devtmpfs devtmpfs /dev
        |mkdir -p /run/aegis /obj/aegis
        |
        |SEED_URL="${m.remoteSeedEndpointUrl}"
        |EXPECTED_SHA256="${seed.sha256Hex}"
        |EXPECTED_FNV1A64="${seed.fnv1a64Hex}"
        |SIGNING_ALG="${seed.algorithm}"
        |TRUSTED_PUBKEY_B64="${seed.publicKeyBase64}"
        |
        |echo "[aegis-init] bringing up loopback & dhcp network for remote seed fetch..."
        |ip link set lo up 2>/dev/null || true
        |ip link set eth0 up 2>/dev/null || true
        |udhcpc -i eth0 -q -n 2>/dev/null || true
        |
        |echo "[aegis-init] fetching remote seed from ${'$'}SEED_URL"
        |curl -fsSL --retry 3 --connect-timeout 10 "${'$'}SEED_URL" -o /run/aegis/seed-epoch0.signed.json
        |
        |echo "[aegis-init] verifying sha256sum before kernel hydration..."
        |echo "${'$'}EXPECTED_SHA256  /run/aegis/seed-epoch0.canonical.json" > /run/aegis/expected.sha256
        |jq -r '.canonicalSeedJson' /run/aegis/seed-epoch0.signed.json > /run/aegis/seed-epoch0.canonical.json
        |sha256sum -c /run/aegis/expected.sha256
        |
        |echo "[aegis-init] verified remote seed (${'$'}SIGNING_ALG · fnv1a64=${'$'}EXPECTED_FNV1A64); handing off to ${m.services.first()}"
        |exec /sbin/aegis-runtime --seed /run/aegis/seed-epoch0.signed.json --vfs /obj/aegis --hostname "${m.hostname}"
    """.trimMargin()

    private fun generateMkosiConf(
        m: SovereignSystemManifest,
        seed: SignedSeedEnvelope,
    ): String = """
        |# reproducible linux uki + dm-verity image specification (generated from system.aegis.json)
        |[Distribution]
        |Distribution=custom
        |Release=${m.baseOs}
        |
        |[Output]
        |Format=uki
        |Output=${m.systemId}-${m.version}.efi
        |Verity=${if (m.dmVerityEnabled) "signed" else "no"}
        |
        |[Content]
        |Hostname=${m.hostname}
        |KernelCommandLine=${m.kernelCmdline}
        |Packages=busybox curl jq openssl ca-certificates ${if (m.meshTransport.contains("tor")) "tor" else ""}
        |# pinned remote seed digest: sha256:${seed.sha256Hex}
        |# pinned epoch 0 fnv1a64 : ${seed.fnv1a64Hex}
        |# enabled services        : ${m.services.joinToString(", ")}
        |# storage adapters        : ${m.storageAdapters.joinToString(", ")}
    """.trimMargin()

    private fun generateFirecrackerConfig(m: SovereignSystemManifest): String = """
        |{
        |  "boot-source": {
        |    "kernel_image_path": "./vmlinux-6.12-aegis",
        |    "initrd_path": "./initramfs-aegis-remote-seed.cpio.gz",
        |    "boot_args": "${m.kernelCmdline}"
        |  },
        |  "drives": [
        |    {
        |      "drive_id": "rootfs",
        |      "path_on_host": "./${m.systemId}-${m.version}.squashfs",
        |      "is_root_device": true,
        |      "is_read_only": ${m.dmVerityEnabled}
        |    }
        |  ],
        |  "machine-config": {
        |    "vcpu_count": ${m.vcpuCount},
        |    "mem_size_mib": ${m.memoryMiB},
        |    "smt": false
        |  },
        |  "metadata": {
        |    "system_id": "${m.systemId}",
        |    "remote_seed_url": "${m.remoteSeedEndpointUrl}",
        |    "mesh_transport": "${m.meshTransport}",
        |    "spot_namespaces": [${m.spotNamespaces.joinToString(", ") { "\"$it\"" }}]
        |  }
        |}
    """.trimMargin()

    private fun generateBuildAndBootScript(
        m: SovereignSystemManifest,
        seed: SignedSeedEnvelope,
    ): String = """
        |#!/usr/bin/env bash
        |# single-command sovereign os packager & remote-seed launcher
        |# system: ${m.systemId} (${m.version}) · base: ${m.baseOs}
        |set -euo pipefail
        |
        |echo "[1/4] verifying bundle checksums (SHA256SUMS)..."
        |sha256sum -c SHA256SUMS
        |
        |echo "[2/4] packing remote-seed initramfs (initramfs/init)..."
        |chmod +x initramfs/init
        |(cd initramfs && find . | cpio -H newc -o | gzip -9 > ../initramfs-aegis-remote-seed.cpio.gz)
        |
        |echo "[3/4] building reproducible uki + dm-verity image via mkosi..."
        |if command -v mkosi >/dev/null 2>&1; then
        |  mkosi --config=mkosi.conf build
        |else
        |  echo "mkosi not installed on host; skipping UKI build (seed sha256=${seed.sha256Hex.take(16)}.. ready)"
        |fi
        |
        |echo "[4/4] booting under firecracker (or qemu fallback) with remote seed ${m.remoteSeedEndpointUrl}..."
        |if command -v firecracker >/dev/null 2>&1; then
        |  firecracker --no-api --config-file firecracker-vm-config.json
        |else
        |  qemu-system-x86_64 -m ${m.memoryMiB} -smp ${m.vcpuCount} -nographic \
        |    -kernel ./vmlinux-6.12-aegis -initrd ./initramfs-aegis-remote-seed.cpio.gz \
        |    -append "${m.kernelCmdline}"
        |fi
    """.trimMargin()
}
