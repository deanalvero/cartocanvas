package io.github.deanalvero.cartocanvas

import platform.Foundation.NSUserDefaults
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSUserDomainMask
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.cache.storage.FileStorage
import kotlinx.io.files.Path

actual fun initializePlatformStorage(context: Any?) = Unit

actual fun readStoredProject(): String? =
    NSUserDefaults.standardUserDefaults.stringForKey("carto-canvas-project-json")

actual fun writeStoredProject(value: String) {
    NSUserDefaults.standardUserDefaults.setObject(value, forKey = "carto-canvas-project-json")
}

actual val isBrowserPlatform: Boolean = false
actual val tileUserAgent: String? = "CartoCanvasKMP/2.0"

actual fun configureOsmHttpCache(config: HttpCache.Config) {
    val cacheRoot = NSSearchPathForDirectoriesInDomains(
        NSCachesDirectory,
        NSUserDomainMask,
        true
    ).firstOrNull() as? String
    if (cacheRoot != null) {
        config.publicStorage(FileStorage(Path("$cacheRoot/cartocanvas-osm-http-cache")))
    }
}
