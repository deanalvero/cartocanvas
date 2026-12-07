package io.github.deanalvero.cartocanvas.demoapp.data

import platform.Foundation.NSUserDefaults

actual fun readLegacyProjectJson(): String? =
    NSUserDefaults.standardUserDefaults.stringForKey("carto-canvas-project-json")
