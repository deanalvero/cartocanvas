@file:OptIn(ExperimentalWasmJsInterop::class)

package io.github.deanalvero.cartocanvas.demoapp.data

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

actual fun readLegacyProjectJson(): String? = js("globalThis.localStorage.getItem('map-canvas-project-json')")
