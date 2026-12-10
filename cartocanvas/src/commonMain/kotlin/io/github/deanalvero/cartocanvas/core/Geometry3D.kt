package io.github.deanalvero.cartocanvas.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

public data class Vec2(val x: Double, val y: Double)

public data class Vec3(val x: Double, val y: Double, val z: Double) {
    internal fun length(): Double = sqrt(x * x + y * y + z * z)
    internal fun normalized(): Vec3 = length().let { if (it == 0.0) this else Vec3(x / it, y / it, z / it) }
    public infix fun dot(o: Vec3): Double = x * o.x + y * o.y + z * o.z
}

public class MeshFace(
    vertexIndices: List<Int>,
    public val materialColorArgb: Int? = null,
) {
    public val vertexIndices: List<Int> = vertexIndices.toList()

    init { require(this.vertexIndices.size >= 3) { "a face needs at least 3 vertices" } }
}

public class Mesh internal constructor(
    public val vertices: List<Vec3>,
    public val faces: List<MeshFace>,
) {
    init { require(vertices.isNotEmpty()) { "a mesh needs at least one vertex" } }

    public val footprintMeters: Double =
        maxOf(vertices.maxOf { it.x } - vertices.minOf { it.x }, vertices.maxOf { it.y } - vertices.minOf { it.y })

    public val heightMeters: Double = vertices.maxOf { it.z }

    public fun faceNormal(face: MeshFace): Vec3 = newellNormal(face.vertexIndices.map { vertices[it] })
}

public class MeshBuilder internal constructor() {
    private val vertices = mutableListOf<Vec3>()
    private val faces = mutableListOf<MeshFace>()

    public fun vertex(x: Double, y: Double, z: Double): Int {
        vertices += Vec3(x, y, z)
        return vertices.lastIndex
    }

    public fun face(vararg indices: Int) { faces += MeshFace(indices.toList()) }
    public fun face(indices: List<Int>, materialColorArgb: Int? = null) {
        faces += MeshFace(indices, materialColorArgb)
    }

    internal fun build(): Mesh {
        faces.forEach { f -> require(f.vertexIndices.all { it in vertices.indices }) { "face references a missing vertex" } }
        return Mesh(vertices.toList(), faces.toList())
    }
}

public fun buildMesh(block: MeshBuilder.() -> Unit): Mesh = MeshBuilder().apply(block).build()

public interface Geometry3D {
    public fun createMesh(): Mesh
}

public data class Size3D(val width: Double, val depth: Double, val height: Double) {
    init { require(width > 0 && depth > 0 && height > 0 && width.isFinite() && depth.isFinite() && height.isFinite()) { "size must be positive and finite" } }
}

public interface ResizableGeometry : Geometry3D {
    public val size: Size3D
    public fun resizedTo(size: Size3D): ResizableGeometry
}

public class MeshGeometry(private val mesh: Mesh) : Geometry3D {
    override fun createMesh(): Mesh = mesh
}

public data class MeshPart(
    public val geometry: Geometry3D,
    public val offset: Vec3 = Vec3(0.0, 0.0, 0.0),
    public val headingDegrees: Double = 0.0,
    public val materialColorArgb: Int? = null,
)

public data class CompositeGeometry(public val parts: List<MeshPart>) : Geometry3D {
    init { require(parts.isNotEmpty()) { "a composite geometry needs at least one part" } }

    override fun createMesh(): Mesh = buildMesh {
        var vertexOffset = 0
        for (part in parts) {
            val source = part.geometry.createMesh()
            val baseVertex = vertexOffset
            val radians = part.headingDegrees * PI / 180.0
            val c = cos(radians)
            val s = sin(radians)
            for (point in source.vertices) {
                vertex(
                    point.x * c - point.y * s + part.offset.x,
                    point.x * s + point.y * c + part.offset.y,
                    point.z + part.offset.z,
                )
            }
            for (sourceFace in source.faces) {
                face(
                    sourceFace.vertexIndices.map { it + baseVertex },
                    part.materialColorArgb ?: sourceFace.materialColorArgb,
                )
            }
            vertexOffset += source.vertices.size
        }
    }
}

public data class ConeGeometry(
    val width: Double,
    val depth: Double,
    val height: Double,
    val segments: Int = 20,
) : ResizableGeometry {
    init { require(segments >= 3) { "segments must be >= 3" } }

    override val size: Size3D get() = Size3D(width, depth, height)
    override fun resizedTo(size: Size3D): ConeGeometry = copy(width = size.width, depth = size.depth, height = size.height)

    override fun createMesh(): Mesh = buildMesh {
        val ring = IntArray(segments)
        for (i in 0 until segments) {
            val angle = 2.0 * PI * i / segments
            ring[i] = vertex(cos(angle) * width / 2.0, sin(angle) * depth / 2.0, 0.0)
        }
        val tip = vertex(0.0, 0.0, height)
        for (i in 0 until segments) {
            face(ring[i], ring[(i + 1) % segments], tip)
        }
        face(ring.reversed())
    }
}

public data class TableWithChairsGeometry(
    val width: Double = 1.8,
    val depth: Double = 2.0,
    val height: Double = 0.9,
    val chairCount: Int = 6,
) : ResizableGeometry {
    init {
        Size3D(width, depth, height)
        require(chairCount == 1 || chairCount == 6 || chairCount == 8) {
            "chairCount must be 1, 6, or 8"
        }
    }

    override val size: Size3D get() = Size3D(width, depth, height)
    override fun resizedTo(size: Size3D): TableWithChairsGeometry =
        copy(width = size.width, depth = size.depth, height = size.height)

    override fun createMesh(): Mesh {
        val twoSidedLayout = chairCount == 6 || chairCount == 8
        val referenceWidth = when (chairCount) {
            1 -> 1.2
            6 -> 1.8
            else -> 2.4
        }
        val referenceDepth = if (twoSidedLayout) 2.0 else 1.3
        val scaleX = width / referenceWidth
        val scaleY = depth / referenceDepth
        val scaleZ = height / 0.9

        val parts = mutableListOf<MeshPart>()
        fun addBox(boxWidth: Double, boxDepth: Double, boxHeight: Double, x: Double, y: Double, z: Double) {
            parts += MeshPart(BoxGeometry(boxWidth, boxDepth, boxHeight), Vec3(x, y, z))
        }

        val topWidth = width
        val topDepth = (if (twoSidedLayout) 0.9 else 0.75) * scaleY
        val tableCenterY = if (twoSidedLayout) 0.0 else -(depth - topDepth) / 2.0
        val topThickness = 0.04 * scaleZ
        val topZ = 0.75 * scaleZ
        val tableLeg = 0.06 * minOf(scaleX, scaleY)
        addBox(topWidth, topDepth, topThickness, 0.0, tableCenterY, topZ - topThickness)
        for (xSign in listOf(-1.0, 1.0)) for (ySign in listOf(-1.0, 1.0)) {
            addBox(
                tableLeg, tableLeg, topZ - topThickness,
                xSign * topWidth * 0.42,
                tableCenterY + ySign * topDepth * 0.34,
                0.0,
            )
        }

        val seatWidth = 0.42 * scaleX
        val seatDepth = 0.42 * scaleY
        val seatThickness = 0.04 * scaleZ
        val seatZ = 0.41 * scaleZ
        val chairClearance = 0.08 * scaleY
        val seatOffsetY = topDepth / 2.0 + chairClearance + seatDepth / 2.0
        val backDepth = 0.04 * scaleY
        val backHeight = 0.45 * scaleZ
        val chairLeg = 0.035 * minOf(scaleX, scaleY)
        val chairXs = when (chairCount) {
            1 -> listOf(0.0)
            6 -> listOf(-0.60 * scaleX, 0.0, 0.60 * scaleX)
            else -> listOf(-0.90 * scaleX, -0.30 * scaleX, 0.30 * scaleX, 0.90 * scaleX)
        }
        val sides = if (twoSidedLayout) listOf(-1.0, 1.0) else listOf(1.0)

        for (side in sides) for (chairX in chairXs) {
            val chairCenterY = tableCenterY + side * seatOffsetY
            addBox(seatWidth, seatDepth, seatThickness, chairX, chairCenterY, seatZ)
            for (xSign in listOf(-1.0, 1.0)) for (ySign in listOf(-1.0, 1.0)) {
                addBox(
                    chairLeg, chairLeg, seatZ,
                    chairX + xSign * seatWidth * 0.36,
                    chairCenterY + ySign * seatDepth * 0.34,
                    0.0,
                )
            }
            addBox(
                seatWidth, backDepth, backHeight,
                chairX,
                chairCenterY + side * (seatDepth * 0.5 - backDepth * 0.5),
                seatZ + seatThickness,
            )
        }
        return CompositeGeometry(parts).createMesh()
    }
}

public data class TreeGeometry(
    val width: Double = 4.5,
    val depth: Double = 4.5,
    val height: Double = 6.0,
) : ResizableGeometry {
    init { Size3D(width, depth, height) }

    override val size: Size3D get() = Size3D(width, depth, height)
    override fun resizedTo(size: Size3D): TreeGeometry = copy(width = size.width, depth = size.depth, height = size.height)

    override fun createMesh(): Mesh {
        val trunkWidth = width * 0.07
        val trunkDepth = depth * 0.07
        val parts = listOf(
            MeshPart(
                geometry = CylinderGeometry(trunkWidth, trunkDepth, height * 0.58, segments = 12),
                materialColorArgb = 0xFF8B5A2B.toInt(),
            ),
            MeshPart(
                ConeGeometry(width, depth, height * 0.54),
                offset = Vec3(0.0, 0.0, height * 0.34),
            ),
            MeshPart(
                ConeGeometry(width * 0.76, depth * 0.76, height * 0.46),
                offset = Vec3(0.0, 0.0, height * 0.48),
            ),
            MeshPart(
                ConeGeometry(width * 0.55, depth * 0.55, height * 0.37),
                offset = Vec3(0.0, 0.0, height * 0.63),
            ),
        )
        return CompositeGeometry(parts).createMesh()
    }
}

public data class BoxGeometry(val width: Double, val depth: Double, val height: Double) : ResizableGeometry {
    override val size: Size3D get() = Size3D(width, depth, height)
    override fun resizedTo(size: Size3D): BoxGeometry = BoxGeometry(size.width, size.depth, size.height)

    override fun createMesh(): Mesh = buildMesh {
        val hw = width / 2; val hd = depth / 2
        val b0 = vertex(-hw, -hd, 0.0); val b1 = vertex(hw, -hd, 0.0)
        val b2 = vertex(hw, hd, 0.0);   val b3 = vertex(-hw, hd, 0.0)
        val t0 = vertex(-hw, -hd, height); val t1 = vertex(hw, -hd, height)
        val t2 = vertex(hw, hd, height);   val t3 = vertex(-hw, hd, height)
        face(t0, t1, t2, t3)
        face(b3, b2, b1, b0)
        face(b0, b1, t1, t0)
        face(b1, b2, t2, t1)
        face(b2, b3, t3, t2)
        face(b3, b0, t0, t3)
    }
}

public data class CylinderGeometry(
    val width: Double,
    val depth: Double,
    val height: Double,
    val segments: Int = 24,
) : ResizableGeometry {
    init { require(segments >= 3) { "segments must be >= 3" } }

    override val size: Size3D get() = Size3D(width, depth, height)
    override fun resizedTo(size: Size3D): CylinderGeometry = copy(width = size.width, depth = size.depth, height = size.height)

    override fun createMesh(): Mesh = buildMesh {
        val bottom = IntArray(segments); val top = IntArray(segments)
        for (i in 0 until segments) {
            val a = 2.0 * PI * i / segments
            val x = cos(a) * width / 2; val y = sin(a) * depth / 2
            bottom[i] = vertex(x, y, 0.0)
            top[i] = vertex(x, y, height)
        }
        for (i in 0 until segments) {
            val j = (i + 1) % segments
            face(bottom[i], bottom[j], top[j], top[i])
        }
        face(top.toList())
        face(bottom.reversed())
    }
}

public data class PyramidGeometry(val width: Double, val depth: Double, val height: Double) : ResizableGeometry {
    override val size: Size3D get() = Size3D(width, depth, height)
    override fun resizedTo(size: Size3D): PyramidGeometry = PyramidGeometry(size.width, size.depth, size.height)

    override fun createMesh(): Mesh = buildMesh {
        val hw = width / 2; val hd = depth / 2
        val b0 = vertex(-hw, -hd, 0.0); val b1 = vertex(hw, -hd, 0.0)
        val b2 = vertex(hw, hd, 0.0);   val b3 = vertex(-hw, hd, 0.0)
        val apex = vertex(0.0, 0.0, height)
        face(b0, b1, apex); face(b1, b2, apex); face(b2, b3, apex); face(b3, b0, apex)
        face(b3, b2, b1, b0)
    }
}

public data class ExtrudedFootprintGeometry(val footprint: List<Vec2>, val height: Double) : Geometry3D {
    init {
        require(footprint.size >= 3) { "footprint needs at least 3 points" }
        require(height > 0 && height.isFinite()) { "height must be positive" }
    }

    override fun createMesh(): Mesh = buildMesh {
        val ring = if (signedArea(footprint) >= 0) footprint else footprint.reversed()
        val bottom = ring.map { vertex(it.x, it.y, 0.0) }
        val top = ring.map { vertex(it.x, it.y, height) }
        for (i in ring.indices) {
            val j = (i + 1) % ring.size
            face(bottom[i], bottom[j], top[j], top[i])
        }
        face(top)
    }
}

private fun signedArea(points: List<Vec2>): Double {
    var sum = 0.0
    for (i in points.indices) {
        val a = points[i]; val b = points[(i + 1) % points.size]
        sum += a.x * b.y - b.x * a.y
    }
    return sum / 2.0
}

internal fun newellNormal(points: List<Vec3>): Vec3 {
    var nx = 0.0; var ny = 0.0; var nz = 0.0
    for (i in points.indices) {
        val c = points[i]; val n = points[(i + 1) % points.size]
        nx += (c.y - n.y) * (c.z + n.z)
        ny += (c.z - n.z) * (c.x + n.x)
        nz += (c.x - n.x) * (c.y + n.y)
    }
    return Vec3(nx, ny, nz).normalized()
}

public data class Placement(
    val anchor: GeoCoordinate,
    val elevationMeters: Double = 0.0,
    val headingDegrees: Double = 0.0,
)

public class ProjectedFace internal constructor(
    public val points: List<ScreenPoint>,
    public val normal: Vec3,
    public val depth: Double,
    public val isFrontFacing: Boolean,
    public val materialColorArgb: Int? = null,
) {
    public fun contains(p: ScreenPoint): Boolean {
        var inside = false
        var j = points.lastIndex
        for (i in points.indices) {
            val a = points[i]; val b = points[j]
            if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) inside = !inside
            j = i
        }
        return inside
    }
}

public fun MapProjection.project(mesh: Mesh, placement: Placement, localScale: Double = 1.0): List<ProjectedFace> {
    val h = placement.headingDegrees * PI / 180.0
    val cosH = cos(h); val sinH = sin(h)
    val local = mesh.vertices.map {
        Vec3(
            (it.x * cosH + it.y * sinH) * localScale,
            (-it.x * sinH + it.y * cosH) * localScale,
            it.z * localScale,
        )
    }
    val geos = local.map { offsetBy(placement.anchor, it.x, it.y) }
    val screen = local.indices.map { toScreen(geos[it], placement.elevationMeters + local[it].z) }
    val ground = local.indices.map { toScreen(geos[it], 0.0) }

    return mesh.faces.map { face ->
        val idx = face.vertexIndices
        val pts = idx.map { screen[it] }
        var area2 = 0.0
        for (i in pts.indices) {
            val a = pts[i]; val b = pts[(i + 1) % pts.size]
            area2 += a.x * b.y - b.x * a.y
        }
        ProjectedFace(
            points = pts,
            normal = newellNormal(idx.map { local[it] }),
            depth = idx.map { ground[it].y }.average(),
            isFrontFacing = area2 < 0.0,
            materialColorArgb = face.materialColorArgb,
        )
    }
}

internal fun offsetBy(anchor: GeoCoordinate, east: Double, north: Double): GeoCoordinate {
    val latRad = anchor.latitude * PI / 180.0
    val dLat = north / EARTH_RADIUS_METERS * 180.0 / PI
    val dLon = east / (EARTH_RADIUS_METERS * cos(latRad).coerceAtLeast(0.01)) * 180.0 / PI
    return GeoCoordinate((anchor.latitude + dLat).coerceIn(-90.0, 90.0), anchor.longitude + dLon)
}
