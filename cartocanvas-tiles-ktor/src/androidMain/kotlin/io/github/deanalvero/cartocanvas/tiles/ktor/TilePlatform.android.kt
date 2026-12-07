package io.github.deanalvero.cartocanvas.tiles.ktor

import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.cache.storage.FileStorage
import kotlinx.io.files.Path

internal actual fun HttpCache.Config.persistTo(directory: String) {
    publicStorage(FileStorage(Path(directory)))
}

internal actual val userAgentHeaderAllowed: Boolean = true
