package com.example.aegis

import com.example.aegis.boot.AegisItsmPluginRegistry
import com.example.aegis.boot.AegisSeedCrypto
import com.example.studio.kernel.PiumartaKernel
import com.example.studio.kernel.PiumartaMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AegisMarketplaceHotSwapTest {

    @Test
    fun `every marketplace plugin has a target vtable and 3 signed semver releases`() {
        val keys = AegisSeedCrypto.generateKeyPair()
        assertEquals(6, AegisItsmPluginRegistry.catalog.size)
        AegisItsmPluginRegistry.catalog.forEach { plugin ->
            assertTrue("Missing targetVTableName for ${plugin.pluginId}", plugin.targetVTableName.endsWith("_vt"))
            assertEquals("Expected 3 versionHistory entries for ${plugin.pluginId}", 3, plugin.versionHistory.size)
            assertEquals(
                "Latest versionHistory entry must match plugin.version for ${plugin.pluginId}",
                plugin.version,
                plugin.versionHistory.first().version,
            )
            // Every historical release must sign and verify cleanly
            plugin.versionHistory.forEach { rel ->
                val bundle = AegisItsmPluginRegistry.signPluginBundle(plugin, keys, versionOverride = rel.version)
                val check = AegisItsmPluginRegistry.verifyPluginBundle(bundle, keys.publicKeyBase64)
                assertTrue("Historical release ${plugin.pluginId}@${rel.version} failed verification", check.valid)
                assertEquals(rel.version, bundle.plugin.version)
            }
        }
    }

    @Test
    fun `hotSwapPluginVTable installs upgrades and rolls back in place while preserving vtable pointer identity`() {
        val kernel = PiumartaKernel()
        val plugin = AegisItsmPluginRegistry.catalog.first { it.pluginId == "@aegis-itsm/snow-migrator" }
        val startEpoch = kernel.snapshot().epoch

        // 1. Cold install v1.0.0
        val r1 = kernel.hotSwapPluginVTable(
            vtableName = plugin.targetVTableName,
            pluginId = plugin.pluginId,
            version = "1.0.0",
            sha256Short = "sha100000000",
            methods = mapOf(
                "version" to PiumartaMethod { _, _ -> "${plugin.pluginId}@1.0.0" },
                "execute" to PiumartaMethod { _, arg -> "V1_EXEC:$arg" },
            ),
            slots = mapOf("tier" to plugin.tier.id),
        )
        assertEquals(null, r1.previousVersion)
        assertEquals("1.0.0", r1.newVersion)
        assertEquals(startEpoch + 1, r1.newEpoch)
        assertEquals("V1_EXEC:1.0.0", r1.liveProbeOutput)

        val vtRefAfterInstall = kernel.findVTable(plugin.targetVTableName)
        assertNotNull(vtRefAfterInstall)
        assertEquals("${plugin.pluginId}@1.0.0", kernel.send(plugin.targetVTableName, "version", null))

        // 2. Live hot-swap upgrade v1.0.0 -> v1.2.0
        val r2 = kernel.hotSwapPluginVTable(
            vtableName = plugin.targetVTableName,
            pluginId = plugin.pluginId,
            version = "1.2.0",
            sha256Short = "sha120000000",
            methods = mapOf(
                "version" to PiumartaMethod { _, _ -> "${plugin.pluginId}@1.2.0" },
                "execute" to PiumartaMethod { _, arg -> "V12_EXEC:$arg" },
                "diffSchema" to PiumartaMethod { _, _ -> "DIFF_OK_1.2.0" },
            ),
        )
        assertEquals("1.0.0", r2.previousVersion)
        assertEquals("1.2.0", r2.newVersion)
        assertEquals(startEpoch + 2, r2.newEpoch)
        assertEquals("V12_EXEC:1.2.0", r2.liveProbeOutput)

        // VTable pointer identity must be preserved in-place
        val vtRefAfterUpgrade = kernel.findVTable(plugin.targetVTableName)
        assertSame(vtRefAfterInstall, vtRefAfterUpgrade)
        assertEquals("${plugin.pluginId}@1.2.0", kernel.send(plugin.targetVTableName, "version", null))
        assertEquals("DIFF_OK_1.2.0", kernel.send(plugin.targetVTableName, "diffSchema", null))

        val vtSnap = kernel.snapshot().vtables.first { it.name == plugin.targetVTableName }
        assertEquals("1.2.0", vtSnap.slots.first { it.key == "active_version" }.value)
        assertEquals("1.0.0", vtSnap.slots.first { it.key == "previous_version" }.value)
        assertEquals("LIVE_SWAPPED", vtSnap.slots.first { it.key == "hotswap_state" }.value)

        // 3. Rollback v1.2.0 -> v1.1.0
        val r3 = kernel.hotSwapPluginVTable(
            vtableName = plugin.targetVTableName,
            pluginId = plugin.pluginId,
            version = "1.1.0",
            sha256Short = "sha110000000",
            methods = mapOf(
                "version" to PiumartaMethod { _, _ -> "${plugin.pluginId}@1.1.0" },
                "execute" to PiumartaMethod { _, arg -> "V11_ROLLBACK:$arg" },
            ),
        )
        assertEquals("1.2.0", r3.previousVersion)
        assertEquals("1.1.0", r3.newVersion)
        assertEquals(startEpoch + 3, r3.newEpoch)
        assertEquals("V11_ROLLBACK:1.1.0", kernel.send(plugin.targetVTableName, "execute", "1.1.0"))
        assertSame(vtRefAfterInstall, kernel.findVTable(plugin.targetVTableName))
    }
}
