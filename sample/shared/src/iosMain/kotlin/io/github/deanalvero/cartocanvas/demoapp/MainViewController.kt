package io.github.deanalvero.cartocanvas.demoapp

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import io.github.deanalvero.cartocanvas.demoapp.data.createPlatformMapRepository

fun MainViewController() = ComposeUIViewController {
    val repository = remember {
        createPlatformMapRepository()
    }
    App(repository)
}
