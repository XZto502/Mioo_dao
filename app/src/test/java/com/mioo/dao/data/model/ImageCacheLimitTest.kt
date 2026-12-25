package com.mioo.dao.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageCacheLimitTest {

    @Test
    fun coercePreservesContinuousValuesAndClampsOutOfRange() {
        assertEquals(ImageCacheLimit.MIN_MB, ImageCacheLimit.coerce(0))
        assertEquals(ImageCacheLimit.MIN_MB, ImageCacheLimit.coerce(128))
        assertEquals(500, ImageCacheLimit.coerce(500))
        assertEquals(853, ImageCacheLimit.coerce(853))
        assertEquals(2000, ImageCacheLimit.coerce(2000))
        assertEquals(ImageCacheLimit.MAX_MB, ImageCacheLimit.coerce(4096))
        assertEquals(ImageCacheLimit.MAX_MB, ImageCacheLimit.coerce(9999))
    }
}
