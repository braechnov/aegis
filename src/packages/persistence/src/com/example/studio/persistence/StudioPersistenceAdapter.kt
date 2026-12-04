package com.example.studio.persistence

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private const val TAG = "S3PersistenceAdapter"

enum class PersistenceMode {
    S3_WRITE_THROUGH,
    LOCAL_FALLBACK_UNCONFIGURED,
    S3_DEGRADED_LOCAL_FALLBACK,
}

data class S3ObjectReceipt(
    val key: String,
    val backend: String, // "S3+LOCAL" | "LOCAL"
    val httpStatus: Int?,
    val etag: String?,
    val sha256Hex: String,
    val bytes: Int,
    val timestamp: String,
    val message: String,
)

data class PersistenceStatusSnapshot(
    val mode: PersistenceMode,
    val bucketDisplay: String,
    val region: String,
    val endpoint: String,
    val keyPrefix: String,
    val credentialsConfigured: Boolean,
    val syncedObjectCount: Int,
    val lastSyncTime: String,
    val lastReceipt: S3ObjectReceipt?,
    val recentReceipts: List<S3ObjectReceipt>,
)

interface StudioPersistenceAdapter {
    fun readLocalText(key: String): String?
    fun writeLocalText(key: String, content: String, contentType: String = "application/json"): S3ObjectReceipt
    suspend fun readObject(key: String): String?
    suspend fun writeObject(key: String, content: String, contentType: String = "application/json"): S3ObjectReceipt
    suspend fun listRemoteKeys(subPrefix: String = ""): Result<List<String>>
    fun statusSnapshot(): PersistenceStatusSnapshot
}

data class S3Config(
    val bucket: String,
    val region: String,
    val endpoint: String,
    val keyPrefix: String,
    val accessKeyId: String,
    val secretAccessKey: String,
) {
    val isConfigured: Boolean
        get() = bucket.isNotBlank() &&
            !bucket.endsWith("_DEFAULT_VALUE") &&
            accessKeyId.isNotBlank() &&
            !accessKeyId.endsWith("_DEFAULT_VALUE") &&
            secretAccessKey.isNotBlank() &&
            !secretAccessKey.endsWith("_DEFAULT_VALUE") &&
            endpoint.startsWith("http")

    companion object {
        fun fromBuildConfig(): S3Config = S3Config(
            bucket = BuildConfig.S3_BUCKET_NAME.trim(),
            region = BuildConfig.S3_REGION.trim().ifEmpty { "eu-north-1" },
            endpoint = BuildConfig.S3_ENDPOINT.trim().trimEnd('/').ifEmpty { "https://s3.eu-north-1.amazonaws.com" },
            keyPrefix = BuildConfig.S3_KEY_PREFIX.trim().trimStart('/').let {
                if (it.isEmpty() || it.endsWith("/")) it else "$it/"
            },
            accessKeyId = BuildConfig.S3_ACCESS_KEY_ID.trim(),
            secretAccessKey = BuildConfig.S3_SECRET_ACCESS_KEY.trim(),
        )
    }
}

/**
 * Local file-backed persistence adapter under `filesDir/aegis-workspace/`.
 */
// TODO(aegis-pure-dispatch): Route java.io.File persistence strictly through capability-gated CasStorage_vt / S3Mirror_vt message dispatches
class LocalFilePersistenceAdapter(
    context: Context,
) {
    val rootDir: File = File(context.filesDir, "aegis-workspace").apply { mkdirs() }

    private fun resolveSafe(key: String): File {
        val clean = key.trim().removePrefix("/")
        val target = File(rootDir, clean).canonicalFile
        val base = rootDir.canonicalFile
        require(target.path == base.path || target.path.startsWith(base.path + File.separator)) {
            "Persistence key escapes workspace root: $key"
        }
        return target
    }

    fun read(key: String): String? {
        val f = resolveSafe(key)
        return if (f.exists() && f.isFile) f.readText() else null
    }

    fun write(key: String, content: String): File {
        val f = resolveSafe(key)
        f.parentFile?.mkdirs()
        f.writeText(content)
        return f
    }

    fun exists(key: String): Boolean = resolveSafe(key).exists()
}

/**
 * AWS Signature Version 4 (AWS4-HMAC-SHA256) S3 HTTP client supporting AWS S3,
 * Cloudflare R2, MinIO, and Google Cloud Storage S3 interoperability endpoints.
 */
// TODO(aegis-pure-dispatch): Move OkHttpClient transport and javax.crypto.Mac SigV4 signing behind thin-host VTable capability proxies on S3Mirror_vt
class S3SigV4Client(
    val config: S3Config = S3Config.fromBuildConfig(),
) {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun fullKey(relativeKey: String): String {
        val clean = relativeKey.trim().removePrefix("/")
        return "${config.keyPrefix}$clean"
    }

    private fun objectPath(objectKey: String): String {
        val encodedSegments = objectKey.split("/")
            .filter { it.isNotEmpty() }
            .joinToString("/") { uriEncode(it) }
        return "/${uriEncode(config.bucket)}/$encodedSegments"
    }

    suspend fun putObject(
        relativeKey: String,
        payload: String,
        contentType: String = "application/json",
    ): Result<Pair<Int, String?>> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("S3 credentials not configured in AI Studio Secrets panel."),
            )
        }
        runCatching {
            val objKey = fullKey(relativeKey)
            val path = objectPath(objKey)
            val fullUrl = "${config.endpoint}$path"
            val bytes = payload.toByteArray(Charsets.UTF_8)
            val payloadHash = sha256Hex(bytes)

            val signedHeaders = signRequest(
                method = "PUT",
                canonicalUri = path,
                canonicalQuery = "",
                payloadHash = payloadHash,
                contentType = contentType,
            )

            val reqBuilder = Request.Builder()
                .url(fullUrl)
                .put(bytes.toRequestBody(contentType.toMediaType()))
            signedHeaders.forEach { (k, v) -> reqBuilder.header(k, v) }

            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = resp.body?.string()?.take(300).orEmpty()
                    throw IllegalStateException("S3 PUT $objKey failed HTTP ${resp.code}: $errBody")
                }
                resp.code to resp.header("ETag")?.trim('"')
            }
        }
    }

    suspend fun getObject(relativeKey: String): Result<String?> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("S3 credentials not configured in AI Studio Secrets panel."),
            )
        }
        runCatching {
            val objKey = fullKey(relativeKey)
            val path = objectPath(objKey)
            val fullUrl = "${config.endpoint}$path"
            val emptyHash = sha256Hex(ByteArray(0))

            val signedHeaders = signRequest(
                method = "GET",
                canonicalUri = path,
                canonicalQuery = "",
                payloadHash = emptyHash,
                contentType = null,
            )

            val reqBuilder = Request.Builder().url(fullUrl).get()
            signedHeaders.forEach { (k, v) -> reqBuilder.header(k, v) }

            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                when {
                    resp.code == 404 -> null
                    resp.isSuccessful -> resp.body?.string()
                    else -> {
                        val errBody = resp.body?.string()?.take(300).orEmpty()
                        throw IllegalStateException("S3 GET $objKey failed HTTP ${resp.code}: $errBody")
                    }
                }
            }
        }
    }

    suspend fun listObjects(subPrefix: String = ""): Result<List<String>> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("S3 credentials not configured in AI Studio Secrets panel."),
            )
        }
        runCatching {
            val prefix = fullKey(subPrefix)
            val path = "/${uriEncode(config.bucket)}"
            val canonicalQuery = "list-type=2&prefix=${uriEncode(prefix)}"
            val fullUrl = "${config.endpoint}$path?$canonicalQuery"
            val emptyHash = sha256Hex(ByteArray(0))

            val signedHeaders = signRequest(
                method = "GET",
                canonicalUri = path,
                canonicalQuery = canonicalQuery,
                payloadHash = emptyHash,
                contentType = null,
            )

            val reqBuilder = Request.Builder().url(fullUrl).get()
            signedHeaders.forEach { (k, v) -> reqBuilder.header(k, v) }

            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("S3 ListObjectsV2 failed HTTP ${resp.code}: ${body.take(300)}")
                }
                Regex("<Key>([^<]+)</Key>").findAll(body).map { it.groupValues[1] }.toList()
            }
        }
    }

    /**
     * Generates an AWS Signature Version 4 (query-string) Pre-Signed HTTPS GET URL
     * valid for [expiresSeconds] (1..604800 seconds / up to 7 days).
     * Works on private S3 buckets without requiring public bucket ACLs.
     */
    fun generatePresignedGetUrl(
        relativeKey: String,
        expiresSeconds: Int = 604_800,
        now: Date = Date(),
    ): Result<String> {
        if (!config.isConfigured) {
            return Result.failure(
                IllegalStateException("S3 credentials not configured in AI Studio Secrets panel."),
            )
        }
        return runCatching {
            val clampedExpiry = expiresSeconds.coerceIn(60, 604_800)
            val objKey = fullKey(relativeKey)
            val canonicalUri = objectPath(objKey)
            val amzDate = utcFormat("yyyyMMdd'T'HHmmss'Z'").format(now)
            val dateStamp = utcFormat("yyyyMMdd").format(now)

            val uri = URI(config.endpoint)
            val host = if (uri.port > 0 && uri.port != 80 && uri.port != 443) {
                "${uri.host}:${uri.port}"
            } else {
                uri.host
            }

            val credentialScope = "$dateStamp/${config.region}/s3/aws4_request"
            val queryParams = listOf(
                "X-Amz-Algorithm" to "AWS4-HMAC-SHA256",
                "X-Amz-Credential" to "${config.accessKeyId}/$credentialScope",
                "X-Amz-Date" to amzDate,
                "X-Amz-Expires" to clampedExpiry.toString(),
                "X-Amz-SignedHeaders" to "host",
            ).sortedBy { it.first }

            val canonicalQuery = queryParams.joinToString("&") { (k, v) ->
                "${uriEncode(k)}=${uriEncode(v)}"
            }
            val canonicalHeaders = "host:$host\n"
            val canonicalRequest = listOf(
                "GET",
                canonicalUri,
                canonicalQuery,
                canonicalHeaders,
                "host",
                "UNSIGNED-PAYLOAD",
            ).joinToString("\n")

            val stringToSign = listOf(
                "AWS4-HMAC-SHA256",
                amzDate,
                credentialScope,
                sha256Hex(canonicalRequest.toByteArray(Charsets.UTF_8)),
            ).joinToString("\n")

            val signingKey = deriveSigningKey(config.secretAccessKey, dateStamp, config.region, "s3")
            val signature = hmacSha256(signingKey, stringToSign).toHexString()

            "${config.endpoint}$canonicalUri?$canonicalQuery&X-Amz-Signature=$signature"
        }
    }

    private fun signRequest(
        method: String,
        canonicalUri: String,
        canonicalQuery: String,
        payloadHash: String,
        contentType: String?,
    ): Map<String, String> {
        val now = Date()
        val amzDate = utcFormat("yyyyMMdd'T'HHmmss'Z'").format(now)
        val dateStamp = utcFormat("yyyyMMdd").format(now)

        val uri = URI(config.endpoint)
        val host = if (uri.port > 0 && uri.port != 80 && uri.port != 443) {
            "${uri.host}:${uri.port}"
        } else {
            uri.host
        }

        val headersToSign = linkedMapOf<String, String>()
        if (contentType != null) headersToSign["content-type"] = contentType
        headersToSign["host"] = host
        headersToSign["x-amz-content-sha256"] = payloadHash
        headersToSign["x-amz-date"] = amzDate

        val sortedKeys = headersToSign.keys.sorted()
        val canonicalHeaders = sortedKeys.joinToString("") { k -> "$k:${headersToSign[k]?.trim()}\n" }
        val signedHeaderList = sortedKeys.joinToString(";")

        val canonicalRequest = listOf(
            method,
            canonicalUri,
            canonicalQuery,
            canonicalHeaders,
            signedHeaderList,
            payloadHash,
        ).joinToString("\n")

        val credentialScope = "$dateStamp/${config.region}/s3/aws4_request"
        val stringToSign = listOf(
            "AWS4-HMAC-SHA256",
            amzDate,
            credentialScope,
            sha256Hex(canonicalRequest.toByteArray(Charsets.UTF_8)),
        ).joinToString("\n")

        val signingKey = deriveSigningKey(config.secretAccessKey, dateStamp, config.region, "s3")
        val signature = hmacSha256(signingKey, stringToSign).toHexString()

        val authorization = "AWS4-HMAC-SHA256 Credential=${config.accessKeyId}/$credentialScope, SignedHeaders=$signedHeaderList, Signature=$signature"

        val out = linkedMapOf(
            "Host" to host,
            "x-amz-date" to amzDate,
            "x-amz-content-sha256" to payloadHash,
            "Authorization" to authorization,
        )
        if (contentType != null) out["Content-Type"] = contentType
        return out
    }

    private fun deriveSigningKey(secret: String, dateStamp: String, region: String, service: String): ByteArray {
        val kDate = hmacSha256("AWS4$secret".toByteArray(Charsets.UTF_8), dateStamp)
        val kRegion = hmacSha256(kDate, region)
        val kService = hmacSha256(kRegion, service)
        return hmacSha256(kService, "aws4_request")
    }

    private fun hmacSha256(key: ByteArray, data: String): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data.toByteArray(Charsets.UTF_8))
    }

    private fun utcFormat(pattern: String): SimpleDateFormat =
        SimpleDateFormat(pattern, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private fun uriEncode(value: String): String =
        URLEncoder.encode(value, "UTF-8")
            .replace("+", "%20")
            .replace("*", "%2A")
            .replace("%7E", "~")
}

/**
 * Write-through / Read-through Composite Persistence Adapter.
 * Persists atomically to local workspace storage immediately and synchronizes objects
 * to the configured S3 bucket via AWS SigV4 when S3 credentials are configured in AI Studio Secrets.
 */
class CompositeS3PersistenceAdapter(
    context: Context,
    private val s3Client: S3SigV4Client = S3SigV4Client(),
) : StudioPersistenceAdapter {

    val local = LocalFilePersistenceAdapter(context)
    private val receipts = mutableListOf<S3ObjectReceipt>()
    private var syncedCount: Int = 0
    private var lastSyncTime: String = "Not yet synced"
    private var lastRemoteFailed: Boolean = false

    private fun nowIso(): String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

    override fun readLocalText(key: String): String? = local.read(key)

    override fun writeLocalText(key: String, content: String, contentType: String): S3ObjectReceipt {
        local.write(key, content)
        val bytes = content.toByteArray(Charsets.UTF_8)
        val receipt = S3ObjectReceipt(
            key = key,
            backend = "LOCAL",
            httpStatus = null,
            etag = null,
            sha256Hex = sha256Hex(bytes),
            bytes = bytes.size,
            timestamp = nowIso(),
            message = if (s3Client.config.isConfigured) {
                "Written locally; queued for S3 bucket '${s3Client.config.bucket}'."
            } else {
                "Written locally (configure S3_* secrets in AI Studio Secrets panel to enable S3 replication)."
            },
        )
        recordReceipt(receipt)
        return receipt
    }

    override suspend fun readObject(key: String): String? {
        if (s3Client.config.isConfigured) {
            val remote = s3Client.getObject(key)
            remote.onSuccess { text ->
                if (text != null) {
                    local.write(key, text)
                    lastRemoteFailed = false
                    return text
                }
            }.onFailure { err ->
                Log.w(TAG, "S3 GET failed for $key, falling back to local cache: ${err.message}")
                lastRemoteFailed = true
            }
        }
        return local.read(key)
    }

    override suspend fun writeObject(
        key: String,
        content: String,
        contentType: String,
    ): S3ObjectReceipt {
        local.write(key, content)
        val bytes = content.toByteArray(Charsets.UTF_8)
        val digest = sha256Hex(bytes)

        if (!s3Client.config.isConfigured) {
            val receipt = S3ObjectReceipt(
                key = key,
                backend = "LOCAL",
                httpStatus = null,
                etag = null,
                sha256Hex = digest,
                bytes = bytes.size,
                timestamp = nowIso(),
                message = "Saved locally. Configure S3_BUCKET_NAME, S3_ACCESS_KEY_ID, and S3_SECRET_ACCESS_KEY in Secrets panel.",
            )
            recordReceipt(receipt)
            return receipt
        }

        val putRes = s3Client.putObject(key, content, contentType)
        val receipt = putRes.fold(
            onSuccess = { (code, etag) ->
                syncedCount++
                lastSyncTime = nowIso()
                lastRemoteFailed = false
                S3ObjectReceipt(
                    key = key,
                    backend = "S3+LOCAL",
                    httpStatus = code,
                    etag = etag,
                    sha256Hex = digest,
                    bytes = bytes.size,
                    timestamp = lastSyncTime,
                    message = "PUT s3://${s3Client.config.bucket}/${s3Client.config.keyPrefix}$key (HTTP $code, ETag=${etag ?: "n/a"})",
                )
            },
            onFailure = { err ->
                Log.e(TAG, "S3 PUT failed for $key", err)
                lastRemoteFailed = true
                S3ObjectReceipt(
                    key = key,
                    backend = "LOCAL",
                    httpStatus = null,
                    etag = null,
                    sha256Hex = digest,
                    bytes = bytes.size,
                    timestamp = nowIso(),
                    message = "Local save OK; S3 PUT failed: ${err.localizedMessage ?: "network error"}",
                )
            },
        )
        recordReceipt(receipt)
        return receipt
    }

    override suspend fun listRemoteKeys(subPrefix: String): Result<List<String>> =
        s3Client.listObjects(subPrefix)

    fun presignGetUrl(relativeKey: String, expiresSeconds: Int = 604_800): Result<String> =
        s3Client.generatePresignedGetUrl(relativeKey, expiresSeconds)

    @Synchronized
    private fun recordReceipt(receipt: S3ObjectReceipt) {
        receipts.add(0, receipt)
        if (receipts.size > 25) receipts.removeAt(receipts.lastIndex)
    }

    @Synchronized
    override fun statusSnapshot(): PersistenceStatusSnapshot {
        val cfg = s3Client.config
        val mode = when {
            !cfg.isConfigured -> PersistenceMode.LOCAL_FALLBACK_UNCONFIGURED
            lastRemoteFailed -> PersistenceMode.S3_DEGRADED_LOCAL_FALLBACK
            else -> PersistenceMode.S3_WRITE_THROUGH
        }
        return PersistenceStatusSnapshot(
            mode = mode,
            bucketDisplay = if (cfg.isConfigured) cfg.bucket else "(unconfigured — set S3_BUCKET_NAME)",
            region = cfg.region,
            endpoint = cfg.endpoint,
            keyPrefix = cfg.keyPrefix,
            credentialsConfigured = cfg.isConfigured,
            syncedObjectCount = syncedCount,
            lastSyncTime = lastSyncTime,
            lastReceipt = receipts.firstOrNull(),
            recentReceipts = receipts.toList(),
        )
    }
}

fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()

private fun ByteArray.toHexString(): String =
    joinToString("") { "%02x".format(it) }
