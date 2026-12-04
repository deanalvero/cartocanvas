package io.github.deanalvero.cartocanvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.onSizeChanged
import io.github.deanalvero.cartocanvas.editor.MapEditorController
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun CartoCanvas(
    controller: MapEditorController,
    modifier: Modifier = Modifier,
    editable: Boolean = true
) {
    val snapshot by controller.snapshot.collectAsState()
    val tiles by controller.tileImages.collectAsState()
    var viewport by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(snapshot.camera, viewport) {
        controller.requestVisibleTiles(viewport.width.toFloat(), viewport.height.toFloat())
    }

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged {
                    viewport = it
                    controller.updateViewport(it)
                }
                .pointerInput(controller, viewport, editable) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val start = down.position
                        var last = start
                        var moved = false
                        var previousCentroid: Offset? = null
                        var previousSpan = 0f
                        var wasMultiTouch = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break

                            if (pressed.size >= 2) {
                                wasMultiTouch = true
                                val centroid = Offset(
                                    pressed.map { it.position.x }.average().toFloat(),
                                    pressed.map { it.position.y }.average().toFloat()
                                )
                                val span = pressed.map { (it.position - centroid).getDistance() }.average().toFloat()
                                val prior = previousCentroid
                                if (prior != null && previousSpan > 0f) {
                                    controller.transform(
                                        pan = centroid - prior,
                                        zoom = (span / previousSpan).coerceIn(0.5f, 2f),
                                        focalPoint = centroid,
                                        viewport = viewport
                                    )
                                    moved = true
                                }
                                previousCentroid = centroid
                                previousSpan = span
                            } else {
                                val position = pressed.first().position
                                if (wasMultiTouch) {
                                    last = position
                                    wasMultiTouch = false
                                    previousCentroid = null
                                    previousSpan = 0f
                                } else {
                                    val delta = position - last
                                    if (delta.getDistance() > 0.5f) {
                                        if (!moved && (position - start).getDistance() > viewConfiguration.touchSlop) {
                                            if (editable) {
                                                controller.beginDrag(start, viewport)
                                            } else {
                                                controller.beginPanDrag()
                                            }
                                            moved = true
                                        }
                                        if (moved) controller.dragBy(delta, viewport)
                                    }
                                    last = position
                                }
                            }
                            event.changes.forEach { it.consume() }
                        }

                        if (!moved) {
                            if (editable) controller.onTap(start, viewport)
                        } else {
                            controller.endDrag()
                        }
                    }
                }
        ) {
            drawRect(Color(0xFFE8EEF2))
            val z = floor(snapshot.camera.zoom).toInt().coerceIn(2, 19)
            val scale = 2.0.pow(snapshot.camera.zoom - z)
            val center = WebMercator.project(snapshot.camera.center, z)
            val halfWidth = size.width / (2.0 * scale)
            val halfHeight = size.height / (2.0 * scale)
            val minX = floor((center.x - halfWidth) / TILE_SIZE).toInt()
            val maxX = floor((center.x + halfWidth) / TILE_SIZE).toInt()
            val minY = floor((center.y - halfHeight) / TILE_SIZE).toInt()
            val maxY = floor((center.y + halfHeight) / TILE_SIZE).toInt()
            val tileCount = 1 shl z

            for (rawX in minX..maxX) {
                for (tileY in minY..maxY) {
                    if (tileY !in 0 until tileCount) continue
                    val tileX = floorMod(rawX, tileCount)
                    val coordinate = TileCoordinate(z, tileX, tileY)
                    val left = (((rawX * TILE_SIZE) - center.x) * scale + size.width / 2.0).toFloat()
                    val top = (((tileY * TILE_SIZE) - center.y) * scale + size.height / 2.0).toFloat()
                    val tileSize = (TILE_SIZE * scale).toFloat()
                    val image = tiles[coordinate]
                    if (image != null) {
                        drawImage(
                            image = image,
                            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                            dstSize = IntSize(tileSize.roundToInt() + 1, tileSize.roundToInt() + 1)
                        )
                    } else {
                        drawRect(Color(0xFFE2E8F0), topLeft = Offset(left, top), size = androidx.compose.ui.geometry.Size(tileSize + 1f, tileSize + 1f))
                        drawRect(Color(0xFFD3DCE3), topLeft = Offset(left, top), size = androidx.compose.ui.geometry.Size(tileSize + 1f, tileSize + 1f), style = Stroke(0.6f))
                    }
                }
            }

            snapshot.shapes.forEach { shape ->
                drawShape(
                    shape = shape,
                    selected = editable && shape.id == snapshot.selectedId,
                    camera = snapshot.camera,
                    viewportWidth = size.width,
                    viewportHeight = size.height
                )
            }
        }

        Surface(
            modifier = Modifier.align(Alignment.BottomEnd).padding(7.dp),
            color = Color(0xF2FFFFFF),
            shadowElevation = 2.dp
        ) {
            Text(
                text = "© OpenStreetMap contributors",
                color = Color(0xFF334155),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawShape(
    shape: GeoShape3D,
    selected: Boolean,
    camera: MapCameraState,
    viewportWidth: Float,
    viewportHeight: Float
) {
    val z = floor(camera.zoom).toInt().coerceIn(2, 19)
    val scale = 2.0.pow(camera.zoom - z)
    val centerWorld = WebMercator.project(camera.center, z)
    val objectWorld = WebMercator.project(shape.anchor, z)
    val worldSize = TILE_SIZE * 2.0.pow(z)
    var dx = objectWorld.x - centerWorld.x
    if (dx > worldSize / 2.0) dx -= worldSize
    if (dx < -worldSize / 2.0) dx += worldSize
    val cx = (viewportWidth / 2.0 + dx * scale).toFloat()
    val cy = (viewportHeight / 2.0 + (objectWorld.y - centerWorld.y) * scale).toFloat()
    val projectedPixelsPerMeter = TILE_SIZE * 2.0.pow(z) / EARTH_CIRCUMFERENCE * scale
    val ppm = projectedPixelsPerMeter / cos(shape.anchor.latitude * PI / 180.0).coerceAtLeast(0.01)
    val boxWidth = (shape.widthMeters * ppm).toFloat().coerceAtLeast(7f)
    val boxDepth = (shape.depthMeters * ppm).toFloat().coerceAtLeast(7f)
    val height = (shape.heightMeters * ppm * 0.85).toFloat().coerceAtLeast(5f)
    val base = parseHexColor(shape.colorHex)
    val left = cx - boxWidth / 2f
    val right = cx + boxWidth / 2f
    val top = cy - boxDepth / 2f
    val bottom = cy + boxDepth / 2f
    val radians = shape.rotationDegrees * PI / 180.0

    fun rotate(point: Offset): Offset {
        val x = point.x - cx
        val y = point.y - cy
        return Offset(
            cx + (x * cos(radians) - y * sin(radians)).toFloat(),
            cy + (x * sin(radians) + y * cos(radians)).toFloat()
        )
    }
    fun path(points: List<Offset>): Path = Path().apply {
        val rotated = points.map(::rotate)
        moveTo(rotated.first().x, rotated.first().y)
        rotated.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }

    when (shape.type) {
        ShapeType.CUBE -> {
            drawPath(path(listOf(Offset(left, top - height), Offset(right, top - height), Offset(right, bottom - height), Offset(left, bottom - height))), shade(base, 1.12f))
            drawPath(path(listOf(Offset(right, top - height), Offset(right, bottom - height), Offset(right, bottom), Offset(right, top))), shade(base, 0.68f))
            drawPath(path(listOf(Offset(left, bottom - height), Offset(right, bottom - height), Offset(right, bottom), Offset(left, bottom))), shade(base, 0.82f))
            drawPath(path(listOf(Offset(left, top), Offset(left, top - height), Offset(left, bottom - height), Offset(left, bottom))), base)
        }
        ShapeType.CYLINDER -> {
            val ovalHeight = boxDepth * 0.28f
            drawOval(shade(base, 0.7f), topLeft = Offset(left, cy - height), size = androidx.compose.ui.geometry.Size(boxWidth, ovalHeight))
            drawRect(base, topLeft = Offset(left, cy - height + ovalHeight / 2), size = androidx.compose.ui.geometry.Size(boxWidth, height))
            drawOval(shade(base, 1.15f), topLeft = Offset(left, cy - height + ovalHeight / 2), size = androidx.compose.ui.geometry.Size(boxWidth, ovalHeight))
            drawLine(shade(base, 0.65f), Offset(left, cy - height + ovalHeight / 2), Offset(left, cy + ovalHeight / 2), strokeWidth = 1f)
            drawLine(shade(base, 0.65f), Offset(right, cy - height + ovalHeight / 2), Offset(right, cy + ovalHeight / 2), strokeWidth = 1f)
        }
        ShapeType.PYRAMID -> {
            drawPath(path(listOf(Offset(cx, top - height), Offset(right, bottom), Offset(cx, bottom + boxDepth * 0.18f), Offset(left, bottom))), shade(base, 0.82f))
            drawPath(path(listOf(Offset(cx, top - height), Offset(right, bottom), Offset(cx, cy + height * 0.12f))), shade(base, 1.12f))
            drawPath(path(listOf(Offset(cx, top - height), Offset(left, bottom), Offset(cx, cy + height * 0.12f))), base)
        }
    }

    if (selected) {
        val corners = listOf(
            rotate(Offset(left - 8f, top - height - 8f)),
            rotate(Offset(right + 8f, top - height - 8f)),
            rotate(Offset(right + 8f, bottom + 8f)),
            rotate(Offset(left - 8f, bottom + 8f))
        )
        val selection = Path().apply {
            moveTo(corners[0].x, corners[0].y)
            corners.drop(1).forEach { lineTo(it.x, it.y) }
            close()
        }
        drawPath(selection, Color(0xFF1D4ED8), style = Stroke(1.7f))
        drawCircle(Color.White, radius = 5f, center = rotate(Offset(cx, top - height)))
        drawCircle(Color(0xFF2563EB), radius = 5f, center = rotate(Offset(cx, top - height)), style = Stroke(1.5f))
    }
}

private fun parseHexColor(hex: String): Color {
    val clean = hex.removePrefix("#")
    val value = clean.toLongOrNull(16) ?: 0x2563EB
    return Color(
        red = ((value shr 16) and 0xFF).toFloat() / 255f,
        green = ((value shr 8) and 0xFF).toFloat() / 255f,
        blue = (value and 0xFF).toFloat() / 255f,
        alpha = 1f
    )
}

private fun shade(color: Color, factor: Float): Color = Color(
    red = (color.red * factor).coerceIn(0f, 1f),
    green = (color.green * factor).coerceIn(0f, 1f),
    blue = (color.blue * factor).coerceIn(0f, 1f),
    alpha = color.alpha
)
