package com.example.aegis

import com.example.metacompiler.AegisCircularTowerCompiler
import com.example.metacompiler.NativeBinaryTarget
import com.example.metacompiler.TrufflePolyglotLanguage
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AegisCircularMetaCompilerTowerTest {

    @Test
    fun `top-level meta-compiler and DSL-in-META-II both compile to valid ELF64 native binaries`() {
        val tower = AegisCircularTowerCompiler(NativeBinaryTarget.LINUX_AARCH64)

        val topLevelMetaBin = tower.compileTopLevelMetaCompilerToBinary()
        assertTrue("Top-level META II binary must succeed: ${topLevelMetaBin.summary}", topLevelMetaBin.success)
        assertTrue("Top-level ELF64 magic missing", topLevelMetaBin.artifact.isValidElf64)
        assertEquals(NativeBinaryTarget.LINUX_AARCH64, topLevelMetaBin.artifact.target)
        assertTrue("Expected non-trivial ELF64 payload", topLevelMetaBin.artifact.elfBytes.size > 128)

        val dslInMetaBin = tower.compileDslCompilerInMetaIiToBinary()
        assertTrue("DSL-in-META-II binary compilation failed: ${dslInMetaBin.summary}", dslInMetaBin.success)
        assertTrue("DSL compiler ELF64 magic missing", dslInMetaBin.artifact.isValidElf64)
        assertEquals(NativeBinaryTarget.LINUX_AARCH64.eMachine, dslInMetaBin.artifact.eMachine)
    }

    @Test
    fun `meta-compiler re-implemented in our DSL is self-circular with bit-identical ELF64 binary fixpoint`() {
        val tower = AegisCircularTowerCompiler(NativeBinaryTarget.LINUX_X86_64)

        val circularProof = tower.verifySelfCircularMetaCompilerInDsl()
        assertTrue("Self-circular DSL meta-compiler failed: ${circularProof.summary}", circularProof.circularFixpointReached)
        assertEquals(
            "Re-implemented meta-compiler generation 1 and generation 2 ELF64 SHA-256 digests must be bit-identical",
            circularProof.gen1Binary.sha256Hex,
            circularProof.gen2Binary.sha256Hex,
        )
        assertArrayEquals(
            "ELF64 machine binary bytes must be identical across circular fixpoint",
            circularProof.gen1Binary.elfBytes,
            circularProof.gen2Binary.elfBytes,
        )
        assertTrue(circularProof.dslCompilerAssembly.contains("ADR"))
        assertTrue(circularProof.selfHostedDslSource.contains(".AEGIS"))
    }

    @Test
    fun `DSL modules, DSL API, and DSL IDE compile to native binaries and support any Truffle language`() {
        val tower = AegisCircularTowerCompiler(NativeBinaryTarget.LINUX_AARCH64)
        val report = tower.buildFullCircularTowerReport()

        assertTrue("Full circular tower verification must pass", report.allStagesVerified)
        assertTrue("Expected >= 4 DSL modules compiled to binary", report.moduleBinaries.size >= 4)
        assertTrue(report.moduleBinaries.all { it.artifact.isValidElf64 })
        assertTrue("API DSL must compile to binary", report.apiBinary.artifact.isValidElf64)
        assertTrue("IDE DSL must compile to binary", report.ideBinary.artifact.isValidElf64)
        assertTrue("IDE DSL must expose panels", report.ideSpec.panels.isNotEmpty())
        assertTrue("API DSL must expose endpoints referencing DSL modules", report.apiRoutes.isNotEmpty())

        // Truffle language equivalence: re-implement or expose module in Python, JS, Ruby, WASM, LLVM
        for (lang in TrufflePolyglotLanguage.entries) {
            val polyMod = tower.compileTruffleModule(
                moduleName = "poly_${lang.id}",
                language = lang,
                source = lang.defaultSampleModule("poly_${lang.id}"),
            )
            assertTrue("Truffle module failed for ${lang.id}", polyMod.compiled)
            assertTrue("Truffle binary stub must be valid ELF64", polyMod.binaryArtifact.isValidElf64)
            assertTrue("Expected Truffle AST representation", polyMod.truffleAst.contains("TruffleNode"))
            assertNotNull("IDE exposure descriptor missing", polyMod.exposedIdeAction)
        }
    }
}
