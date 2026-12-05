package io.github.deanalvero.cartocanvas.demoapp.data

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor

@Entity(tableName = "saved_maps")
data class SavedMapEntity(
    @PrimaryKey val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val isDefault: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "map_view_states",
    foreignKeys = [
        ForeignKey(
            entity = SavedMapEntity::class,
            parentColumns = ["id"],
            childColumns = ["mapId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["mapId"], name = "index_map_view_states_mapId")]
)
data class MapViewStateEntity(
    @PrimaryKey val mapId: String,
    val centerLatitude: Double,
    val centerLongitude: Double,
    val zoom: Double,
    val bearing: Double = 0.0,
    val pitch: Double = 0.0
)

@Entity(
    tableName = "map_layers",
    foreignKeys = [
        ForeignKey(
            entity = SavedMapEntity::class,
            parentColumns = ["id"],
            childColumns = ["mapId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["mapId"], name = "index_map_layers_mapId")]
)
data class MapLayerEntity(
    @PrimaryKey val id: String,
    val mapId: String,
    val name: String,
    val sortOrder: Int,
    val visible: Boolean = true,
    val locked: Boolean = false
)

@Entity(
    tableName = "map_shapes",
    foreignKeys = [
        ForeignKey(
            entity = SavedMapEntity::class,
            parentColumns = ["id"],
            childColumns = ["mapId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MapLayerEntity::class,
            parentColumns = ["id"],
            childColumns = ["layerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["mapId"], name = "index_map_shapes_mapId"),
        Index(value = ["layerId"], name = "index_map_shapes_layerId")
    ]
)
data class MapShapeEntity(
    @PrimaryKey val id: String,
    val mapId: String,
    val layerId: String,
    val type: String,
    val latitude: Double,
    val longitude: Double,
    val widthMeters: Double,
    val depthMeters: Double,
    val heightMeters: Double,
    val elevationMeters: Double,
    val rotationDegrees: Double,
    val colorHex: String
)

@Entity(tableName = "app_metadata")
data class AppMetadataEntity(
    @PrimaryKey val key: String,
    val value: String
)

data class SavedMapListRow(
    @Embedded val map: SavedMapEntity,
    val shapeCount: Int
)

@Database(
    entities = [
        SavedMapEntity::class,
        MapViewStateEntity::class,
        MapLayerEntity::class,
        MapShapeEntity::class,
        AppMetadataEntity::class
    ],
    version = 1,
    exportSchema = true
)
@ConstructedBy(CartoCanvasDatabaseConstructor::class)
abstract class CartoCanvasDatabase : RoomDatabase() {
    abstract fun mapDao(): MapDao
}

@Suppress("KotlinNoActualForExpect")
expect object CartoCanvasDatabaseConstructor :
    RoomDatabaseConstructor<CartoCanvasDatabase> {
    override fun initialize(): CartoCanvasDatabase
}
