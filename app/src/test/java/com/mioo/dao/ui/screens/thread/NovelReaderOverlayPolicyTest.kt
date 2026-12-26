package com.mioo.dao.ui.screens.thread

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovelReaderOverlayPolicyTest {

    @Test
    fun compactReplyOverlayAllowedWhenCreatorModeOrNovelReaderActive() {
        assertFalse(shouldAllowCompactReplyOverlay(enableCreatorMode = false, novelReaderOpen = false))
        assertTrue(shouldAllowCompactReplyOverlay(enableCreatorMode = true, novelReaderOpen = false))
        assertTrue(shouldAllowCompactReplyOverlay(enableCreatorMode = false, novelReaderOpen = true))
        assertTrue(shouldAllowCompactReplyOverlay(enableCreatorMode = true, novelReaderOpen = true))
    }

    @Test
    fun topOverlayPausesNovelReaderBackAndVolumeKeysForAnyOverlay() {
        assertFalse(
            hasNovelReaderTopOverlay(
                hasActiveImage = false,
                referenceImageOpen = false,
                hasRefPopup = false,
                replySheetOpen = false,
                showDoodlePad = false
            )
        )
        assertTrue(
            hasNovelReaderTopOverlay(
                hasActiveImage = true,
                referenceImageOpen = false,
                hasRefPopup = false,
                replySheetOpen = false,
                showDoodlePad = false
            )
        )
        assertTrue(
            hasNovelReaderTopOverlay(
                hasActiveImage = false,
                referenceImageOpen = true,
                hasRefPopup = false,
                replySheetOpen = false,
                showDoodlePad = false
            )
        )
        assertTrue(
            hasNovelReaderTopOverlay(
                hasActiveImage = false,
                referenceImageOpen = false,
                hasRefPopup = true,
                replySheetOpen = false,
                showDoodlePad = false
            )
        )
        assertTrue(
            hasNovelReaderTopOverlay(
                hasActiveImage = false,
                referenceImageOpen = false,
                hasRefPopup = false,
                replySheetOpen = true,
                showDoodlePad = false
            )
        )
        assertTrue(
            hasNovelReaderTopOverlay(
                hasActiveImage = false,
                referenceImageOpen = false,
                hasRefPopup = false,
                replySheetOpen = false,
                showDoodlePad = true
            )
        )
    }
}
