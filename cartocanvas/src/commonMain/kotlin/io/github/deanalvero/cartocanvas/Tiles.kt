package io.github.deanalvero.cartocanvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.deanalvero.cartocanvas.core.MapProjection
import io.github.deanalvero.cartocanvas.core.MAX_CAMERA_PITCH_DEGREES
import io.github.deanalvero.cartocanvas.core.TileCoordinate
import io.github.deanalvero.cartocanvas.core.placeTiles
import io.github.deanalvero.cartocanvas.core.visibleTiles
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt

@Immutable
public data class AttributionEntry(
    public val label: String,
    public val url: String? = null
) {
    init {
        require(label.isNotBlank()) { "Attribution label cannot be blank" }
    }
}

@Immutable
public data class Attribution(
    public val entries: List<AttributionEntry>,
) {
    init {
        require(entries.isNotEmpty()) { "Attribution must contain at least one entry" }
    }
}

public interface TileSource {
    public val id: String
    public val attribution: Attribution

    public val zoomRange: IntRange
    public val requestHeaders: Map<String, String> get() = emptyMap()
    public fun urlFor(tile: TileCoordinate): String
}

public class OsmTileSource(
    userAgent: String,
    private val urlTemplate: String = "https://tile.openstreetmap.org/{z}/{x}/{y}.png",
) : TileSource {
    init {
        require(userAgent.isNotBlank()) {
            "OSM requires an identifying User-Agent, e.g. \"MyApp/1.2\""
        }
    }

    override val id: String = "osm-standard"
    override val attribution: Attribution = Attribution(
        entries = listOf(
            AttributionEntry(
                label = "© OpenStreetMap contributors",
                url = "https://www.openstreetmap.org/copyright"
            )
        )
    )
    override val zoomRange: IntRange = 0..19
    override val requestHeaders: Map<String, String> = mapOf("User-Agent" to userAgent)

    override fun urlFor(tile: TileCoordinate): String =
        urlTemplate
            .replace("{z}", tile.zoom.toString())
            .replace("{x}", tile.x.toString())
            .replace("{y}", tile.y.toString())
}

public interface TileLoader {
    public fun tileFor(source: TileSource, tile: TileCoordinate): ImageBitmap?
    public fun setVisible(source: TileSource, tiles: Set<TileCoordinate>)
}

@Composable
public fun MapScope.TileLayer(
    source: TileSource,
    loader: TileLoader,
    modifier: Modifier = Modifier,
    background: Color = Color(0xFFE8EEF2),
    attribution: @Composable (Attribution) -> Unit = { DefaultAttribution(it) }
) {
    LaunchedEffect(source, loader, camera) {
        snapshotFlow { camera.projection?.let { it.visibleTiles(tileZoomFor(it.camera.zoom, source)) } }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { loader.setVisible(source, it) }
    }

    Canvas(modifier.fillMaxSize()) {
        drawRect(background)
        val projection = camera.projection ?: return@Canvas
        val bearing = projection.camera.bearing.toFloat()
        val pitchRadians = projection.camera.pitch
            .coerceIn(0.0, MAX_CAMERA_PITCH_DEGREES) * PI / 180.0
        val pitchScaleY = cos(pitchRadians).toFloat()
        val pivot = Offset(size.width / 2f, size.height / 2f)
        val tiles = projection.placeTiles(tileZoomFor(projection.camera.zoom, source))
        scale(scaleX = 1f, scaleY = pitchScaleY, pivot = pivot) {
            if (bearing == 0f) drawTiles(tiles, source, loader)
            else rotate(-bearing, pivot) { drawTiles(tiles, source, loader) }
        }
    }

    Box(Modifier.align(Alignment.BottomEnd).padding(7.dp)) { attribution(source.attribution) }
}

private fun DrawScope.drawTiles(
    tiles: List<io.github.deanalvero.cartocanvas.core.PlacedTile>,
    source: TileSource,
    loader: TileLoader,
) {
    for (placed in tiles) {
        val left = placed.left.toFloat()
        val top = placed.top.toFloat()
        val side = placed.size.toFloat()
        val image = loader.tileFor(source, placed.tile)
        if (image != null) {
            drawImage(
                image = image,
                dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                dstSize = IntSize(side.roundToInt() + 1, side.roundToInt() + 1),
            )
        } else {
            drawRect(Color(0xFFE2E8F0), topLeft = Offset(left, top), size = Size(side + 1f, side + 1f))
            drawRect(Color(0xFFD3DCE3), topLeft = Offset(left, top), size = Size(side + 1f, side + 1f), style = Stroke(0.6f))
        }
    }
}

private fun tileZoomFor(cameraZoom: Double, source: TileSource): Int =
    floor(cameraZoom).toInt().coerceIn(source.zoomRange)

public fun MapProjection.visibleTilesFor(source: TileSource): Set<TileCoordinate> =
    visibleTiles(tileZoomFor(camera.zoom, source))

public fun TileSource.cameraZoomRange(
    extraZoomLevels: Int = DEFAULT_EXTRA_ZOOM_LEVELS,
    minimumZoom: Double = CameraState.DefaultZoomRange.start
): ClosedFloatingPointRange<Double> {
    require(!zoomRange.isEmpty()) { "Tile source zoom range cannot be empty" }
    require(extraZoomLevels >= 0) { "extraZoomLevels cannot be negative" }
    require(minimumZoom.isFinite() && minimumZoom >= 0.0) {
        "minimumZoom must be finite and non-negative"
    }

    val maximumCameraZoom = zoomRange.last.toDouble() + extraZoomLevels
    require(minimumZoom <= maximumCameraZoom) {
        "minimumZoom ($minimumZoom) cannot exceed maximum camera zoom ($maximumCameraZoom)"
    }
    return minimumZoom..maximumCameraZoom
}

@Composable
public fun DefaultAttribution(attribution: Attribution, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    Row(
        modifier = modifier
            .background(Color(0xF2FFFFFF))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        attribution.entries.forEachIndexed { index, entry ->
            if (index > 0) {
                BasicText(
                    text = "·",
                    style = TextStyle(color = Color(0xFF64748B), fontSize = 11.sp)
                )
            }
            val tap = entry.url?.let { url ->
                Modifier.clickable { runCatching { uriHandler.openUri(url) } }
            } ?: Modifier
            BasicText(
                text = entry.label,
                modifier = tap,
                style = TextStyle(color = Color(0xFF334155), fontSize = 11.sp)
            )
        }
    }
}
