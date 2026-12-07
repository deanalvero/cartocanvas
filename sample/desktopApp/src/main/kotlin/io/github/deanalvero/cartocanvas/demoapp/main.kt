package io.github.deanalvero.cartocanvas.demoapp

import androidx.compose.runtime.remember
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import java.io.File
import io.github.deanalvero.cartocanvas.demoapp.data.createPlatformMapRepository

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "CartoCanvas"
    ) {
        val repository = remember {
            createPlatformMapRepository()
        }
        val tileCacheDirectory = remember {
            File(System.getProperty("user.home"), ".cartocanvas/osm-http-cache").absolutePath
        }
        App(repository, tileCacheDirectory)
    }
}
