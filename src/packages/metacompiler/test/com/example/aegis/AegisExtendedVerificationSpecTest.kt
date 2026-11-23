package com.example.aegis

import com.example.aegis.kernel.AdapterKind
import com.example.aegis.kernel.AegisGenesisKernel
import com.example.aegis.kernel.PolyglotLang
import com.example.aegis.peg.AegisMetaCompiler
import com.example.aegis.peg.AegisPegEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SEALED IMMUTABLE EXTENDED BDD/TDD SPECIFICATION SUITE (RULES-001).
 * Authored RED-FIRST prior to production extension code. Never weaken or edit assertions to force GREEN.
 */
class AegisExtendedVerificationSpecTest {

    @Test
    fun `dual-ledger adapters expose append-only L1 W3C PROV log entries after round-trip`() {
        val kernel = AegisGenesisKernel()
        for (kind in AdapterKind.entries) {
            val report = kernel.runAdapterRoundTrip(kind)
            val entries = kernel.provLogFor(kind)
            assertEquals("${kind.displayName} provLogFor size must match report count", report.provLedgerCount, entries.size)
            assertTrue("${kind.displayName} latest PROV entry must carry source hash", entries.last().imageHash == report.sourceImageHash)
            assertTrue("${kind.displayName} latest PROV entry must link wasDerivedFrom", entries.last().wasDerivedFrom.isNotBlank())
        }
    }

    @Test
    fun `polyglot addMethod supplies idiomatic templates for all 5 supported languages`() {
        for (lang in PolyglotLang.entries) {
            val template = AegisGenesisKernel.polyglotTemplateFor(lang)
            assertTrue("Template for ${lang.id} must be non-blank", template.isNotBlank())
        }
        assertTrue("SQL template must include SELECT", AegisGenesisKernel.polyglotTemplateFor(PolyglotLang.SQL).contains("SELECT", ignoreCase = true))
        assertTrue("Rust-WASM template must include fn", AegisGenesisKernel.polyglotTemplateFor(PolyglotLang.RUST_WASM).contains("fn "))
    }

    @Test
    fun `Packrat vs Pika comparison evaluates left-associative expressions and records memo counts`() {
        val kernel = AegisGenesisKernel()
        val peg = AegisPegEngine(kernel)
        val cmp = peg.comparePackratVsPika("10 - 3 - 2 + 4 * 2")
        assertTrue("Packrat must match", cmp.packrat.matched)
        assertTrue("Pika must match", cmp.pika.matched)
        assertEquals("Both parsers must agree on value 13", "13", cmp.pika.evaluatedValue)
        assertEquals("Evaluated results must agree", cmp.packrat.evaluatedValue, cmp.pika.evaluatedValue)
        assertTrue("Pika must confirm left recursion handling", cmp.pika.leftRecursionHandled)
        assertTrue("Comparison summary must be lowercase british prose", cmp.summary == cmp.summary.lowercase())
    }

    @Test
    fun `Bayfront META II live execution parses sample input into TREE-META AST preview`() {
        val compiler = AegisMetaCompiler()
        val preset = AegisMetaCompiler.presets.first()
        val exec = compiler.executeCompiledGrammar(preset.grammar, preset.sampleInput)
        assertTrue("Compiled execution must succeed", exec.succeeded)
        assertTrue("Rule count must be >= 5 for META II self-hosting grammar", exec.ruleCount >= 5)
        assertTrue("Token count must be > 0", exec.tokenCount > 0)
        assertTrue("AST output must contain TreeMetaRoot", exec.astOutput.contains("TreeMetaRoot"))
    }
}
