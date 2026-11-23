# @aegis/registry-broker — AWS Lambda Entitlement Broker (`eu-north-1`)

Stateless HTTP API Gateway + AWS Lambda (Node.js 22 / `arm64`) broker for monetising **`@aegis-itsm/*`** ServiceNow-rival plugin packs hosted in Amazon S3 (`eu-north-1`).

## How It Works
1. **Publish from your personal Aegis Android Console**:
   - Open **Studio → Channel 17 (BYOC Ed25519 Pricing & Plugin Registry)**.
   - Tap **Sign & Publish Registry to S3** to upload signed `registry/index.json`, `registry/public/*` (free), and `registry/commercial/*` (paid) bundles to your `eu-north-1` bucket.
   - Tap **Copy Publisher PubKey** and **Mint Signed Licence** to generate a customer `aegis_lic_v1.<payload>.<sig>` bearer token.
2. **Deploy this broker to `eu-north-1`**:
   ```bash
   cd infra/registry-broker
   npm install
   sam build
   sam deploy \
     --region eu-north-1 \
     --stack-name aegis-itsm-registry-broker \
     --capabilities CAPABILITY_IAM \
     --resolve-s3 \
     --parameter-overrides \
       S3BucketName="aegis-sovereign-seed-eu-north-1" \
       S3KeyPrefix="aegis/" \
       PublisherPublicKeyBase64="<PASTE_PUBKEY_FROM_ANDROID_CONSOLE>"
   ```
3. **Test a customer plugin download**:
   ```bash
   curl -X POST "https://<API_ID>.execute-api.eu-north-1.amazonaws.com/v1/registry/download" \
     -H "Authorization: Bearer <PASTE_AEGIS_LIC_V1_TOKEN>" \
     -H "Content-Type: application/json" \
     -d '{"pluginId":"@aegis-itsm/snow-migrator","version":"1.0.0"}'
   ```
   Returns a **60-second S3 pre-signed URL** (`downloadUrl`) if and only if the Ed25519 licence signature is valid, unexpired, and entitled to `@aegis-itsm/snow-migrator`.
