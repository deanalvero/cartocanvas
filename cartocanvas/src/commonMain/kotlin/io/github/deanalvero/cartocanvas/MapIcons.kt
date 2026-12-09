package io.github.deanalvero.cartocanvas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

@Immutable
public enum class MapIconAnchor(
    public val horizontalFraction: Float,
    public val verticalFraction: Float,
) {
    CENTER(0.5f, 0.5f),
    BOTTOM_CENTER(0.5f, 1.0f),
    TOP_CENTER(0.5f, 0.0f),
}

@Immutable
public data class MapIcon(
    public val id: String,
    public val coordinate: io.github.deanalvero.cartocanvas.core.GeoCoordinate,
    public val contentDescription: String? = null,
    public val anchor: MapIconAnchor = MapIconAnchor.BOTTOM_CENTER,
)

@Composable
public fun MapScope.IconOverlayLayer(
    icons: List<MapIcon>,
    modifier: Modifier = Modifier,
    onIconClick: ((MapIcon) -> Unit)? = null,
    content: @Composable (MapIcon) -> Unit,
) {
    val projection = camera.projection
    Box(modifier = modifier.fillMaxSize()) {
        if (projection != null) {
            for (icon in icons) {
                key(icon.id) {
                    val screen = projection.toScreen(icon.coordinate)
                    var iconModifier = Modifier
                        .offset {
                            IntOffset(screen.x.roundToInt(), screen.y.roundToInt())
                        }
                        .graphicsLayer {
                            translationX = -size.width * icon.anchor.horizontalFraction
                            translationY = -size.height * icon.anchor.verticalFraction
                        }
                    icon.contentDescription?.let { description ->
                        iconModifier = iconModifier.semantics { contentDescription = description }
                    }
                    if (onIconClick != null) {
                        iconModifier = iconModifier.clickable { onIconClick(icon) }
                    }
                    Box(modifier = iconModifier) {
                        content(icon)
                    }
                }
            }
        }
    }
}

