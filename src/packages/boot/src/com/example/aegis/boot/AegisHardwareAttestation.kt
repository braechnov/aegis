package com.example.aegis.boot

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class HardwareKeyRecord(
    val keyId: String,
    val alias: String,
    val algorithm: String,
    val backing: String, // "ANDROID_KEYSTORE_STRONGBOX" | "ANDROID_KEYSTORE_TEE" | "ANDROID_KEYSTORE_SW" | "JVM_EPHEMERAL_FALLBACK"
    val hardwareBacked: Boolean,
    val publicKeyBase64: String,
    val createdAtIso: String,
    val revoked: Boolean = false,
)

data class AttestationPolicySnapshot(
    val activeKey: HardwareKeyRecord,
    val revokedKeyIds: List<String>,
    val rotationCount: Int,
    val manifestRevocationJson: String,
)

/**
 * P11 Hardware-Backed Key Attestation, Rotation & Revocation Registry.
 * Provisions ECDSA-P256 signing keys inside the Android Keystore (StrongBox / TEE when available)
 * with graceful fallback to JVM software keys during headless unit tests, and enforces
 * revocation list (CRL) checks before accepting any SignedSeedEnvelope.
 */
class AegisHardwareAttestationManager {
    private val revokedKeys = LinkedHashSet<String>()
    private val history = mutableListOf<HardwareKeyRecord>()
    private var activeKeyPair: SeedKeyPair? = null
    private var rotationCounter = 0

    private fun nowIso(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())

    @Synchronized
    fun ensureActiveKey(): HardwareKeyRecord {
        history.lastOrNull { !it.revoked }?.let { return it }
        return rotateSigningKey(revokePrevious = false)
    }

    @Synchronized
    fun rotateSigningKey(revokePrevious: Boolean = true): HardwareKeyRecord {
        if (revokePrevious) {
            history.lastOrNull { !it.revoked }?.let { prev ->
                revokedKeys.add(prev.keyId)
                val idx = history.indexOfFirst { it.keyId == prev.keyId }
                if (idx >= 0) history[idx] = prev.copy(revoked = true)
            }
        }
        rotationCounter++
        val keyId = "aegis-hw-k$rotationCounter-${System.currentTimeMillis() % 10000}"
        val alias = "aegis_seed_signer_$keyId"
        val created = tryProvisionAndroidKeystoreKey(keyId, alias) ?: provisionJvmFallbackKey(keyId, alias)
        history.add(created)
        return created
    }

    @Synchronized
    fun revokeKey(keyId: String): Boolean {
        val idx = history.indexOfFirst { it.keyId == keyId }
        if (idx < 0) return false
        revokedKeys.add(keyId)
        history[idx] = history[idx].copy(revoked = true)
        if (history.none { !it.revoked }) {
            rotateSigningKey(revokePrevious = false)
        }
        return true
    }

    @Synchronized
    fun signCanonicalSeed(canonicalSeedJson: String, epoch: Int = 0): SignedSeedEnvelope {
        val rec = ensureActiveKey()
        val bytes = canonicalSeedJson.toByteArray(Charsets.UTF_8)
        val sha256 = AegisSeedCrypto.sha256Hex(bytes)
        val fnv = com.example.aegis.kernel.fnv1a64Hex(canonicalSeedJson)

        val sigBytes: ByteArray = if (rec.backing.startsWith("ANDROID_KEYSTORE")) {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val priv = ks.getKey(rec.alias, null) as java.security.PrivateKey
            Signature.getInstance("SHA256withECDSA").run {
                initSign(priv)
                update(bytes)
                sign()
            }
        } else {
            val kp = activeKeyPair ?: AegisSeedCrypto.generateKeyPair().also { activeKeyPair = it }
            Signature.getInstance(kp.algorithm).run {
                initSign(kp.keyPair.private)
                update(bytes)
                sign()
            }
        }

        return SignedSeedEnvelope(
            schemaVersion = "aegis.seed/v1",
            epoch = epoch,
            algorithm = if (rec.backing.startsWith("ANDROID_KEYSTORE")) "SHA256withECDSA" else rec.algorithm,
            keyFactoryAlg = if (rec.algorithm == "Ed25519") "Ed25519" else "EC",
            signedAt = nowIso(),
            fnv1a64Hex = fnv,
            sha256Hex = sha256,
            publicKeyBase64 = rec.publicKeyBase64,
            signatureBase64 = AegisSeedCrypto.encodeBase64(sigBytes),
            canonicalSeedJson = canonicalSeedJson,
        )
    }

    @Synchronized
    fun verifyEnvelopeWithRevocation(envelope: SignedSeedEnvelope): SeedVerificationResult {
        val matchingRevoked = history.firstOrNull { it.revoked && it.publicKeyBase64 == envelope.publicKeyBase64 }
        if (matchingRevoked != null) {
            return SeedVerificationResult(
                verified = false,
                sha256Matches = false,
                fnv1a64Matches = false,
                signatureMatches = false,
                pinnedKeyMatches = false,
                detail = "REJECTED: signing key '${matchingRevoked.keyId}' is in the hardware revocation list (CRL)",
            )
        }
        return AegisSeedCrypto.verifyEnvelope(envelope)
    }

    @Synchronized
    fun snapshot(): AttestationPolicySnapshot {
        val active = ensureActiveKey()
        val revokedJson = revokedKeys.joinToString(prefix = "[", postfix = "]") { "\"$it\"" }
        val manifestSnippet = """
            {
              "attestation": {
                "activeKeyId": "${active.keyId}",
                "backing": "${active.backing}",
                "hardwareBacked": ${active.hardwareBacked},
                "algorithm": "${active.algorithm}",
                "publicKeyBase64": "${active.publicKeyBase64}",
                "revokedKeyIds": $revokedJson
              }
            }
        """.trimIndent()
        return AttestationPolicySnapshot(
            activeKey = active,
            revokedKeyIds = revokedKeys.toList(),
            rotationCount = rotationCounter,
            manifestRevocationJson = manifestSnippet,
        )
    }

    @Synchronized
    fun exportRevocationStateJson(): String {
        val revokedJson = revokedKeys.joinToString(prefix = "[", postfix = "]") { "\"$it\"" }
        return """{"rotationCount":$rotationCounter,"revokedKeyIds":$revokedJson}"""
    }

    @Synchronized
    fun restoreRevocationStateJson(rawJson: String) {
        runCatching {
            val obj = kotlinx.serialization.json.Json.parseToJsonElement(rawJson).let {
                it as? kotlinx.serialization.json.JsonObject
            } ?: return
            val savedRot = (obj["rotationCount"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull()
            if (savedRot != null && savedRot > rotationCounter) {
                rotationCounter = savedRot
            }
            val arr = obj["revokedKeyIds"] as? kotlinx.serialization.json.JsonArray
            arr?.forEach { elem ->
                val id = (elem as? kotlinx.serialization.json.JsonPrimitive)?.content
                if (!id.isNullOrBlank()) revokedKeys.add(id)
            }
        }
    }

    private fun tryProvisionAndroidKeystoreKey(keyId: String, alias: String): HardwareKeyRecord? {
        return try {
            val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore")
            val specBuilder = KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
            )
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)

            var strongBoxUsed = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    specBuilder.setIsStrongBoxBacked(true)
                    kpg.initialize(specBuilder.build())
                    kpg.generateKeyPair()
                    strongBoxUsed = true
                } catch (_: Throwable) {
                    val teeSpec = KeyGenParameterSpec.Builder(
                        alias,
                        KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
                    )
                        .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                        .setDigests(KeyProperties.DIGEST_SHA256)
                        .build()
                    kpg.initialize(teeSpec)
                    kpg.generateKeyPair()
                }
            } else {
                kpg.initialize(specBuilder.build())
                kpg.generateKeyPair()
            }

            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val cert = ks.getCertificate(alias) ?: return null
            val priv = ks.getKey(alias, null) as? java.security.PrivateKey
            val hwBacked = if (priv != null) {
                runCatching {
                    val factory = KeyFactory.getInstance(priv.algorithm, "AndroidKeyStore")
                    val info = factory.getKeySpec(priv, KeyInfo::class.java)
                    @Suppress("DEPRECATION")
                    info.isInsideSecureHardware
                }.getOrDefault(strongBoxUsed)
            } else strongBoxUsed

            val backing = when {
                strongBoxUsed -> "ANDROID_KEYSTORE_STRONGBOX"
                hwBacked -> "ANDROID_KEYSTORE_TEE"
                else -> "ANDROID_KEYSTORE_SW"
            }
            HardwareKeyRecord(
                keyId = keyId,
                alias = alias,
                algorithm = "SHA256withECDSA",
                backing = backing,
                hardwareBacked = hwBacked,
                publicKeyBase64 = AegisSeedCrypto.encodeBase64(cert.publicKey.encoded),
                createdAtIso = nowIso(),
                revoked = false,
            )
        } catch (_: Throwable) {
            null
        }
    }

    private fun provisionJvmFallbackKey(keyId: String, alias: String): HardwareKeyRecord {
        val kp = AegisSeedCrypto.generateKeyPair()
        activeKeyPair = kp
        return HardwareKeyRecord(
            keyId = keyId,
            alias = alias,
            algorithm = kp.algorithm,
            backing = "JVM_EPHEMERAL_FALLBACK",
            hardwareBacked = false,
            publicKeyBase64 = kp.publicKeyBase64,
            createdAtIso = nowIso(),
            revoked = false,
        )
    }
}
