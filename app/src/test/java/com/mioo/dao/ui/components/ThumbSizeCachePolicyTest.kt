package com.mioo.dao.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThumbSizeCachePolicyTest {

    @Test
    fun boundedEvictionKeepsNewest512EntriesInsteadOfClearingAll() {
        val index = BoundedSizeIndex(maxEntries = 512)
        val initial = LinkedHashMap<String, String>()
        for (i in 0 until 512) {
            initial["url_$i"] = "100x$i"
        }
        index.seed(initial)
        assertEquals(512, index.size)

        // Touch url_0 (promote it as hot) and add 3 brand new entries.
        val result = index.applyBatch(
            linkedMapOf(
                "url_0" to "200x200",
                "url_512" to "300x300",
                "url_513" to "300x301",
                "url_514" to "300x302"
            )
        )

        assertEquals(512, index.size)
        // Only the 3 oldest untouched entries (url_1, url_2, url_3) are evicted; url_0 is preserved!
        assertEquals(listOf("url_1", "url_2", "url_3"), result.removals)
        assertEquals(
            mapOf(
                "url_0" to "200x200",
                "url_512" to "300x300",
                "url_513" to "300x301",
                "url_514" to "300x302"
            ),
            result.puts
        )
        val keys = index.keysSnapshot().toSet()
        assertTrue("url_0" in keys)
        assertTrue("url_514" in keys)
        assertFalse("url_1" in keys)
        assertFalse("url_3" in keys)
        assertTrue("url_4" in keys)
    }

    @Test
    fun unchangedValuesProduceNoDiskWrites() {
        val index = BoundedSizeIndex(maxEntries = 4)
        index.seed(mapOf("a" to "10x20", "b" to "30x40"))

        val result = index.applyBatch(mapOf("a" to "10x20", "b" to "30x40"))
        assertTrue(result.puts.isEmpty())
        assertTrue(result.removals.isEmpty())
        assertEquals(2, index.size)
    }

    @Test
    fun batchExceedingCapacityEvictsExcessAndOmitsDroppedNewPuts() {
        val index = BoundedSizeIndex(maxEntries = 3)
        val batch = linkedMapOf(
            "k1" to "1x1",
            "k2" to "2x2",
            "k3" to "3x3",
            "k4" to "4x4",
            "k5" to "5x5"
        )
        val result = index.applyBatch(batch)
        assertEquals(3, index.size)
        assertEquals(listOf("k1", "k2"), result.removals)
        assertEquals(mapOf("k3" to "3x3", "k4" to "4x4", "k5" to "5x5"), result.puts)
    }
}
