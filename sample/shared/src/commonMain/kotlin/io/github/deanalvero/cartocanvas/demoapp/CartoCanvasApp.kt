package io.github.deanalvero.cartocanvas.demoapp

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.deanalvero.cartocanvas.CartoCanvas
import io.github.deanalvero.cartocanvas.EditorSnapshot
import io.github.deanalvero.cartocanvas.MapTool
import io.github.deanalvero.cartocanvas.editor.MapEditorController

private enum class AppScreen {
    HOME,
    VIEW_MAP,
    EDIT_MAP
}

@Composable
fun CartoCanvasApp() {
    val controller = remember { MapEditorController() }
    var currentScreen by remember { mutableStateOf(AppScreen.HOME) }

    LaunchedEffect(controller) {
        controller.restore()
    }

    DisposableEffect(controller) {
        onDispose { controller.close() }
    }

    when (currentScreen) {
        AppScreen.HOME -> HomeScreen(
            onViewMap = {
                controller.setTool(MapTool.NAVIGATE)
                controller.clearSelection()
                currentScreen = AppScreen.VIEW_MAP
            },
            onEditMap = {
                controller.setTool(MapTool.NAVIGATE)
                controller.clearSelection()
                currentScreen = AppScreen.EDIT_MAP
            }
        )

        AppScreen.VIEW_MAP -> MapWorkspace(
            controller = controller,
            editable = false,
            onHome = {
                controller.setTool(MapTool.NAVIGATE)
                controller.clearSelection()
                currentScreen = AppScreen.HOME
            }
        )

        AppScreen.EDIT_MAP -> MapWorkspace(
            controller = controller,
            editable = true,
            onHome = {
                controller.setTool(MapTool.NAVIGATE)
                controller.clearSelection()
                currentScreen = AppScreen.HOME
            }
        )
    }
}

@Composable
private fun HomeScreen(
    onViewMap: () -> Unit,
    onEditMap: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFFF8FAFC)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "CartoCanvas",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF172033)
                )
                Text(
                    text = "Explore the map or create geographic 3D shapes.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFF64748B)
                )

                Spacer(Modifier.height(8.dp))

                Button(
                    onClick = onViewMap,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Text("View map", fontSize = 16.sp)
                }

                OutlinedButton(
                    onClick = onEditMap,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Text("Edit map", fontSize = 16.sp)
                }

                Spacer(Modifier.height(4.dp))

                Text(
                    text = "Starting location · Austin, Texas\n30.3602142, -97.7429507",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF64748B)
                )
            }
        }
    }
}

@Composable
private fun MapWorkspace(
    controller: MapEditorController,
    editable: Boolean,
    onHome: () -> Unit
) {
    val snapshot by controller.snapshot.collectAsState()

    Scaffold(
        topBar = {
            MapToolbar(
                snapshot = snapshot,
                editable = editable,
                onHome = onHome,
                onZoomIn = { controller.zoomBy(1.25) },
                onZoomOut = { controller.zoomBy(0.8) },
                onReset = controller::resetCamera,
                onSelectTool = controller::setTool
            )
        },
        bottomBar = {
            MapStatusBar(
                snapshot = snapshot,
                editable = editable,
                onAdjust = controller::adjustSelected,
                onDelete = controller::deleteSelected
            )
        },
        containerColor = Color(0xFFE8EEF2)
    ) { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
        ) {
            CartoCanvas(
                controller = controller,
                modifier = Modifier.fillMaxSize(),
                editable = editable
            )
        }
    }
}

@Composable
private fun MapToolbar(
    snapshot: EditorSnapshot,
    editable: Boolean,
    onHome: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onReset: () -> Unit,
    onSelectTool: (MapTool) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding(),
        color = Color(0xFFF8FAFC),
        shadowElevation = 3.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onHome) {
                    Text("‹ Home")
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp)
                ) {
                    Text(
                        text = "CartoCanvas",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF172033)
                    )
                    Text(
                        text = if (editable) "Edit map" else "View map",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (editable) {
                    ToolButton(
                        label = "Navigate",
                        selected = snapshot.tool == MapTool.NAVIGATE
                    ) {
                        onSelectTool(MapTool.NAVIGATE)
                    }
                    ToolButton(
                        label = "+ Cube",
                        selected = snapshot.tool == MapTool.ADD_CUBE
                    ) {
                        onSelectTool(MapTool.ADD_CUBE)
                    }
                    ToolButton(
                        label = "+ Cylinder",
                        selected = snapshot.tool == MapTool.ADD_CYLINDER
                    ) {
                        onSelectTool(MapTool.ADD_CYLINDER)
                    }
                    ToolButton(
                        label = "+ Pyramid",
                        selected = snapshot.tool == MapTool.ADD_PYRAMID
                    ) {
                        onSelectTool(MapTool.ADD_PYRAMID)
                    }
                }

                OutlinedButton(
                    onClick = onZoomIn,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text("Zoom +")
                }
                OutlinedButton(
                    onClick = onZoomOut,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text("Zoom −")
                }
                TextButton(onClick = onReset) {
                    Text("Reset view")
                }
            }
        }
    }
}

@Composable
private fun MapStatusBar(
    snapshot: EditorSnapshot,
    editable: Boolean,
    onAdjust: (
        widthDelta: Double,
        depthDelta: Double,
        heightDelta: Double,
        rotationDelta: Double
    ) -> Unit,
    onDelete: () -> Unit
) {
    val selected = if (editable) {
        snapshot.shapes.firstOrNull { it.id == snapshot.selectedId }
    } else {
        null
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        color = Color(0xFFF1F5F9),
        shadowElevation = 2.dp
    ) {
        if (selected != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Selected ${selected.type.name.lowercase()} · " +
                            "${selected.widthMeters.toInt()} × " +
                            "${selected.depthMeters.toInt()} × " +
                            "${selected.heightMeters.toInt()} m",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1E293B)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmallControl("W −") { onAdjust(-2.0, 0.0, 0.0, 0.0) }
                    SmallControl("W +") { onAdjust(2.0, 0.0, 0.0, 0.0) }
                    SmallControl("D −") { onAdjust(0.0, -2.0, 0.0, 0.0) }
                    SmallControl("D +") { onAdjust(0.0, 2.0, 0.0, 0.0) }
                    SmallControl("H −") { onAdjust(0.0, 0.0, -2.0, 0.0) }
                    SmallControl("H +") { onAdjust(0.0, 0.0, 2.0, 0.0) }
                    SmallControl("↶ 15°") { onAdjust(0.0, 0.0, 0.0, -15.0) }
                    SmallControl("↷ 15°") { onAdjust(0.0, 0.0, 0.0, 15.0) }
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = Color(0xFFB91C1C))
                    }
                }
            }
        } else {
            val instruction = when {
                !editable ->
                    "View only · Drag to pan · Pinch to zoom"
                snapshot.tool == MapTool.NAVIGATE ->
                    "Drag to pan · Pinch to zoom · Tap a shape to select · Drag a shape to move"
                else ->
                    "Tap the map to place a ${snapshot.tool.name.removePrefix("ADD_").lowercase()}"
            }

            Text(
                text = instruction,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                fontSize = 11.sp,
                color = Color(0xFF475569)
            )
        }
    }
}

@Composable
private fun ToolButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    if (selected) {
        Button(
            onClick = onClick,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(label, fontSize = 12.sp)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(label, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SmallControl(
    label: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp)
    ) {
        Text(label, fontSize = 11.sp)
    }
}
