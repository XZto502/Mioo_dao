package com.mioo.dao.ui.designsystem

import kotlin.math.hypot
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Test

class HyperIconsGeometryTest {

    @Test
    fun regularHexagonVerticesAreEquilateralAndMatchAspectRatio() {
        val cx = 12f
        val cy = 12f
        val radius = 8.4f
        val vertices = regularHexagonVertices(cx = cx, cy = cy, radius = radius)

        assertEquals(6, vertices.size)

        vertices.forEach { (vx, vy) ->
            val distFromCenter = hypot((vx - cx).toDouble(), (vy - cy).toDouble())
            assertEquals(radius.toDouble(), distFromCenter, 1e-4)
        }

        for (i in vertices.indices) {
            val (x1, y1) = vertices[i]
            val (x2, y2) = vertices[(i + 1) % vertices.size]
            val sideLength = hypot((x2 - x1).toDouble(), (y2 - y1).toDouble())
            assertEquals(radius.toDouble(), sideLength, 1e-4)
        }

        val minX = vertices.minOf { it.first }
        val maxX = vertices.maxOf { it.first }
        val minY = vertices.minOf { it.second }
        val maxY = vertices.maxOf { it.second }

        val width = (maxX - minX).toDouble()
        val height = (maxY - minY).toDouble()
        val expectedRatio = 2.0 / sqrt(3.0)

        assertEquals(16.8, width, 1e-4)
        assertEquals(radius * sqrt(3.0), height, 1e-4)
        assertEquals(expectedRatio, width / height, 1e-4)
    }
}
