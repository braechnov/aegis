package com.example.aegis

import com.example.aegis.boot.AegisRemoteSeedBooter
import com.example.aegis.boot.AegisSeedCrypto
import com.example.aegis.boot.SovereignSystemManifest
import com.example.aegis.boot.SovereignSystemPackager
import com.example.aegis.kernel.AegisGenesisKernel
import com.example.aegis.kernel.AegisSovereignOsBridge
import com.example.studio.kernel.PiumartaKernel
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress

/**
 * SEALED IMMUTABLE BDD/TDD SPECIFICATION FOR SINGLE-CONFIG SYSTEM PACKAGING &
 * CRYPTOGRAPHICALLY VERIFIED REMOTE-SEED OS COLD BOOT (RULES-001).
 *
 * Authored RED-FIRST prior to production code. Never weaken or edit assertions to force GREEN.
 */
class AegisRemoteSeedBootSpecTest {

    @Test
    fun `single declarative configuration file parses, validates, and rejects malformed manifests`() {
        val defaultJson = SovereignSystemManifest.defaultConfigJson()
        val parsed = SovereignSystemManifest.parseJson(defaultJson)
        assertTrue("Default manifest must validate cleanly", parsed.validate().isEmpty())
        assertTrue("Default endpoint must be HTTPS or HTTP", parsed.remoteSeedEndpointUrl.startsWith("http"))
        assertTrue("Default services list must be non-empty", parsed.services.isNotEmpty())

        val invalid = parsed.copy(systemId = "", remoteSeedEndpointUrl = "ftp://insecure", services = emptyList())
        val errors = invalid.validate()
        assertTrue("Malformed manifest must report >= 3 validation errors", errors.size >= 3)
    }

    @Test
    fun `cryptographic seed signing verifies authentic envelopes and rejects 1-byte tampering`() {
        val kernel = AegisGenesisKernel()
        val keyPair = AegisSeedCrypto.generateKeyPair()
        val canonicalSeed = kernel.exportCanonicalSeedJson()
        val envelope = AegisSeedCrypto.signSeed(canonicalSeed, keyPair)

        assertEquals(64, envelope.sha256Hex.length)
        assertEquals(16, envelope.fnv1a64Hex.length)
        assertTrue("Valid signed seed envelope must pass verification", AegisSeedCrypto.verifyEnvelope(envelope).verified)

        // Flip 1 character in payload -> must be cryptographically rejected
        val tampered = envelope.copy(canonicalSeedJson = envelope.canonicalSeedJson.replaceFirst("O00_Nil", "O00_Tam"))
        val tamperedCheck = AegisSeedCrypto.verifyEnvelope(tampered)
        assertFalse("Tampered seed payload MUST fail cryptographic verification", tamperedCheck.verified)
    }

    @Test
    fun `real HTTP remote-seed endpoint cold-boots a fresh kernel and blocks tampered remote seeds`() = runBlocking {
        val sourceKernel = AegisGenesisKernel()
        val expectedHash = sourceKernel.s_compileToImage().stage1Hash
        val keyPair = AegisSeedCrypto.generateKeyPair()
        val validEnvelope = AegisSeedCrypto.signSeed(sourceKernel.exportCanonicalSeedJson(), keyPair)
        val validJson = validEnvelope.toJson()

        val tamperedEnvelope = validEnvelope.copy(
            canonicalSeedJson = validEnvelope.canonicalSeedJson.replaceFirst("itsm:Incident", "itsm:Tampered"),
        )
        val tamperedJson = tamperedEnvelope.toJson()

        // Spin up a genuine local HTTP endpoint serving both valid and tampered remote seeds
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port
        server.createContext("/seed-epoch0.signed.json") { exchange ->
            val bytes = validJson.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/seed-tampered.signed.json") { exchange ->
            val bytes = tamperedJson.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()

        try {
            val targetKernel = AegisGenesisKernel()
            val piumarta = PiumartaKernel()
            val bridge = AegisSovereignOsBridge(targetKernel, piumarta)
            val booter = AegisRemoteSeedBooter(targetKernel, bridge)

            // 1. Authentic remote seed boot over live HTTP
            val bootResult = booter.bootFromRemoteEndpoint(
                endpointUrl = "http://127.0.0.1:$port/seed-epoch0.signed.json",
                trustedPublicKeyBase64 = validEnvelope.publicKeyBase64,
            )
            assertTrue("Authentic remote seed boot must succeed: ${bootResult.message}", bootResult.succeeded)
            assertTrue("Cryptographic signature must be verified", bootResult.signatureVerified)
            assertEquals("Hydrated fnv1a64 hash must match source epoch 0 hash", expectedHash, bootResult.hydratedFnv1a64)
            assertEquals("Booted kernel must contain 21 Epoch 0 objects", 21, targetKernel.epoch0Objects().size)

            // 2. Tampered remote seed over live HTTP MUST be rejected
            val badBoot = booter.bootFromRemoteEndpoint(
                endpointUrl = "http://127.0.0.1:$port/seed-tampered.signed.json",
                trustedPublicKeyBase64 = validEnvelope.publicKeyBase64,
            )
            assertFalse("Tampered remote seed MUST be rejected", badBoot.succeeded)
            assertFalse("Tampered signatureVerified must be false", badBoot.signatureVerified)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `single-config packager deterministically emits all 7 bootable OS artifacts and SHA256SUMS`() {
        val kernel = AegisGenesisKernel()
        val manifest = SovereignSystemManifest.parseJson(SovereignSystemManifest.defaultConfigJson())
        val keyPair = AegisSeedCrypto.generateKeyPair()
        val bundle = SovereignSystemPackager.packageSystem(manifest, kernel, keyPair)

        val paths = bundle.artifacts.map { it.relativePath }.toSet()
        assertEquals("Packager must emit exactly 7 system artifacts", 7, bundle.artifacts.size)
        assertTrue(paths.contains("system.aegis.json"))
        assertTrue(paths.contains("seed-epoch0.signed.json"))
        assertTrue(paths.contains("SHA256SUMS"))
        assertTrue(paths.contains("initramfs/init"))
        assertTrue(paths.contains("mkosi.conf"))
        assertTrue(paths.contains("firecracker-vm-config.json"))
        assertTrue(paths.contains("build-and-boot.sh"))

        val initScript = bundle.artifacts.first { it.relativePath == "initramfs/init" }.content
        assertTrue("POSIX init script must reference configured remote seed URL", initScript.contains(manifest.remoteSeedEndpointUrl))
        assertTrue("POSIX init script must verify SHA-256 before boot", initScript.contains("sha256sum"))
        assertEquals(64, bundle.bundleSha256.length)
    }
}
