package io.github.deanalvero.cartocanvas.demoapp

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Carto Canvas Demo App",
    ) {
        App()
    }
}
