package io.github.deanalvero.cartocanvas.demoapp.data

import io.github.deanalvero.cartocanvas.EditorSnapshot
import io.github.deanalvero.cartocanvas.GeoCoordinate
import io.github.deanalvero.cartocanvas.MapCameraState
import io.github.deanalvero.cartocanvas.ShapeType

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

import kotlin.random.Random

class InMemoryMapRepository : MapRepository {

    private val mutex = Mutex()

    private val maps = linkedMapOf<String, SavedMap>()

    private val documents = linkedMapOf<String, MapDocument>()

    private val _maps = MutableStateFlow<List<SavedMap>>(emptyList())

    private var legacyMigrationCompleted = false

    override fun observeMaps(): Flow<List<SavedMap>> = _maps.asStateFlow()

    override suspend fun getMap(
        mapId: String
    ): SavedMap? = mutex.withLock {
        maps[mapId]
    }

    override suspend fun loadDocument(
        mapId: String
    ): MapDocument? = mutex.withLock {
        documents[mapId]?.copy(
            shapes = documents[mapId]!!.shapes.toList()
        )
    }

    override suspend fun initializeDefaultMap(
        geoJson: String,
        legacySnapshot: EditorSnapshot?,
        legacyStorageReadSucceeded: Boolean
    ) {
        val predefinedShapes = GeoJsonShapeCodec.decodePointShapes(geoJson)
        mutex.withLock {
            val now = nowMillis()

            val previousMap = maps[DEFAULT_MAP_ID]
            val previousDocument = documents[DEFAULT_MAP_ID]

            maps[DEFAULT_MAP_ID] = SavedMap(
                id = DEFAULT_MAP_ID,
                name = DEFAULT_MAP_NAME,
                center = DEFAULT_MAP_CENTER,
                isDefault = true,
                createdAtMillis =
                    previousMap?.createdAtMillis ?: now,
                updatedAtMillis =
                    previousMap?.updatedAtMillis ?: now,
                shapeCount = predefinedShapes.size
            )

            documents[DEFAULT_MAP_ID] = MapDocument(
                mapId = DEFAULT_MAP_ID,
                camera = previousDocument?.camera
                    ?: MapCameraState(
                        center = DEFAULT_MAP_CENTER,
                        zoom = 16.5
                    ),
                shapes = predefinedShapes
            )

            if (
                legacyStorageReadSucceeded &&
                !legacyMigrationCompleted
            ) {
                migrateLegacySnapshot(
                    legacySnapshot,
                    now
                )

                legacyMigrationCompleted = true
            }

            publishMaps()
        }
    }

    private fun migrateLegacySnapshot(
        snapshot: EditorSnapshot?,
        now: Long
    ) {

        val hasLegacyContent = snapshot?.let {
            it.shapes.isNotEmpty() ||
                    !it.isUntouchedLegacyDefault()
        } == true

        if (!hasLegacyContent) return

        if (maps.containsKey("legacy-imported-map")) return

        val legacy = snapshot ?: return

        val id = "legacy-imported-map"

        maps[id] = SavedMap(
            id = id,
            name = "Imported map",
            center = legacy.camera.center,
            isDefault = false,
            createdAtMillis = now,
            updatedAtMillis = now,
            shapeCount = legacy.shapes.size
        )

        documents[id] = MapDocument(
            mapId = id,
            camera = legacy.camera,
            shapes = legacy.shapes.toList()
        )
    }

    override suspend fun createMap(
        name: String,
        center: GeoCoordinate
    ): SavedMap = mutex.withLock {

        require(name.isNotBlank()) {
            "Map name cannot be blank"
        }

        require(
            center.latitude.isFinite() &&
                    center.latitude in -90.0..90.0
        ) {
            "Invalid latitude"
        }

        require(
            center.longitude.isFinite() &&
                    center.longitude in -180.0..180.0
        ) {
            "Invalid longitude"
        }

        val now = nowMillis()
        val id = newMapId()

        val map = SavedMap(
            id = id,
            name = name.trim(),
            center = center,
            isDefault = false,
            createdAtMillis = now,
            updatedAtMillis = now,
            shapeCount = 0
        )

        maps[id] = map

        documents[id] = MapDocument(
            mapId = id,
            camera = MapCameraState(
                center = center,
                zoom = 16.5
            ),
            shapes = emptyList()
        )

        publishMaps()

        map
    }

    override suspend fun saveCamera(
        mapId: String,
        camera: MapCameraState
    ) = mutex.withLock {

        val document = documents[mapId] ?: return@withLock

        documents[mapId] = document.copy(
            camera = camera
        )
    }

    override suspend fun saveSnapshot(
        mapId: String,
        snapshot: EditorSnapshot
    ) = mutex.withLock {

        val map = maps[mapId] ?: return@withLock

        val existing = documents[mapId]
            ?: return@withLock

        if (map.isDefault) {
            require(existing.shapes == snapshot.shapes) {
                "Default map shapes cannot be edited"
            }

            documents[mapId] = existing.copy(
                camera = snapshot.camera
            )

            return@withLock
        }

        val contentChanged =
            existing.shapes != snapshot.shapes

        documents[mapId] = MapDocument(
            mapId = mapId,
            camera = snapshot.camera,
            shapes = snapshot.shapes.toList()
        )

        if (contentChanged) {
            maps[mapId] = map.copy(
                updatedAtMillis = nowMillis(),
                shapeCount = snapshot.shapes.size
            )

            publishMaps()
        }
    }

    override suspend fun deleteMap(
        mapId: String
    ) = mutex.withLock {

        val map = maps[mapId] ?: return@withLock

        require(!map.isDefault) {
            "The default map cannot be deleted"
        }

        maps.remove(mapId)
        documents.remove(mapId)

        publishMaps()
    }

    private fun newMapId(): String {
        while (true) {
            val candidate =
                "map-${Random.nextLong().toString(16)}"

            if (!maps.containsKey(candidate)) {
                return candidate
            }
        }
    }

    private fun publishMaps() {
        _maps.value = maps.values.sortedWith(
            compareByDescending<SavedMap> { it.isDefault }
                .thenByDescending { it.updatedAtMillis }
        )
    }

    private fun nowMillis(): Long = kotlin.time.Clock.System.now().toEpochMilliseconds()
}