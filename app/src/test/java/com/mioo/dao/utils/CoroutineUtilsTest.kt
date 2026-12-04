package com.mioo.dao.utils

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoroutineUtilsTest {
    @Test
    fun returnsSuccessForNormalValue() {
        val result = suspendRunCatching { 42 }
        assertTrue(result.isSuccess)
        assertEquals(42, result.getOrNull())
    }

    @Test
    fun returnsFailureForRegularException() {
        val result = suspendRunCatching { throw IllegalStateException("boom") }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalStateException)
    }

    @Test(expected = CancellationException::class)
    fun rethrowsCancellationException() {
        suspendRunCatching { throw CancellationException("cancelled") }
    }
}
