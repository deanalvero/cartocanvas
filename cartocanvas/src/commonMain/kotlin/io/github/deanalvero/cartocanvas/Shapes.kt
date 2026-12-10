package io.github.deanalvero.cartocanvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import io.github.deanalvero.cartocanvas.core.Geometry3D
import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import io.github.deanalvero.cartocanvas.core.MapProjection
import io.github.deanalvero.cartocanvas.core.Mesh
import io.github.deanalvero.cartocanvas.core.Placement
import io.github.deanalvero.cartocanvas.core.ProjectedFace
import io.github.deanalvero.cartocanvas.core.ResizableGeometry
import io.github.deanalvero.cartocanvas.core.Size3D
import io.github.deanalvero.cartocanvas.core.Vec3
import io.github.deanalvero.cartocanvas.core.project
import kotlin.jvm.JvmInline
import kotlin.math.max

@JvmInline
public value class ShapeId(public val value: String)

@Immutable
public data class ShapeStyle(
    val fill: Color = Color(0xFF2563EB),
    val outline: Color? = null,
)

@Immutable
public data class Shape3D(
    val id: ShapeId,
    val geometry: Geometry3D,
    val placement: Placement,
    val style: ShapeStyle = ShapeStyle(),
)

public fun Shape3D.movedTo(anchor: GeoCoordinate): Shape3D = copy(placement = placement.copy(anchor = anchor))

public fun Shape3D.rotatedBy(degrees: Double): Shape3D =
    copy(placement = placement.copy(headingDegrees = ((placement.headingDegrees + degrees) % 360.0 + 360.0) % 360.0))

public fun Shape3D.resizedBy(dWidth: Double = 0.0, dDepth: Double = 0.0, dHeight: Double = 0.0): Shape3D {
    val g = geometry as? ResizableGeometry ?: return this
    val s = g.size
    val next = Size3D(
        (s.width + dWidth).coerceIn(1.0, 500.0),
        (s.depth + dDepth).coerceIn(1.0, 500.0),
        (s.height + dHeight).coerceIn(1.0, 500.0),
    )
    return copy(geometry = g.resizedTo(next))
}

public class ShapeRenderContext internal constructor(
    public val projection: MapProjection,
    public val highlighted: Set<ShapeId>,
    private val meshes: MeshCache,
    private val minFootprintPx: Float,
) {
    public fun meshOf(shape: Shape3D): Mesh = meshes[shape.geometry]

    public fun facesOf(shape: Shape3D): List<ProjectedFace> = projection.shapeFaces(shape, meshOf(shape), minFootprintPx)

    public fun drawOrder(shapes: List<Shape3D>): List<Shape3D> = shapes.drawOrder(projection)
}

public fun interface ShapeRenderer {
    public fun draw(scope: DrawScope, shapes: List<Shape3D>, context: ShapeRenderContext)

    public companion object {
        public val Default: ShapeRenderer = FlatShadedRenderer()
    }
}

public class FlatShadedRenderer(light: Vec3 = Vec3(-0.35, -0.55, 0.75)) : ShapeRenderer {
    private val lightDir: Vec3 = light.let { l ->
        val len = kotlin.math.sqrt(l.x * l.x + l.y * l.y + l.z * l.z)
        Vec3(l.x / len, l.y / len, l.z / len)
    }

    override fun draw(scope: DrawScope, shapes: List<Shape3D>, context: ShapeRenderContext) {
        for (shape in context.drawOrder(shapes)) {
            val faces = context.facesOf(shape).filter { it.isFrontFacing }.sortedBy { it.depth }
            for (face in faces) {
                val brightness = (0.55 + 0.45 * max(0.0, face.normal dot lightDir)).toFloat()
                val path = face.toPath()
                val baseColor = face.materialColorArgb?.let { Color(it) } ?: shape.style.fill
                scope.drawPath(path, baseColor.scaled(brightness))
                shape.style.outline?.let { scope.drawPath(path, it, style = Stroke(1f)) }
            }
            if (shape.id in context.highlighted) {
                faces.forEach { scope.drawPath(it.toPath(), HighlightColor, style = Stroke(2f)) }
            }
        }
    }
}

@Composable
public fun MapScope.ShapeLayer(
    shapes: List<Shape3D>,
    modifier: Modifier = Modifier,
    highlighted: Set<ShapeId> = emptySet(),
    renderer: ShapeRenderer = ShapeRenderer.Default,
    minFootprintPx: Float = DEFAULT_MIN_FOOTPRINT_PX,
    onShapeClick: ((Shape3D) -> Unit)? = null,
) {
    val meshes = remember { MeshCache() }
    remember(shapes) { meshes.retainOnly(shapes.map { it.geometry }) }
    val latestShapes by rememberUpdatedState(shapes)
    val latestOnClick by rememberUpdatedState(onShapeClick)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(camera, onShapeClick != null) {
                if (onShapeClick != null) detectTapGestures { position ->
                    val projection = camera.projection ?: return@detectTapGestures
                    latestShapes.pick(position, projection, minFootprintPx)?.let { latestOnClick?.invoke(it) }
                }
            },
    ) {
        val projection = camera.projection ?: return@Canvas
        renderer.draw(this, shapes, ShapeRenderContext(projection, highlighted, meshes, minFootprintPx))
    }
}

public fun List<Shape3D>.pick(
    position: Offset,
    projection: MapProjection,
    minFootprintPx: Float = DEFAULT_MIN_FOOTPRINT_PX,
): Shape3D? {
    val point = position.toScreenPoint()
    return drawOrder(projection).asReversed().firstOrNull { shape ->
        shape.projectedFaces(projection, minFootprintPx).any { it.isFrontFacing && it.contains(point) }
    }
}

public fun Shape3D.projectedFaces(
    projection: MapProjection,
    minFootprintPx: Float = DEFAULT_MIN_FOOTPRINT_PX,
): List<ProjectedFace> = projection.shapeFaces(this, geometry.createMesh(), minFootprintPx)

public const val DEFAULT_MIN_FOOTPRINT_PX: Float = 7f

internal fun MapProjection.shapeFaces(shape: Shape3D, mesh: Mesh, minFootprintPx: Float): List<ProjectedFace> {
    val footprintPx = mesh.footprintMeters * pixelsPerMeter(shape.placement.anchor)
    val scale = if (footprintPx > 0.0 && footprintPx < minFootprintPx) minFootprintPx / footprintPx else 1.0
    return project(mesh, shape.placement, scale)
}

internal fun List<Shape3D>.drawOrder(projection: MapProjection): List<Shape3D> =
    sortedBy { projection.toScreen(it.placement.anchor).y + it.placement.elevationMeters * 1e-6 }

internal class MeshCache {
    private val map = HashMap<Geometry3D, Mesh>()
    operator fun get(geometry: Geometry3D): Mesh = map.getOrPut(geometry) { geometry.createMesh() }
    fun retainOnly(live: Collection<Geometry3D>) { map.keys.retainAll(live.toSet()) }
}

private val HighlightColor = Color(0xFF1D4ED8)

private fun Color.scaled(f: Float): Color =
    Color((red * f).coerceIn(0f, 1f), (green * f).coerceIn(0f, 1f), (blue * f).coerceIn(0f, 1f), alpha)

public fun ProjectedFace.toPath(): Path = Path().apply {
    moveTo(points.first().x.toFloat(), points.first().y.toFloat())
    for (i in 1 until points.size) lineTo(points[i].x.toFloat(), points[i].y.toFloat())
    close()
}
