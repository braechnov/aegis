# @aegis/telemetry-broker — Real-Time WebSocket & Legacy-TV XHR Telemetry Broker

Zero-dependency Node.js 22 service implementing **RFC 6455 WebSocket** fan-out plus an **HTTP/XHR polling fallback** for legacy Panasonic TV browsers. Connects the **Aegis Android Console**, **10-ft TV Wallboard (`docs/index.html`)**, and **QR-paired mobile remotes** in real time.

## Endpoints

| Protocol / Method | Path | Auth | Behavior |
| :--- | :--- | :--- | :--- |
| `WS` / `WSS` | `/v1/telemetry` (or `/`) | Optional `?token=` or `Authorization: Bearer` | Real-time bidirectional telemetry (`kernel.telemetry`) and remote control (`channel.select`, `autocycle.toggle`, `hello`, `ping`). |
| `GET` | `/v1/telemetry` | Optional token | Legacy Panasonic TV XHR proxy polling endpoint returning the latest cached `kernel.telemetry` JSON envelope. |
| `POST` | `/v1/telemetry` | Optional token | Accepts JSON `kernel.telemetry`, `channel.select`, or `autocycle.toggle` messages from XHR-fallback TVs or CI webhooks and broadcasts to all WS peers. |
| `GET` | `/health` | Public | Lightweight readiness probe (`ok`, `clients`, `activeChannel`, `autoCycle`, `framesIngested`, `uptimeSec`). |

## Quick Start (Local)

```bash
cd infra/telemetry-broker
# Open local mode (LAN/dev):
npm start

# Authenticated mode (recommended for public / Cloud Run):
AEGIS_BROKER_TOKEN="replace-with-strong-token" PORT=8787 npm start

# Run automated integration tests:
npm test
```

## Connect the TV Wallboard & Android Console

1. **TV Wallboard (`docs/index.html`):**
   Open your GitHub Pages wallboard URL with the `?ws=` query parameter:
   ```text
   https://<owner>.github.io/<repo>/?ws=wss://<your-broker-host>/v1/telemetry?token=<TOKEN>
   ```
   The **WebSocket Health** telemetry row transitions from `Reconnecting` to green **`Connected (native)`** (or **`Connected (xhr-poll-proxy)`** on legacy TV browsers without WebSockets).

2. **Aegis Android Console:**
   Open **Studio → TV Broadcast → Live WebSocket Telemetry Broker**, paste your `ws://` or `wss://` broker URL (and optional token), and tap **Connect Broker**. Channel switches and manual snapshot pushes stream immediately to every connected TV wallboard.

## Deploy with Docker / Cloud Run

```bash
docker build -t aegis-telemetry-broker infra/telemetry-broker
docker run -p 8787:8787 -e AEGIS_BROKER_TOKEN="your-secret" aegis-telemetry-broker
```

Or deploy directly to Google Cloud Run (supports WebSockets natively):
```bash
gcloud run deploy aegis-telemetry-broker \
  --source infra/telemetry-broker \
  --region europe-west1 \
  --port 8787 \
  --set-env-vars AEGIS_BROKER_TOKEN="your-secret" \
  --allow-unauthenticated
```
