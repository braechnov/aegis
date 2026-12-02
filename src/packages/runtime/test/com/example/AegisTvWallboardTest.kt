package com.example

import com.example.runtime.AegisLanTvServer
import com.example.runtime.AegisTvWallboardRenderer
import com.example.runtime.TvChannelSummary
import com.example.runtime.TvKanbanSummary
import com.example.runtime.TvWallboardSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger

class AegisTvWallboardTest {

    private fun sampleSnapshot(channel: Int = 2): TvWallboardSnapshot = TvWallboardSnapshot(
        projectName = "aegis",
        epoch0Hash = "fnv1a64:deadbeef12345678",
        epoch0ObjectCount = 21,
        vts46To48Pass = 43,
        vts46To48Total = 43,
        vts01To45Pass = 41,
        vts01To45Total = 41,
        sovereignMountPath = "/obj/aegis",
        mountedVTablesCount = 52,
        piumartaEpoch = 7,
        monorepoPackages = listOf("@aegis/app", "@aegis/kernel", "@aegis/boot", "@aegis/runtime"),
        activeChannel = channel,
        activeSdlcPhase = "P2 · Implement",
        s3Mode = "LOCAL_FALLBACK_UNCONFIGURED",
        s3BucketDisplay = "aegis-sovereign-seed-eu-north-1",
        s3Region = "eu-north-1",
        copilotRole = "Architect",
        copilotModel = "Gemini Flash",
        copilotThreads = 2,
        kanban = TvKanbanSummary(backlog = 4, inProgress = 2, review = 1, done = 5),
        channels = (1..18).map { ch ->
            TvChannelSummary(
                channel = ch,
                routeId = "ch-$ch",
                title = "Channel $ch",
                category = "Aegis Studio",
                summary = "Operational telemetry for channel $ch",
            )
        },
        timestampIso = "12:00:00",
    )

    @Test
    fun `panasonic html is self-contained ES5 with zero external CDNs`() {
        val liveHtml = AegisTvWallboardRenderer.renderPanasonicHtml(sampleSnapshot(), livePollEnabled = true)
        val staticHtml = AegisTvWallboardRenderer.renderPanasonicHtml(sampleSnapshot(), livePollEnabled = false)

        assertTrue(liveHtml.contains("var LIVE_POLL = true;"))
        assertTrue(staticHtml.contains("var LIVE_POLL = false;"))
        assertTrue(liveHtml.contains("XMLHttpRequest"))
        assertTrue(liveHtml.contains("AEGIS · 10-FT TV WALLBOARD"))
        assertFalse("Must not use ES6 fetch() for legacy Panasonic browser compatibility", liveHtml.contains("fetch("))
        assertFalse("Must not depend on external stylesheet or script CDNs", liveHtml.contains("https://cdn"))
        assertFalse("Must pre-render initial channel title instead of Loading...", liveHtml.contains(">Loading...<"))
        assertTrue("Must pre-render active channel title server-side", liveHtml.contains("CH 02 &middot; Channel 2"))
        assertTrue(staticHtml.contains("Channel 18"))
        assertTrue("Must render bottom-right Mobile Remote QR dock", liveHtml.contains("id=\"qr-dock\""))
        assertTrue("Must encode mobile control WS endpoint", liveHtml.contains("wss://your-internal-aegis-stream.com"))
        assertTrue("Must include self-contained inline SVG QR encoder", liveHtml.contains("function generateQrSvg"))
    }

    @Test
    fun `embedded lan server serves live html, static html, json snapshot, health, favicon, and channel sync`() {
        val currentCh = AtomicInteger(1)
        val server = AegisLanTvServer(
            snapshotProvider = { sampleSnapshot(channel = currentCh.get()) },
            onChannelRequested = { ch -> currentCh.set(ch) },
        )
        try {
            val status = server.start(preferredPort = 0)
            assertTrue("Server should be running", status.isRunning)
            assertTrue("Bound port should be positive", status.port > 0)

            // 1. Live HTML at /tv and trailing slash /tv/
            val tvConn = (URL("http://127.0.0.1:${status.port}/tv/").openConnection() as HttpURLConnection)
            assertEquals(200, tvConn.responseCode)
            val tvBody = tvConn.inputStream.bufferedReader().readText()
            assertTrue(tvBody.contains("var LIVE_POLL = true;"))
            tvConn.disconnect()

            // 2. Standalone static HTML at /static
            val staticConn = (URL("http://127.0.0.1:${status.port}/static").openConnection() as HttpURLConnection)
            assertEquals(200, staticConn.responseCode)
            val staticBody = staticConn.inputStream.bufferedReader().readText()
            assertTrue(staticBody.contains("var LIVE_POLL = false;"))
            staticConn.disconnect()

            // 3. Remote channel switch via /api/channel?ch=9
            val chConn = (URL("http://127.0.0.1:${status.port}/api/channel?ch=9").openConnection() as HttpURLConnection)
            assertEquals(200, chConn.responseCode)
            val jsonBody = chConn.inputStream.bufferedReader().readText()
            assertEquals(9, currentCh.get())
            assertTrue(jsonBody.contains("\"activeChannel\":9"))
            assertTrue(jsonBody.contains("\"s3Region\":\"eu-north-1\""))
            chConn.disconnect()

            // 4. Health & favicon endpoints
            val healthConn = (URL("http://127.0.0.1:${status.port}/api/health").openConnection() as HttpURLConnection)
            assertEquals(200, healthConn.responseCode)
            assertTrue(healthConn.inputStream.bufferedReader().readText().contains("\"ok\":true"))
            healthConn.disconnect()

            val favConn = (URL("http://127.0.0.1:${status.port}/favicon.ico").openConnection() as HttpURLConnection)
            assertEquals(204, favConn.responseCode)
            favConn.disconnect()

            // 5. Loopback self-test probe
            val probeResult = server.probeLoopbackHealth()
            assertTrue("Expected PASS from loopback probe, got: $probeResult", probeResult.startsWith("PASS"))

            assertTrue("Server should track served requests", server.status().requestCount >= 5)
        } finally {
            val stopped = server.stop()
            assertFalse(stopped.isRunning)
        }
    }

    @Test
    fun `detects android emulator NAT addresses and builds valid SigV4 presigned S3 TV URL`() {
        assertTrue(AegisLanTvServer.isEmulatorNatAddress("10.0.2.15"))
        assertTrue(AegisLanTvServer.isEmulatorNatAddress("127.0.0.1"))
        assertFalse(AegisLanTvServer.isEmulatorNatAddress("192.168.1.42"))
        assertEquals("/tv", AegisLanTvServer.normalizePath("http://192.168.1.42:8080/tv/"))

        val s3 = com.example.studio.persistence.S3SigV4Client(
            com.example.studio.persistence.S3Config(
                bucket = "aegis-tv-bucket",
                region = "eu-north-1",
                endpoint = "https://s3.eu-north-1.amazonaws.com",
                keyPrefix = "aegis/",
                accessKeyId = "AKIAEXAMPLEKEY123456",
                secretAccessKey = "exampleSecretKeyValue1234567890abcdef",
            ),
        )
        val url = s3.generatePresignedGetUrl("tv/index.html", expiresSeconds = 604_800).getOrThrow()
        assertTrue(url.startsWith("https://s3.eu-north-1.amazonaws.com/aegis-tv-bucket/aegis/tv/index.html?"))
        assertTrue(url.contains("X-Amz-Algorithm=AWS4-HMAC-SHA256"))
        assertTrue(url.contains("X-Amz-Expires=604800"))
        assertTrue(url.contains("X-Amz-SignedHeaders=host"))
        assertTrue(Regex("X-Amz-Signature=[0-9a-f]{64}").containsMatchIn(url))

        val relayHtml = AegisTvWallboardRenderer.renderPanasonicHtml(
            snapshot = sampleSnapshot(),
            livePollEnabled = false,
            remotePollUrl = url,
        )
        assertTrue(relayHtml.contains("CLOUD S3 RELAY"))
        assertTrue(relayHtml.contains("X-Amz-Signature="))
    }

    @Test
    fun `panasonic html includes intuitive kernel command deck and direct controls`() {
        val html = AegisTvWallboardRenderer.renderPanasonicHtml(sampleSnapshot(channel = 5), livePollEnabled = true)
        assertTrue("Must include interactive kernel console panel", html.contains("id=\"kernel-console-panel\""))
        assertTrue("Must expose ES5 kernel send handler", html.contains("window.__aegisKernelSend"))
        assertTrue("Must expose ES5 Freddie ternary slot handler", html.contains("window.__aegisKernelSetSlot"))
        assertTrue("Must include kernel output log container", html.contains("id=\"kernel-log\""))
        assertFalse("Panasonic HTML must stay zero-CDN", html.contains("https://cdn"))
    }

    @Test
    fun `embedded lan server executes interactive kernel commands via api kernel endpoint`() {
        val received = mutableListOf<com.example.runtime.KernelRemoteCommand>()
        val server = AegisLanTvServer(
            snapshotProvider = { sampleSnapshot(channel = 5) },
            onKernelCommand = { cmd ->
                received += cmd
                com.example.runtime.KernelRemoteCommandResult(
                    ok = true,
                    output = "vtable=${cmd.vt} selector=${cmd.selector} action=${cmd.action} => OK",
                    epoch = 8,
                    vtable = cmd.vt,
                    action = cmd.action,
                )
            },
        )
        try {
            val status = server.start(preferredPort = 0)
            assertTrue(status.isRunning)

            // 1. Legacy Panasonic TV GET query form
            val getConn = (URL("http://127.0.0.1:${status.port}/api/kernel?action=send&vt=vtable_vt&selector=%23status").openConnection() as HttpURLConnection)
            assertEquals(200, getConn.responseCode)
            val getBody = getConn.inputStream.bufferedReader().readText()
            assertTrue("GET /api/kernel must return ok=true: $getBody", getBody.contains("\"ok\":true"))
            assertTrue("GET /api/kernel must include command output: $getBody", getBody.contains("selector=#status"))
            assertTrue("GET /api/kernel must embed refreshed snapshot: $getBody", getBody.contains("\"snapshot\":{"))
            getConn.disconnect()

            // 2. Modern POST JSON form for Freddie 4-state slot mutation
            val postConn = (URL("http://127.0.0.1:${status.port}/api/kernel").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            postConn.outputStream.use {
                it.write("""{"action":"slot","vt":"ternary_vt","slotKey":"tv_probe","slotValue":"ok","ternaryState":"RESOLVED"}""".toByteArray())
            }
            assertEquals(200, postConn.responseCode)
            val postBody = postConn.inputStream.bufferedReader().readText()
            assertTrue("POST /api/kernel must return ok=true: $postBody", postBody.contains("\"ok\":true"))
            assertEquals(2, received.size)
            assertEquals("slot", received[1].action)
            assertEquals("ternary_vt", received[1].vt)
            assertEquals("RESOLVED", received[1].ternaryState)
            postConn.disconnect()
        } finally {
            server.stop()
        }
    }

    @Test
    fun `telemetry broker protocol encodes and decodes kernel command and result frames`() {
        val cmdJson = com.example.runtime.TelemetryBrokerProtocol.encodeKernelCommand(
            commandId = "cmd-42",
            action = "send",
            vt = "ObjVfs_vt",
            selector = "#verify",
            arg = null,
        )
        val decoded = com.example.runtime.TelemetryBrokerProtocol.decodeInbound(cmdJson)
        assertTrue(decoded is com.example.runtime.TelemetryBrokerInboundEvent.KernelCommand)
        val kCmd = decoded as com.example.runtime.TelemetryBrokerInboundEvent.KernelCommand
        assertEquals("cmd-42", kCmd.commandId)
        assertEquals("ObjVfs_vt", kCmd.vt)
        assertEquals("#verify", kCmd.selector)

        val resJson = com.example.runtime.TelemetryBrokerProtocol.encodeKernelResult(
            commandId = "cmd-42",
            result = com.example.runtime.KernelRemoteCommandResult(
                ok = true,
                output = "ObjVfs_vt #verify => VERIFIED (+1)",
                epoch = 9,
                vtable = "ObjVfs_vt",
                action = "send",
            ),
            snapshot = sampleSnapshot(channel = 5),
        )
        assertTrue(resJson.contains("\"type\":\"kernel.result\""))
        assertTrue(resJson.contains("\"commandId\":\"cmd-42\""))
        assertTrue(resJson.contains("VERIFIED (+1)"))
    }
}

