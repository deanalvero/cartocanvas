package io.github.deanalvero.cartocanvas.editor

import io.github.deanalvero.cartocanvas.Shape3D
import io.github.deanalvero.cartocanvas.ShapeId
import io.github.deanalvero.cartocanvas.core.BoxGeometry
import io.github.deanalvero.cartocanvas.core.CylinderGeometry
import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import io.github.deanalvero.cartocanvas.core.Placement
import io.github.deanalvero.cartocanvas.core.PyramidGeometry
import io.github.deanalvero.cartocanvas.core.TableWithChairsGeometry
import io.github.deanalvero.cartocanvas.core.TreeGeometry
import io.github.deanalvero.cartocanvas.movedTo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ShapeEditorTest {
    private val here = GeoCoordinate(30.36, -97.74)
    private fun shape(id: String) = ShapeFactories.Cube.create(ShapeId(id), here)

    @Test
    fun addedAppendsAndChangedReplacesInPlace() {
        val a = shape("a"); val b = shape("b")
        val list = emptyList<Shape3D>().applying(ShapeEdit.Added(a)).applying(ShapeEdit.Added(b))
        assertEquals(listOf(a, b), list)
        val moved = a.movedTo(GeoCoordinate(1.0, 1.0))
        assertEquals(listOf(moved, b), list.applying(ShapeEdit.Changed(moved)))
    }

    @Test
    fun addingAnExistingIdReplacesInsteadOfDuplicating() {
        val a = shape("a")
        val moved = a.movedTo(GeoCoordinate(2.0, 2.0))
        assertEquals(listOf(moved), listOf(a).applying(ShapeEdit.Added(moved)))
    }

    @Test
    fun changingOrRemovingAMissingIdIsHarmless() {
        val a = shape("a")
        assertEquals(listOf(a), listOf(a).applying(ShapeEdit.Changed(shape("ghost"))))
        assertEquals(listOf(a), listOf(a).applying(ShapeEdit.Removed(ShapeId("ghost"))))
        assertEquals(emptyList(), listOf(a).applying(ShapeEdit.Removed(a.id)))
    }

    @Test
    fun theReducerNeverMutatesItsInput() {
        val original = listOf(shape("a"))
        original.applying(ShapeEdit.Removed(ShapeId("a")))
        assertEquals(1, original.size)
    }

    @Test
    fun previewOverlaysInFlightDragsWithoutTouchingTheCommittedList() {
        val state = ShapeEditorState()
        val a = shape("a"); val b = shape("b")
        val committed = listOf(a, b)
        assertSame(committed, state.preview(committed))

        val dragged = a.movedTo(GeoCoordinate(5.0, 5.0))
        state.previews = mapOf(a.id to dragged)
        assertEquals(listOf(dragged, b), state.preview(committed))
        assertEquals(listOf(a, b), committed)
    }

    @Test
    fun selectionAndToolAreEphemeralEditorState() {
        val state = ShapeEditorState()
        assertNull(state.selectedId)
        assertTrue(state.tool is EditorTool.Select)
        state.select(ShapeId("a")); assertEquals(ShapeId("a"), state.selectedId)
        state.tool = EditorTool.Place(ShapeFactories.Pyramid, "pyramid")
        assertEquals("pyramid", (state.tool as EditorTool.Place).label)
    }

    @Test
    fun presetsKeepTheOldDefaultsAndGeometries() {
        val cube = ShapeFactories.Cube.create(ShapeId("c"), here)
        val cylinder = ShapeFactories.Cylinder.create(ShapeId("y"), here)
        val pyramid = ShapeFactories.Pyramid.create(ShapeId("p"), here)
        assertEquals(BoxGeometry(24.0, 20.0, 16.0), cube.geometry)
        assertEquals(CylinderGeometry(24.0, 20.0, 16.0), cylinder.geometry)
        assertEquals(PyramidGeometry(24.0, 20.0, 16.0), pyramid.geometry)
        assertEquals(Placement(here), cube.placement)
    }

    @Test
    fun furnitureAndTreePresetsAreEachOneShapeWithTheExpectedGeometry() {
        val sixChairTable = ShapeFactories.TableWithSixChairs.create(ShapeId("six"), here)
        val oneChairTable = ShapeFactories.TableWithOneChair.create(ShapeId("one"), here)
        val tree = ShapeFactories.Tree.create(ShapeId("tree"), here)

        assertEquals(TableWithChairsGeometry(), sixChairTable.geometry)
        assertEquals(TableWithChairsGeometry(width = 1.2, depth = 1.3, height = 0.9, chairCount = 1), oneChairTable.geometry)
        assertEquals(TreeGeometry(), tree.geometry)
        assertEquals(Placement(here), sixChairTable.placement)
        assertEquals(Placement(here), oneChairTable.placement)
        assertEquals(Placement(here), tree.placement)
    }
}
