package io.github.deanalvero.cartocanvas.demoapp.data

import io.github.deanalvero.cartocanvas.EditorSnapshot
import io.github.deanalvero.cartocanvas.GeoCoordinate
import io.github.deanalvero.cartocanvas.GeoShape3D
import io.github.deanalvero.cartocanvas.MapCameraState
import io.github.deanalvero.cartocanvas.ShapeType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.random.Random
import kotlin.math.abs

class RoomMapRepository(
    private val database: CartoCanvasDatabase
) : MapRepository {
    private val dao = database.mapDao()

    override fun observeMaps(): Flow<List<SavedMap>> =
        dao.observeMaps().map { rows ->
            rows.map { row -> row.map.toDomain(row.shapeCount) }
        }

    override suspend fun getMap(mapId: String): SavedMap? {
        val map = dao.getMap(mapId) ?: return null
        return map.toDomain(dao.getShapes(mapId).size)
    }

    override suspend fun loadDocument(mapId: String): MapDocument? {
        val map = dao.getMap(mapId)?.toDomain() ?: return null
        val savedCamera = dao.getViewState(mapId)
        val camera = savedCamera?.toDomain() ?: MapCameraState(center = map.center)
        val shapes = dao.getShapes(mapId).map(MapShapeEntity::toDomain)
        return MapDocument(mapId = mapId, camera = camera, shapes = shapes)
    }

    override suspend fun initializeDefaultMap(
        geoJson: String,
        legacySnapshot: EditorSnapshot?,
        legacyStorageReadSucceeded: Boolean
    ) {
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        val layerId = "$DEFAULT_MAP_ID-default-layer"
        val predefinedShapes = GeoJsonShapeCodec.decodePointShapes(geoJson)
        require(predefinedShapes.map { it.id }.distinct().size == predefinedShapes.size) {
            "Default GeoJSON feature IDs must be unique"
        }

        val previousMap = dao.getMap(DEFAULT_MAP_ID)
        val previousViewState = dao.getViewState(DEFAULT_MAP_ID)
        val defaultMap = SavedMapEntity(
            id = DEFAULT_MAP_ID,
            name = DEFAULT_MAP_NAME,
            latitude = DEFAULT_MAP_CENTER.latitude,
            longitude = DEFAULT_MAP_CENTER.longitude,
            isDefault = true,
            createdAtMillis = previousMap?.createdAtMillis ?: now,
            updatedAtMillis = previousMap?.updatedAtMillis ?: now
        )
        val defaultViewState = previousViewState ?: MapViewStateEntity(
            mapId = DEFAULT_MAP_ID,
            centerLatitude = DEFAULT_MAP_CENTER.latitude,
            centerLongitude = DEFAULT_MAP_CENTER.longitude,
            zoom = 16.5
        )
        val defaultLayer = MapLayerEntity(
            id = layerId,
            mapId = DEFAULT_MAP_ID,
            name = "Predefined shapes",
            sortOrder = 0,
            visible = true,
            locked = true
        )

        dao.seedDefaultMap(
            map = defaultMap,
            viewState = defaultViewState,
            layer = defaultLayer,
            shapes = predefinedShapes.map { it.toEntity(DEFAULT_MAP_ID, layerId) }
        )

        if (legacyStorageReadSucceeded) {
            migrateLegacySnapshotIfNeeded(legacySnapshot, now)
        }
    }

    private suspend fun migrateLegacySnapshotIfNeeded(
        legacySnapshot: EditorSnapshot?,
        now: Long
    ) {
        val migrationKey = "legacy_editor_snapshot_migrated_v1"
        if (dao.getMetadata(migrationKey)?.value == "true") return

        val hasLegacyContent = legacySnapshot?.let { snapshot ->
            snapshot.shapes.isNotEmpty() || !snapshot.isUntouchedLegacyDefault()
        } == true

        if (legacySnapshot != null && hasLegacyContent &&
            dao.getMap("legacy-imported-map") == null
        ) {
            val id = "legacy-imported-map"
            val layerId = "$id-default-layer"
            val map = SavedMapEntity(
                id = id,
                name = "Imported map",
                latitude = legacySnapshot.camera.center.latitude,
                longitude = legacySnapshot.camera.center.longitude,
                isDefault = false,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            dao.createUserMapWithDocument(
                map = map,
                viewState = legacySnapshot.camera.toEntity(id),
                layer = MapLayerEntity(
                    id = layerId,
                    mapId = id,
                    name = "Objects",
                    sortOrder = 0,
                    visible = true,
                    locked = false
                ),
                shapes = legacySnapshot.shapes.map { it.toEntity(id, layerId) }
            )
        }
        dao.upsertMetadata(
            AppMetadataEntity(key = migrationKey, value = "true")
        )
    }

    override suspend fun createMap(name: String, center: GeoCoordinate): SavedMap {
        require(name.isNotBlank()) { "Map name cannot be blank" }
        require(center.latitude.isFinite() && center.latitude in -90.0..90.0) {
            "Latitude must be between -90 and 90"
        }
        require(center.longitude.isFinite() && center.longitude in -180.0..180.0) {
            "Longitude must be between -180 and 180"
        }
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        val id = newMapId()
        val layerId = "$id-default-layer"
        val map = SavedMapEntity(
            id = id,
            name = name.trim(),
            latitude = center.latitude,
            longitude = center.longitude,
            isDefault = false,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        dao.createUserMap(
            map = map,
            viewState = MapViewStateEntity(
                mapId = id,
                centerLatitude = center.latitude,
                centerLongitude = center.longitude,
                zoom = 16.5
            ),
            layer = MapLayerEntity(
                id = layerId,
                mapId = id,
                name = "Objects",
                sortOrder = 0,
                visible = true,
                locked = false
            )
        )
        return map.toDomain(shapeCount = 0)
    }

    override suspend fun saveCamera(mapId: String, camera: MapCameraState) {
        if (dao.getMap(mapId) == null) return
        dao.saveCameraState(camera.toEntity(mapId))
    }

    override suspend fun saveSnapshot(mapId: String, snapshot: EditorSnapshot) {
        val map = dao.getMap(mapId) ?: return
        val camera = snapshot.camera.toEntity(mapId)
        val existingShapes = dao.getShapes(mapId).map(MapShapeEntity::toDomain)
        if (map.isDefault) {
            require(existingShapes == snapshot.shapes) {
                "The default map's predefined shapes cannot be edited"
            }
            dao.saveCameraState(camera)
            return
        }

        val existingLayer = dao.getLayers(mapId).firstOrNull()
        val layer = existingLayer ?: MapLayerEntity(
            id = "$mapId-default-layer",
            mapId = mapId,
            name = "Objects",
            sortOrder = 0,
            visible = true,
            locked = false
        )
        val newShapes = snapshot.shapes.map { it.toEntity(mapId, layer.id) }
        val contentChanged = existingShapes != snapshot.shapes
        val updatedMap = if (contentChanged) {
            map.copy(updatedAtMillis = kotlin.time.Clock.System.now().toEpochMilliseconds())
        } else {
            map
        }
        dao.replaceUserDocument(
            map = updatedMap,
            mapId = mapId,
            viewState = camera,
            layer = layer,
            shapes = newShapes
        )
    }

    override suspend fun deleteMap(mapId: String) {
        val map = dao.getMap(mapId) ?: return
        require(!map.isDefault) { "The default map cannot be deleted" }
        dao.deleteUserMap(mapId)
    }

    private suspend fun newMapId(): String {
        while (true) {
            val candidate = "map-${Random.nextLong().toString(16)}"
            if (dao.getMap(candidate) == null) return candidate
        }
    }

    override fun close() {
        database.close()
    }
}

private fun SavedMapEntity.toDomain(shapeCount: Int = 0) = SavedMap(
    id = id,
    name = name,
    center = GeoCoordinate(latitude, longitude),
    isDefault = isDefault,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
    shapeCount = shapeCount
)

private fun MapViewStateEntity.toDomain() = MapCameraState(
    center = GeoCoordinate(centerLatitude, centerLongitude),
    zoom = zoom,
    bearing = bearing,
    pitch = pitch
)

private fun MapCameraState.toEntity(mapId: String) = MapViewStateEntity(
    mapId = mapId,
    centerLatitude = center.latitude,
    centerLongitude = center.longitude,
    zoom = zoom,
    bearing = bearing,
    pitch = pitch
)

private fun GeoShape3D.toEntity(mapId: String, layerId: String) = MapShapeEntity(
    id = id,
    mapId = mapId,
    layerId = layerId,
    type = type.name,
    latitude = anchor.latitude,
    longitude = anchor.longitude,
    widthMeters = widthMeters,
    depthMeters = depthMeters,
    heightMeters = heightMeters,
    elevationMeters = elevationMeters,
    rotationDegrees = rotationDegrees,
    colorHex = colorHex
)

private fun MapShapeEntity.toDomain() = GeoShape3D(
    id = id,
    type = ShapeType.valueOf(type),
    anchor = GeoCoordinate(latitude, longitude),
    widthMeters = widthMeters,
    depthMeters = depthMeters,
    heightMeters = heightMeters,
    rotationDegrees = rotationDegrees,
    colorHex = colorHex,
    elevationMeters = elevationMeters
)

internal fun EditorSnapshot.isUntouchedLegacyDefault(): Boolean {
    val previousDefaultCenters = listOf(
        GeoCoordinate(30.3602142, -97.7429507),
        DEFAULT_MAP_CENTER
    )
    val atKnownDefaultCenter = previousDefaultCenters.any { oldCenter ->
        abs(camera.center.latitude - oldCenter.latitude) < 1e-7 &&
            abs(camera.center.longitude - oldCenter.longitude) < 1e-7
    }
    return shapes.isEmpty() &&
        atKnownDefaultCenter &&
        abs(camera.zoom - 16.5) < 1e-7 &&
        abs(camera.bearing) < 1e-7 &&
        abs(camera.pitch) < 1e-7
}
