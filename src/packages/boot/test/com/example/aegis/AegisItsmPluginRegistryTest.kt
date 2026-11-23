package com.example.aegis

import com.example.aegis.boot.AegisItsmPluginRegistry
import com.example.aegis.boot.AegisSeedCrypto
import com.example.aegis.boot.ItsmPluginTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AegisItsmPluginRegistryTest {

    @Test
    fun `all 6 servicenow-rival plugins sign and verify cleanly and reject tampering`() {
        val publisherKeys = AegisSeedCrypto.generateKeyPair()
        val bundles = AegisItsmPluginRegistry.catalog.map { plugin ->
            AegisItsmPluginRegistry.signPluginBundle(plugin, publisherKeys)
        }
        assertEquals(6, bundles.size)
        bundles.forEach { b ->
            val res = AegisItsmPluginRegistry.verifyPluginBundle(b, publisherKeys.publicKeyBase64)
            assertTrue("Expected valid signature for ${b.plugin.pluginId}: ${res.detail}", res.valid)
        }

        // Tamper with payload -> must fail both SHA-256 and signature
        val tampered = bundles.first().copy(
            canonicalPayloadJson = bundles.first().canonicalPayloadJson + " ",
        )
        val tamperedRes = AegisItsmPluginRegistry.verifyPluginBundle(tampered, publisherKeys.publicKeyBase64)
        assertFalse(tamperedRes.valid)
        assertFalse(tamperedRes.sha256Valid)
        assertFalse(tamperedRes.signatureValid)

        val indexJson = AegisItsmPluginRegistry.buildSignedRegistryIndexJson(bundles, publisherKeys, "eu-north-1")
        assertTrue(indexJson.contains("@aegis-itsm/snow-migrator"))
        assertTrue(indexJson.contains("registry/commercial/aegis-itsm-snow-migrator@1.2.0.aegis-pkg.json"))
        assertTrue(indexJson.contains("eu-north-1"))
    }

    @Test
    fun `customer licences enforce tier entitlements, expiry, and bearer token round-trip`() {
        val publisherKeys = AegisSeedCrypto.generateKeyPair()
        val now = 1_800_000_000L

        val proLicence = AegisItsmPluginRegistry.mintOrgLicence(
            orgName = "Nordic Bank Ops",
            tier = ItsmPluginTier.PRO,
            validDays = 365,
            airGappedAllowed = false,
            publisherKeyPair = publisherKeys,
            nowEpochSec = now,
        )

        // Pro can install @aegis-itsm/snow-migrator
        val proOk = AegisItsmPluginRegistry.verifyBearerToken(
            token = proLicence.bearerToken,
            trustedPublisherPublicKeyBase64 = publisherKeys.publicKeyBase64,
            algorithm = proLicence.algorithm,
            keyFactoryAlg = proLicence.keyFactoryAlg,
            requestedPluginId = "@aegis-itsm/snow-migrator",
            nowEpochSec = now + 60,
        )
        assertTrue(proOk.valid)

        // Pro CANNOT install Enterprise-only @aegis-itsm/grc-prov-audit
        val proDenied = AegisItsmPluginRegistry.verifyBearerToken(
            token = proLicence.bearerToken,
            trustedPublisherPublicKeyBase64 = publisherKeys.publicKeyBase64,
            algorithm = proLicence.algorithm,
            keyFactoryAlg = proLicence.keyFactoryAlg,
            requestedPluginId = "@aegis-itsm/grc-prov-audit",
            nowEpochSec = now + 60,
        )
        assertFalse(proDenied.valid)
        assertTrue(proDenied.signatureValid)
        assertFalse(proDenied.entitledForPlugin)

        // Expired licence is rejected
        val expired = AegisItsmPluginRegistry.verifyOrgLicence(
            licence = proLicence,
            requestedPluginId = "@aegis-itsm/snow-migrator",
            trustedPublisherPublicKeyBase64 = publisherKeys.publicKeyBase64,
            nowEpochSec = proLicence.expiresAtEpochSec + 10,
        )
        assertFalse(expired.valid)
        assertFalse(expired.notExpired)
    }
}
