package io.github.deanalvero.cartocanvas.demoapp

import androidx.compose.runtime.remember
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import io.github.deanalvero.cartocanvas.demoapp.data.createPlatformMapRepository

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "CartoCanvas"
    ) {
        val repository = remember {
            createPlatformMapRepository()
        }
        App(repository)
    }
}
