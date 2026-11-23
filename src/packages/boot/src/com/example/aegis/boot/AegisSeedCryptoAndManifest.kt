package com.example.aegis.boot

import com.example.aegis.kernel.fnv1a64Hex
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SovereignSystemManifest(
    val schemaVersion: String = "aegis.system/v1",
    val systemId: String,
    val version: String,
    val hostname: String,
    val remoteSeedEndpointUrl: String,
    val baseOs: String,
    val kernelCmdline: String,
    val dmVerityEnabled: Boolean,
    val vcpuCount: Int,
    val memoryMiB: Int,
    val meshTransport: String,
    val storageAdapters: List<String>,
    val services: List<String>,
    val spotNamespaces: List<String>,
) {
    fun validate(): List<String> {
        val errors = mutableListOf<String>()
        if (systemId.isBlank()) errors.add("systemId must not be blank")
        if (hostname.isBlank()) errors.add("hostname must not be blank")
        if (!remoteSeedEndpointUrl.startsWith("https://") && !remoteSeedEndpointUrl.startsWith("http://")) {
            errors.add("remoteSeedEndpointUrl must use https:// or http://")
        }
        if (baseOs.isBlank()) errors.add("baseOs must not be blank")
        if (vcpuCount < 1 || vcpuCount > 128) errors.add("vcpuCount must be between 1 and 128")
        if (memoryMiB < 128) errors.add("memoryMiB must be >= 128")
        if (services.isEmpty()) errors.add("services must declare at least one boot service")
        if (spotNamespaces.isEmpty()) errors.add("spotNamespaces must declare at least one canonical SPOT")
        return errors
    }

    fun toPrettyJson(): String {
        val pretty = Json { prettyPrint = true }
        val obj = buildJsonObject {
            put("schemaVersion", schemaVersion)
            put("systemId", systemId)
            put("version", version)
            put("hostname", hostname)
            put("remoteSeedEndpointUrl", remoteSeedEndpointUrl)
            put("baseOs", baseOs)
            put("kernelCmdline", kernelCmdline)
            put("dmVerityEnabled", dmVerityEnabled)
            put("vcpuCount", vcpuCount)
            put("memoryMiB", memoryMiB)
            put("meshTransport", meshTransport)
            put("storageAdapters", buildJsonArray { storageAdapters.forEach { add(JsonPrimitive(it)) } })
            put("services", buildJsonArray { services.forEach { add(JsonPrimitive(it)) } })
            put("spotNamespaces", buildJsonArray { spotNamespaces.forEach { add(JsonPrimitive(it)) } })
        }
        return pretty.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), obj)
    }

    companion object {
        val presets: List<Pair<String, SovereignSystemManifest>> = listOf(
            "firecracker-minimal" to SovereignSystemManifest(
                systemId = "aegis-microvm",
                version = "1.0.0-p5",
                hostname = "aegis-node-01",
                remoteSeedEndpointUrl = "https://seeds.aegis.internal/epoch0/seed-epoch0.signed.json",
                baseOs = "lfs-12.4-minimal-80mb",
                kernelCmdline = "console=ttyS0 reboot=k panic=1 pci=off root=/dev/vda ro quiet aegis.vfs=/obj/aegis",
                dmVerityEnabled = true,
                vcpuCount = 2,
                memoryMiB = 512,
                meshTransport = "tor-onion-v3+kademlia-dht",
                storageAdapters = listOf("postgresql", "sqlite", "lmdb", "gemstone/s", "s3"),
                services = listOf("aegis-remote-seed-init", "obj-vfs-fuse", "piumarta-kerneld", "tor-onion-v3", "s3-prov-syncd"),
                spotNamespaces = listOf("sys:Nil", "sys.core:Namespace", "sys.meta:TreeMetaCompiler", "cmdb:ConfigurationItemRole", "itsm:Incident"),
            ),
            "bare-metal-uki" to SovereignSystemManifest(
                systemId = "aegis-baremetal",
                version = "1.0.0-uki",
                hostname = "aegis-host-uk01",
                remoteSeedEndpointUrl = "https://s3.eu-north-1.amazonaws.com/aegis-seeds/epoch0/seed-epoch0.signed.json",
                baseOs = "lfs-12.4-uki-verity",
                kernelCmdline = "quiet splash lockdown=confidentiality root=/dev/dm-0 ro aegis.vfs=/obj/aegis",
                dmVerityEnabled = true,
                vcpuCount = 8,
                memoryMiB = 8192,
                meshTransport = "wireguard+tor-onion-v3",
                storageAdapters = listOf("postgresql", "lmdb", "s3"),
                services = listOf("aegis-remote-seed-init", "obj-vfs-fuse", "opennebula-agent", "firecracker-pool", "s3-prov-syncd"),
                spotNamespaces = listOf("sys:Nil", "sys.core:Namespace", "sys.meta:TreeMetaCompiler", "cmdb:ConfigurationItemRole", "itsm:Incident"),
            ),
            "edge-tor-relay" to SovereignSystemManifest(
                systemId = "aegis-edge",
                version = "1.0.0-edge",
                hostname = "aegis-edge-relay",
                remoteSeedEndpointUrl = "https://seeds.aegis.internal/edge/seed-epoch0.signed.json",
                baseOs = "alpine-3.21-read-only",
                kernelCmdline = "console=ttyS0 root=/dev/ram0 ro aegis.vfs=/obj/aegis aegis.offline_cache=1",
                dmVerityEnabled = true,
                vcpuCount = 2,
                memoryMiB = 1024,
                meshTransport = "tor-onion-v3-only",
                storageAdapters = listOf("sqlite", "lmdb", "s3"),
                services = listOf("aegis-remote-seed-init", "obj-vfs-fuse", "tor-onion-v3", "kademlia-gossipd"),
                spotNamespaces = listOf("sys:Nil", "sys.core:Namespace", "cmdb:ConfigurationItemRole", "itsm:Incident"),
            ),
        )

        fun defaultConfigJson(): String = presets.first().second.toPrettyJson()

        fun parseJson(raw: String): SovereignSystemManifest {
            val obj = Json.parseToJsonElement(raw).jsonObject
            return SovereignSystemManifest(
                schemaVersion = obj["schemaVersion"]?.jsonPrimitive?.content ?: "aegis.system/v1",
                systemId = obj["systemId"]?.jsonPrimitive?.content.orEmpty(),
                version = obj["version"]?.jsonPrimitive?.content ?: "1.0.0",
                hostname = obj["hostname"]?.jsonPrimitive?.content.orEmpty(),
                remoteSeedEndpointUrl = obj["remoteSeedEndpointUrl"]?.jsonPrimitive?.content.orEmpty(),
                baseOs = obj["baseOs"]?.jsonPrimitive?.content.orEmpty(),
                kernelCmdline = obj["kernelCmdline"]?.jsonPrimitive?.content.orEmpty(),
                dmVerityEnabled = obj["dmVerityEnabled"]?.jsonPrimitive?.boolean ?: true,
                vcpuCount = obj["vcpuCount"]?.jsonPrimitive?.int ?: 2,
                memoryMiB = obj["memoryMiB"]?.jsonPrimitive?.int ?: 512,
                meshTransport = obj["meshTransport"]?.jsonPrimitive?.content ?: "tor-onion-v3+kademlia-dht",
                storageAdapters = obj["storageAdapters"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
                services = obj["services"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
                spotNamespaces = obj["spotNamespaces"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
            )
        }
    }
}

data class SeedKeyPair(
    val algorithm: String, // "Ed25519" or "SHA256withECDSA"
    val keyFactoryAlg: String, // "Ed25519" or "EC"
    val keyPair: KeyPair,
    val publicKeyBase64: String,
)

data class SignedSeedEnvelope(
    val schemaVersion: String = "aegis.seed/v1",
    val epoch: Int = 0,
    val algorithm: String,
    val keyFactoryAlg: String,
    val signedAt: String,
    val fnv1a64Hex: String,
    val sha256Hex: String,
    val publicKeyBase64: String,
    val signatureBase64: String,
    val canonicalSeedJson: String,
) {
    fun toJson(): String {
        val pretty = Json { prettyPrint = true }
        val obj = buildJsonObject {
            put("schemaVersion", schemaVersion)
            put("epoch", epoch)
            put("algorithm", algorithm)
            put("keyFactoryAlg", keyFactoryAlg)
            put("signedAt", signedAt)
            put("fnv1a64Hex", fnv1a64Hex)
            put("sha256Hex", sha256Hex)
            put("publicKeyBase64", publicKeyBase64)
            put("signatureBase64", signatureBase64)
            put("canonicalSeedJson", canonicalSeedJson)
        }
        return pretty.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), obj)
    }

    companion object {
        fun parseJson(raw: String): SignedSeedEnvelope {
            val obj = Json.parseToJsonElement(raw).jsonObject
            return SignedSeedEnvelope(
                schemaVersion = obj["schemaVersion"]?.jsonPrimitive?.content ?: "aegis.seed/v1",
                epoch = obj["epoch"]?.jsonPrimitive?.int ?: 0,
                algorithm = obj.getValue("algorithm").jsonPrimitive.content,
                keyFactoryAlg = obj["keyFactoryAlg"]?.jsonPrimitive?.content ?: if (obj.getValue("algorithm").jsonPrimitive.content == "Ed25519") "Ed25519" else "EC",
                signedAt = obj["signedAt"]?.jsonPrimitive?.content.orEmpty(),
                fnv1a64Hex = obj.getValue("fnv1a64Hex").jsonPrimitive.content,
                sha256Hex = obj.getValue("sha256Hex").jsonPrimitive.content,
                publicKeyBase64 = obj.getValue("publicKeyBase64").jsonPrimitive.content,
                signatureBase64 = obj.getValue("signatureBase64").jsonPrimitive.content,
                canonicalSeedJson = obj.getValue("canonicalSeedJson").jsonPrimitive.content,
            )
        }
    }
}

data class SeedVerificationResult(
    val verified: Boolean,
    val sha256Matches: Boolean,
    val fnv1a64Matches: Boolean,
    val signatureMatches: Boolean,
    val pinnedKeyMatches: Boolean,
    val detail: String,
)

/**
 * Pure-JVM & Android API 24..36 compatible cryptographic seed signer/verifier.
 * Prefers Ed25519 (JDK 15+ / Android 13+) and falls back cleanly to ECDSA-P256 (SHA256withECDSA) on older Android APIs.
 */
object AegisSeedCrypto {

    fun sha256Hex(text: String): String = sha256Hex(text.toByteArray(Charsets.UTF_8))

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(String.format(Locale.US, "%02x", b))
        }
        return sb.toString()
    }

    fun generateKeyPair(): SeedKeyPair {
        return try {
            val gen = KeyPairGenerator.getInstance("Ed25519")
            val kp = gen.generateKeyPair()
            SeedKeyPair(
                algorithm = "Ed25519",
                keyFactoryAlg = "Ed25519",
                keyPair = kp,
                publicKeyBase64 = encodeBase64(kp.public.encoded),
            )
        } catch (_: Exception) {
            val gen = KeyPairGenerator.getInstance("EC")
            gen.initialize(ECGenParameterSpec("secp256r1"))
            val kp = gen.generateKeyPair()
            SeedKeyPair(
                algorithm = "SHA256withECDSA",
                keyFactoryAlg = "EC",
                keyPair = kp,
                publicKeyBase64 = encodeBase64(kp.public.encoded),
            )
        }
    }

    fun signSeed(canonicalSeedJson: String, seedKeyPair: SeedKeyPair, epoch: Int = 0): SignedSeedEnvelope {
        val bytes = canonicalSeedJson.toByteArray(Charsets.UTF_8)
        val sha256 = sha256Hex(bytes)
        val fnv = fnv1a64Hex(canonicalSeedJson)
        val sig = Signature.getInstance(seedKeyPair.algorithm)
        sig.initSign(seedKeyPair.keyPair.private)
        sig.update(bytes)
        val sigBytes = sig.sign()
        val now = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
        return SignedSeedEnvelope(
            epoch = epoch,
            algorithm = seedKeyPair.algorithm,
            keyFactoryAlg = seedKeyPair.keyFactoryAlg,
            signedAt = now,
            fnv1a64Hex = fnv,
            sha256Hex = sha256,
            publicKeyBase64 = seedKeyPair.publicKeyBase64,
            signatureBase64 = encodeBase64(sigBytes),
            canonicalSeedJson = canonicalSeedJson,
        )
    }

    fun verifyEnvelope(
        envelope: SignedSeedEnvelope,
        trustedPublicKeyBase64: String? = null,
    ): SeedVerificationResult {
        val bytes = envelope.canonicalSeedJson.toByteArray(Charsets.UTF_8)
        val computedSha = sha256Hex(bytes)
        val computedFnv = fnv1a64Hex(envelope.canonicalSeedJson)
        val shaOk = computedSha.equals(envelope.sha256Hex, ignoreCase = true)
        val fnvOk = computedFnv.equals(envelope.fnv1a64Hex, ignoreCase = true)
        val pinnedOk = trustedPublicKeyBase64.isNullOrBlank() || trustedPublicKeyBase64.trim() == envelope.publicKeyBase64.trim()

        val sigOk = try {
            val pubBytes = decodeBase64(envelope.publicKeyBase64)
            val sigBytes = decodeBase64(envelope.signatureBase64)
            val pubKey = KeyFactory.getInstance(envelope.keyFactoryAlg).generatePublic(X509EncodedKeySpec(pubBytes))
            val verifier = Signature.getInstance(envelope.algorithm)
            verifier.initVerify(pubKey)
            verifier.update(bytes)
            verifier.verify(sigBytes)
        } catch (_: Exception) {
            false
        }

        val allOk = shaOk && fnvOk && pinnedOk && sigOk
        val detail = if (allOk) {
            "verified (${envelope.algorithm} · sha256=${computedSha.take(16)}.. · fnv1a64=$computedFnv)"
        } else {
            "rejected (sha256=$shaOk, fnv1a64=$fnvOk, pinnedKey=$pinnedOk, signature=$sigOk)"
        }
        return SeedVerificationResult(
            verified = allOk,
            sha256Matches = shaOk,
            fnv1a64Matches = fnvOk,
            signatureMatches = sigOk,
            pinnedKeyMatches = pinnedOk,
            detail = detail,
        )
    }

    // Pure-Kotlin RFC 4648 Base64 codec (API 24+ & pure JVM safe with zero Android framework dependency)
    private const val B64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    fun encodeBase64(input: ByteArray): String {
        val out = StringBuilder((input.size + 2) / 3 * 4)
        var i = 0
        while (i < input.size) {
            val b0 = input[i++].toInt() and 0xFF
            val hasB1 = i < input.size
            val b1 = if (hasB1) input[i++].toInt() and 0xFF else 0
            val hasB2 = i < input.size
            val b2 = if (hasB2) input[i++].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(B64_ALPHABET[(triple ushr 18) and 0x3F])
            out.append(B64_ALPHABET[(triple ushr 12) and 0x3F])
            out.append(if (hasB1) B64_ALPHABET[(triple ushr 6) and 0x3F] else '=')
            out.append(if (hasB2) B64_ALPHABET[triple and 0x3F] else '=')
        }
        return out.toString()
    }

    fun decodeBase64(input: String): ByteArray {
        val clean = input.filter { !it.isWhitespace() }
        val table = IntArray(128) { -1 }
        B64_ALPHABET.forEachIndexed { idx, ch -> table[ch.code] = idx }
        val out = ArrayList<Byte>(clean.length * 3 / 4)
        var i = 0
        while (i + 3 < clean.length) {
            val c0 = table[clean[i].code]
            val c1 = table[clean[i + 1].code]
            val c2 = if (clean[i + 2] == '=') -1 else table[clean[i + 2].code]
            val c3 = if (clean[i + 3] == '=') -1 else table[clean[i + 3].code]
            out.add(((c0 shl 2) or (c1 ushr 4)).toByte())
            if (c2 >= 0) out.add((((c1 and 0x0F) shl 4) or (c2 ushr 2)).toByte())
            if (c3 >= 0) out.add((((c2 and 0x03) shl 6) or c3).toByte())
            i += 4
        }
        return out.toByteArray()
    }
}
