@file:OptIn(ExperimentalWasmJsInterop::class)

package io.github.deanalvero.cartocanvas

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

actual fun initializePlatformStorage(context: Any?) = Unit

actual fun readStoredProject(): String? = js("globalThis.localStorage.getItem('map-canvas-project-json')")

actual fun writeStoredProject(value: String) {
    js("globalThis.localStorage.setItem('map-canvas-project-json', value)")
}

actual val isBrowserPlatform: Boolean = true
actual val tileUserAgent: String? = null
actual fun configureOsmHttpCache(config: io.ktor.client.plugins.cache.HttpCache.Config) = Unit
