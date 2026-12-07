package io.github.deanalvero.cartocanvas.demoapp.data

actual fun readLegacyProjectJson(): String? =
    js("globalThis.localStorage.getItem('map-canvas-project-json')")
