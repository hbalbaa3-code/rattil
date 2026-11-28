package dev.rattil.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.hypot

class StarGeometryTest {
    @Test
    fun cornersAlternateBetweenTheTwoRadii() {
        val p = StarGeometry.points(50f, 50f, 40f)
        assertEquals(32, p.size)
        for (k in 0 until 16) {
            val d = hypot(p[2 * k] - 50f, p[2 * k + 1] - 50f)
            assertEquals(if (k % 2 == 0) 40f else 40f * StarGeometry.INNER, d, 0.001f)
        }
    }

    @Test
    fun startsAtTheTopPoint() {
        val p = StarGeometry.points(0f, 0f, 10f)
        assertEquals(0f, p[0], 0.0001f)
        assertEquals(-10f, p[1], 0.0001f)
    }

    @Test
    fun crossingPointsLieOnTheSquaresEdges() {
        // Corner 1 sits on the edge from corner 0 (top) to corner 4 (right) of the turned square.
        val p = StarGeometry.points(0f, 0f, 1f)
        val (x0, y0, x4, y4) = listOf(p[0], p[1], p[8], p[9])
        val cross = (x4 - x0) * (p[3] - y0) - (y4 - y0) * (p[2] - x0)
        assertEquals(0f, cross, 0.0001f)
    }
}
