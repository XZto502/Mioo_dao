package com.mioo.dao.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SpoilerLayoutCacheTest {

    private class FakeSpoilerMetrics(
        private val lineStarts: IntArray,
        private val lineEnds: IntArray,
        private val lineTops: FloatArray,
        private val lineBottoms: FloatArray,
        private val charBoxes: List<Rect>,
        private val visibleLineEndOverride: Int? = null
    ) : SpoilerTextMetrics {
        override val lineCount: Int get() = lineStarts.size
        override val textLength: Int get() = charBoxes.size

        override fun getLineEnd(lineIndex: Int, visibleEnd: Boolean): Int {
            return if (!visibleEnd && lineIndex == lineCount - 1 && visibleLineEndOverride != null) {
                visibleLineEndOverride
            } else {
                lineEnds[lineIndex]
            }
        }

        override fun getLineStart(lineIndex: Int): Int = lineStarts[lineIndex]

        override fun getLineForOffset(offset: Int): Int {
            for (i in lineStarts.indices) {
                if (offset < lineEnds[i]) return i
            }
            return (lineCount - 1).coerceAtLeast(0)
        }

        override fun getLineTop(lineIndex: Int): Float = lineTops[lineIndex]
        override fun getLineBottom(lineIndex: Int): Float = lineBottoms[lineIndex]
        override fun getBoundingBox(offset: Int): Rect = charBoxes[offset]
    }

    @Test
    fun spoilerLayoutCache_reusesResultForIdenticalLayoutAndInvalidatesOnChange() {
        val cache = SpoilerLayoutCache()
        val range = listOf(AnnotatedString.Range("0", 0, 3))
        val layoutA = Any()
        val layoutB = Any()
        var computeCount = 0

        val first = cache.getOrComputeInternal(layoutA, range, 1.5f) {
            computeCount++
            listOf(listOf(Rect(0f, 1.5f, 30f, 18.5f)))
        }
        val second = cache.getOrComputeInternal(layoutA, range, 1.5f) {
            computeCount++
            listOf(listOf(Rect(99f, 99f, 100f, 100f)))
        }

        assertEquals(1, computeCount)
        assertSame(first, second)

        cache.getOrComputeInternal(layoutB, range, 1.5f) {
            computeCount++
            listOf(listOf(Rect(0f, 1.5f, 32f, 18.5f)))
        }
        assertEquals(2, computeCount)

        val newRange = listOf(AnnotatedString.Range("0", 0, 3))
        cache.getOrComputeInternal(layoutB, newRange, 1.5f) {
            computeCount++
            listOf(listOf(Rect(0f, 1.5f, 32f, 18.5f)))
        }
        assertEquals(3, computeCount)

        cache.getOrComputeInternal(layoutB, newRange, 3.0f) {
            computeCount++
            listOf(listOf(Rect(0f, 3f, 32f, 17f)))
        }
        assertEquals(4, computeCount)

        val cleared = cache.getOrComputeInternal(null, newRange, 3.0f) {
            computeCount++
            listOf(listOf(Rect(0f, 0f, 1f, 1f)))
        }
        assertTrue(cleared.isEmpty())
        assertEquals(4, computeCount)
    }

    @Test
    fun computeSpoilerRects_splitsAcrossLinesAndRespectsVisibleEndAndInset() {
        // 10 chars across 2 lines: [0..5) on line 0, [5..10) on line 1
        val boxes = (0 until 10).map { i ->
            val col = i % 5
            val row = i / 5
            Rect(col * 10f, row * 20f, (col + 1) * 10f, (row + 1) * 20f)
        }
        val metrics = FakeSpoilerMetrics(
            lineStarts = intArrayOf(0, 5),
            lineEnds = intArrayOf(5, 10),
            lineTops = floatArrayOf(0f, 20f),
            lineBottoms = floatArrayOf(20f, 40f),
            charBoxes = boxes
        )
        val ranges = listOf(
            AnnotatedString.Range("0", 2, 8),
            AnnotatedString.Range("1", 9, 10)
        )

        val rects = computeSpoilerRects(metrics, ranges, insetPx = 1.5f)
        assertEquals(2, rects.size)
        assertEquals(
            listOf(
                Rect(20f, 1.5f, 50f, 18.5f),
                Rect(0f, 21.5f, 30f, 38.5f)
            ),
            rects[0]
        )
        assertEquals(listOf(Rect(40f, 21.5f, 50f, 38.5f)), rects[1])
    }

    @Test
    fun computeSpoilerRects_returnsEmptyWhenClippedOrZeroLines() {
        val emptyMetrics = FakeSpoilerMetrics(
            lineStarts = intArrayOf(),
            lineEnds = intArrayOf(),
            lineTops = floatArrayOf(),
            lineBottoms = floatArrayOf(),
            charBoxes = emptyList()
        )
        assertTrue(computeSpoilerRects(emptyMetrics, listOf(AnnotatedString.Range("0", 0, 2)), 1.5f).isEmpty())

        val boxes = (0 until 5).map { i -> Rect(i * 10f, 0f, (i + 1) * 10f, 20f) }
        val clipped = FakeSpoilerMetrics(
            lineStarts = intArrayOf(0),
            lineEnds = intArrayOf(5),
            lineTops = floatArrayOf(0f),
            lineBottoms = floatArrayOf(20f),
            charBoxes = boxes,
            visibleLineEndOverride = 3
        )
        val rects = computeSpoilerRects(clipped, listOf(AnnotatedString.Range("0", 3, 5)), 1.5f)
        assertEquals(1, rects.size)
        assertTrue(rects[0].isEmpty())
    }
}
