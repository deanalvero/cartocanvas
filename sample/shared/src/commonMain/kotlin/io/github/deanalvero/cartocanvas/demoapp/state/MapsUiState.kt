package io.github.deanalvero.cartocanvas.demoapp.state

import io.github.deanalvero.cartocanvas.demoapp.data.MapDocument
import io.github.deanalvero.cartocanvas.demoapp.data.SavedMap

data class MapsUiState(
    val maps: List<SavedMap> = emptyList(),
    val selectedMapId: String? = null,
    val selectedMap: SavedMap? = null,
    val selectedDocument: MapDocument? = null,
    val isLoading: Boolean = true,
    val isDocumentLoading: Boolean = false,
    val isEditing: Boolean = false,
    val isImporting: Boolean = false,
    val showCreateMapDialog: Boolean = false,
    val createMapForm: CreateMapFormState = CreateMapFormState(),
    val errorMessage: String? = null
)
