package io.github.deanalvero.cartocanvas

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import io.github.deanalvero.cartocanvas.core.CameraPosition
import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import io.github.deanalvero.cartocanvas.core.MapProjection
import io.github.deanalvero.cartocanvas.core.MAX_CAMERA_PITCH_DEGREES
import io.github.deanalvero.cartocanvas.core.ScreenPoint
import io.github.deanalvero.cartocanvas.core.WebMercatorProjection
import kotlin.math.ln

public const val DEFAULT_EXTRA_ZOOM_LEVELS: Int = 4

@Stable
public class CameraState(
    initialPosition: CameraPosition,
    public val zoomRange: ClosedFloatingPointRange<Double> = DefaultZoomRange,
) {
    public var position: CameraPosition by mutableStateOf(initialPosition.constrainedTo(zoomRange))
        private set

    internal var viewportSize: IntSize by mutableStateOf(IntSize.Zero)

    public val projection: MapProjection? by derivedStateOf {
        val size = viewportSize
        if (size.width <= 0 || size.height <= 0) null
        else WebMercatorProjection(position, size.width.toDouble(), size.height.toDouble())
    }

    public fun moveTo(target: CameraPosition) {
        position = target.constrainedTo(zoomRange)
    }

    public fun panBy(deltaPx: Offset) {
        val p = projection ?: return
        val newCenter = p.toGeo(ScreenPoint(p.widthPx / 2.0 - deltaPx.x, p.heightPx / 2.0 - deltaPx.y))
        position = position.copy(center = newCenter)
    }

    public fun zoomBy(factor: Double, focalPx: Offset? = null) {
        val p = projection ?: return
        if (!factor.isFinite() || factor <= 0.0) return
        val focal = focalPx?.let { ScreenPoint(it.x.toDouble(), it.y.toDouble()) }
            ?: ScreenPoint(p.widthPx / 2.0, p.heightPx / 2.0)
        val anchor = p.toGeo(focal)
        val newZoom = (position.zoom + ln(factor) / ln(2.0)).coerceIn(zoomRange)
        val zoomed = WebMercatorProjection(position.copy(zoom = newZoom), p.widthPx, p.heightPx)
        val landed = zoomed.toScreen(anchor)
        val newCenter = zoomed.toGeo(
            ScreenPoint(zoomed.widthPx / 2.0 - (focal.x - landed.x), zoomed.heightPx / 2.0 - (focal.y - landed.y))
        )
        position = position.copy(center = newCenter, zoom = newZoom)
    }

    public fun rotateBy(degrees: Double) {
        position = position.copy(bearing = ((position.bearing + degrees) % 360.0 + 360.0) % 360.0)
    }

    public suspend fun animateTo(target: CameraPosition, animationSpec: AnimationSpec<Float> = tween(350)) {
        val from = position
        val to = target.constrainedTo(zoomRange)
        Animatable(0f).animateTo(1f, animationSpec) { position = lerp(from, to, value.toDouble()) }
    }

    public companion object {
        public val DefaultZoomRange: ClosedFloatingPointRange<Double> = 2.0..23.0

        public val Saver: androidx.compose.runtime.saveable.Saver<CameraState, Any> = listSaver(
            save = { s ->
                val c = s.position
                listOf(c.center.latitude, c.center.longitude, c.zoom, c.bearing, c.pitch, s.zoomRange.start, s.zoomRange.endInclusive)
            },
            restore = { v ->
                CameraState(CameraPosition(GeoCoordinate(v[0], v[1]), v[2], v[3], v[4]), v[5]..v[6])
            },
        )
    }
}

@Composable
public fun rememberCameraState(
    initialPosition: CameraPosition,
    zoomRange: ClosedFloatingPointRange<Double> = CameraState.DefaultZoomRange
): CameraState = rememberSaveable(zoomRange, saver = CameraState.Saver) {
    CameraState(initialPosition, zoomRange)
}

@Composable
public fun rememberCameraState(
    initialPosition: CameraPosition,
    tileSource: TileSource,
    extraZoomLevels: Int = DEFAULT_EXTRA_ZOOM_LEVELS,
    minimumZoom: Double = CameraState.DefaultZoomRange.start
): CameraState = rememberCameraState(
    initialPosition = initialPosition,
    zoomRange = tileSource.cameraZoomRange(
        extraZoomLevels = extraZoomLevels,
        minimumZoom = minimumZoom
    )
)

@Immutable
public data class CameraGestures(
    val pan: Boolean = true,
    val zoom: Boolean = true,
    val rotate: Boolean = false,
    val doubleTapZoom: Boolean = true,
) {
    public companion object {
        public val None: CameraGestures = CameraGestures(pan = false, zoom = false, rotate = false, doubleTapZoom = false)
    }
}

private fun CameraPosition.constrainedTo(zoomRange: ClosedFloatingPointRange<Double>): CameraPosition =
    copy(
        zoom = zoom.coerceIn(zoomRange),
        pitch = pitch.coerceIn(0.0, MAX_CAMERA_PITCH_DEGREES),
    )

private fun lerp(a: CameraPosition, b: CameraPosition, t: Double): CameraPosition {
    fun mix(x: Double, y: Double) = x + (y - x) * t
    fun mixAngle(x: Double, y: Double): Double {
        var d = (y - x) % 360.0
        if (d > 180.0) d -= 360.0 else if (d < -180.0) d += 360.0
        return x + d * t
    }
    return CameraPosition(
        center = GeoCoordinate(mix(a.center.latitude, b.center.latitude), mixAngle(a.center.longitude, b.center.longitude)),
        zoom = mix(a.zoom, b.zoom),
        bearing = mixAngle(a.bearing, b.bearing),
        pitch = mix(a.pitch, b.pitch),
    )
}
