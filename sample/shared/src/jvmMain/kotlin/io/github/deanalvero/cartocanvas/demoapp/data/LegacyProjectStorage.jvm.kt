package io.github.deanalvero.cartocanvas.demoapp.data

import java.io.File

actual fun readLegacyProjectJson(): String? = runCatching {
    File(System.getProperty("user.home"), ".cartocanvas/project.json").takeIf { it.isFile }?.readText()
}.getOrNull()
