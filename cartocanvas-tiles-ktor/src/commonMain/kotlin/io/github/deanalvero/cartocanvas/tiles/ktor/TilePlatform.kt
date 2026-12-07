package io.github.deanalvero.cartocanvas.tiles.ktor

import io.ktor.client.plugins.cache.HttpCache

internal expect fun HttpCache.Config.persistTo(directory: String)

internal expect val userAgentHeaderAllowed: Boolean
