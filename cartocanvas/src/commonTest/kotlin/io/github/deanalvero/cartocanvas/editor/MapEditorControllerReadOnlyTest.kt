package io.github.deanalvero.cartocanvas.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import io.github.deanalvero.cartocanvas.EditorSnapshot
import io.github.deanalvero.cartocanvas.GeoCoordinate
import io.github.deanalvero.cartocanvas.GeoShape3D
import io.github.deanalvero.cartocanvas.MapTool
import io.github.deanalvero.cartocanvas.ShapeType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MapEditorControllerReadOnlyTest {

    @Test
    fun readOnlyControllerCannotAddMoveResizeOrDeleteShapes() {
        val existingShape = GeoShape3D(
            id = "read-only-cube",
            type = ShapeType.CUBE,
            anchor = GeoCoordinate(30.3602697, -97.7423043)
        )
        val controller = MapEditorController(
            initialSnapshot = EditorSnapshot(
                shapes = listOf(existingShape),
                selectedId = existingShape.id,
                tool = MapTool.ADD_PYRAMID
            ),
            editable = false
        )

        try {
            assertNull(controller.snapshot.value.selectedId)
            assertEquals(MapTool.NAVIGATE, controller.snapshot.value.tool)

            controller.setTool(MapTool.ADD_CUBE)
            controller.onTap(Offset(100f, 100f), IntSize(200, 200))
            controller.beginDrag(Offset(100f, 100f), IntSize(200, 200))
            controller.dragBy(Offset(36f, 18f), IntSize(200, 200))
            controller.endDrag()
            controller.adjustSelected(
                widthDelta = 20.0,
                depthDelta = 20.0,
                heightDelta = 20.0,
                rotationDelta = 45.0
            )
            controller.deleteSelected()

            assertEquals(listOf(existingShape), controller.snapshot.value.shapes)
            assertEquals(MapTool.NAVIGATE, controller.snapshot.value.tool)
        } finally {
            controller.close()
        }
    }
}
