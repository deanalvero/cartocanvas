package io.github.deanalvero.cartocanvas.demoapp.state

import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import io.github.deanalvero.cartocanvas.demoapp.data.InMemoryMapRepository
import io.github.deanalvero.cartocanvas.demoapp.data.LegacySnapshot
import io.github.deanalvero.cartocanvas.demoapp.data.MapDocument
import io.github.deanalvero.cartocanvas.demoapp.data.MapRepository
import io.github.deanalvero.cartocanvas.demoapp.data.shapeOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class MapsViewModelTest {

    private val geoJson = """
        {"type":"FeatureCollection","features":[
          {"type":"Feature","id":"cube-a","geometry":{"type":"Point","coordinates":[-97.7423043,30.3602697]},"properties":{"shapeType":"CUBE"}}
        ]}
    """.trimIndent()

    private class RecordingRepository(
        private val delegate: MapRepository = InMemoryMapRepository()
    ) : MapRepository by delegate {
        val events = CopyOnWriteArrayList<String>()

        override suspend fun initializeDefaultMap(
            geoJson: String,
            legacySnapshot: LegacySnapshot?,
            legacyStorageReadSucceeded: Boolean
        ) {
            events += "init"
            delegate.initializeDefaultMap(geoJson, legacySnapshot, legacyStorageReadSucceeded)
        }

        override suspend fun saveDocument(document: MapDocument) {
            events += "save"
            delegate.saveDocument(document)
        }

        override fun close() {
            events += "close"
            delegate.close()
        }
    }

    private fun newViewModel(repository: MapRepository, debounceMillis: Long = 25) = MapsViewModel(
        repository = repository,
        tileCacheDirectory = null,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        cameraSaveDebounceMillis = debounceMillis
    )

    private suspend fun awaitUntil(timeoutMillis: Long = 5_000, condition: suspend () -> Boolean) {
        withTimeout(timeoutMillis) { while (!condition()) delay(5) }
    }

    private suspend fun openNewMap(repository: MapRepository, viewModel: MapsViewModel): MapDocument {
        val map = repository.createMap("Mine", GeoCoordinate(10.0, 20.0))
        viewModel.selectMap(map.id)
        awaitUntil { viewModel.uiState.value.selectedDocument != null }
        return viewModel.uiState.value.selectedDocument!!
    }

    @Test
    fun initializeRunsOnlyOnceEvenIfTheUiAsksAgainAfterRecreation() = runBlocking<Unit> {
        val repository = RecordingRepository()
        val viewModel = newViewModel(repository)
        assertFalse(viewModel.isInitialized)

        viewModel.initialize(geoJson, legacySnapshotJson = null)
        viewModel.initialize(geoJson, legacySnapshotJson = null)
        assertTrue(viewModel.isInitialized)

        awaitUntil { viewModel.uiState.value.maps.any { it.isDefault } }
        assertEquals(1, repository.events.count { it == "init" })
        viewModel.shutdown().join()
    }

    @Test
    fun persistNowPublishesTheLatestDocumentSoARecreatedScreenRebuildsFromIt() = runBlocking<Unit> {
        val repository = RecordingRepository()
        val viewModel = newViewModel(repository)
        val opened = openNewMap(repository, viewModel)

        val edited = opened.copy(shapes = opened.shapes + shapeOf("s1", "CUBE", GeoCoordinate(10.0, 20.0)))
        viewModel.persistNow(edited)

        assertEquals(edited, viewModel.uiState.value.selectedDocument)
        awaitUntil { repository.loadDocument(opened.mapId) == edited }
        viewModel.shutdown().join()
    }

    @Test
    fun persistNowForAnotherMapDoesNotReplaceTheOpenDocument() = runBlocking<Unit> {
        val repository = RecordingRepository()
        val viewModel = newViewModel(repository)
        val opened = openNewMap(repository, viewModel)

        viewModel.persistNow(opened.copy(mapId = "some-other-map"))

        assertEquals(opened, viewModel.uiState.value.selectedDocument)
        viewModel.shutdown().join()
    }

    @Test
    fun cameraSavesAreCoalescedIntoOneWrite() = runBlocking<Unit> {
        val repository = RecordingRepository()
        val viewModel = newViewModel(repository, debounceMillis = 80)
        val opened = openNewMap(repository, viewModel)

        repeat(5) { i -> viewModel.persistDebounced(opened.copy(camera = opened.camera.copy(zoom = 10.0 + i))) }

        awaitUntil { repository.events.count { it == "save" } >= 1 }
        delay(250)
        assertEquals(1, repository.events.count { it == "save" })
        assertEquals(14.0, repository.loadDocument(opened.mapId)!!.camera.zoom, 1e-9)
        viewModel.shutdown().join()
    }

    @Test
    fun clearingFlushesPendingChangesBeforeTheRepositoryIsClosed() = runBlocking<Unit> {
        val repository = RecordingRepository()
        val viewModel = newViewModel(repository, debounceMillis = 60_000)
        val opened = openNewMap(repository, viewModel)

        viewModel.persistDebounced(opened.copy(camera = opened.camera.copy(zoom = 12.5)))
        viewModel.shutdown().join()

        val save = repository.events.indexOf("save")
        val close = repository.events.indexOf("close")
        assertTrue(save >= 0, "pending change was never saved: ${repository.events}")
        assertTrue(close > save, "repository closed before the flush: ${repository.events}")
        assertEquals(12.5, repository.loadDocument(opened.mapId)!!.camera.zoom, 1e-9)
    }

    @Test
    fun shutdownIsIdempotentAndRejectsLaterWork() = runBlocking<Unit> {
        val repository = RecordingRepository()
        val viewModel = newViewModel(repository)
        val opened = openNewMap(repository, viewModel)

        val first = viewModel.shutdown()
        assertSame(first, viewModel.shutdown())
        first.join()
        assertEquals(1, repository.events.count { it == "close" })

        val savesBefore = repository.events.count { it == "save" }
        viewModel.selectMap("anything")
        viewModel.persistNow(opened)
        delay(50)
        assertEquals(savesBefore, repository.events.count { it == "save" })
    }

    @Test
    fun importingGeoJsonCreatesPersistsAndSelectsANewMap() = runBlocking<Unit> {
        val repository = InMemoryMapRepository()
        val viewModel = newViewModel(repository)
        viewModel.initialize(geoJson, legacySnapshotJson = null)
        awaitUntil { viewModel.uiState.value.maps.any { it.isDefault } }

        val importedGeoJson = """
            {"type":"FeatureCollection","name":"Imported park","features":[
              {"type":"Feature","id":"park-cube","geometry":{"type":"Point","coordinates":[-80.0,40.0]},"properties":{"shapeType":"CUBE"}}
            ]}
        """.trimIndent()
        viewModel.importMap("park.geojson", importedGeoJson)

        awaitUntil { viewModel.uiState.value.selectedMap?.name == "Imported park" && viewModel.uiState.value.selectedDocument != null }
        val state = viewModel.uiState.value
        assertFalse(state.isImporting)
        assertEquals("park-cube", state.selectedDocument!!.shapes.single().id.value)
        assertEquals(GeoCoordinate(40.0, -80.0), state.selectedMap!!.center)
        viewModel.shutdown().join()
    }

    @Test
    fun creatingAMapSelectsItWithoutAnyUiCallback() = runBlocking<Unit> {
        val repository = RecordingRepository()
        val viewModel = newViewModel(repository)

        viewModel.showCreateMapDialog()
        viewModel.updateCreateMapForm(CreateMapFormState(name = "Lake", latitude = "30.1", longitude = "-97.5"))
        viewModel.createMap()

        awaitUntil { viewModel.uiState.value.selectedMap?.name == "Lake" }
        assertFalse(viewModel.uiState.value.showCreateMapDialog)
        assertNull(viewModel.uiState.value.errorMessage)
        viewModel.shutdown().join()
    }
}
