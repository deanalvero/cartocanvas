package io.github.deanalvero.cartocanvas.demoapp.data

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MapDao {
    @Query(
        """
        SELECT saved_maps.*,
               (SELECT COUNT(*) FROM map_shapes WHERE map_shapes.mapId = saved_maps.id) AS shapeCount
        FROM saved_maps
        ORDER BY CASE WHEN isDefault = 1 THEN 0 ELSE 1 END,
                 updatedAtMillis DESC,
                 name COLLATE NOCASE ASC
        """
    )
    fun observeMaps(): Flow<List<SavedMapListRow>>

    @Query("SELECT * FROM saved_maps WHERE id = :mapId LIMIT 1")
    suspend fun getMap(mapId: String): SavedMapEntity?

    @Upsert
    suspend fun upsertMap(map: SavedMapEntity)

    @Query("DELETE FROM saved_maps WHERE id = :mapId AND isDefault = 0")
    suspend fun deleteUserMap(mapId: String)

    @Query("SELECT * FROM map_view_states WHERE mapId = :mapId LIMIT 1")
    suspend fun getViewState(mapId: String): MapViewStateEntity?

    @Upsert
    suspend fun upsertViewState(viewState: MapViewStateEntity)

    @Query("SELECT * FROM map_layers WHERE mapId = :mapId ORDER BY sortOrder ASC")
    suspend fun getLayers(mapId: String): List<MapLayerEntity>

    @Upsert
    suspend fun upsertLayer(layer: MapLayerEntity)

    @Query("SELECT * FROM map_shapes WHERE mapId = :mapId ORDER BY id ASC")
    suspend fun getShapes(mapId: String): List<MapShapeEntity>

    @Upsert
    suspend fun upsertShapes(shapes: List<MapShapeEntity>)

    @Query("DELETE FROM map_shapes WHERE mapId = :mapId")
    suspend fun deleteShapesForMap(mapId: String)

    @Upsert
    suspend fun upsertMetadata(value: AppMetadataEntity)

    @Query("SELECT * FROM app_metadata WHERE `key` = :key LIMIT 1")
    suspend fun getMetadata(key: String): AppMetadataEntity?

    @Transaction
    suspend fun seedDefaultMap(
        map: SavedMapEntity,
        viewState: MapViewStateEntity,
        layer: MapLayerEntity,
        shapes: List<MapShapeEntity>
    ) {
        upsertMap(map)
        upsertViewState(viewState)
        upsertLayer(layer)
        deleteShapesForMap(map.id)
        if (shapes.isNotEmpty()) upsertShapes(shapes)
    }

    @Transaction
    suspend fun createUserMap(
        map: SavedMapEntity,
        viewState: MapViewStateEntity,
        layer: MapLayerEntity
    ) {
        upsertMap(map)
        upsertViewState(viewState)
        upsertLayer(layer)
    }

    @Transaction
    suspend fun saveCameraState(
        viewState: MapViewStateEntity
    ) {
        upsertViewState(viewState)
    }

    @Transaction
    suspend fun replaceUserDocument(
        map: SavedMapEntity,
        mapId: String,
        viewState: MapViewStateEntity,
        layer: MapLayerEntity,
        shapes: List<MapShapeEntity>
    ) {
        upsertMap(map)
        upsertViewState(viewState)
        upsertLayer(layer)
        deleteShapesForMap(mapId)
        if (shapes.isNotEmpty()) upsertShapes(shapes)
    }

    @Transaction
    suspend fun createUserMapWithDocument(
        map: SavedMapEntity,
        viewState: MapViewStateEntity,
        layer: MapLayerEntity,
        shapes: List<MapShapeEntity>
    ) {
        upsertMap(map)
        upsertViewState(viewState)
        upsertLayer(layer)
        if (shapes.isNotEmpty()) upsertShapes(shapes)
    }
}
