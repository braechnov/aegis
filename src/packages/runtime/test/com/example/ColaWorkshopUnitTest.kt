package com.example

import com.example.metacompiler.COLA_DSL_GRAMMAR
import com.example.metacompiler.MetaIICompiler
import com.example.metacompiler.SELF_HOSTING_META_II_GRAMMAR
import com.example.runtime.ColaRuntime
import com.example.runtime.ColaScriptInterpreter
import com.example.runtime.ICState
import com.example.runtime.MetaKey
import com.example.runtime.VTableState
import com.example.ui.DEFAULT_COLA_DSL_INPUT
import com.example.ui.DEFAULT_SCRATCHPAD
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColaWorkshopUnitTest {
    @Test
    fun metaCircularKnotAndEpochInvalidationWork() {
        val rt = ColaRuntime()
        assertEquals(rt.vtableVt, rt.objectVt(MetaKey.VTABLE))
        assertEquals(rt.vtableVt, rt.vtableVt(MetaKey.VTABLE))
        assertNull((rt.objectVt(MetaKey.STATE) as VTableState).parent)
        assertEquals(rt.objectVt, (rt.vtableVt(MetaKey.STATE) as VTableState).parent)

        val epochBefore = rt.epoch
        val pointVt = rt.delegated(rt.objectVt, "Point")
        rt.addMethod(pointVt, "answer", "(self) => 42") { _, _ -> 42 }
        assertEquals(epochBefore + 1, rt.epoch)

        val p = rt.allocate(pointVt, "p1")
        assertEquals(42, rt.send(p, "answer"))

        // Swizzle method and ensure epoch bumps and new implementation runs
        rt.addMethod(pointVt, "answer", "(self) => 99") { _, _ -> 99 }
        assertEquals(epochBefore + 2, rt.epoch)
        assertEquals(99, rt.send(p, "answer"))
    }

    @Test
    fun defaultScratchpadExecutesSuperSendAndPicTelemetry() {
        val rt = ColaRuntime()
        val logs = mutableListOf<String>()
        val interpreter = ColaScriptInterpreter(rt) { logs.add(it) }
        interpreter.execute(DEFAULT_SCRATCHPAD)

        assertTrue(logs.contains("p2 normSq = 25"))
        assertTrue(logs.contains("p3 normSq = 169"))
        assertEquals(8, logs.size)

        val telemetry = rt.getSendSiteTelemetry()
        assertEquals(1, telemetry.size)
        val pic = telemetry.first()
        assertEquals(ICState.POLYMORPHIC, pic.state)
        assertEquals(6, pic.hits)
        assertEquals(2, pic.misses)

        val snap = rt.snapshotGraph()
        assertTrue(snap.nodes.any { it.label == "Point" })
        assertTrue(snap.nodes.any { it.label == "Point3D" })
        assertTrue(snap.nodes.any { it.label == "p2" })
        assertTrue(snap.nodes.any { it.label == "p3" })
    }

    @Test
    fun metaIISelfHostingReachesFixedPoint() {
        val stage1 = MetaIICompiler.compileGrammar(SELF_HOSTING_META_II_GRAMMAR)
        assertTrue("Stage 1 failed: ${stage1.error}", stage1.success)

        val stage2 = MetaIICompiler.compileWithGrammar(
            SELF_HOSTING_META_II_GRAMMAR,
            SELF_HOSTING_META_II_GRAMMAR,
        )
        assertTrue("Stage 2 failed: ${stage2.error}", stage2.success)
        assertEquals(stage1.output, stage2.output)
    }

    @Test
    fun metaIIColaDslCompilesAndInjectsIntoRuntime() {
        val compiled = MetaIICompiler.compileWithGrammar(COLA_DSL_GRAMMAR, DEFAULT_COLA_DSL_INPUT)
        assertTrue("COLA-DSL failed: ${compiled.error}", compiled.success)

        val rt = ColaRuntime()
        val interpreter = ColaScriptInterpreter(rt)
        val result = interpreter.execute(compiled.output)
        assertEquals(15.0, (result as Number).toDouble(), 0.0001)

        val counterVt = rt.findVTableByLabel("Counter")
        assertNotNull(counterVt)
        val snap = rt.snapshotGraph()
        val c1Node = snap.nodes.firstOrNull { it.label == "c1" }
        assertNotNull(c1Node)
        assertEquals("15", c1Node!!.slots.first { it.key == "count" }.displayValue)
    }

    @Test
    fun baseObjectHeaderAndVTableDispatcherHierarchyWork() {
        val dispatcher = com.example.runtime.EpochVTableDispatcher()
        val rootVt = com.example.runtime.ColaVTableHeader(
            state = com.example.runtime.VTableState(linkedMapOf(), parent = null),
            dispatcher = dispatcher,
            vtableProvider = { null },
        )
        rootVt.state.methods["ping"] = com.example.runtime.MethodEntry("(self) => 'pong'") { _, _ -> "pong" }

        val childVt = com.example.runtime.ColaVTableHeader(
            parent = rootVt,
            vtable = rootVt,
            dispatcher = dispatcher,
        )
        val instance = com.example.runtime.ColaInstanceHeader(vtable = childVt, dispatcher = dispatcher)

        assertTrue(rootVt is com.example.runtime.ColaObjectHeader)
        assertTrue(childVt is com.example.runtime.ColaObjectHeader)
        assertTrue(instance is com.example.runtime.ColaObjectHeader)
        assertEquals(childVt, instance.vtableHeader)
        assertEquals(childVt, instance(MetaKey.VTABLE))
        assertNull(instance(MetaKey.STATE))
        assertEquals("pong", instance("ping"))
    }
}
