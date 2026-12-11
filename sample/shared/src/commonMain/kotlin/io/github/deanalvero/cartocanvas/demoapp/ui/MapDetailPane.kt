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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.ZoomInMap
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import io.github.deanalvero.cartocanvas.demoapp.data.GeoJsonShapeCodec
import io.github.deanalvero.cartocanvas.demoapp.data.MapDocument
import io.github.deanalvero.cartocanvas.demoapp.data.SavedMap
import io.github.deanalvero.cartocanvas.demoapp.data.ShapeKinds
import io.github.deanalvero.cartocanvas.demoapp.icon.ThreeDRotation
import io.github.deanalvero.cartocanvas.demoapp.state.MapsViewModel
import io.github.deanalvero.cartocanvas.demoapp.state.MapsUiState
import io.github.deanalvero.cartocanvas.editor.EditorTool
import io.github.deanalvero.cartocanvas.editor.ShapeEdit
import io.github.deanalvero.cartocanvas.editor.ShapeEditorLayer
import io.github.deanalvero.cartocanvas.editor.ShapeEditorState
import io.github.deanalvero.cartocanvas.editor.ShapeFactories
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
    viewModel: MapsViewModel,
    downloadGeoJson: (fileName: String, contents: String) -> Unit,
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
                    Button(onClick = { viewModel.selectMap(map.id) }) {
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
                viewModel = viewModel,
                downloadGeoJson = downloadGeoJson,
            )
        }
    }
}

@Composable
private fun MapCanvasSession(
    map: SavedMap,
    initial: MapDocument,
    editing: Boolean,
    viewModel: MapsViewModel,
    downloadGeoJson: (fileName: String, contents: String) -> Unit,
) {
    val canEdit = editing && !map.isDefault

    val camera = rememberCameraState(initial.camera, tileSource = DemoOsmTiles)
    val editor = rememberShapeEditorState()
    var shapes by remember { mutableStateOf(initial.shapes) }
    val latestShapes by rememberUpdatedState(shapes)

    LaunchedEffect(camera) {
        snapshotFlow { camera.position }
            .drop(1)
            .collect { viewModel.persistDebounced(MapDocument(map.id, it, latestShapes)) }
    }
    DisposableEffect(map.id) {
        onDispose { viewModel.persistNow(MapDocument(map.id, camera.position, latestShapes)) }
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
        viewModel.persistNow(MapDocument(map.id, camera.position, updated))
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            CartoCanvas(
                camera = camera,
                modifier = Modifier.fillMaxSize(),
                contentDescription = "Map of ${map.name}"
            ) {
                TileLayer(DemoOsmTiles, viewModel.tileLoader)
                ShapeLayer(shapes = if (canEdit) editor.preview(shapes) else shapes)
                if (canEdit) {
                    ShapeEditorLayer(
                        shapes = shapes,
                        state = editor,
                        onEdit = onEdit,
                        newId = ::newShapeId
                    )
                }
            }
            MapCanvasToolbar(
                camera = camera,
                map = map,
                editor = editor,
                editing = canEdit,
                canEditMap = !map.isDefault,
                onToggleEditing = {
                    if (canEdit) viewModel.finishEditing() else viewModel.startEditing()
                },
                onDownload = {
                    val geoJson = GeoJsonShapeCodec.encodePointShapes(shapes, map.name)
                    downloadGeoJson(map.geoJsonFileName(), geoJson)
                },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
        if (canEdit) {
            SelectedShapeInspector(shapes = shapes, editor = editor, onEdit = onEdit)
        }
    }
}

private fun SavedMap.geoJsonFileName(): String {
    val safeName = name
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .ifBlank { id }
    return "$safeName.geojson"
}

private fun newShapeId(): ShapeId = ShapeId("shape-${Random.nextLong()}")

@Composable
private fun MapCanvasToolbar(
    camera: CameraState,
    map: SavedMap,
    editor: ShapeEditorState,
    editing: Boolean,
    canEditMap: Boolean,
    onToggleEditing: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var addMenuExpanded by remember { mutableStateOf(false) }
    val isometric = camera.position.pitch >= CameraPosition.ISOMETRIC_PITCH / 2.0
    var topDownBearing by remember(camera) {
        mutableStateOf(if (isometric) 0.0 else camera.position.bearing)
    }
    val resetCamera = { scope.launch { camera.animateTo(CameraPosition(map.center, DEFAULT_MAP_ZOOM)) }; Unit }
    val toggleView = {
        val current = camera.position
        val target = if (isometric) {
            current.copy(bearing = topDownBearing, pitch = CameraPosition.TOP_DOWN_PITCH)
        } else {
            topDownBearing = current.bearing
            current.copy(
                bearing = CameraPosition.ISOMETRIC_BEARING,
                pitch = CameraPosition.ISOMETRIC_PITCH,
            )
        }
        scope.launch { camera.animateTo(target) }
        Unit
    }
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (editing) {
            MapToolbarIconButton(
                imageVector = Icons.Filled.SelectAll,
                contentDescription = "Select tool",
                selected = editor.tool is EditorTool.Select,
                onClick = { editor.tool = EditorTool.Select }
            )
            Box {
                MapToolbarIconButton(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Add shape",
                    selected = editor.tool is EditorTool.Place,
                    onClick = { addMenuExpanded = true }
                )
                DropdownMenu(
                    expanded = addMenuExpanded,
                    onDismissRequest = { addMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Cylinder") },
                        onClick = {
                            editor.tool = EditorTool.Place(ShapeFactories.Cylinder, "cylinder")
                            addMenuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Cube") },
                        onClick = {
                            editor.tool = EditorTool.Place(ShapeFactories.Cube, "cube")
                            addMenuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Pyramid") },
                        onClick = {
                            editor.tool = EditorTool.Place(ShapeFactories.Pyramid, "pyramid")
                            addMenuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Table · 6 chairs") },
                        onClick = {
                            editor.tool = EditorTool.Place(ShapeFactories.TableWithSixChairs, "table with six chairs")
                            addMenuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Table · 8 chairs") },
                        onClick = {
                            editor.tool = EditorTool.Place(ShapeFactories.TableWithEightChairs, "table with eight chairs")
                            addMenuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Table · 1 chair") },
                        onClick = {
                            editor.tool = EditorTool.Place(ShapeFactories.TableWithOneChair, "table with one chair")
                            addMenuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Tree") },
                        onClick = {
                            editor.tool = EditorTool.Place(ShapeFactories.Tree, "tree")
                            addMenuExpanded = false
                        }
                    )
                }
            }
        }
        MapToolbarIconButton(
            imageVector = Icons.Filled.ZoomOutMap,
            contentDescription = "Zoom out",
            onClick = { camera.zoomBy(0.8) }
        )
        MapToolbarIconButton(
            imageVector = Icons.Filled.ZoomInMap,
            contentDescription = "Zoom in",
            onClick = { camera.zoomBy(1.25) }
        )
        MapToolbarIconButton(
            imageVector = Icons.Filled.Map,
            contentDescription = "Reset view",
            onClick = resetCamera
        )
        MapToolbarIconButton(
            imageVector = ThreeDRotation,
            contentDescription = if (isometric) "Switch to top view" else "Switch to isometric view",
            selected = isometric,
            onClick = toggleView
        )
        MapToolbarIconButton(
            imageVector = Icons.Filled.FileDownload,
            contentDescription = "Download current map as GeoJSON",
            onClick = onDownload,
        )
        if (canEditMap) {
            MapToolbarIconButton(
                imageVector = if (editing) Icons.Filled.Check else Icons.Filled.Edit,
                contentDescription = if (editing) "Finish editing map" else "Edit map",
                selected = editing,
                onClick = onToggleEditing,
            )
        }
    }
}

@Composable
private fun MapToolbarIconButton(
    imageVector: ImageVector,
    contentDescription: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f)
    }
    Surface(
        color = containerColor,
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        shape = CircleShape,
        tonalElevation = 2.dp
    ) {
        IconButton(onClick = onClick) {
            Icon(imageVector = imageVector, contentDescription = contentDescription)
        }
    }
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
