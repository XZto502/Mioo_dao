package com.mioo.dao.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IslandImageTest {
    private val host = IslandImage.HOST

    @Test
    fun inlineGifPrefersOriginalWithThumbnailFallbackAndNoPrefetch() {
        val original = "$host/image/2026-12-03/sample.GIF"
        val thumb = "$host/thumb/2026-12-03/sample.GIF"
        for (input in listOf(original, thumb, "$thumb?source=/image/other.png#preview")) {
            val source = IslandImage.listSources(input)
            assertEquals(original, source.primary)
            assertEquals(thumb, source.fallback)
            assertNull(source.prefetch)
        }
        // Existing URL helper is still used by the full-screen viewer.
        assertEquals(thumb, IslandImage.listUrl(original))
    }

    @Test
    fun staticIslandImagesKeepThumbnailPrefetchAndOriginalFallback() {
        for (extension in listOf("jpg", "png", "webp")) {
            val full = "$host/image/2026-12-03/sample.$extension"
            val thumb = "$host/thumb/2026-12-03/sample.$extension"
            val source = IslandImage.listSources(full)
            assertEquals(thumb, source.primary)
            assertEquals(full, source.fallback)
            assertEquals(thumb, source.prefetch)
        }
    }

    @Test
    fun externalGifOrQueryOnlyExtensionDoesNotActivateOriginalFirst() {
        val external = "https://example.com/assets/sample.gif"
        assertEquals(IslandImage.ListImageSources(external, null, external), IslandImage.listSources(external))
        for (input in listOf(
            "$host/image/2026-12-03/still.png?name=movie.gif",
            "https://image.nmb.best.example.com/image/sample.gif",
        )) {
            val source = IslandImage.listSources(input)
            assertEquals(IslandImage.listUrl(input), source.primary)
            assertEquals(source.primary, source.prefetch)
        }
    }
}
