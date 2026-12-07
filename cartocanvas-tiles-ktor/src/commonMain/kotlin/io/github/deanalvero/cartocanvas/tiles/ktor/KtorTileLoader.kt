package io.github.deanalvero.cartocanvas.tiles.ktor

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.decodeToImageBitmap
import io.github.deanalvero.cartocanvas.TileLoader
import io.github.deanalvero.cartocanvas.TileSource
import io.github.deanalvero.cartocanvas.core.TileCoordinate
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

public class KtorTileLoader(
    cacheDirectory: String? = null,
    maxConcurrentRequests: Int = 2,
    private val maxMemoryTiles: Int = 160,
    client: HttpClient? = null,
) : TileLoader {

    init {
        require(maxConcurrentRequests >= 1) { "maxConcurrentRequests must be >= 1" }
        require(maxMemoryTiles >= 1) { "maxMemoryTiles must be >= 1" }
    }

    private data class TileKey(val sourceId: String, val tile: TileCoordinate)

    private val http: HttpClient = client ?: createTileHttpClient(cacheDirectory)
    private val ownsClient: Boolean = client == null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private val permits = Semaphore(maxConcurrentRequests)
    private val bitmaps = mutableStateMapOf<TileKey, ImageBitmap>()
    private val recency = Recency<TileKey>()
    private val downloads = HashMap<TileKey, Job>()
    private val wantedBySource = HashMap<String, Set<TileKey>>()

    override fun tileFor(source: TileSource, tile: TileCoordinate): ImageBitmap? =
        bitmaps[TileKey(source.id, tile)]

    override fun setVisible(source: TileSource, tiles: Set<TileCoordinate>) {
        val wanted = tiles.mapTo(LinkedHashSet()) { TileKey(source.id, it) }
        scope.launch { applyVisible(source, wanted) }
    }

    public fun close() {
        scope.cancel()
        if (ownsClient) http.close()
    }

    private fun applyVisible(source: TileSource, wanted: Set<TileKey>) {
        wantedBySource[source.id] = wanted

        for (key in downloads.keys.filterNot(::isWanted)) downloads.remove(key)?.cancel()

        for (key in wanted) {
            if (key in bitmaps) {
                recency.touch(key)
            } else if (key !in downloads) {
                downloads[key] = scope.launch { download(source, key) }
            }
        }
    }

    private suspend fun download(source: TileSource, key: TileKey) {
        val self = currentCoroutineContext()[Job]
        try {
            permits.withPermit {
                val response = http.get(source.urlFor(key.tile)) {
                    headers {
                        append(HttpHeaders.Accept, "image/png,image/*;q=0.9,*/*;q=0.5")
                        for ((name, value) in source.requestHeaders) {
                            if (userAgentHeaderAllowed || !name.equals(HttpHeaders.UserAgent, ignoreCase = true)) {
                                set(name, value)
                            }
                        }
                    }
                }
                if (response.status.isSuccess()) {
                    val bytes: ByteArray = response.body()
                    val image = withContext(Dispatchers.Default) { runCatching { bytes.decodeToImageBitmap() }.getOrNull() }
                    if (image != null) store(key, image)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // no-op
        } finally {
            if (downloads[key] === self) downloads.remove(key)
        }
    }

    private fun store(key: TileKey, image: ImageBitmap) {
        bitmaps[key] = image
        recency.touch(key)
        evict()
    }

    private fun isWanted(key: TileKey): Boolean = wantedBySource.values.any { key in it }

    private fun evict() {
        for (dropped in recency.evict(maxMemoryTiles, ::isWanted)) bitmaps.remove(dropped)
    }
}

public fun createTileHttpClient(cacheDirectory: String? = null): HttpClient = HttpClient {
    install(HttpCache) {
        if (cacheDirectory != null) persistTo(cacheDirectory)
    }
    expectSuccess = false
}
