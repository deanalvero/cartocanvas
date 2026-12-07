package io.github.deanalvero.cartocanvas.demoapp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import io.github.deanalvero.cartocanvas.demoapp.data.MapRepository
import io.github.deanalvero.cartocanvas.demoapp.data.readLegacyProjectJson
import io.github.deanalvero.cartocanvas.demoapp.resources.Res
import io.github.deanalvero.cartocanvas.demoapp.state.MapsStateHolder
import io.github.deanalvero.cartocanvas.demoapp.ui.SavedMapsScreen
import kotlinx.coroutines.CancellationException

@Composable
fun CartoCanvasApp(repository: MapRepository, tileCacheDirectory: String? = null) {
    val stateHolder = remember(repository, tileCacheDirectory) {
        MapsStateHolder(repository, tileCacheDirectory)
    }
    val state by stateHolder.uiState.collectAsState()

    LaunchedEffect(stateHolder) {
        try {
            val defaultGeoJson = Res.readBytes(
                "files/default-shoal-creek.geojson"
            ).decodeToString()
            val legacyRead = runCatching { readLegacyProjectJson() }
            stateHolder.initialize(
                defaultGeoJson = defaultGeoJson,
                legacySnapshotJson = legacyRead.getOrNull(),
                legacyStorageReadSucceeded = legacyRead.isSuccess
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            stateHolder.reportInitializationFailure(
                error.message ?: "Unable to load the default map asset"
            )
        }
    }

    DisposableEffect(stateHolder, repository) {
        onDispose {
            stateHolder.close(onClosed = repository::close)
        }
    }

    SavedMapsScreen(
        state = state,
        stateHolder = stateHolder
    )
}
