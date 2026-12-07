package io.github.deanalvero.cartocanvas.demoapp

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import io.github.deanalvero.cartocanvas.demoapp.data.createPlatformMapRepository
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask

fun MainViewController() = ComposeUIViewController {
    val repository = remember {
        createPlatformMapRepository()
    }
    val tileCacheDirectory = remember {
        (NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).firstOrNull() as? String)
            ?.let { "$it/cartocanvas-osm-http-cache" }
    }
    App(repository, tileCacheDirectory)
}
