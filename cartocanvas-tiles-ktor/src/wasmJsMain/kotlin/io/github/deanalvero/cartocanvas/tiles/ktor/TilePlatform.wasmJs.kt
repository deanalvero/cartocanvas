package io.github.deanalvero.cartocanvas.tiles.ktor

import io.ktor.client.plugins.cache.HttpCache

internal actual fun HttpCache.Config.persistTo(directory: String) = Unit

internal actual val userAgentHeaderAllowed: Boolean = false
