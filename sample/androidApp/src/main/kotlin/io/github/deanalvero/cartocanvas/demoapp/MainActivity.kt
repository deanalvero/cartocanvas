package io.github.deanalvero.cartocanvas.demoapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.deanalvero.cartocanvas.demoapp.data.createPlatformMapRepository

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val tileCacheDirectory = cacheDir.resolve("osm-http-cache").absolutePath
        val appContext = applicationContext

        setContent {
            App(
                repositoryFactory = { createPlatformMapRepository(appContext) },
                tileCacheDirectory = tileCacheDirectory
            )
        }
    }
}
