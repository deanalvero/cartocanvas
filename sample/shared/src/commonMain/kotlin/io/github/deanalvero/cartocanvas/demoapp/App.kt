package io.github.deanalvero.cartocanvas.demoapp

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import io.github.deanalvero.cartocanvas.demoapp.data.MapRepository

@Composable
fun App(repositoryFactory: () -> MapRepository, tileCacheDirectory: String? = null) {
    MaterialTheme {
        CartoCanvasApp(repositoryFactory, tileCacheDirectory)
    }
}
