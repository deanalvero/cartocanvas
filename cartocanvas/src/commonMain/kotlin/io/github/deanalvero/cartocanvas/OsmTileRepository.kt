package io.github.deanalvero.cartocanvas

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.decodeToImageBitmap
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.request.get
import io.ktor.client.request.headers
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.floor
import kotlin.math.pow

private const val OSM_TILE_URL = "https://tile.openstreetmap.org"
private const val MAX_MEMORY_TILES = 160

class OsmTileRepository {
    private val client = HttpClient {
        install(HttpCache) {
            configureOsmHttpCache(this)
        }
        expectSuccess = false
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val semaphore = Semaphore(4)
    private val stateMutex = Mutex()
    private val inFlight = mutableSetOf<TileCoordinate>()
    private val memory = linkedMapOf<TileCoordinate, ImageBitmap>()

    private val _images = MutableStateFlow<Map<TileCoordinate, ImageBitmap>>(emptyMap())
    val images: StateFlow<Map<TileCoordinate, ImageBitmap>> = _images.asStateFlow()

    fun requestTiles(tiles: Set<TileCoordinate>) {
        tiles.forEach { coordinate ->
            scope.launch {
                val shouldStart = stateMutex.withLock {
                    if (memory.containsKey(coordinate)) {
                        false
                    } else {
                        inFlight.add(coordinate)
                    }
                }
                if (!shouldStart) return@launch

                try {
                    semaphore.withPermit {
                        val url = "$OSM_TILE_URL/${coordinate.zoom}/${coordinate.x}/${coordinate.y}.png"
                        val response = client.get(url) {
                            headers {
                                append(HttpHeaders.Accept, "image/png,image/*;q=0.9,*/*;q=0.5")
                                tileUserAgent?.let { set(HttpHeaders.UserAgent, it) }
                            }
                        }

                        if (response.status.isSuccess()) {
                            val bytes: ByteArray = response.body()
                            val image = runCatching { bytes.decodeToImageBitmap() }.getOrNull()
                            if (image != null) {
                                stateMutex.withLock {
                                    memory[coordinate] = image
                                    while (memory.size > MAX_MEMORY_TILES) {
                                        val oldest = memory.keys.firstOrNull() ?: break
                                        memory.remove(oldest)
                                    }
                                    _images.update { current ->
                                        val next = current + (coordinate to image)
                                        if (next.size <= MAX_MEMORY_TILES) next
                                        else next.entries.drop(next.size - MAX_MEMORY_TILES).associate { it.toPair() }
                                    }
                                }
                            }
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // no-op
                } finally {
                    stateMutex.withLock { inFlight.remove(coordinate) }
                }
            }
        }
    }

    fun close() {
        scope.cancel()
        client.close()
    }
}

fun visibleTiles(
    camera: MapCameraState,
    viewportWidth: Float,
    viewportHeight: Float
): Set<TileCoordinate> {
    if (viewportWidth <= 0f || viewportHeight <= 0f) return emptySet()
    val z = floor(camera.zoom).toInt().coerceIn(2, 19)
    val scale = 2.0.pow(camera.zoom - z)
    val center = WebMercator.project(camera.center, z)
    val halfWidth = viewportWidth / (2.0 * scale)
    val halfHeight = viewportHeight / (2.0 * scale)
    val minX = floor((center.x - halfWidth) / TILE_SIZE).toInt()
    val maxX = floor((center.x + halfWidth) / TILE_SIZE).toInt()
    val minY = floor((center.y - halfHeight) / TILE_SIZE).toInt()
    val maxY = floor((center.y + halfHeight) / TILE_SIZE).toInt()
    val count = 1 shl z
    val result = LinkedHashSet<TileCoordinate>()
    for (rawX in minX..maxX) {
        for (y in minY..maxY) {
            if (y !in 0 until count) continue
            result += TileCoordinate(z, floorMod(rawX, count), y)
        }
    }
    return result
}
