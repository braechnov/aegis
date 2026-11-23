package com.example.aegis.boot

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class ItsmPluginTier(
    val id: String,
    val label: String,
    val s3Prefix: String,
    val annualFlatUsd: Int,
) {
    COMMUNITY("community", "Community (Free)", "registry/public/", 0),
    PRO("pro", "Pro (Flat Instance)", "registry/commercial/", 5880),
    ENTERPRISE("enterprise", "Enterprise (Unlimited + Air-Gap)", "registry/commercial/", 17880),
}

data class PluginVersionRelease(
    val version: String,
    val releasedAt: String,
    val changelog: String,
    val vtableSelectors: List<String>,
    val breakingChange: Boolean = false,
)

data class ItsmPluginDefinition(
    val pluginId: String,
    val slug: String,
    val version: String,
    val displayName: String,
    val tier: ItsmPluginTier,
    val annualUsd: Int,
    val summary: String,
    val targetVTableName: String,
    val spotNamespaces: List<String>,
    val workflows: List<String>,
    val dslRules: List<String>,
    val versionHistory: List<PluginVersionRelease>,
) {
    val s3ObjectKey: String
        get() = "${tier.s3Prefix}$slug@$version.aegis-pkg.json"

    fun s3ObjectKeyFor(targetVersion: String): String =
        "${tier.s3Prefix}$slug@$targetVersion.aegis-pkg.json"
}

data class SignedPluginBundle(
    val plugin: ItsmPluginDefinition,
    val algorithm: String,
    val keyFactoryAlg: String,
    val signedAt: String,
    val sha256Hex: String,
    val publicKeyBase64: String,
    val signatureBase64: String,
    val canonicalPayloadJson: String,
) {
    fun toEnvelopeJson(): String {
        val pretty = Json { prettyPrint = true }
        val obj = buildJsonObject {
            put("schemaVersion", "aegis.plugin.envelope/v1")
            put("pluginId", plugin.pluginId)
            put("version", plugin.version)
            put("tier", plugin.tier.id)
            put("s3ObjectKey", plugin.s3ObjectKey)
            put("algorithm", algorithm)
            put("keyFactoryAlg", keyFactoryAlg)
            put("signedAt", signedAt)
            put("sha256Hex", sha256Hex)
            put("publicKeyBase64", publicKeyBase64)
            put("signatureBase64", signatureBase64)
            put("canonicalPayloadJson", canonicalPayloadJson)
        }
        return pretty.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), obj)
    }
}

data class SignedOrgLicence(
    val licenceId: String,
    val orgId: String,
    val orgName: String,
    val tier: ItsmPluginTier,
    val entitledPlugins: List<String>,
    val maxInstances: Int,
    val airGappedAllowed: Boolean,
    val issuedAt: String,
    val expiresAtEpochSec: Long,
    val algorithm: String,
    val keyFactoryAlg: String,
    val publicKeyBase64: String,
    val signatureBase64: String,
    val canonicalPayloadJson: String,
) {
    /**
     * Compact offline-verifiable bearer token for the eu-north-1 Lambda Entitlement Broker:
     * `aegis_lic_v1.<base64(canonicalPayloadJson)>.<signatureBase64>`
     */
    val bearerToken: String
        get() {
            val payloadB64 = AegisSeedCrypto.encodeBase64(canonicalPayloadJson.toByteArray(Charsets.UTF_8))
            return "aegis_lic_v1.$payloadB64.$signatureBase64"
        }

    fun toPrettyJson(): String {
        val pretty = Json { prettyPrint = true }
        val obj = buildJsonObject {
            put("schemaVersion", "aegis.licence/v1")
            put("licenceId", licenceId)
            put("orgId", orgId)
            put("orgName", orgName)
            put("tier", tier.id)
            put("entitledPlugins", buildJsonArray { entitledPlugins.forEach { add(JsonPrimitive(it)) } })
            put("maxInstances", maxInstances)
            put("airGappedAllowed", airGappedAllowed)
            put("issuedAt", issuedAt)
            put("expiresAtEpochSec", expiresAtEpochSec)
            put("algorithm", algorithm)
            put("keyFactoryAlg", keyFactoryAlg)
            put("publicKeyBase64", publicKeyBase64)
            put("signatureBase64", signatureBase64)
            put("bearerToken", bearerToken)
        }
        return pretty.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), obj)
    }
}

data class LicenceVerificationResult(
    val valid: Boolean,
    val signatureValid: Boolean,
    val notExpired: Boolean,
    val entitledForPlugin: Boolean,
    val detail: String,
)

data class PluginVerificationResult(
    val valid: Boolean,
    val sha256Valid: Boolean,
    val signatureValid: Boolean,
    val detail: String,
)

/**
 * Founder-side ServiceNow-rival plugin catalog, Ed25519 bundle signer,
 * S3 registry index builder, and offline-verifiable B2B customer licence minter.
 */
object AegisItsmPluginRegistry {

    private val compactJson = Json { prettyPrint = false }
    private val prettyJson = Json { prettyPrint = true }

    val catalog: List<ItsmPluginDefinition> = listOf(
        ItsmPluginDefinition(
            pluginId = "@aegis-itsm/core",
            slug = "aegis-itsm-core",
            version = "1.2.0",
            displayName = "Core ITSM & CMDB Base",
            tier = ItsmPluginTier.COMMUNITY,
            annualUsd = 0,
            summary = "Open-core Incident, Service Request, basic Change, and BFO/gUFO CMDB CI graph for self-hosted adoption.",
            targetVTableName = "ItsmCore_vt",
            spotNamespaces = listOf("itsm:Incident", "itsm:ServiceRequest", "cmdb:ConfigurationItemRole"),
            workflows = listOf("incident-triage-v1", "request-fulfilment-v1"),
            dslRules = listOf("priority = impact * urgency", "state in {New, InProgress, Resolved, Closed}"),
            versionHistory = listOf(
                PluginVersionRelease(
                    version = "1.2.0",
                    releasedAt = "2026-11-18",
                    changelog = "Added P1/P2 auto-triage closure & zero-copy CMDB CI edge traversal.",
                    vtableSelectors = listOf("version", "execute", "triageIncident", "spotManifest"),
                ),
                PluginVersionRelease(
                    version = "1.1.0",
                    releasedAt = "2026-10-04",
                    changelog = "Introduced BFO/gUFO ConfigurationItemRole validation on incident links.",
                    vtableSelectors = listOf("version", "execute", "triageIncident"),
                ),
                PluginVersionRelease(
                    version = "1.0.0",
                    releasedAt = "2026-08-20",
                    changelog = "Initial open-core release: Incident, ServiceRequest, and base CMDB graph.",
                    vtableSelectors = listOf("version", "execute"),
                ),
            ),
        ),
        ItsmPluginDefinition(
            pluginId = "@aegis-itsm/snow-migrator",
            slug = "aegis-itsm-snow-migrator",
            version = "1.2.0",
            displayName = "ServiceNow Update Set & CMDB Migrator",
            tier = ItsmPluginTier.PRO,
            annualUsd = 5880,
            summary = "Imports ServiceNow XML Update Sets, Table API schemas, and cmdb_ci hierarchies directly into Aegis M1 SPOTs.",
            targetVTableName = "SnowMigrator_vt",
            spotNamespaces = listOf("migrator:SnowTableMap", "migrator:UpdateSetBridge"),
            workflows = listOf("snow-xml-ingest-v1", "cmdb-ci-reconcile-v1"),
            dslRules = listOf("map(cmdb_ci_server -> cmdb:ConfigurationItemRole)", "preserve(sys_id -> prov:wasDerivedFrom)"),
            versionHistory = listOf(
                PluginVersionRelease(
                    version = "1.2.0",
                    releasedAt = "2026-11-19",
                    changelog = "Added Xanadu/Yokohama Table API delta sync + sys_id -> W3C PROV lineage preservation.",
                    vtableSelectors = listOf("version", "execute", "importUpdateSet", "spotManifest"),
                ),
                PluginVersionRelease(
                    version = "1.1.0",
                    releasedAt = "2026-10-12",
                    changelog = "Added cmdb_rel_ci dependency graph importer with cycle guard.",
                    vtableSelectors = listOf("version", "execute", "importUpdateSet"),
                ),
                PluginVersionRelease(
                    version = "1.0.0",
                    releasedAt = "2026-09-01",
                    changelog = "Initial XML Update Set parser for incident and sys_user tables.",
                    vtableSelectors = listOf("version", "execute"),
                ),
            ),
        ),
        ItsmPluginDefinition(
            pluginId = "@aegis-itsm/cmdb-discovery",
            slug = "aegis-itsm-cmdb-discovery",
            version = "1.1.2",
            displayName = "AWS / K8s / Linux CMDB Discovery",
            tier = ItsmPluginTier.PRO,
            annualUsd = 5880,
            summary = "Automated multi-cloud & bare-metal CI discovery with live dependency topology and blast-radius impact traversal.",
            targetVTableName = "CmdbDiscovery_vt",
            spotNamespaces = listOf("cmdb:AwsResourceCi", "cmdb:K8sWorkloadCi", "cmdb:DependencyEdge"),
            workflows = listOf("aws-eu-north-1-scan-v1", "blast-radius-compute-v1"),
            dslRules = listOf("edge(dependsOn) => propagate(degraded_status)"),
            versionHistory = listOf(
                PluginVersionRelease(
                    version = "1.1.2",
                    releasedAt = "2026-11-15",
                    changelog = "Added eu-north-1 AWS Resource Explorer connector & real-time blast-radius scoring.",
                    vtableSelectors = listOf("version", "execute", "scanTopology", "spotManifest"),
                ),
                PluginVersionRelease(
                    version = "1.1.0",
                    releasedAt = "2026-10-01",
                    changelog = "Added Kubernetes Pod/Service/Ingress CI auto-discovery.",
                    vtableSelectors = listOf("version", "execute", "scanTopology"),
                ),
                PluginVersionRelease(
                    version = "1.0.0",
                    releasedAt = "2026-08-28",
                    changelog = "Initial Linux systemd + SSH host discovery probe.",
                    vtableSelectors = listOf("version", "execute"),
                ),
            ),
        ),
        ItsmPluginDefinition(
            pluginId = "@aegis-itsm/cab-governance",
            slug = "aegis-itsm-cab-governance",
            version = "2.0.0",
            displayName = "ITIL 4 CAB & Maude Deadlock-Free Gates",
            tier = ItsmPluginTier.PRO,
            annualUsd = 5880,
            summary = "ISO 20000 Change Advisory Board approval workflows formally checked for zero deadlocks plus automated SLA breach escalation.",
            targetVTableName = "CabGovernance_vt",
            spotNamespaces = listOf("itsm:ChangeRequest", "itsm:CabDecision", "itsm:SlaTimer"),
            workflows = listOf("normal-change-cab-v1", "emergency-change-fasttrack-v1", "sla-breach-escalator-v1"),
            dslRules = listOf("risk == HIGH => require(cab_quorum >= 2 && maude_verified)"),
            versionHistory = listOf(
                PluginVersionRelease(
                    version = "2.0.0",
                    releasedAt = "2026-11-20",
                    changelog = "Major v2: Mandatory Maude LTL deadlock proof before CAB approval gate promotion.",
                    vtableSelectors = listOf("version", "execute", "evaluateCabGate", "spotManifest"),
                    breakingChange = true,
                ),
                PluginVersionRelease(
                    version = "1.1.0",
                    releasedAt = "2026-10-10",
                    changelog = "Added emergency change fast-track & P1 SLA breach escalation timers.",
                    vtableSelectors = listOf("version", "execute", "evaluateCabGate"),
                ),
                PluginVersionRelease(
                    version = "1.0.0",
                    releasedAt = "2026-09-05",
                    changelog = "Initial ITIL 4 Normal Change CAB quorum rules.",
                    vtableSelectors = listOf("version", "execute"),
                ),
            ),
        ),
        ItsmPluginDefinition(
            pluginId = "@aegis-itsm/grc-prov-audit",
            slug = "aegis-itsm-grc-prov-audit",
            version = "1.3.0",
            displayName = "GRC ISO 27001 / DORA / NIS2 W3C PROV Ledger",
            tier = ItsmPluginTier.ENTERPRISE,
            annualUsd = 17880,
            summary = "Continuous compliance control evidence backed by immutable W3C PROV dual-ledger snapshots and cryptographic auditor export packs.",
            targetVTableName = "GrcProvAudit_vt",
            spotNamespaces = listOf("grc:ControlObjective", "grc:EvidenceArtifact", "grc:ProvAuditAttestation"),
            workflows = listOf("iso27001-continuous-attest-v1", "dora-incident-report-v1"),
            dslRules = listOf("every(change_deploy) => append(W3C_PROV_L1_LEDGER)"),
            versionHistory = listOf(
                PluginVersionRelease(
                    version = "1.3.0",
                    releasedAt = "2026-11-17",
                    changelog = "Added EU DORA ICT incident reporting templates & Ed25519 auditor bundle exports.",
                    vtableSelectors = listOf("version", "execute", "attestControl", "spotManifest"),
                ),
                PluginVersionRelease(
                    version = "1.2.0",
                    releasedAt = "2026-10-18",
                    changelog = "Added NIS2 supply-chain evidence mapping to W3C PROV dual-ledger.",
                    vtableSelectors = listOf("version", "execute", "attestControl"),
                ),
                PluginVersionRelease(
                    version = "1.0.0",
                    releasedAt = "2026-09-12",
                    changelog = "Initial ISO 27001 Annex A control attestation engine.",
                    vtableSelectors = listOf("version", "execute"),
                ),
            ),
        ),
        ItsmPluginDefinition(
            pluginId = "@aegis-itsm/secops-bridge",
            slug = "aegis-itsm-secops-bridge",
            version = "1.1.0",
            displayName = "SecOps SIR & CVE-to-CI War-Room Bridge",
            tier = ItsmPluginTier.ENTERPRISE,
            annualUsd = 17880,
            summary = "Security Incident Response playbooks linking CVEs and SIEM alerts directly to impacted CMDB CIs and automated containment tasks.",
            targetVTableName = "SecOpsBridge_vt",
            spotNamespaces = listOf("secops:SecurityIncident", "secops:CveExposure", "secops:ContainmentPlaybook"),
            workflows = listOf("cve-ci-impact-sweep-v1", "p1-warroom-containment-v1"),
            dslRules = listOf("cvss >= 9.0 && exposed_ci => escalate(P1_WARROOM)"),
            versionHistory = listOf(
                PluginVersionRelease(
                    version = "1.1.0",
                    releasedAt = "2026-11-16",
                    changelog = "Added CVSS >= 9.0 automated P1 war-room dispatch & Tor mesh isolation playbook.",
                    vtableSelectors = listOf("version", "execute", "containCve", "spotManifest"),
                ),
                PluginVersionRelease(
                    version = "1.0.1",
                    releasedAt = "2026-10-08",
                    changelog = "Hardened SIEM webhook schema validation & false-positive deduplication.",
                    vtableSelectors = listOf("version", "execute", "containCve"),
                ),
                PluginVersionRelease(
                    version = "1.0.0",
                    releasedAt = "2026-09-15",
                    changelog = "Initial CVE-to-CMDB exposure sweep engine.",
                    vtableSelectors = listOf("version", "execute"),
                ),
            ),
        ),
    )

    fun entitledPluginsForTier(tier: ItsmPluginTier): List<String> = when (tier) {
        ItsmPluginTier.COMMUNITY -> catalog.filter { it.tier == ItsmPluginTier.COMMUNITY }.map { it.pluginId }
        ItsmPluginTier.PRO -> catalog.filter { it.tier != ItsmPluginTier.ENTERPRISE }.map { it.pluginId }
        ItsmPluginTier.ENTERPRISE -> catalog.map { it.pluginId }
    }

    private fun utcNowIso(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }

    fun signPluginBundle(
        plugin: ItsmPluginDefinition,
        publisherKeyPair: SeedKeyPair,
        versionOverride: String? = null,
    ): SignedPluginBundle {
        val effectivePlugin = if (versionOverride != null && versionOverride != plugin.version) {
            plugin.copy(version = versionOverride)
        } else {
            plugin
        }
        val payloadObj = buildJsonObject {
            put("schemaVersion", "aegis.plugin/v1")
            put("pluginId", effectivePlugin.pluginId)
            put("slug", effectivePlugin.slug)
            put("version", effectivePlugin.version)
            put("displayName", effectivePlugin.displayName)
            put("targetVTableName", effectivePlugin.targetVTableName)
            put("tier", effectivePlugin.tier.id)
            put("annualUsd", effectivePlugin.annualUsd)
            put("summary", effectivePlugin.summary)
            put("spotNamespaces", buildJsonArray { effectivePlugin.spotNamespaces.forEach { add(JsonPrimitive(it)) } })
            put("workflows", buildJsonArray { effectivePlugin.workflows.forEach { add(JsonPrimitive(it)) } })
            put("dslRules", buildJsonArray { effectivePlugin.dslRules.forEach { add(JsonPrimitive(it)) } })
        }
        val canonical = compactJson.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), payloadObj)
        val bytes = canonical.toByteArray(Charsets.UTF_8)
        val sha256 = AegisSeedCrypto.sha256Hex(bytes)
        val sigBytes = signBytes(bytes, publisherKeyPair)
        return SignedPluginBundle(
            plugin = effectivePlugin,
            algorithm = publisherKeyPair.algorithm,
            keyFactoryAlg = publisherKeyPair.keyFactoryAlg,
            signedAt = utcNowIso(),
            sha256Hex = sha256,
            publicKeyBase64 = publisherKeyPair.publicKeyBase64,
            signatureBase64 = AegisSeedCrypto.encodeBase64(sigBytes),
            canonicalPayloadJson = canonical,
        )
    }

    fun verifyPluginBundle(
        bundle: SignedPluginBundle,
        trustedPublisherPublicKeyBase64: String? = null,
    ): PluginVerificationResult {
        val bytes = bundle.canonicalPayloadJson.toByteArray(Charsets.UTF_8)
        val shaOk = AegisSeedCrypto.sha256Hex(bytes).equals(bundle.sha256Hex, ignoreCase = true)
        val keyPinnedOk = trustedPublisherPublicKeyBase64.isNullOrBlank() ||
            trustedPublisherPublicKeyBase64.trim() == bundle.publicKeyBase64.trim()
        val sigOk = keyPinnedOk && verifyBytes(
            bytes = bytes,
            signatureBase64 = bundle.signatureBase64,
            publicKeyBase64 = bundle.publicKeyBase64,
            algorithm = bundle.algorithm,
            keyFactoryAlg = bundle.keyFactoryAlg,
        )
        val valid = shaOk && sigOk
        val detail = if (valid) {
            "verified ${bundle.plugin.pluginId}@${bundle.plugin.version} (${bundle.algorithm} · sha256=${bundle.sha256Hex.take(12)}..)"
        } else {
            "rejected ${bundle.plugin.pluginId} (sha256=$shaOk, pinnedKey=$keyPinnedOk, signature=$sigOk)"
        }
        return PluginVerificationResult(valid = valid, sha256Valid = shaOk, signatureValid = sigOk, detail = detail)
    }

    fun buildSignedRegistryIndexJson(
        bundles: List<SignedPluginBundle>,
        publisherKeyPair: SeedKeyPair,
        s3Region: String = "eu-north-1",
    ): String {
        val itemsArray = buildJsonArray {
            bundles.forEach { b ->
                add(
                    buildJsonObject {
                        put("pluginId", b.plugin.pluginId)
                        put("slug", b.plugin.slug)
                        put("version", b.plugin.version)
                        put("displayName", b.plugin.displayName)
                        put("tier", b.plugin.tier.id)
                        put("annualUsd", b.plugin.annualUsd)
                        put("s3ObjectKey", b.plugin.s3ObjectKey)
                        put("sha256Hex", b.sha256Hex)
                        put("signatureBase64", b.signatureBase64)
                    },
                )
            }
        }
        val bodyObj = buildJsonObject {
            put("schemaVersion", "aegis.registry/v1")
            put("product", "aegis-itsm-servicenow-rival")
            put("region", s3Region)
            put("publishedAt", utcNowIso())
            put("publisherAlgorithm", publisherKeyPair.algorithm)
            put("publisherPublicKeyBase64", publisherKeyPair.publicKeyBase64)
            put("plugins", itemsArray)
        }
        val canonicalBody = compactJson.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), bodyObj)
        val indexSig = AegisSeedCrypto.encodeBase64(signBytes(canonicalBody.toByteArray(Charsets.UTF_8), publisherKeyPair))
        val envelope = buildJsonObject {
            put("registry", bodyObj)
            put("indexSha256Hex", AegisSeedCrypto.sha256Hex(canonicalBody.toByteArray(Charsets.UTF_8)))
            put("indexSignatureBase64", indexSig)
        }
        return prettyJson.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), envelope)
    }

    fun mintOrgLicence(
        orgName: String,
        tier: ItsmPluginTier,
        validDays: Int,
        airGappedAllowed: Boolean,
        publisherKeyPair: SeedKeyPair,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
    ): SignedOrgLicence {
        val cleanName = orgName.trim().ifEmpty { "Acme Enterprise Ltd" }
        val orgSlug = cleanName.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifEmpty { "org" }
        val licenceId = "LIC-${tier.id.uppercase(Locale.US).take(3)}-${(nowEpochSec % 100000L).toString().padStart(5, '0')}"
        val entitled = entitledPluginsForTier(tier)
        val maxInstances = when (tier) {
            ItsmPluginTier.COMMUNITY -> 1
            ItsmPluginTier.PRO -> 5
            ItsmPluginTier.ENTERPRISE -> 100
        }
        val expiresAt = nowEpochSec + (validDays.coerceAtLeast(1).toLong() * 86400L)
        val issuedAt = utcNowIso()
        val payloadObj = buildJsonObject {
            put("schemaVersion", "aegis.licence/v1")
            put("licenceId", licenceId)
            put("orgId", orgSlug)
            put("orgName", cleanName)
            put("tier", tier.id)
            put("entitledPlugins", buildJsonArray { entitled.forEach { add(JsonPrimitive(it)) } })
            put("maxInstances", maxInstances)
            put("airGappedAllowed", airGappedAllowed && tier == ItsmPluginTier.ENTERPRISE)
            put("issuedAt", issuedAt)
            put("expiresAtEpochSec", expiresAt)
        }
        val canonical = compactJson.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), payloadObj)
        val sigBytes = signBytes(canonical.toByteArray(Charsets.UTF_8), publisherKeyPair)
        return SignedOrgLicence(
            licenceId = licenceId,
            orgId = orgSlug,
            orgName = cleanName,
            tier = tier,
            entitledPlugins = entitled,
            maxInstances = maxInstances,
            airGappedAllowed = airGappedAllowed && tier == ItsmPluginTier.ENTERPRISE,
            issuedAt = issuedAt,
            expiresAtEpochSec = expiresAt,
            algorithm = publisherKeyPair.algorithm,
            keyFactoryAlg = publisherKeyPair.keyFactoryAlg,
            publicKeyBase64 = publisherKeyPair.publicKeyBase64,
            signatureBase64 = AegisSeedCrypto.encodeBase64(sigBytes),
            canonicalPayloadJson = canonical,
        )
    }

    fun verifyOrgLicence(
        licence: SignedOrgLicence,
        requestedPluginId: String? = null,
        trustedPublisherPublicKeyBase64: String? = null,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
    ): LicenceVerificationResult {
        val keyPinnedOk = trustedPublisherPublicKeyBase64.isNullOrBlank() ||
            trustedPublisherPublicKeyBase64.trim() == licence.publicKeyBase64.trim()
        val sigOk = keyPinnedOk && verifyBytes(
            bytes = licence.canonicalPayloadJson.toByteArray(Charsets.UTF_8),
            signatureBase64 = licence.signatureBase64,
            publicKeyBase64 = licence.publicKeyBase64,
            algorithm = licence.algorithm,
            keyFactoryAlg = licence.keyFactoryAlg,
        )
        val notExpired = licence.expiresAtEpochSec > nowEpochSec
        val requestedTier = catalog.firstOrNull { it.pluginId == requestedPluginId }?.tier
        val entitled = requestedPluginId == null ||
            requestedTier == ItsmPluginTier.COMMUNITY ||
            licence.entitledPlugins.contains("*") ||
            licence.entitledPlugins.contains(requestedPluginId)

        val valid = sigOk && notExpired && entitled
        val detail = when {
            !sigOk -> "REJECTED: invalid cryptographic signature or untrusted publisher key"
            !notExpired -> "REJECTED: licence ${licence.licenceId} expired at epoch ${licence.expiresAtEpochSec}"
            !entitled -> "REJECTED: tier ${licence.tier.id} is not entitled to $requestedPluginId"
            else -> "VERIFIED: ${licence.licenceId} (${licence.orgName} · ${licence.tier.label}) authorised${requestedPluginId?.let { " for $it" } ?: ""}"
        }
        return LicenceVerificationResult(
            valid = valid,
            signatureValid = sigOk,
            notExpired = notExpired,
            entitledForPlugin = entitled,
            detail = detail,
        )
    }

    fun verifyBearerToken(
        token: String,
        trustedPublisherPublicKeyBase64: String,
        algorithm: String,
        keyFactoryAlg: String,
        requestedPluginId: String? = null,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
    ): LicenceVerificationResult {
        val parts = token.trim().split(".")
        if (parts.size != 3 || parts[0] != "aegis_lic_v1") {
            return LicenceVerificationResult(false, false, false, false, "REJECTED: malformed aegis_lic_v1 token")
        }
        return try {
            val payloadJson = String(AegisSeedCrypto.decodeBase64(parts[1]), Charsets.UTF_8)
            val obj = compactJson.parseToJsonElement(payloadJson).jsonObject
            val tierId = obj["tier"]!!.jsonPrimitive.content
            val tier = ItsmPluginTier.entries.first { it.id == tierId }
            val licence = SignedOrgLicence(
                licenceId = obj["licenceId"]!!.jsonPrimitive.content,
                orgId = obj["orgId"]!!.jsonPrimitive.content,
                orgName = obj["orgName"]!!.jsonPrimitive.content,
                tier = tier,
                entitledPlugins = obj["entitledPlugins"]!!.jsonArray.map { it.jsonPrimitive.content },
                maxInstances = obj["maxInstances"]!!.jsonPrimitive.int,
                airGappedAllowed = obj["airGappedAllowed"]!!.jsonPrimitive.boolean,
                issuedAt = obj["issuedAt"]!!.jsonPrimitive.content,
                expiresAtEpochSec = obj["expiresAtEpochSec"]!!.jsonPrimitive.long,
                algorithm = algorithm,
                keyFactoryAlg = keyFactoryAlg,
                publicKeyBase64 = trustedPublisherPublicKeyBase64,
                signatureBase64 = parts[2],
                canonicalPayloadJson = payloadJson,
            )
            verifyOrgLicence(licence, requestedPluginId, trustedPublisherPublicKeyBase64, nowEpochSec)
        } catch (ex: Exception) {
            LicenceVerificationResult(false, false, false, false, "REJECTED: token parse failure (${ex.message})")
        }
    }

    private fun signBytes(bytes: ByteArray, keyPair: SeedKeyPair): ByteArray {
        val signer = Signature.getInstance(keyPair.algorithm)
        signer.initSign(keyPair.keyPair.private)
        signer.update(bytes)
        return signer.sign()
    }

    private fun verifyBytes(
        bytes: ByteArray,
        signatureBase64: String,
        publicKeyBase64: String,
        algorithm: String,
        keyFactoryAlg: String,
    ): Boolean = try {
        val pubKey = KeyFactory.getInstance(keyFactoryAlg)
            .generatePublic(X509EncodedKeySpec(AegisSeedCrypto.decodeBase64(publicKeyBase64)))
        val verifier = Signature.getInstance(algorithm)
        verifier.initVerify(pubKey)
        verifier.update(bytes)
        verifier.verify(AegisSeedCrypto.decodeBase64(signatureBase64))
    } catch (_: Exception) {
        false
    }
}
