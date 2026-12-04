package io.github.deanalvero.cartocanvas

import android.content.Context
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.cache.storage.FileStorage
import kotlinx.io.files.Path

private var applicationContext: Context? = null

actual fun initializePlatformStorage(context: Any?) {
    applicationContext = (context as? Context)?.applicationContext
}

actual fun readStoredProject(): String? =
    applicationContext
        ?.getSharedPreferences("carto-canvas-project", Context.MODE_PRIVATE)
        ?.getString("project-json", null)

actual fun writeStoredProject(value: String) {
    applicationContext
        ?.getSharedPreferences("carto-canvas-project", Context.MODE_PRIVATE)
        ?.edit()
        ?.putString("project-json", value)
        ?.apply()
}

actual val isBrowserPlatform: Boolean = false
actual val tileUserAgent: String? = "CartoCanvasKMP/2.0"

actual fun configureOsmHttpCache(config: HttpCache.Config) {
    val directory = applicationContext?.cacheDir?.resolve("osm-http-cache")
    if (directory != null) config.publicStorage(FileStorage(Path(directory.absolutePath)))
}
