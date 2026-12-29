package com.mioo.dao.ui.screens.thread

import com.mioo.dao.data.local.ThreadProgressEntity
import com.mioo.dao.data.local.ReaderProgressEntity
import com.mioo.dao.data.model.Thread
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadReadingPositionsTest {
    private val regular = ThreadProgressEntity("10", 20, 12, 81, "500")
    private val po = ThreadProgressEntity("10", 1, 3, 13, "90")

    @Test fun readerKeepsIndependentCharacterAnchorsAcrossPoSwitches() {
        val positions = ReaderPositions()
        val all = ReaderProgressEntity("10", "500", 20, 193, false)
        val onlyPo = ReaderProgressEntity("10", "90", 1, 2012, true)
        positions.record(all)
        positions.record(onlyPo)
        assertEquals(onlyPo, positions.latest)
        assertEquals(all, positions.forMode(false))
        assertEquals(onlyPo, positions.forMode(true))
        positions.record(all)
        assertEquals(all, positions.latest)
        positions.clear()
        assertNull(positions.forMode(false))
        assertNull(positions.forMode(true))
        assertNull(positions.latest)
    }

    @Test fun firstPageNumberAloneDoesNotMeanTheThreadIsLoaded() {
        val failed = ThreadListUiState(startPage = 1, errorMessage = "断网")
        assertTrue(failed.canRetryOpening)
        assertTrue(failed.copy(startPage = 20).canRetryOpening)
        assertFalse(failed.copy(isLoading = true).canRetryOpening)
        assertFalse(failed.copy(thread = Thread(10)).canRetryOpening)
        assertFalse(failed.copy(errorMessage = null).canRetryOpening)
    }

    @Test fun switchingAndSavingInPoDoesNotReplaceNormalProgress() = runBlocking {
        val positions = ThreadReadingPositions()
        assertEquals(regular, positions.record(false, regular))
        assertNull(positions.forMode(true))
        assertNull(positions.record(true, po))
        assertEquals(regular, positions.forMode(false))
        assertEquals(po, positions.forOpening(true, false) { error("Wrong data source") })
        assertEquals(regular, positions.forOpening(false, false) { error("Write still in flight") })
        positions.clear()
        assertNull(positions.forMode(false))
        assertNull(positions.forMode(true))
    }

    @Test fun retryPreservesTheOriginalOpeningTarget() = runBlocking {
        val positions = ThreadReadingPositions()
        assertNull(positions.forOpening(true, false) { error("PO cannot use normal pages") })
        assertEquals(regular, positions.forOpening(false, false) { regular })
        assertEquals(regular, positions.forOpening(false, false) { error("Retry lost page 20") })
        assertNull(positions.forOpening(false, true) { error("Latest ignores progress") })
        assertNull(positions.forOpening(false, true) { error("Retry must still open latest") })
    }
}
