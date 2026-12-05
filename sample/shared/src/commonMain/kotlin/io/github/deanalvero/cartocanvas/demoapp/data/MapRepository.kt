package io.github.deanalvero.cartocanvas.demoapp.data

import io.github.deanalvero.cartocanvas.EditorSnapshot
import io.github.deanalvero.cartocanvas.GeoCoordinate
import io.github.deanalvero.cartocanvas.GeoShape3D
import io.github.deanalvero.cartocanvas.MapCameraState
import kotlinx.coroutines.flow.Flow

const val DEFAULT_MAP_ID = "shoal-creek-default"
const val DEFAULT_MAP_NAME = "7800 Shoal Creek Blvd, Austin, TX 78758, United States"
val DEFAULT_MAP_CENTER = GeoCoordinate(30.3602697, -97.7423043)

data class SavedMap(
    val id: String,
    val name: String,
    val center: GeoCoordinate,
    val isDefault: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val shapeCount: Int = 0
)

data class MapDocument(
    val mapId: String,
    val camera: MapCameraState,
    val shapes: List<GeoShape3D>
)

interface MapRepository {
    fun observeMaps(): Flow<List<SavedMap>>
    suspend fun getMap(mapId: String): SavedMap?
    suspend fun loadDocument(mapId: String): MapDocument?
    suspend fun initializeDefaultMap(
        geoJson: String,
        legacySnapshot: EditorSnapshot? = null,
        legacyStorageReadSucceeded: Boolean = true
    )
    suspend fun createMap(name: String, center: GeoCoordinate): SavedMap
    suspend fun saveCamera(mapId: String, camera: MapCameraState)
    suspend fun saveSnapshot(mapId: String, snapshot: EditorSnapshot)
    suspend fun deleteMap(mapId: String)

    fun close() = Unit
}
