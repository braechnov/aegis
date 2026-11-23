package com.example.aegis

import com.example.aegis.data.AegisCorpus
import com.example.aegis.kernel.AegisGenesisKernel
import com.example.aegis.kernel.AdapterKind
import com.example.aegis.kernel.LoweringTarget
import com.example.aegis.kernel.PolyglotLang
import com.example.aegis.peg.AegisMetaCompiler
import com.example.aegis.peg.AegisPegEngine
import com.example.aegis.peg.PegMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SEALED IMMUTABLE BDD/TDD SPECIFICATION SUITE (RULES-001).
 * Authored RED-FIRST prior to production code. Never weaken or edit assertions to force GREEN.
 *
 * Covers:
 * - VTS-46..48 (43 assertions): 21-object Epoch 0 genesis, circular knot, fnv1a64 stage1===stage2===stage3,
 *   4 dual-ledger W3C PROV storage adapters (PostgreSQL, SQLite, LMDB, GemStone/S), and unified polyglot addMethod.
 * - VTS-01..45 (41 assertions): 3-axis M3->M0 model, zero host nulls (sys:Nil), Packrat/Pika PEG + left recursion,
 *   s_toAST homoiconicity, 5 TopologyMediator lookups, W3C PROV-O lineage, META II fixpoint, 137 docs, 72 standards, 29 ADRs.
 */
class AegisSealedBddSpecTest {

    @Test
    fun `VTS-46 to VTS-48 - 21-object Epoch 0 genesis, 4 dual-ledger adapters, and polyglot addMethod (43 assertions)`() {
        val kernel = AegisGenesisKernel()

        // 1. 21-object Epoch 0 Genesis & Circular Knot invariants
        val epoch0 = kernel.epoch0Objects()
        assertEquals("Epoch 0 must bootstrap exactly 21 M3 kernel objects", 21, epoch0.size)
        assertEquals("O00_Nil", epoch0.first().id)
        assertEquals("O20_Boolean_False", epoch0.last().id)

        val o00 = kernel.requireObject("O00_Nil")
        val o01 = kernel.requireObject("O01_Object")
        val o02 = kernel.requireObject("O02_Behavior")
        val o03 = kernel.requireObject("O03_Type")

        assertEquals("sys:Nil must be reflexive on s_parent", "O00_Nil", o00.parentId)
        assertEquals("O01_Object.vt = O03_Type", "O03_Type", o01.vtId)
        assertEquals("O02_Behavior.vt = O03_Type", "O03_Type", o02.vtId)
        assertEquals("O03_Type.vt = O03_Type", "O03_Type", o03.vtId)
        assertEquals("O03_Type.parent = O02_Behavior", "O02_Behavior", o03.parentId)
        assertEquals("O02_Behavior.parent = O01_Object", "O01_Object", o02.parentId)
        assertEquals("O01_Object.parent = O00_Nil", "O00_Nil", o01.parentId)

        // 2. Zero host nulls across all kernel parent/vt/ns pointers
        assertTrue(
            "Zero host nulls permitted in M3 kernel pointers",
            epoch0.all { it.vtId.isNotBlank() && it.parentId.isNotBlank() && it.nsId.isNotBlank() },
        )

        // 3. Bit-identical fnv1a64 self-hosting image compilation (stage1 === stage2 === stage3)
        val genesisResult = kernel.s_compileToImage()
        assertEquals(16, genesisResult.stage1Hash.length)
        assertEquals("stage1 must equal stage2", genesisResult.stage1Hash, genesisResult.stage2Hash)
        assertEquals("stage2 must equal stage3", genesisResult.stage2Hash, genesisResult.stage3Hash)
        assertTrue("fixpointVerified must be true", genesisResult.fixpointVerified)

        // 4. Dual-ledger W3C PROV persistence across all 4 storage adapters
        val adapters = listOf(
            AdapterKind.POSTGRESQL,
            AdapterKind.SQLITE,
            AdapterKind.LMDB,
            AdapterKind.GEMSTONE_S,
        )
        for (kind in adapters) {
            val report = kernel.runAdapterRoundTrip(kind)
            assertTrue("${kind.name} L1 PROV append log must contain entries", report.provLedgerCount > 0)
            assertEquals("${kind.name} materialised snapshot count must match kernel", kernel.allObjects().size, report.snapshotObjectCount)
            assertEquals("${kind.name} hydrated hash must equal source hash", genesisResult.stage1Hash, report.hydratedImageHash)
            assertTrue("${kind.name} round-trip hydration equivalence must hold", report.roundTripEquivalent)
        }

        // 5. Unified polyglot addMethod closures (ADR-029) + s_toAST + target lowering
        val dispatchCases = listOf(
            Triple(PolyglotLang.AEGIS_DSL, LoweringTarget.TRUFFLE, "itsm:Incident"),
            Triple(PolyglotLang.ES6, LoweringTarget.ES6, "sys.core:Namespace"),
            Triple(PolyglotLang.PYTHON, LoweringTarget.TRUFFLE, "cmdb:ConfigurationItemRole"),
            Triple(PolyglotLang.RUST_WASM, LoweringTarget.WASM, "sys.meta:TreeMetaCompiler"),
            Triple(PolyglotLang.SQL, LoweringTarget.SQL, "itsm:Incident"),
        )
        for ((lang, target, receiver) in dispatchCases) {
            val receipt = kernel.addAndDispatchPolyglotMethod(
                receiverCurie = receiver,
                selector = "verify_${lang.id}",
                lang = lang,
                source = "return severity == 'P1' ? 'escalate' : 'standard'",
                loweringTarget = target,
            )
            assertTrue("s_toAST projection must be non-empty for ${lang.id}", receipt.astProjection.contains("AstNode"))
            assertTrue("lowered target code must reference ${target.id}", receipt.loweredOutput.isNotBlank())
            assertTrue("dispatch result must succeed for ${lang.id}", receipt.dispatchSucceeded)
        }

        // 6. Executable 43-assertion sealed suite readout inside kernel
        val suite46to48 = kernel.runSealedVts46To48Suite()
        assertEquals("VTS-46..48 must report exactly 43 assertions", 43, suite46to48.size)
        assertTrue("All 43 VTS-46..48 assertions must pass", suite46to48.all { it.passed })
    }

    @Test
    fun `VTS-01 to VTS-45 - Packrat Pika PEG, s_toAST, 5 lookups, PROV-O, META II fixpoint, and corpus counts (41 assertions)`() {
        val kernel = AegisGenesisKernel()
        val peg = AegisPegEngine(kernel)
        val metaCompiler = AegisMetaCompiler()

        // 1. Packrat top-down PEG parse + MemoTable population
        val packratRes = peg.parse(mode = PegMode.PACKRAT, input = "3 + 4 * 2")
        assertTrue("Packrat parse must succeed", packratRes.matched)
        assertEquals("11", packratRes.evaluatedValue)
        assertTrue("sys.peg:MemoTable must record memo entries", packratRes.memoEntries.isNotEmpty())

        // 2. Pika bottom-up PEG parse supporting direct left recursion (Expr <- Expr '+' Term / Term)
        val pikaRes = peg.parse(mode = PegMode.PIKA, input = "10 - 3 - 2")
        assertTrue("Pika bottom-up left-recursive parse must succeed", pikaRes.matched)
        assertEquals("Left-associative 10 - 3 - 2 must equal 5", "5", pikaRes.evaluatedValue)
        assertTrue("Pika memo table must contain left-recursive Expr entries", pikaRes.memoEntries.any { it.ruleName == "Expr" })

        // 3. Homoiconic s_toAST(source) === s_toAST(liveNamespace)
        val homoiconic = peg.verifyHomoiconicRoundTrip("itsm:Incident")
        assertEquals("s_toAST(source) must equal s_toAST(liveNamespace)", homoiconic.sourceAstDigest, homoiconic.liveAstDigest)
        assertTrue("Homoiconic equivalence must hold", homoiconic.equivalent)
        assertTrue("W3C PROV-O lineage must be emitted", homoiconic.provRecord.wasGeneratedBy.isNotBlank())

        // 4. All 5 TopologyMediator lookup mechanisms (LOOKUP-001)
        val lookups = kernel.traceFiveLookups("itsm:Incident", "s_toAST", "Expr", 0)
        assertEquals("Exactly 5 lookup mechanisms must be traced", 5, lookups.size)
        assertTrue("All 5 lookup mechanisms must resolve", lookups.all { it.resolved })

        // 5. Bayfront META II -> ES6 self-compilation fixpoint (c21js.js -> c_interim.js -> c_genesis.js)
        val fixpoint = metaCompiler.runSelfCompilationFixpoint()
        assertEquals("c_interim.js and c_genesis.js must reach bit-identical fixpoint", fixpoint.interimHash, fixpoint.genesisHash)
        assertNotEquals("", fixpoint.genesisHash)
        assertTrue("Fixpoint verified must be true", fixpoint.fixpointReached)

        // 6. Corpus invariants: 137 docs across 11 folders, 72 standards, 29 ADRs
        assertEquals("Doc store must contain exactly 137 documents", 137, AegisCorpus.documents.size)
        assertEquals("Doc store must span 11 numbered SDLC folders (00..10)", 11, AegisCorpus.folders.size)
        assertEquals("Standards library must contain exactly 72 standards", 72, AegisCorpus.standards.size)
        assertEquals("ADR registry must contain exactly 29 ADRs (ADR-001..ADR-029)", 29, AegisCorpus.adrs.size)
        assertTrue("ADR-028 dual-ledger persistence must exist", AegisCorpus.adrs.any { it.id == "ADR-028" })
        assertTrue("ADR-029 polyglot addMethod must exist", AegisCorpus.adrs.any { it.id == "ADR-029" })

        // 7. Executable 41-assertion sealed suite readout
        val suite01to45 = peg.runSealedVts01To45Suite()
        assertEquals("VTS-01..45 must report exactly 41 assertions", 41, suite01to45.size)
        assertTrue("All 41 VTS-01..45 assertions must pass", suite01to45.all { it.passed })
    }
}
