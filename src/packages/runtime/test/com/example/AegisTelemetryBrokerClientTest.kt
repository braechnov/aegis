package com.example

import com.example.runtime.TelemetryBrokerInboundEvent
import com.example.runtime.TelemetryBrokerProtocol
import com.example.runtime.TvChannelSummary
import com.example.runtime.TvKanbanSummary
import com.example.runtime.TvWallboardSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AegisTelemetryBrokerClientTest {

    private fun sampleSnapshot() = TvWallboardSnapshot(
        projectName = "aegis",
        epoch0Hash = "fnv1a64-epoch0",
        epoch0ObjectCount = 21,
        vts46To48Pass = 43,
        vts46To48Total = 43,
        vts01To45Pass = 41,
        vts01To45Total = 41,
        sovereignMountPath = "/obj/aegis",
        mountedVTablesCount = 52,
        piumartaEpoch = 9,
        monorepoPackages = listOf("@aegis/kernel", "@aegis/runtime"),
        activeChannel = 4,
        activeSdlcPhase = "P2 · Implement (Gate 3)",
        s3Mode = "S3+LOCAL",
        s3BucketDisplay = "aegis-sovereign-seed-eu-north-1",
        s3Region = "eu-north-1",
        copilotRole = "Architect",
        copilotModel = "Gemini 3.8 Flash",
        copilotThreads = 2,
        kanban = TvKanbanSummary(1, 2, 1, 3),
        channels = listOf(
            TvChannelSummary(4, "delivery-specs", "Delivery & Specs", "SDLC", "Kanban & 36 LLDs"),
        ),
        timestampIso = "2026-11-22T15:00:00Z",
    )

    @Test
    fun `encodes hello, channel select, and telemetry envelope frames cleanly`() {
        val hello = TelemetryBrokerProtocol.encodeHello(channel = 5)
        assertTrue(hello.contains("\"type\":\"hello\""))
        assertTrue(hello.contains("\"channel\":5"))

        val ch = TelemetryBrokerProtocol.encodeChannelSelect(channel = 12)
        assertTrue(ch.contains("\"channel\":9")) // clamped to 1..9

        val envelope = TelemetryBrokerProtocol.encodeTelemetryEnvelope(
            snapshot = sampleSnapshot(),
            eventNote = "Live Android push",
        )
        assertTrue(envelope.contains("\"type\":\"kernel.telemetry\""))
        assertTrue(envelope.contains("\"piumartaEpoch\":9"))
        assertTrue(envelope.contains("\"eventNote\":\"Live Android push\""))
    }

    @Test
    fun `decodes inbound welcome, channel select, autocycle toggle, and error frames`() {
        val welcome = TelemetryBrokerProtocol.decodeInbound(
            """{"type":"welcome","clientId":"peer-3","connectedClients":4,"activeChannel":6,"autoCycle":true}""",
        )
        assertEquals(
            TelemetryBrokerInboundEvent.Welcome("peer-3", 4, 6, true),
            welcome,
        )

        val ch = TelemetryBrokerProtocol.decodeInbound("""{"type":"channel.select","channel":7}""")
        assertEquals(TelemetryBrokerInboundEvent.ChannelSelect(7), ch)

        val cycle = TelemetryBrokerProtocol.decodeInbound("""{"type":"autocycle.toggle","enabled":true}""")
        assertEquals(TelemetryBrokerInboundEvent.AutoCycleToggle(true), cycle)

        val err = TelemetryBrokerProtocol.decodeInbound("""{"type":"error","message":"Unauthorized"}""")
        assertEquals(TelemetryBrokerInboundEvent.BrokerError("Unauthorized"), err)
    }

    @Test
    fun `normalizes http, https, and bare hostnames into ws or wss broker urls`() {
        assertEquals("wss://broker.aegis.internal/v1/telemetry", TelemetryBrokerProtocol.normalizeBrokerUrl("https://broker.aegis.internal/v1/telemetry"))
        assertEquals("ws://10.0.2.2:8787/v1/telemetry", TelemetryBrokerProtocol.normalizeBrokerUrl("http://10.0.2.2:8787/v1/telemetry"))
        assertEquals("wss://your-internal-aegis-stream.com", TelemetryBrokerProtocol.normalizeBrokerUrl("your-internal-aegis-stream.com"))
    }
}
