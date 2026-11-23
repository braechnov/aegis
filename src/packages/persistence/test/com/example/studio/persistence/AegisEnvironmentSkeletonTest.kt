package com.example.studio.persistence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AegisEnvironmentSkeletonTest {

    @Test
    fun `registry defines skeletons for all 13 documented keys and excludes GEMINI_API_KEY`() {
        val keys = AegisEnvironmentSkeleton.allKeySpecs.map { it.key }
        val expected = listOf(
            "S3_BUCKET_NAME",
            "S3_REGION",
            "S3_ENDPOINT",
            "S3_KEY_PREFIX",
            "S3_ACCESS_KEY_ID",
            "S3_SECRET_ACCESS_KEY",
            "AWS_REGION",
            "AWS_DEFAULT_REGION",
            "AWS_PROFILE",
            "AWS_AGENT_RUNTIME_ROLE_ARN",
            "KEYSTORE_PATH",
            "STORE_PASSWORD",
            "KEY_PASSWORD",
        )
        assertEquals(expected, keys)
        assertFalse("GEMINI_API_KEY must not be declared", keys.contains("GEMINI_API_KEY"))
    }

    @Test
    fun `sane defaults target eu-north-1 and mark CI signing keys as external`() {
        val byKey = AegisEnvironmentSkeleton.allKeySpecs.associateBy { it.key }
        assertEquals("eu-north-1", byKey.getValue("S3_REGION").saneDefault)
        assertEquals("https://s3.eu-north-1.amazonaws.com", byKey.getValue("S3_ENDPOINT").saneDefault)
        assertEquals("eu-north-1", byKey.getValue("AWS_REGION").saneDefault)
        assertEquals("eu-north-1", byKey.getValue("AWS_DEFAULT_REGION").saneDefault)
        assertTrue(byKey.getValue("AWS_AGENT_RUNTIME_ROLE_ARN").saneDefault.contains("eu-north-1"))

        val dotEnv = AegisEnvironmentSkeleton.renderDotEnvSkeleton()
        assertTrue(dotEnv.contains("S3_BUCKET_NAME=S3_BUCKET_NAME_DEFAULT_VALUE"))
        assertTrue(dotEnv.contains("AWS_AGENT_RUNTIME_ROLE_ARN=AWS_AGENT_RUNTIME_ROLE_ARN_DEFAULT_VALUE"))
        assertFalse("CI signing passwords must never enter .env", dotEnv.contains("STORE_PASSWORD"))
        assertFalse("CI signing passwords must never enter .env", dotEnv.contains("KEY_PASSWORD"))
    }

    @Test
    fun `audit distinguishes skeleton placeholders from configured values and masks secrets`() {
        val audit = AegisEnvironmentSkeleton.audit(
            runtimeValues = mapOf(
                "S3_BUCKET_NAME" to "my-prod-aegis-bucket",
                "S3_REGION" to "eu-north-1",
                "S3_ENDPOINT" to "https://s3.eu-north-1.amazonaws.com",
                "S3_KEY_PREFIX" to "aegis/",
                "S3_ACCESS_KEY_ID" to "AKIAEXAMPLE123456",
                "S3_SECRET_ACCESS_KEY" to "S3_SECRET_ACCESS_KEY_DEFAULT_VALUE",
                "AWS_REGION" to "eu-north-1",
                "AWS_DEFAULT_REGION" to "eu-north-1",
                "AWS_PROFILE" to "default",
                "AWS_AGENT_RUNTIME_ROLE_ARN" to "arn:aws:iam::999988887777:role/aegis-agent-runtime-eu-north-1",
            ),
        ).associateBy { it.spec.key }

        assertEquals(AegisEnvValueState.CONFIGURED, audit.getValue("S3_BUCKET_NAME").state)
        assertEquals(AegisEnvValueState.DEFAULT_ACTIVE, audit.getValue("S3_REGION").state)
        assertEquals(AegisEnvValueState.CONFIGURED, audit.getValue("S3_ACCESS_KEY_ID").state)
        assertEquals("AKI***456", audit.getValue("S3_ACCESS_KEY_ID").displayValue)
        assertEquals(AegisEnvValueState.PLACEHOLDER_SKELETON, audit.getValue("S3_SECRET_ACCESS_KEY").state)
        assertEquals("<UNSET_SKELETON>", audit.getValue("S3_SECRET_ACCESS_KEY").displayValue)
        assertEquals(AegisEnvValueState.CONFIGURED, audit.getValue("AWS_AGENT_RUNTIME_ROLE_ARN").state)
        assertEquals(AegisEnvValueState.CI_ONLY_EXTERNAL, audit.getValue("STORE_PASSWORD").state)
    }
}
