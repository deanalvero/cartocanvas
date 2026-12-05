package io.github.deanalvero.cartocanvas.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import io.github.deanalvero.cartocanvas.EARTH_CIRCUMFERENCE
import io.github.deanalvero.cartocanvas.EditorSnapshot
import io.github.deanalvero.cartocanvas.GeoCoordinate
import io.github.deanalvero.cartocanvas.GeoShape3D
import io.github.deanalvero.cartocanvas.MapCameraState
import io.github.deanalvero.cartocanvas.MapTool
import io.github.deanalvero.cartocanvas.OsmTileRepository
import io.github.deanalvero.cartocanvas.ShapeType
import io.github.deanalvero.cartocanvas.TILE_SIZE
import io.github.deanalvero.cartocanvas.WebMercator
import io.github.deanalvero.cartocanvas.WorldPoint
import io.github.deanalvero.cartocanvas.normalizeDegrees
import io.github.deanalvero.cartocanvas.visibleTiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.collections.plus
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.random.Random

class MapEditorController(
    initialSnapshot: EditorSnapshot = EditorSnapshot(),
    editable: Boolean = true,
    private val onSnapshotChanged: (EditorSnapshot) -> Unit = {},
    tileRepository: OsmTileRepository? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val ownsTileRepository = tileRepository == null
    private val activeTileRepository: OsmTileRepository = tileRepository ?: OsmTileRepository()
    private val _snapshot = MutableStateFlow(
        if (editable) initialSnapshot else initialSnapshot.copy(
            selectedId = null,
            tool = MapTool.NAVIGATE
        )
    )
    var editable: Boolean = editable
        private set
    val snapshot: StateFlow<EditorSnapshot> = _snapshot.asStateFlow()
    val tileImages = activeTileRepository.images

    private var dragShapeId: String? = null
    private var lastViewport: IntSize = IntSize.Zero

    fun updateViewport(viewport: IntSize) {
        lastViewport = viewport
    }

    fun setEditable(value: Boolean) {
        if (editable == value) return
        editable = value
        if (!value) {
            dragShapeId = null
            _snapshot.value = _snapshot.value.copy(
                selectedId = null,
                tool = MapTool.NAVIGATE
            )
        }
    }

    fun requestVisibleTiles(width: Float, height: Float) {
        activeTileRepository.requestTiles(visibleTiles(_snapshot.value.camera, width, height))
    }

    fun setTool(tool: MapTool) {
        if (!editable && tool != MapTool.NAVIGATE) return
        dragShapeId = null
        update { it.copy(tool = tool) }
    }

    fun zoomBy(factor: Double) {
        val viewport = lastViewport
        if (viewport.width <= 0 || viewport.height <= 0) return
        zoomAround(factor, Offset(viewport.width / 2f, viewport.height / 2f), viewport)
    }

    fun resetCamera(center: GeoCoordinate = GeoCoordinate(30.3602697, -97.7423043)) =
        update { it.copy(camera = MapCameraState(center = center)) }

    fun onTap(position: Offset, viewport: IntSize) {
        if (viewport.width <= 0 || viewport.height <= 0) return
        val current = _snapshot.value
        when (current.tool) {
            MapTool.ADD_CUBE, MapTool.ADD_CYLINDER, MapTool.ADD_PYRAMID -> {
                if (!editable) return
                val type = when (current.tool) {
                    MapTool.ADD_CUBE -> ShapeType.CUBE
                    MapTool.ADD_CYLINDER -> ShapeType.CYLINDER
                    else -> ShapeType.PYRAMID
                }
                val shape = GeoShape3D(
                    id = "shape-${Random.nextLong()}",
                    type = type,
                    anchor = screenToGeo(position, viewport, current.camera),
                    colorHex = when (type) {
                        ShapeType.CUBE -> "#2563EB"
                        ShapeType.CYLINDER -> "#0F9D78"
                        ShapeType.PYRAMID -> "#EA8A22"
                    }
                )
                update { it.copy(shapes = it.shapes + shape, selectedId = shape.id, tool = MapTool.NAVIGATE) }
            }
            MapTool.NAVIGATE -> {
                val hit = hitTest(position, viewport, current)
                update { it.copy(selectedId = hit?.id) }
            }
        }
    }

    fun beginDrag(position: Offset, viewport: IntSize) {
        val current = _snapshot.value
        val hit = if (editable) hitTest(position, viewport, current) else null
        dragShapeId = hit?.id
        if (hit != null && current.selectedId != hit.id) {
            update { it.copy(selectedId = hit.id) }
        }
    }

    fun dragBy(delta: Offset, viewport: IntSize) {
        if (viewport.width <= 0 || viewport.height <= 0) return
        val id = dragShapeId
        if (id != null) {
            val current = _snapshot.value
            val shape = current.shapes.firstOrNull { it.id == id } ?: return
            val currentScreen = geoToScreen(shape.anchor, viewport, current.camera)
            val newAnchor = screenToGeo(currentScreen + delta, viewport, current.camera)
            update { state ->
                state.copy(shapes = state.shapes.map { if (it.id == id) it.copy(anchor = newAnchor) else it })
            }
        } else {
            panByPixels(delta, viewport)
        }
    }

    fun endDrag() {
        dragShapeId = null
    }

    fun transform(pan: Offset, zoom: Float, focalPoint: Offset, viewport: IntSize) {
        if (viewport.width <= 0 || viewport.height <= 0) return
        if (zoom.isFinite() && zoom > 0f && abs(zoom - 1f) > 0.0001f) {
            zoomAround(zoom.toDouble(), focalPoint, viewport)
        }
        if (pan != Offset.Zero) panByPixels(pan, viewport)
    }

    fun adjustSelected(
        widthDelta: Double = 0.0,
        depthDelta: Double = 0.0,
        heightDelta: Double = 0.0,
        rotationDelta: Double = 0.0
    ) {
        if (!editable) return
        val selectedId = _snapshot.value.selectedId ?: return
        update { state ->
            state.copy(shapes = state.shapes.map { shape ->
                if (shape.id != selectedId) shape else shape.copy(
                    widthMeters = (shape.widthMeters + widthDelta).coerceIn(1.0, 500.0),
                    depthMeters = (shape.depthMeters + depthDelta).coerceIn(1.0, 500.0),
                    heightMeters = (shape.heightMeters + heightDelta).coerceIn(1.0, 500.0),
                    rotationDegrees = normalizeDegrees(shape.rotationDegrees + rotationDelta)
                )
            })
        }
    }

    fun deleteSelected() {
        if (!editable) return
        val id = _snapshot.value.selectedId ?: return
        update { it.copy(shapes = it.shapes.filterNot { shape -> shape.id == id }, selectedId = null) }
    }

    private fun panByPixels(delta: Offset, viewport: IntSize) {
        val current = _snapshot.value
        val z = floor(current.camera.zoom).toInt().coerceIn(2, 19)
        val scale = 2.0.pow(current.camera.zoom - z)
        val center = WebMercator.project(current.camera.center, z)
        val newCenter = WorldPoint(
            center.x - delta.x / scale,
            center.y - delta.y / scale
        )
        update { it.copy(camera = it.camera.copy(center = WebMercator.unproject(newCenter, z))) }
    }

    private fun zoomAround(factor: Double, focal: Offset, viewport: IntSize) {
        if (!factor.isFinite() || factor <= 0.0) return
        val current = _snapshot.value
        val anchor = screenToGeo(focal, viewport, current.camera)
        val newZoom = (current.camera.zoom + ln(factor) / ln(2.0)).coerceIn(MapZoom.MIN, MapZoom.MAX_CAMERA)
        val z = floor(newZoom).toInt().coerceIn(MapZoom.MIN.toInt(), MapZoom.MAX_TILE)
        val scale = 2.0.pow(newZoom - z)
        val anchorWorld = WebMercator.project(anchor, z)
        val center = WorldPoint(
            anchorWorld.x - (focal.x - viewport.width / 2.0) / scale,
            anchorWorld.y - (focal.y - viewport.height / 2.0) / scale
        )
        update {
            it.copy(
                camera = it.camera.copy(
                    center = WebMercator.unproject(center, z),
                    zoom = newZoom
                )
            )
        }
    }

    private fun screenToGeo(point: Offset, viewport: IntSize, camera: MapCameraState): GeoCoordinate {
        val z = floor(camera.zoom).toInt().coerceIn(2, 19)
        val scale = 2.0.pow(camera.zoom - z)
        val center = WebMercator.project(camera.center, z)
        return WebMercator.unproject(
            WorldPoint(
                center.x + (point.x - viewport.width / 2.0) / scale,
                center.y + (point.y - viewport.height / 2.0) / scale
            ), z
        )
    }

    private fun geoToScreen(coordinate: GeoCoordinate, viewport: IntSize, camera: MapCameraState): Offset {
        val z = floor(camera.zoom).toInt().coerceIn(2, 19)
        val scale = 2.0.pow(camera.zoom - z)
        val center = WebMercator.project(camera.center, z)
        val point = WebMercator.project(coordinate, z)
        val worldSize = TILE_SIZE * 2.0.pow(z)
        var dx = point.x - center.x
        if (dx > worldSize / 2.0) dx -= worldSize
        if (dx < -worldSize / 2.0) dx += worldSize
        return Offset(
            (viewport.width / 2.0 + dx * scale).toFloat(),
            (viewport.height / 2.0 + (point.y - center.y) * scale).toFloat()
        )
    }

    private fun hitTest(position: Offset, viewport: IntSize, state: EditorSnapshot): GeoShape3D? {
        return state.shapes.asReversed().firstOrNull { shape ->
            val center = geoToScreen(shape.anchor, viewport, state.camera)
            val ppm = pixelsPerGroundMeter(shape.anchor, state.camera.zoom)
            val halfW = (shape.widthMeters * ppm / 2.0).toFloat() + 14f
            val halfD = (shape.depthMeters * ppm / 2.0).toFloat() + 14f
            val height = (shape.heightMeters * ppm * 0.85).toFloat()
            position.x in (center.x - halfW)..(center.x + halfW) &&
                position.y in (center.y - halfD - height)..(center.y + halfD)
        }
    }

    private fun pixelsPerGroundMeter(coordinate: GeoCoordinate, zoom: Double): Double {
        val z = floor(zoom).toInt().coerceIn(2, 19)
        val fractionScale = 2.0.pow(zoom - z)
        val projectedPixelsPerMeter = TILE_SIZE * 2.0.pow(z) / EARTH_CIRCUMFERENCE
        val latitudeCorrection = 1.0 / cos(coordinate.latitude * PI / 180.0).coerceAtLeast(0.01)
        return projectedPixelsPerMeter * fractionScale * latitudeCorrection
    }

    private fun update(transform: (EditorSnapshot) -> EditorSnapshot) {
        val updated = transform(_snapshot.value)
        if (updated != _snapshot.value) {
            _snapshot.value = updated
            onSnapshotChanged(updated)
        }
    }

    fun close() {
        if (ownsTileRepository) activeTileRepository.close()
        scope.cancel()
    }
}
