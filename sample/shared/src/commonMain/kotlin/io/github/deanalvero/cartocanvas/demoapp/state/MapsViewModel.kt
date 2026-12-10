package io.github.deanalvero.cartocanvas.demoapp.state

import androidx.lifecycle.ViewModel
import io.github.deanalvero.cartocanvas.core.CameraPosition
import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import io.github.deanalvero.cartocanvas.demoapp.data.DEFAULT_MAP_ZOOM
import io.github.deanalvero.cartocanvas.demoapp.data.GeoJsonShapeCodec
import io.github.deanalvero.cartocanvas.demoapp.data.LegacySnapshotJson
import io.github.deanalvero.cartocanvas.demoapp.data.MapRepository
import io.github.deanalvero.cartocanvas.demoapp.data.MapDocument
import io.github.deanalvero.cartocanvas.tiles.ktor.KtorTileLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.launch

class MapsViewModel(
    private val repository: MapRepository,
    tileCacheDirectory: String? = null,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val cameraSaveDebounceMillis: Long = 450
) : ViewModel() {
    val tileLoader = KtorTileLoader(cacheDirectory = tileCacheDirectory)
    private val _uiState = MutableStateFlow(MapsUiState())
    val uiState: StateFlow<MapsUiState> = _uiState.asStateFlow()

    private val saveJobs = mutableMapOf<String, Job>()
    private val pendingDocuments = MutableStateFlow<Map<String, MapDocument>>(emptyMap())
    private val saveVersions = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val saveMutex = Mutex()
    private var observationJob: Job? = null
    private var selectionJob: Job? = null
    private var initializationJob: Job? = null
    private var createMapJob: Job? = null
    private var importMapJob: Job? = null
    private var selectionGeneration = 0
    private var initialized = false
    private var isClosing = false
    private var shutdownJob: Job? = null

    val isInitialized: Boolean get() = initialized

    init {
        observationJob = scope.launch {
            repository.observeMaps().collect { maps ->
                _uiState.update { current ->
                    val selected = current.selectedMapId?.let { id ->
                        maps.firstOrNull { it.id == id }
                    }
                    current.copy(
                        maps = maps,
                        selectedMap = selected,
                        isLoading = current.isLoading && maps.none { it.isDefault }
                    )
                }
            }
        }
    }

    fun reportInitializationFailure(message: String) {
        if (isClosing) return
        _uiState.update { current ->
            current.copy(isLoading = false, errorMessage = message)
        }
    }

    fun initialize(
        defaultGeoJson: String,
        legacySnapshotJson: String?,
        legacyStorageReadSucceeded: Boolean = true
    ) {
        if (initialized) return
        initialized = true
        initializationJob = scope.launch {
            try {
                val legacy = legacySnapshotJson?.let(LegacySnapshotJson::decode)
                repository.initializeDefaultMap(
                    geoJson = defaultGeoJson,
                    legacySnapshot = legacy,
                    legacyStorageReadSucceeded = legacyStorageReadSucceeded
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Unable to initialize maps"
                    )
                }
            }
        }
    }

    fun selectMap(mapId: String) {
        if (isClosing) return
        val generation = ++selectionGeneration
        selectionJob?.cancel()
        _uiState.update { current ->
            current.copy(
                selectedMapId = mapId,
                selectedMap = current.maps.firstOrNull { it.id == mapId },
                selectedDocument = null,
                isDocumentLoading = true,
                isEditing = false,
                errorMessage = null
            )
        }
        selectionJob = scope.launch {
            try {
                val map = repository.getMap(mapId)
                    ?: error("The selected map no longer exists")
                val document = repository.loadDocument(mapId)
                    ?: error("Unable to load the selected map")
                if (generation == selectionGeneration) {
                    _uiState.update { current ->
                        current.copy(
                            selectedMap = map,
                            selectedDocument = document,
                            isDocumentLoading = false
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (generation == selectionGeneration) {
                    _uiState.update { current ->
                        current.copy(
                            isDocumentLoading = false,
                            errorMessage = error.message ?: "Unable to open map"
                        )
                    }
                }
            }
        }
    }

    fun clearSelection() {
        if (isClosing) return
        selectionGeneration++
        selectionJob?.cancel()
        _uiState.update { current ->
            current.copy(
                selectedMapId = null,
                selectedMap = null,
                selectedDocument = null,
                isDocumentLoading = false,
                isEditing = false
            )
        }
    }

    fun startEditing() {
        if (isClosing) return
        val current = _uiState.value
        val selected = current.selectedMap ?: return
        if (selected.isDefault || current.selectedDocument == null || current.isDocumentLoading) return
        _uiState.update { it.copy(isEditing = true) }
    }

    fun finishEditing() {
        if (isClosing) return
        _uiState.update { it.copy(isEditing = false) }
    }

    fun showCreateMapDialog() {
        if (isClosing) return
        _uiState.update {
            it.copy(
                showCreateMapDialog = true,
                createMapForm = CreateMapFormState()
            )
        }
    }

    fun dismissCreateMapDialog() {
        if (isClosing) return
        if (_uiState.value.createMapForm.isCreating) return
        _uiState.update { it.copy(showCreateMapDialog = false) }
    }

    fun updateCreateMapForm(form: CreateMapFormState) {
        if (isClosing) return
        _uiState.update { it.copy(createMapForm = form.copy(error = null)) }
    }

    fun createMap() {
        if (isClosing) return
        val form = _uiState.value.createMapForm
        if (!form.canCreate) {
            _uiState.update {
                it.copy(
                    createMapForm = form.copy(
                        error = "Enter a name and valid latitude/longitude."
                    )
                )
            }
            return
        }
        val latitude = form.latitude.toDoubleOrNull() ?: return
        val longitude = form.longitude.toDoubleOrNull() ?: return
        _uiState.update {
            it.copy(createMapForm = form.copy(isCreating = true, error = null))
        }
        createMapJob = scope.launch {
            try {
                val map = repository.createMap(
                    name = form.name.trim(),
                    center = GeoCoordinate(latitude, longitude)
                )
                _uiState.update {
                    it.copy(
                        showCreateMapDialog = false,
                        createMapForm = CreateMapFormState()
                    )
                }
                selectMap(map.id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        createMapForm = form.copy(
                            isCreating = false,
                            error = error.message ?: "Unable to create map"
                        )
                    )
                }
            }
        }
    }

    fun importMap(fileName: String, geoJsonContents: String) {
        if (isClosing || importMapJob?.isActive == true) return
        _uiState.update { it.copy(isImporting = true, errorMessage = null) }
        importMapJob = scope.launch {
            var createdMapId: String? = null
            try {
                val imported = GeoJsonShapeCodec.decodeMap(geoJsonContents, fileName)
                val map = repository.createMap(imported.name, imported.center)
                createdMapId = map.id
                repository.saveDocument(
                    MapDocument(
                        mapId = map.id,
                        camera = CameraPosition(imported.center, DEFAULT_MAP_ZOOM),
                        shapes = imported.shapes,
                    )
                )
                selectMap(map.id)
                _uiState.update { it.copy(isImporting = false) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                createdMapId?.let { id -> runCatching { repository.deleteMap(id) } }
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        errorMessage = error.message ?: "Unable to import GeoJSON map",
                    )
                }
            }
        }
    }

    fun persistDebounced(document: MapDocument) {
        scheduleSave(document, debounceMillis = cameraSaveDebounceMillis)
    }

    fun persistNow(document: MapDocument) {
        publishLatest(document)
        scheduleSave(document, debounceMillis = 0)
    }

    private fun publishLatest(document: MapDocument) {
        _uiState.update { current ->
            if (current.selectedMapId == document.mapId &&
                current.selectedDocument != null &&
                current.selectedDocument != document
            ) current.copy(selectedDocument = document) else current
        }
    }

    private fun scheduleSave(
        document: MapDocument,
        debounceMillis: Long
    ) {
        if (isClosing) return
        val mapId = document.mapId
        pendingDocuments.update { it + (mapId to document) }
        val version = (saveVersions.value[mapId] ?: 0L) + 1L
        saveVersions.update { current -> current + (mapId to version) }
        saveJobs[mapId]?.cancel()
        saveJobs[mapId] = scope.launch {
            if (debounceMillis > 0) delay(debounceMillis)
            persistPendingDocument(mapId, version)
        }
    }

    private suspend fun persistPendingDocument(
        mapId: String,
        expectedVersion: Long
    ) {
        try {
            saveMutex.lock()
            try {
                if (saveVersions.value[mapId] != expectedVersion) return
                val document = pendingDocuments.value[mapId] ?: return
                repository.saveDocument(document)
                if (saveVersions.value[mapId] == expectedVersion) {
                    pendingDocuments.update { it - mapId }
                }
            } finally {
                saveMutex.unlock()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _uiState.update { current ->
                current.copy(
                    errorMessage = error.message ?: "Unable to save map"
                )
            }
        }
    }

    fun clearError() {
        if (isClosing) return
        _uiState.update { it.copy(errorMessage = null) }
    }

    override fun onCleared() {
        shutdown()
    }

    internal fun shutdown(): Job {
        shutdownJob?.let { return it }
        isClosing = true
        selectionJob?.cancel()
        val job = scope.launch {
            initializationJob?.join()
            createMapJob?.join()
            importMapJob?.join()
            selectionJob?.cancelAndJoin()
            observationJob?.cancelAndJoin()

            try {
                val outstandingSaveJobs = saveJobs.values.toList()
                outstandingSaveJobs.forEach { it.cancelAndJoin() }
                saveJobs.clear()
                saveMutex.lock()
                try {
                    val documentsToFlush = pendingDocuments.value
                    val failedDocuments = mutableMapOf<String, MapDocument>()
                    documentsToFlush.forEach { (mapId, document) ->
                        try {
                            repository.saveDocument(document)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            failedDocuments[mapId] = document
                            _uiState.update { current ->
                                current.copy(
                                    errorMessage = error.message ?: "Unable to flush map changes"
                                )
                            }
                        }
                    }
                    pendingDocuments.value = failedDocuments
                } finally {
                    saveMutex.unlock()
                }
            } finally {
                try {
                    tileLoader.close()
                } finally {
                    try {
                        repository.close()
                    } finally {
                        scope.cancel()
                    }
                }
            }
        }
        shutdownJob = job
        return job
    }
}
