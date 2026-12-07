package io.github.deanalvero.cartocanvas.tiles.ktor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RecencyTest {
    @Test
    fun evictsLeastRecentlyUsedFirst() {
        val r = Recency<String>()
        listOf("a", "b", "c", "d").forEach(r::touch)
        assertEquals(listOf("a", "b"), r.evict(limit = 2) { false })
        assertEquals(2, r.size)
    }

    @Test
    fun touchingAKeyMakesItSurvive() {
        val r = Recency<String>()
        listOf("a", "b", "c").forEach(r::touch)
        r.touch("a")
        assertEquals(listOf("b"), r.evict(limit = 2) { false })
    }

    @Test
    fun neverEvictsAProtectedKeyEvenIfItIsTheOldest() {
        val r = Recency<String>()
        listOf("visible", "x", "y", "z").forEach(r::touch)
        val dropped = r.evict(limit = 2) { it == "visible" }
        assertEquals(listOf("x", "y"), dropped)
        assertTrue("visible" !in dropped)
    }

    @Test
    fun mayExceedTheLimitWhenEverythingLeftIsProtected() {
        val r = Recency<String>()
        listOf("a", "b", "c").forEach(r::touch)
        assertEquals(emptyList(), r.evict(limit = 1) { true })
        assertEquals(3, r.size)
    }

    @Test
    fun doesNothingUnderTheLimit() {
        val r = Recency<String>()
        listOf("a", "b").forEach(r::touch)
        assertEquals(emptyList(), r.evict(limit = 5) { false })
    }
}
