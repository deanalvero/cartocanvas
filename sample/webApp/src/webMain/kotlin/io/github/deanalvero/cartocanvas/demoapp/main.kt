package io.github.deanalvero.cartocanvas.demoapp

import androidx.compose.ui.window.ComposeViewport
import io.github.deanalvero.cartocanvas.demoapp.data.createPlatformMapRepository

fun main() {
    val repository = createPlatformMapRepository()
    ComposeViewport {
        App(repository)
    }
}
