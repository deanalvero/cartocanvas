package io.github.deanalvero.cartocanvas

import java.io.File
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.cache.storage.FileStorage
import kotlinx.io.files.Path

private val projectFile: File
    get() = File(System.getProperty("user.home"), ".cartocanvas/project.json")

actual fun initializePlatformStorage(context: Any?) = Unit

actual fun readStoredProject(): String? = runCatching {
    projectFile.takeIf { it.isFile }?.readText()
}.getOrNull()

actual fun writeStoredProject(value: String) {
    runCatching {
        projectFile.parentFile?.mkdirs()
        projectFile.writeText(value)
    }
}

actual val isBrowserPlatform: Boolean = false
actual val tileUserAgent: String? = "CartoCanvasKMP/2.0"

actual fun configureOsmHttpCache(config: HttpCache.Config) {
    val directory = File(System.getProperty("user.home"), ".cartocanvas/osm-http-cache")
    config.publicStorage(FileStorage(Path(directory.absolutePath)))
}
