package dev.rattil.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.min

/** The hizb star (۞) with an open centre, as in the Mushaf's margin mark. */
@Composable
fun HizbStar(color: Color, hole: Color, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Canvas(modifier.size(size)) {
        drawHizbStar(center, min(this.size.width, this.size.height) / 2f, color, hole)
    }
}

fun DrawScope.drawHizbStar(at: Offset, radius: Float, color: Color, hole: Color) {
    val points = StarGeometry.points(at.x, at.y, radius)
    val path = Path().apply {
        moveTo(points[0], points[1])
        for (k in 1 until StarGeometry.CORNERS) lineTo(points[2 * k], points[2 * k + 1])
        close()
    }
    drawPath(path, color)
    drawCircle(hole, radius = radius * 0.3f, center = at)
}
