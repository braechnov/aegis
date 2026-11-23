import crypto from "node:crypto";
import { S3Client, GetObjectCommand } from "@aws-sdk/client-s3";
import { getSignedUrl } from "@aws-sdk/s3-request-presigner";

const REGION = process.env.AWS_REGION || "eu-north-1";
const BUCKET = process.env.S3_BUCKET_NAME || "aegis-sovereign-seed-eu-north-1";
const KEY_PREFIX = (process.env.S3_KEY_PREFIX || "aegis/").replace(/^\/+/, "");
const PUBLISHER_PUBKEY_B64 = (process.env.AEGIS_PUBLISHER_PUBLIC_KEY_B64 || "").trim();
const PUBLISHER_ALG = (process.env.AEGIS_PUBLISHER_ALGORITHM || "Ed25519").trim();
const PRESIGN_TTL_SEC = Number(process.env.PRESIGN_TTL_SEC || "60");

const s3 = new S3Client({ region: REGION });

const COMMUNITY_PLUGINS = new Set(["@aegis-itsm/core"]);

function jsonResponse(statusCode, payload) {
  return {
    statusCode,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
    },
    body: JSON.stringify(payload),
  };
}

function pluginIdToSlug(pluginId) {
  return String(pluginId || "")
    .trim()
    .replace(/^@/, "")
    .replace(/\//g, "-");
}

function verifyBearerLicence(authHeader, requestedPluginId) {
  if (!PUBLISHER_PUBKEY_B64) {
    return { valid: false, reason: "Server misconfigured: AEGIS_PUBLISHER_PUBLIC_KEY_B64 is unset" };
  }
  const raw = String(authHeader || "").replace(/^Bearer\s+/i, "").trim();
  const parts = raw.split(".");
  if (parts.length !== 3 || parts[0] !== "aegis_lic_v1") {
    return { valid: false, reason: "Malformed aegis_lic_v1 bearer token" };
  }

  let payloadBytes;
  let payload;
  try {
    payloadBytes = Buffer.from(parts[1], "base64");
    payload = JSON.parse(payloadBytes.toString("utf8"));
  } catch {
    return { valid: false, reason: "Unable to decode licence payload JSON" };
  }

  let sigOk = false;
  try {
    const pubKey = crypto.createPublicKey({
      key: Buffer.from(PUBLISHER_PUBKEY_B64, "base64"),
      format: "der",
      type: "spki",
    });
    const sigBytes = Buffer.from(parts[2], "base64");
    if (PUBLISHER_ALG.toLowerCase() === "ed25519") {
      sigOk = crypto.verify(null, payloadBytes, pubKey, sigBytes);
    } else {
      sigOk = crypto.verify("sha256", payloadBytes, pubKey, sigBytes);
    }
  } catch (err) {
    return { valid: false, reason: `Signature verification error: ${err.message}` };
  }

  if (!sigOk) {
    return { valid: false, reason: "Invalid publisher signature on licence token" };
  }

  const nowSec = Math.floor(Date.now() / 1000);
  if (typeof payload.expiresAtEpochSec !== "number" || payload.expiresAtEpochSec <= nowSec) {
    return { valid: false, reason: `Licence ${payload.licenceId || "unknown"} has expired` };
  }

  const entitled = Array.isArray(payload.entitledPlugins) ? payload.entitledPlugins : [];
  if (
    requestedPluginId &&
    !COMMUNITY_PLUGINS.has(requestedPluginId) &&
    !entitled.includes("*") &&
    !entitled.includes(requestedPluginId)
  ) {
    return {
      valid: false,
      reason: `Tier '${payload.tier}' is not entitled to ${requestedPluginId}`,
    };
  }

  return { valid: true, payload };
}

export async function handler(event) {
  const method = event?.requestContext?.http?.method || event?.httpMethod || "GET";
  const path = event?.rawPath || event?.path || "/";

  // 1. Public signed registry catalog index
  if (method === "GET" && path.endsWith("/v1/registry/index.json")) {
    const cmd = new GetObjectCommand({
      Bucket: BUCKET,
      Key: `${KEY_PREFIX}registry/index.json`,
    });
    const url = await getSignedUrl(s3, cmd, { expiresIn: PRESIGN_TTL_SEC });
    return jsonResponse(200, {
      region: REGION,
      indexPresignedUrl: url,
      expiresInSeconds: PRESIGN_TTL_SEC,
    });
  }

  // 2. Entitlement-checked plugin bundle download (vends 60s S3 pre-signed URL)
  if (method === "POST" && path.endsWith("/v1/registry/download")) {
    let body = {};
    try {
      body = JSON.parse(event.body || "{}");
    } catch {
      return jsonResponse(400, { error: "Invalid JSON body" });
    }

    const pluginId = String(body.pluginId || "").trim();
    const version = String(body.version || "1.0.0").trim();
    if (!pluginId.startsWith("@aegis-itsm/")) {
      return jsonResponse(400, { error: "pluginId must be scoped under @aegis-itsm/*" });
    }
    if (!/^\d+\.\d+\.\d+(-[a-zA-Z0-9.-]+)?$/.test(version)) {
      return jsonResponse(400, { error: "Invalid semver version" });
    }

    const isCommunity = COMMUNITY_PLUGINS.has(pluginId);
    let licenceInfo = null;
    if (!isCommunity) {
      const authHeader = event.headers?.authorization || event.headers?.Authorization || "";
      const check = verifyBearerLicence(authHeader, pluginId);
      if (!check.valid) {
        return jsonResponse(403, { error: check.reason });
      }
      licenceInfo = {
        licenceId: check.payload.licenceId,
        orgId: check.payload.orgId,
        tier: check.payload.tier,
      };
    }

    const slug = pluginIdToSlug(pluginId);
    const prefix = isCommunity ? "registry/public/" : "registry/commercial/";
    const objectKey = `${KEY_PREFIX}${prefix}${slug}@${version}.aegis-pkg.json`;

    const cmd = new GetObjectCommand({ Bucket: BUCKET, Key: objectKey });
    const downloadUrl = await getSignedUrl(s3, cmd, { expiresIn: PRESIGN_TTL_SEC });

    return jsonResponse(200, {
      pluginId,
      version,
      region: REGION,
      s3Key: objectKey,
      downloadUrl,
      expiresInSeconds: PRESIGN_TTL_SEC,
      licence: licenceInfo,
    });
  }

  // 3. Stripe / B2B billing webhook skeleton (hook your automated licence minter here)
  if (method === "POST" && path.endsWith("/v1/webhooks/stripe")) {
    const sig = event.headers?.["stripe-signature"] || event.headers?.["Stripe-Signature"];
    if (!sig) {
      return jsonResponse(400, { error: "Missing Stripe-Signature header" });
    }
    // Verify HMAC with STRIPE_WEBHOOK_SECRET from AWS Secrets Manager, then mint & email aegis_lic_v1 token.
    return jsonResponse(202, {
      received: true,
      note: "Skeleton webhook acknowledged; attach AWS KMS / Secrets Manager signing key to auto-mint customer licences.",
    });
  }

  return jsonResponse(404, { error: `Unknown route: ${method} ${path}` });
}
