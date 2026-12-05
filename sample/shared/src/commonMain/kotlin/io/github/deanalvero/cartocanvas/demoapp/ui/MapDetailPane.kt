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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.deanalvero.cartocanvas.CartoCanvas
import io.github.deanalvero.cartocanvas.EditorSnapshot
import io.github.deanalvero.cartocanvas.MapTool
import io.github.deanalvero.cartocanvas.demoapp.data.SavedMap
import io.github.deanalvero.cartocanvas.demoapp.state.MapsStateHolder
import io.github.deanalvero.cartocanvas.demoapp.state.MapsUiState
import io.github.deanalvero.cartocanvas.editor.MapEditorController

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
                initialSnapshot = EditorSnapshot(
                    camera = document.camera,
                    shapes = document.shapes,
                    selectedId = null,
                    tool = MapTool.NAVIGATE
                ),
                editing = state.isEditing,
                stateHolder = stateHolder
            )
        }
    }
}

@Composable
private fun MapCanvasSession(
    map: SavedMap,
    initialSnapshot: EditorSnapshot,
    editing: Boolean,
    stateHolder: MapsStateHolder
) {
    val controller = remember(map.id) {
        MapEditorController(
            initialSnapshot = initialSnapshot,
            editable = editing && !map.isDefault,
            onSnapshotChanged = { snapshot ->
                stateHolder.persistSnapshotDebounced(map.id, snapshot)
            },
            tileRepository = stateHolder.tileRepository
        )
    }
    SideEffect {
        controller.setEditable(editing && !map.isDefault)
    }
    DisposableEffect(controller, map.id) {
        onDispose {
            stateHolder.persistSnapshotNow(map.id, controller.snapshot.value)
            controller.close()
        }
    }

    val snapshot by controller.snapshot.collectAsState()
    Column(Modifier.fillMaxSize()) {
        MapCanvasToolbar(
            controller = controller,
            map = map,
            editing = editing && !map.isDefault
        )
        CartoCanvas(
            controller = controller,
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
        if (editing && !map.isDefault) {
            SelectedShapeInspector(
                snapshot = snapshot,
                controller = controller
            )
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

@Composable
private fun MapCanvasToolbar(
    controller: MapEditorController,
    map: SavedMap,
    editing: Boolean
) {
    val snapshot by controller.snapshot.collectAsState()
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
                CanvasToolButton("Select", snapshot.tool == MapTool.NAVIGATE) {
                    controller.setTool(MapTool.NAVIGATE)
                }
                CanvasToolButton("+ Cube", snapshot.tool == MapTool.ADD_CUBE) {
                    controller.setTool(MapTool.ADD_CUBE)
                }
                CanvasToolButton("+ Cylinder", snapshot.tool == MapTool.ADD_CYLINDER) {
                    controller.setTool(MapTool.ADD_CYLINDER)
                }
                CanvasToolButton("+ Pyramid", snapshot.tool == MapTool.ADD_PYRAMID) {
                    controller.setTool(MapTool.ADD_PYRAMID)
                }
                OutlinedButton(onClick = { controller.zoomBy(1.25) }) { Text("Zoom +") }
                TextButton(onClick = { controller.resetCamera(map.center) }) { Text("Reset") }
            } else {
                OutlinedButton(onClick = { controller.zoomBy(1.25) }) { Text("Zoom +") }
                OutlinedButton(onClick = { controller.zoomBy(0.8) }) { Text("Zoom −") }
                TextButton(onClick = { controller.resetCamera(map.center) }) { Text("Reset view") }
            }
        }
    }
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
    snapshot: EditorSnapshot,
    controller: MapEditorController
) {
    val selected = snapshot.shapes.firstOrNull { it.id == snapshot.selectedId }
    if (selected == null) {
        Text(
            text = when (snapshot.tool) {
                MapTool.NAVIGATE -> "Select a shape or choose a shape tool to add one."
                else -> "Tap the map to place a ${snapshot.tool.name.removePrefix("ADD_").lowercase()}."
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(
                "Selected ${selected.type.name.lowercase()} · " +
                    "${selected.widthMeters.toInt()} × ${selected.depthMeters.toInt()} × " +
                    "${selected.heightMeters.toInt()} m",
                style = MaterialTheme.typography.labelMedium
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmallControl("W −") { controller.adjustSelected(widthDelta = -2.0) }
                SmallControl("W +") { controller.adjustSelected(widthDelta = 2.0) }
                SmallControl("D −") { controller.adjustSelected(depthDelta = -2.0) }
                SmallControl("D +") { controller.adjustSelected(depthDelta = 2.0) }
                SmallControl("H −") { controller.adjustSelected(heightDelta = -2.0) }
                SmallControl("H +") { controller.adjustSelected(heightDelta = 2.0) }
                SmallControl("↶ 15°") { controller.adjustSelected(rotationDelta = -15.0) }
                SmallControl("↷ 15°") { controller.adjustSelected(rotationDelta = 15.0) }
                TextButton(onClick = controller::deleteSelected) {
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
