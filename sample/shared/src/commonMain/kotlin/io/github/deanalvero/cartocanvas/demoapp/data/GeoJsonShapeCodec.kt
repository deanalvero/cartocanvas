package io.github.deanalvero.cartocanvas.demoapp.data

import io.github.deanalvero.cartocanvas.Shape3D
import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import io.github.deanalvero.cartocanvas.core.ResizableGeometry
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class ImportedGeoJsonMap(
    val name: String,
    val center: GeoCoordinate,
    val shapes: List<Shape3D>,
)

object GeoJsonShapeCodec {
    private val json = Json { ignoreUnknownKeys = true }
    private val exportJson = Json { prettyPrint = true; prettyPrintIndent = "  " }

    fun encodePointShapes(shapes: List<Shape3D>, collectionName: String): String {
        val features = buildJsonArray {
            shapes.forEach { shape ->
                val size = shape.geometry as? ResizableGeometry
                    ?: error("GeoJSON export does not support ${shape.geometry::class.simpleName}")
                val anchor = shape.placement.anchor

                add(
                    buildJsonObject {
                        put("type", JsonPrimitive("Feature"))
                        put("id", JsonPrimitive(shape.id.value))
                        put(
                            "geometry",
                            buildJsonObject {
                                put("type", JsonPrimitive("Point"))
                                put(
                                    "coordinates",
                                    buildJsonArray {
                                        add(JsonPrimitive(anchor.longitude))
                                        add(JsonPrimitive(anchor.latitude))
                                    }
                                )
                            }
                        )
                        put(
                            "properties",
                            buildJsonObject {
                                put("shapeType", JsonPrimitive(ShapeKinds.typeOf(shape.geometry)))
                                put("widthMeters", JsonPrimitive(size.size.width))
                                put("depthMeters", JsonPrimitive(size.size.depth))
                                put("heightMeters", JsonPrimitive(size.size.height))
                                put("rotationDegrees", JsonPrimitive(shape.placement.headingDegrees))
                                put("colorHex", JsonPrimitive(shape.style.fill.toHex()))
                                put("elevationMeters", JsonPrimitive(shape.placement.elevationMeters))
                            }
                        )
                    }
                )
            }
        }

        val collection = buildJsonObject {
            put("type", JsonPrimitive("FeatureCollection"))
            put("name", JsonPrimitive(collectionName))
            put("features", features)
        }
        return exportJson.encodeToString(JsonElement.serializer(), collection)
    }

    fun decodeMap(source: String, fallbackFileName: String): ImportedGeoJsonMap {
        val root = json.parseToJsonElement(source).jsonObject
        require(root["type"]?.jsonPrimitive?.content == "FeatureCollection") {
            "GeoJSON must be a FeatureCollection"
        }

        val shapes = decodePointShapes(source)
        require(shapes.isNotEmpty()) { "GeoJSON contains no CartoCanvas map features" }

        val collectionName = root["name"]?.jsonPrimitive?.content
            ?.trim()
            ?.takeIf(String::isNotEmpty)
        val fallbackName = fallbackFileName
            .substringAfterLast('/')
            .substringBeforeLast('.', fallbackFileName)
            .replace(Regex("[-_]+"), " ")
            .trim()
            .ifBlank { "Imported map" }

        val latitudes = shapes.map { it.placement.anchor.latitude }
        val longitudes = shapes.map { it.placement.anchor.longitude }
        val center = GeoCoordinate(
            latitude = (latitudes.minOrNull()!! + latitudes.maxOrNull()!!) / 2.0,
            longitude = (longitudes.minOrNull()!! + longitudes.maxOrNull()!!) / 2.0,
        )

        return ImportedGeoJsonMap(
            name = collectionName ?: fallbackName,
            center = center,
            shapes = shapes,
        )
    }

    fun decodePointShapes(source: String): List<Shape3D> {
        val root = json.parseToJsonElement(source).jsonObject
        require(root["type"]?.jsonPrimitive?.content == "FeatureCollection") {
            "Default GeoJSON must be a FeatureCollection"
        }

        val features = root["features"]?.jsonArray
            ?: error("GeoJSON FeatureCollection is missing features")

        return features.map { featureElement ->
            val feature = featureElement.jsonObject
            val geometry = feature["geometry"]?.jsonObject
                ?: error("GeoJSON feature is missing geometry")
            require(geometry["type"]?.jsonPrimitive?.content == "Point") {
                "CartoCanvas shape features must use Point geometry"
            }
            val coordinates = geometry["coordinates"]?.jsonArray
                ?: error("GeoJSON Point is missing coordinates")
            require(coordinates.size >= 2) { "GeoJSON coordinates need longitude and latitude" }

            val longitude = coordinates[0].jsonPrimitive.double
            val latitude = coordinates[1].jsonPrimitive.double
            require(latitude in -90.0..90.0 && longitude in -180.0..180.0) {
                "GeoJSON feature has an invalid geographic coordinate"
            }

            val properties = feature["properties"]?.jsonObject
                ?: error("GeoJSON feature is missing properties")
            val id = feature["id"]?.jsonPrimitive?.content
                ?: properties["id"]?.jsonPrimitive?.content
                ?: error("GeoJSON feature is missing an id")
            val shapeType = properties["shapeType"]?.jsonPrimitive?.content
                ?: error("GeoJSON feature is missing shapeType")

            shapeOf(
                id = id,
                type = shapeType,
                anchor = GeoCoordinate(latitude, longitude),
                widthMeters = properties["widthMeters"]?.jsonPrimitive?.double ?: 24.0,
                depthMeters = properties["depthMeters"]?.jsonPrimitive?.double ?: 20.0,
                heightMeters = properties["heightMeters"]?.jsonPrimitive?.double ?: 16.0,
                rotationDegrees = properties["rotationDegrees"]?.jsonPrimitive?.double ?: 0.0,
                colorHex = properties["colorHex"]?.jsonPrimitive?.content ?: DEFAULT_SHAPE_COLOR_HEX,
                elevationMeters = properties["elevationMeters"]?.jsonPrimitive?.double ?: 0.0
            )
        }
    }
}
