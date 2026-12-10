package io.github.deanalvero.cartocanvas.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import io.github.deanalvero.cartocanvas.DEFAULT_MIN_FOOTPRINT_PX
import io.github.deanalvero.cartocanvas.MapScope
import io.github.deanalvero.cartocanvas.Shape3D
import io.github.deanalvero.cartocanvas.ShapeId
import io.github.deanalvero.cartocanvas.ShapeStyle
import io.github.deanalvero.cartocanvas.core.BoxGeometry
import io.github.deanalvero.cartocanvas.core.CylinderGeometry
import io.github.deanalvero.cartocanvas.core.TableWithChairsGeometry
import io.github.deanalvero.cartocanvas.core.TreeGeometry
import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import io.github.deanalvero.cartocanvas.core.Placement
import io.github.deanalvero.cartocanvas.core.PyramidGeometry
import io.github.deanalvero.cartocanvas.core.ScreenPoint
import io.github.deanalvero.cartocanvas.movedTo
import io.github.deanalvero.cartocanvas.pick
import io.github.deanalvero.cartocanvas.projectedFaces
import io.github.deanalvero.cartocanvas.toPath
import io.github.deanalvero.cartocanvas.toScreenPoint

public sealed interface EditorTool {
    public data object Select : EditorTool
    public class Place(public val factory: ShapeFactory, public val label: String = "shape") : EditorTool
}

public fun interface ShapeFactory {
    public fun create(id: ShapeId, at: GeoCoordinate): Shape3D
}

public object ShapeFactories {
    public val Cube: ShapeFactory = ShapeFactory { id, at ->
        Shape3D(id, BoxGeometry(24.0, 20.0, 16.0), Placement(at), ShapeStyle(Color(0xFF2563EB)))
    }
    public val Cylinder: ShapeFactory = ShapeFactory { id, at ->
        Shape3D(id, CylinderGeometry(24.0, 20.0, 16.0), Placement(at), ShapeStyle(Color(0xFF0F9D78)))
    }
    public val Pyramid: ShapeFactory = ShapeFactory { id, at ->
        Shape3D(id, PyramidGeometry(24.0, 20.0, 16.0), Placement(at), ShapeStyle(Color(0xFFEA8A22)))
    }
    public val TableWithSixChairs: ShapeFactory = ShapeFactory { id, at ->
        Shape3D(id, TableWithChairsGeometry(), Placement(at), ShapeStyle(Color(0xFFB77945)))
    }
    public val TableWithEightChairs: ShapeFactory = ShapeFactory { id, at ->
        Shape3D(
            id,
            TableWithChairsGeometry(width = 2.4, depth = 2.0, height = 0.9, chairCount = 8),
            Placement(at),
            ShapeStyle(Color(0xFFB77945)),
        )
    }
    public val TableWithOneChair: ShapeFactory = ShapeFactory { id, at ->
        Shape3D(
            id,
            TableWithChairsGeometry(width = 1.2, depth = 1.3, height = 0.9, chairCount = 1),
            Placement(at),
            ShapeStyle(Color(0xFFB77945)),
        )
    }
    public val Tree: ShapeFactory = ShapeFactory { id, at ->
        Shape3D(id, TreeGeometry(), Placement(at), ShapeStyle(Color(0xFF2F855A)))
    }
}

public sealed interface ShapeEdit {
    public data class Added(val shape: Shape3D) : ShapeEdit
    public data class Changed(val shape: Shape3D) : ShapeEdit
    public data class Removed(val id: ShapeId) : ShapeEdit
}

public fun List<Shape3D>.applying(edit: ShapeEdit): List<Shape3D> = when (edit) {
    is ShapeEdit.Added ->
        if (any { it.id == edit.shape.id }) map { if (it.id == edit.shape.id) edit.shape else it }
        else this + edit.shape
    is ShapeEdit.Changed -> map { if (it.id == edit.shape.id) edit.shape else it }
    is ShapeEdit.Removed -> filterNot { it.id == edit.id }
}

@Stable
public class ShapeEditorState(initialTool: EditorTool = EditorTool.Select) {
    public var tool: EditorTool by mutableStateOf(initialTool)

    public var selectedId: ShapeId? by mutableStateOf(null)
        private set

    public fun select(id: ShapeId?) {
        selectedId = id
    }

    internal var previews: Map<ShapeId, Shape3D> by mutableStateOf(emptyMap())

    public fun preview(committed: List<Shape3D>): List<Shape3D> {
        val p = previews
        return if (p.isEmpty()) committed else committed.map { p[it.id] ?: it }
    }
}

@Composable
public fun rememberShapeEditorState(): ShapeEditorState = remember { ShapeEditorState() }

@Composable
public fun MapScope.ShapeEditorLayer(
    shapes: List<Shape3D>,
    state: ShapeEditorState,
    onEdit: (ShapeEdit) -> Unit,
    newId: () -> ShapeId,
    modifier: Modifier = Modifier,
    minFootprintPx: Float = DEFAULT_MIN_FOOTPRINT_PX,
) {
    val latestShapes by rememberUpdatedState(shapes)
    val latestOnEdit by rememberUpdatedState(onEdit)
    val latestNewId by rememberUpdatedState(newId)

    Canvas(
        modifier = modifier.fillMaxSize().pointerInput(camera, state, minFootprintPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = true)
                val projection = camera.projection ?: return@awaitEachGesture
                val tool = state.tool
                val hit = latestShapes.pick(down.position, projection, minFootprintPx)

                when {
                    tool is EditorTool.Select && hit != null -> {
                        down.consume()
                        state.select(hit.id)
                        val pastSlop = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                            ?: return@awaitEachGesture

                        val grabStart = projection.toScreen(hit.placement.anchor)
                        var dragged = Offset.Zero
                        val finished = drag(pastSlop.id) { change ->
                            change.consume()
                            dragged += change.positionChange()
                            val anchor = projection.toGeo(ScreenPoint(grabStart.x + dragged.x, grabStart.y + dragged.y))
                            state.previews = mapOf(hit.id to hit.movedTo(anchor))
                        }
                        val result = state.previews[hit.id]
                        state.previews = emptyMap()
                        if (finished && result != null) latestOnEdit(ShapeEdit.Changed(result))
                    }

                    tool is EditorTool.Place -> {
                        val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                        up.consume()
                        val at = projection.toGeo(up.position.toScreenPoint())
                        val shape = tool.factory.create(latestNewId(), at)
                        latestOnEdit(ShapeEdit.Added(shape))
                        state.select(shape.id)
                        state.tool = EditorTool.Select
                    }
                    else -> if (waitForUpOrCancellation() != null) state.select(null)
                }
            }
        },
    ) {
        val projection = camera.projection ?: return@Canvas
        val id = state.selectedId ?: return@Canvas
        val base = latestShapes.firstOrNull { it.id == id } ?: return@Canvas
        val selected = state.previews[id] ?: base
        val outline = Color(0xFF1D4ED8)
        val faces = selected.projectedFaces(projection, minFootprintPx)
        faces.filter { it.isFrontFacing }.forEach { drawPath(it.toPath(), outline, style = Stroke(1.7f)) }
        val handle = Offset(
            projection.toScreen(selected.placement.anchor).x.toFloat(),
            faces.minOf { face -> face.points.minOf { it.y } }.toFloat(),
        )
        drawCircle(Color.White, radius = 5f, center = handle)
        drawCircle(Color(0xFF2563EB), radius = 5f, center = handle, style = Stroke(1.5f))
    }
}
