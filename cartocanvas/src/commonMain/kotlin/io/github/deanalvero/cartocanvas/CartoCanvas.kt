package io.github.deanalvero.cartocanvas

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import io.github.deanalvero.cartocanvas.core.ScreenPoint
import kotlin.math.pow

@Composable
public fun CartoCanvas(
    camera: CameraState,
    modifier: Modifier = Modifier,
    gestures: CameraGestures = CameraGestures(),
    onMapClick: ((GeoCoordinate) -> Unit)? = null,
    contentDescription: String? = null,
    content: @Composable MapScope.() -> Unit,
) {
    val latestOnMapClick = rememberUpdatedState(onMapClick)
    Box(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { camera.viewportSize = it }
            .then(
                if (contentDescription == null) Modifier
                else Modifier.semantics { this.contentDescription = contentDescription }
            )
            .cameraGestures(camera, gestures, latestOnMapClick),
    ) {
        MapScopeImpl(this, camera).content()
    }
}

@Stable
public interface MapScope : BoxScope {
    public val camera: CameraState
}

private class MapScopeImpl(
    box: BoxScope,
    override val camera: CameraState,
) : MapScope, BoxScope by box

private fun Modifier.cameraGestures(
    camera: CameraState,
    gestures: CameraGestures,
    onMapClick: State<((GeoCoordinate) -> Unit)?>,
): Modifier = this
    .pointerInput(camera, gestures.pan, gestures.zoom, gestures.rotate) {
        if (gestures.pan || gestures.zoom || gestures.rotate) {
            detectTransformGestures { centroid, pan, zoom, rotation ->
                if (gestures.zoom && zoom != 1f) camera.zoomBy(zoom.toDouble(), centroid)
                if (gestures.rotate && rotation != 0f) camera.rotateBy(-rotation.toDouble())
                if (gestures.pan && pan != Offset.Zero) camera.panBy(pan)
            }
        }
    }
    .pointerInput(camera, gestures.zoom) {
        if (gestures.zoom) awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type != PointerEventType.Scroll) continue
                val change = event.changes.firstOrNull() ?: continue
                val delta = change.scrollDelta.y
                if (delta == 0f) continue
                camera.zoomBy(2.0.pow(-delta * 0.25).coerceIn(0.5, 2.0), change.position)
                change.consume()
            }
        }
    }
    .pointerInput(camera, gestures.doubleTapZoom) {
        val zoomIn: (Offset) -> Unit = { camera.zoomBy(2.0, it) }
        detectTapGestures(
            onDoubleTap = if (gestures.doubleTapZoom) zoomIn else null,
            onTap = { position ->
                val callback = onMapClick.value
                val geo = camera.projection?.toGeo(position.toScreenPoint())
                if (callback != null && geo != null) callback(geo)
            },
        )
    }

public fun Offset.toScreenPoint(): ScreenPoint = ScreenPoint(x.toDouble(), y.toDouble())
public fun ScreenPoint.toOffset(): Offset = Offset(x.toFloat(), y.toFloat())
