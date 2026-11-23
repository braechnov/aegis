package com.example.studio.persistence

import com.example.BuildConfig

enum class AegisEnvScope {
    APP_RUNTIME_S3,
    AWS_OPERATIONAL,
    CI_RELEASE_SIGNING,
}

enum class AegisEnvValueState {
    CONFIGURED,
    DEFAULT_ACTIVE,
    PLACEHOLDER_SKELETON,
    CI_ONLY_EXTERNAL,
}

data class AegisEnvKeySpec(
    val key: String,
    val scope: AegisEnvScope,
    val requiredForLiveAws: Boolean,
    val isSecret: Boolean,
    val saneDefault: String,
    val skeletonPlaceholder: String,
    val skeletonFile: String,
    val description: String,
)

data class AegisEnvKeyAuditEntry(
    val spec: AegisEnvKeySpec,
    val state: AegisEnvValueState,
    val displayValue: String,
)

/**
 * Typed skeleton registry for all AWS, S3, and operational environment keys
 * documented in `docs/environment-setup.md`.
 *
 * Runtime keys are sourced exclusively from `BuildConfig` (populated via `.env` /
 * the Secrets panel in AI Studio). CI-only signing keys are never embedded in `BuildConfig`.
 */
object AegisEnvironmentSkeleton {

    val allKeySpecs: List<AegisEnvKeySpec> = listOf(
        AegisEnvKeySpec(
            key = "S3_BUCKET_NAME",
            scope = AegisEnvScope.APP_RUNTIME_S3,
            requiredForLiveAws = true,
            isSecret = false,
            saneDefault = "aegis-sovereign-seed-eu-north-1",
            skeletonPlaceholder = "S3_BUCKET_NAME_DEFAULT_VALUE",
            skeletonFile = "config/aws/s3-bucket-config.skeleton.json",
            description = "Target S3 bucket storing dual-ledger W3C PROV snapshots and packaged OS bundles.",
        ),
        AegisEnvKeySpec(
            key = "S3_REGION",
            scope = AegisEnvScope.APP_RUNTIME_S3,
            requiredForLiveAws = false,
            isSecret = false,
            saneDefault = "eu-north-1",
            skeletonPlaceholder = "eu-north-1",
            skeletonFile = "config/aws/s3-bucket-config.skeleton.json",
            description = "AWS region used for SigV4 request signing and remote-seed endpoints.",
        ),
        AegisEnvKeySpec(
            key = "S3_ENDPOINT",
            scope = AegisEnvScope.APP_RUNTIME_S3,
            requiredForLiveAws = false,
            isSecret = false,
            saneDefault = "https://s3.eu-north-1.amazonaws.com",
            skeletonPlaceholder = "https://s3.eu-north-1.amazonaws.com",
            skeletonFile = "config/aws/s3-bucket-config.skeleton.json",
            description = "S3 API base URL (AWS S3 eu-north-1, MinIO, R2, or LocalStack).",
        ),
        AegisEnvKeySpec(
            key = "S3_KEY_PREFIX",
            scope = AegisEnvScope.APP_RUNTIME_S3,
            requiredForLiveAws = false,
            isSecret = false,
            saneDefault = "aegis/",
            skeletonPlaceholder = "aegis/",
            skeletonFile = "config/aws/s3-bucket-config.skeleton.json",
            description = "Object key prefix inside the bucket for Aegis runtime artefacts.",
        ),
        AegisEnvKeySpec(
            key = "S3_ACCESS_KEY_ID",
            scope = AegisEnvScope.APP_RUNTIME_S3,
            requiredForLiveAws = true,
            isSecret = true,
            saneDefault = "S3_ACCESS_KEY_ID_DEFAULT_VALUE",
            skeletonPlaceholder = "S3_ACCESS_KEY_ID_DEFAULT_VALUE",
            skeletonFile = "config/aws/iam-s3-user-policy.skeleton.json",
            description = "Least-privilege IAM access key ID scoped to S3_BUCKET_NAME.",
        ),
        AegisEnvKeySpec(
            key = "S3_SECRET_ACCESS_KEY",
            scope = AegisEnvScope.APP_RUNTIME_S3,
            requiredForLiveAws = true,
            isSecret = true,
            saneDefault = "S3_SECRET_ACCESS_KEY_DEFAULT_VALUE",
            skeletonPlaceholder = "S3_SECRET_ACCESS_KEY_DEFAULT_VALUE",
            skeletonFile = "config/aws/iam-s3-user-policy.skeleton.json",
            description = "Matching IAM secret access key paired with S3_ACCESS_KEY_ID.",
        ),
        AegisEnvKeySpec(
            key = "AWS_REGION",
            scope = AegisEnvScope.AWS_OPERATIONAL,
            requiredForLiveAws = true,
            isSecret = false,
            saneDefault = "eu-north-1",
            skeletonPlaceholder = "eu-north-1",
            skeletonFile = "config/env/aws-runtime.env.example",
            description = "Primary AWS SDK and Agent Toolkit MCP proxy target region.",
        ),
        AegisEnvKeySpec(
            key = "AWS_DEFAULT_REGION",
            scope = AegisEnvScope.AWS_OPERATIONAL,
            requiredForLiveAws = false,
            isSecret = false,
            saneDefault = "eu-north-1",
            skeletonPlaceholder = "eu-north-1",
            skeletonFile = "config/env/aws-runtime.env.example",
            description = "Default region for AWS CLI v2.35+ commands.",
        ),
        AegisEnvKeySpec(
            key = "AWS_PROFILE",
            scope = AegisEnvScope.AWS_OPERATIONAL,
            requiredForLiveAws = false,
            isSecret = false,
            saneDefault = "default",
            skeletonPlaceholder = "default",
            skeletonFile = "config/env/aws-runtime.env.example",
            description = "AWS CLI named profile initialised via aws configure agent-toolkit.",
        ),
        AegisEnvKeySpec(
            key = "AWS_AGENT_RUNTIME_ROLE_ARN",
            scope = AegisEnvScope.AWS_OPERATIONAL,
            requiredForLiveAws = true,
            isSecret = false,
            saneDefault = "arn:aws:iam::123456789012:role/aegis-agent-runtime-eu-north-1",
            skeletonPlaceholder = "AWS_AGENT_RUNTIME_ROLE_ARN_DEFAULT_VALUE",
            skeletonFile = "config/aws/iam-agent-runtime-role.skeleton.json",
            description = "Delegated IAM execution role ARN assumed by automated Aegis agents and CI.",
        ),
        AegisEnvKeySpec(
            key = "KEYSTORE_PATH",
            scope = AegisEnvScope.CI_RELEASE_SIGNING,
            requiredForLiveAws = false,
            isSecret = false,
            saneDefault = "./my-upload-key.jks",
            skeletonPlaceholder = "./my-upload-key.jks",
            skeletonFile = "config/env/ci-release.env.example",
            description = "CI-only path to the Android release upload keystore.",
        ),
        AegisEnvKeySpec(
            key = "STORE_PASSWORD",
            scope = AegisEnvScope.CI_RELEASE_SIGNING,
            requiredForLiveAws = false,
            isSecret = true,
            saneDefault = "<YOUR_UPLOAD_KEYSTORE_PASSWORD>",
            skeletonPlaceholder = "<YOUR_UPLOAD_KEYSTORE_PASSWORD>",
            skeletonFile = "config/env/ci-release.env.example",
            description = "CI-only password for the Android upload keystore (never in BuildConfig).",
        ),
        AegisEnvKeySpec(
            key = "KEY_PASSWORD",
            scope = AegisEnvScope.CI_RELEASE_SIGNING,
            requiredForLiveAws = false,
            isSecret = true,
            saneDefault = "<YOUR_UPLOAD_KEY_ALIAS_PASSWORD>",
            skeletonPlaceholder = "<YOUR_UPLOAD_KEY_ALIAS_PASSWORD>",
            skeletonFile = "config/env/ci-release.env.example",
            description = "CI-only password for the upload key alias (never in BuildConfig).",
        ),
    )

    fun runtimeValuesFromBuildConfig(): Map<String, String> = mapOf(
        "S3_BUCKET_NAME" to BuildConfig.S3_BUCKET_NAME.trim(),
        "S3_REGION" to BuildConfig.S3_REGION.trim(),
        "S3_ENDPOINT" to BuildConfig.S3_ENDPOINT.trim(),
        "S3_KEY_PREFIX" to BuildConfig.S3_KEY_PREFIX.trim(),
        "S3_ACCESS_KEY_ID" to BuildConfig.S3_ACCESS_KEY_ID.trim(),
        "S3_SECRET_ACCESS_KEY" to BuildConfig.S3_SECRET_ACCESS_KEY.trim(),
        "AWS_REGION" to BuildConfig.AWS_REGION.trim(),
        "AWS_DEFAULT_REGION" to BuildConfig.AWS_DEFAULT_REGION.trim(),
        "AWS_PROFILE" to BuildConfig.AWS_PROFILE.trim(),
        "AWS_AGENT_RUNTIME_ROLE_ARN" to BuildConfig.AWS_AGENT_RUNTIME_ROLE_ARN.trim(),
    )

    fun audit(
        runtimeValues: Map<String, String> = runtimeValuesFromBuildConfig(),
    ): List<AegisEnvKeyAuditEntry> = allKeySpecs.map { spec ->
        if (spec.scope == AegisEnvScope.CI_RELEASE_SIGNING) {
            return@map AegisEnvKeyAuditEntry(
                spec = spec,
                state = AegisEnvValueState.CI_ONLY_EXTERNAL,
                displayValue = if (spec.isSecret) "<CI_SECRET>" else spec.saneDefault,
            )
        }
        val raw = runtimeValues[spec.key].orEmpty().trim()
        val isPlaceholder = raw.isEmpty() ||
            raw.endsWith("_DEFAULT_VALUE") ||
            (raw.startsWith("<") && raw.endsWith(">"))
        val state = when {
            isPlaceholder -> AegisEnvValueState.PLACEHOLDER_SKELETON
            raw == spec.saneDefault -> AegisEnvValueState.DEFAULT_ACTIVE
            else -> AegisEnvValueState.CONFIGURED
        }
        val display = when {
            state == AegisEnvValueState.PLACEHOLDER_SKELETON -> "<UNSET_SKELETON>"
            spec.isSecret -> maskSecret(raw)
            else -> raw
        }
        AegisEnvKeyAuditEntry(
            spec = spec,
            state = state,
            displayValue = display,
        )
    }

    fun maskSecret(value: String): String {
        val trimmed = value.trim()
        if (trimmed.length <= 6) return "******"
        return "${trimmed.take(3)}***${trimmed.takeLast(3)}"
    }

    fun renderDotEnvSkeleton(): String = buildString {
        allKeySpecs
            .filter { it.scope != AegisEnvScope.CI_RELEASE_SIGNING }
            .forEach { spec ->
                appendLine("${spec.key}=${spec.skeletonPlaceholder}")
            }
    }.trimEnd()
}
