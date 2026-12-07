package io.github.deanalvero.cartocanvas.demoapp.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.deanalvero.cartocanvas.CameraState
import io.github.deanalvero.cartocanvas.CartoCanvas
import io.github.deanalvero.cartocanvas.Shape3D
import io.github.deanalvero.cartocanvas.ShapeId
import io.github.deanalvero.cartocanvas.ShapeLayer
import io.github.deanalvero.cartocanvas.TileLayer
import io.github.deanalvero.cartocanvas.rememberCameraState
import io.github.deanalvero.cartocanvas.core.CameraPosition
import io.github.deanalvero.cartocanvas.core.ResizableGeometry
import io.github.deanalvero.cartocanvas.demoapp.DemoOsmTiles
import io.github.deanalvero.cartocanvas.demoapp.data.DEFAULT_MAP_ZOOM
import io.github.deanalvero.cartocanvas.demoapp.data.MapDocument
import io.github.deanalvero.cartocanvas.demoapp.data.SavedMap
import io.github.deanalvero.cartocanvas.demoapp.data.ShapeKinds
import io.github.deanalvero.cartocanvas.demoapp.state.MapsStateHolder
import io.github.deanalvero.cartocanvas.demoapp.state.MapsUiState
import io.github.deanalvero.cartocanvas.editor.EditorTool
import io.github.deanalvero.cartocanvas.editor.ShapeEdit
import io.github.deanalvero.cartocanvas.editor.ShapeEditorLayer
import io.github.deanalvero.cartocanvas.editor.ShapeEditorState
import io.github.deanalvero.cartocanvas.editor.ShapeFactories
import io.github.deanalvero.cartocanvas.editor.ShapeFactory
import io.github.deanalvero.cartocanvas.editor.applying
import io.github.deanalvero.cartocanvas.editor.rememberShapeEditorState
import io.github.deanalvero.cartocanvas.resizedBy
import io.github.deanalvero.cartocanvas.rotatedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
internal fun MapDetailPane(
    state: MapsUiState,
    map: SavedMap,
    stateHolder: MapsStateHolder
) {
    val document = state.selectedDocument?.takeIf { it.mapId == map.id }
    when {
        state.isDocumentLoading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading ${map.name}…")
            }
        }
        document == null -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Unable to load ${map.name}")
                    Button(onClick = { stateHolder.selectMap(map.id) }) {
                        Text("Retry")
                    }
                }
            }
        }
        else -> key(map.id) {
            MapCanvasSession(
                map = map,
                initial = document,
                editing = state.isEditing,
                stateHolder = stateHolder
            )
        }
    }
}

@Composable
private fun MapCanvasSession(
    map: SavedMap,
    initial: MapDocument,
    editing: Boolean,
    stateHolder: MapsStateHolder
) {
    val canEdit = editing && !map.isDefault

    val camera = rememberCameraState(initial.camera)
    val editor = rememberShapeEditorState()
    var shapes by remember { mutableStateOf(initial.shapes) }
    val latestShapes by rememberUpdatedState(shapes)

    LaunchedEffect(camera) {
        snapshotFlow { camera.position }
            .drop(1)
            .collect { stateHolder.persistDebounced(MapDocument(map.id, it, latestShapes)) }
    }
    DisposableEffect(map.id) {
        onDispose { stateHolder.persistNow(MapDocument(map.id, camera.position, latestShapes)) }
    }

    LaunchedEffect(canEdit) {
        if (!canEdit) {
            editor.select(null)
            editor.tool = EditorTool.Select
        }
    }

    val onEdit: (ShapeEdit) -> Unit = { edit ->
        val updated = shapes.applying(edit)
        shapes = updated
        stateHolder.persistNow(MapDocument(map.id, camera.position, updated))
    }

    Column(Modifier.fillMaxSize()) {
        MapCanvasToolbar(camera = camera, map = map, editor = editor, editing = canEdit)
        CartoCanvas(
            camera = camera,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentDescription = "Map of ${map.name}"
        ) {
            TileLayer(DemoOsmTiles, stateHolder.tileLoader)
            ShapeLayer(shapes = if (canEdit) editor.preview(shapes) else shapes)
            if (canEdit) {
                ShapeEditorLayer(shapes = shapes, state = editor, onEdit = onEdit, newId = ::newShapeId)
            }
        }
        if (canEdit) {
            SelectedShapeInspector(shapes = shapes, editor = editor, onEdit = onEdit)
        } else {
            Text(
                text = "View only · Drag to pan · Pinch to zoom",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun newShapeId(): ShapeId = ShapeId("shape-${Random.nextLong()}")

@Composable
private fun MapCanvasToolbar(
    camera: CameraState,
    map: SavedMap,
    editor: ShapeEditorState,
    editing: Boolean
) {
    val scope = rememberCoroutineScope()
    val resetCamera = { scope.launch { camera.animateTo(CameraPosition(map.center, DEFAULT_MAP_ZOOM)) }; Unit }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (editing) {
                CanvasToolButton("Select", editor.tool is EditorTool.Select) {
                    editor.tool = EditorTool.Select
                }
                PlaceToolButton("+ Cube", "cube", ShapeFactories.Cube, editor)
                PlaceToolButton("+ Cylinder", "cylinder", ShapeFactories.Cylinder, editor)
                PlaceToolButton("+ Pyramid", "pyramid", ShapeFactories.Pyramid, editor)
                OutlinedButton(onClick = { camera.zoomBy(1.25) }) { Text("Zoom +") }
                TextButton(onClick = { resetCamera() }) { Text("Reset") }
            } else {
                OutlinedButton(onClick = { camera.zoomBy(1.25) }) { Text("Zoom +") }
                OutlinedButton(onClick = { camera.zoomBy(0.8) }) { Text("Zoom −") }
                TextButton(onClick = { resetCamera() }) { Text("Reset view") }
            }
        }
    }
}

@Composable
private fun PlaceToolButton(
    text: String,
    label: String,
    factory: ShapeFactory,
    editor: ShapeEditorState
) {
    val active = (editor.tool as? EditorTool.Place)?.factory === factory
    CanvasToolButton(text, active) { editor.tool = EditorTool.Place(factory, label) }
}

@Composable
private fun CanvasToolButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    if (selected) Button(onClick = onClick) { Text(label, fontSize = 12.sp) }
    else OutlinedButton(onClick = onClick) { Text(label, fontSize = 12.sp) }
}

@Composable
private fun SelectedShapeInspector(
    shapes: List<Shape3D>,
    editor: ShapeEditorState,
    onEdit: (ShapeEdit) -> Unit
) {
    val selected = shapes.firstOrNull { it.id == editor.selectedId }
    if (selected == null) {
        val tool = editor.tool
        Text(
            text = when (tool) {
                is EditorTool.Place -> "Tap the map to place a ${tool.label}."
                EditorTool.Select -> "Select a shape or choose a shape tool to add one."
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val change = { updated: Shape3D -> onEdit(ShapeEdit.Changed(updated)) }
    val size = (selected.geometry as? ResizableGeometry)?.size
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(
                "Selected ${ShapeKinds.labelOf(selected.geometry)}" +
                    (size?.let { " · ${it.width.toInt()} × ${it.depth.toInt()} × ${it.height.toInt()} m" } ?: ""),
                style = MaterialTheme.typography.labelMedium
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (size != null) {
                    SmallControl("W −") { change(selected.resizedBy(dWidth = -2.0)) }
                    SmallControl("W +") { change(selected.resizedBy(dWidth = 2.0)) }
                    SmallControl("D −") { change(selected.resizedBy(dDepth = -2.0)) }
                    SmallControl("D +") { change(selected.resizedBy(dDepth = 2.0)) }
                    SmallControl("H −") { change(selected.resizedBy(dHeight = -2.0)) }
                    SmallControl("H +") { change(selected.resizedBy(dHeight = 2.0)) }
                }
                SmallControl("↶ 15°") { change(selected.rotatedBy(-15.0)) }
                SmallControl("↷ 15°") { change(selected.rotatedBy(15.0)) }
                TextButton(
                    onClick = {
                        onEdit(ShapeEdit.Removed(selected.id))
                        editor.select(null)
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun SmallControl(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick) { Text(label, fontSize = 11.sp) }
}
