package com.mioo.dao.data.repository

import com.mioo.dao.data.model.NovelPaperTheme
import com.mioo.dao.data.model.NovelReaderSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

class NovelReaderSettingsSyncTest {

    @Test
    fun debouncerCoalescesRapidUpdatesIntoSingleSave() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val saved = CopyOnWriteArrayList<NovelReaderSettings>()
            val debouncer = NovelReaderSettingsDebouncer(
                scope = scope,
                delayMs = 80L,
                save = { saved.add(it) }
            )

            debouncer.schedule(NovelReaderSettings(fontSizeSp = 19.0f))
            debouncer.schedule(NovelReaderSettings(fontSizeSp = 19.5f))
            debouncer.schedule(NovelReaderSettings(fontSizeSp = 20.0f))

            assertEquals(0, saved.size)
            delay(180L)
            assertEquals(1, saved.size)
            assertEquals(20.0f, saved.single().fontSizeSp, 0.001f)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun decodeMemoSkipsUnchangedRawValuesIncludingInitialNull() {
        val memo = NovelReaderSettingsDecodeMemo()
        var decodeCalls = 0

        // First null value decodes once.
        val first = memo.decodeIfChanged(null) {
            decodeCalls++
            NovelReaderSettings()
        }
        assertEquals(NovelReaderSettings(), first)
        assertEquals(1, decodeCalls)

        // Repeated null skips decode.
        val second = memo.decodeIfChanged(null) {
            decodeCalls++
            NovelReaderSettings()
        }
        assertNull(second)
        assertEquals(1, decodeCalls)

        // Changed raw string decodes once.
        val rawWarm = NovelReaderSettings(paperTheme = NovelPaperTheme.WARM_PAPER).toJsonString()
        val third = memo.decodeIfChanged(rawWarm) {
            decodeCalls++
            NovelReaderSettings.fromJsonString(rawWarm)
        }
        assertEquals(NovelPaperTheme.WARM_PAPER, third?.paperTheme)
        assertEquals(2, decodeCalls)

        // Unrelated DataStore emission with identical rawWarm skips decode.
        val fourth = memo.decodeIfChanged(rawWarm) {
            decodeCalls++
            NovelReaderSettings.fromJsonString(rawWarm)
        }
        assertNull(fourth)
        assertEquals(2, decodeCalls)
    }
}
