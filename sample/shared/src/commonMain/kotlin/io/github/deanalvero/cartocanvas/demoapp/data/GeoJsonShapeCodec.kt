package io.github.deanalvero.cartocanvas.demoapp.data

import io.github.deanalvero.cartocanvas.GeoCoordinate
import io.github.deanalvero.cartocanvas.GeoShape3D
import io.github.deanalvero.cartocanvas.ShapeType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object GeoJsonShapeCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun decodePointShapes(source: String): List<GeoShape3D> {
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
            val shapeType = ShapeType.valueOf(
                properties["shapeType"]?.jsonPrimitive?.content
                    ?: error("GeoJSON feature is missing shapeType")
            )

            GeoShape3D(
                id = id,
                type = shapeType,
                anchor = GeoCoordinate(latitude, longitude),
                widthMeters = properties["widthMeters"]?.jsonPrimitive?.double ?: 24.0,
                depthMeters = properties["depthMeters"]?.jsonPrimitive?.double ?: 20.0,
                heightMeters = properties["heightMeters"]?.jsonPrimitive?.double ?: 16.0,
                rotationDegrees = properties["rotationDegrees"]?.jsonPrimitive?.double ?: 0.0,
                colorHex = properties["colorHex"]?.jsonPrimitive?.content ?: "#2563EB",
                elevationMeters = properties["elevationMeters"]?.jsonPrimitive?.double ?: 0.0
            )
        }
    }
}
