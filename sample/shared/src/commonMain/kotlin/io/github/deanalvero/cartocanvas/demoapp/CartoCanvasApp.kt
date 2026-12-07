package io.github.deanalvero.cartocanvas.demoapp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.deanalvero.cartocanvas.demoapp.data.MapRepository
import io.github.deanalvero.cartocanvas.demoapp.data.readLegacyProjectJson
import io.github.deanalvero.cartocanvas.demoapp.resources.Res
import io.github.deanalvero.cartocanvas.demoapp.state.MapsViewModel
import io.github.deanalvero.cartocanvas.demoapp.ui.SavedMapsScreen
import kotlinx.coroutines.CancellationException

@Composable
fun CartoCanvasApp(repositoryFactory: () -> MapRepository, tileCacheDirectory: String? = null) {
    val viewModel = viewModel<MapsViewModel>(
        factory = viewModelFactory {
            initializer { MapsViewModel(repositoryFactory(), tileCacheDirectory) }
        }
    )
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(viewModel) {
        if (viewModel.isInitialized) return@LaunchedEffect
        try {
            val defaultGeoJson = Res.readBytes(
                "files/default-shoal-creek.geojson"
            ).decodeToString()
            val legacyRead = runCatching { readLegacyProjectJson() }
            viewModel.initialize(
                defaultGeoJson = defaultGeoJson,
                legacySnapshotJson = legacyRead.getOrNull(),
                legacyStorageReadSucceeded = legacyRead.isSuccess
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            viewModel.reportInitializationFailure(
                error.message ?: "Unable to load the default map asset"
            )
        }
    }

    SavedMapsScreen(
        state = state,
        viewModel = viewModel
    )
}
