package io.github.deanalvero.cartocanvas

expect fun initializePlatformStorage(context: Any? = null)
expect fun readStoredProject(): String?
expect fun writeStoredProject(value: String)
expect val isBrowserPlatform: Boolean
expect val tileUserAgent: String?
expect fun configureOsmHttpCache(config: io.ktor.client.plugins.cache.HttpCache.Config)
