package com.mioo.dao.ui.components

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.*
import org.junit.Test

class ViewerPagingTest {
    @Test fun imageFreePagesStillContinueSearching() {
        assertTrue(shouldLoadViewerPage(4, 5, true, false, false, 2, 1))
        assertTrue(shouldLoadViewerPage(4, 5, true, false, false, 3, 2))
    }
    @Test fun requestBlockedDuringLoadResumesWhenLoadFinishes() {
        assertFalse(shouldLoadViewerPage(0, 1, true, true, false, 1, null))
        assertTrue(shouldLoadViewerPage(0, 1, true, false, false, 1, null))
    }
    @Test fun samePageErrorsAndEndNeverCauseRequestLoops() {
        assertFalse(shouldLoadViewerPage(4, 5, true, false, false, 2, 2))
        assertFalse(shouldLoadViewerPage(4, 5, true, false, true, 2, 1))
        assertFalse(shouldLoadViewerPage(4, 5, false, false, false, 2, 1))
        assertFalse(shouldLoadViewerPage(0, 5, true, false, false, 2, 1))
        assertFalse(shouldLoadViewerPage(0, 0, true, false, false, 2, 1))
    }
    @Test fun backwardsPagingTraversesImageFreePagesWithoutSkippingRequests() {
        assertTrue(shouldLoadPreviousViewerPage(0, 3, 8, false, false, null))
        assertFalse(shouldLoadPreviousViewerPage(0, 3, 8, true, false, 8))
        assertFalse(shouldLoadPreviousViewerPage(0, 3, 8, false, false, 8))
        assertTrue(shouldLoadPreviousViewerPage(0, 3, 7, false, false, 8))
        assertTrue(shouldLoadPreviousViewerPage(1, 3, 6, false, false, 7))
        assertFalse(shouldLoadPreviousViewerPage(0, 3, 1, false, false, 2))
        assertFalse(shouldLoadPreviousViewerPage(0, 3, 7, false, true, 8))
    }

    @Test fun longImagesDefaultToFillWidthAtTopWhileNormalImagesStayFit() {
        val container = IntSize(1080, 2400)
        // Normal 4:3 image -> null (stays 1f Fit)
        assertNull(computeStripFillPose(container, IntSize(1200, 900)))
        // Long strip image (1080 x 4320, ratio = 4.0 > 2.2) -> fills width (zoom = 1.8) aligned to top (maxY > 0)
        val pose = computeStripFillPose(container, IntSize(1080, 4320))
        assertNotNull(pose)
        assertEquals(1.8f, pose!!.first, 0.01f)
        assertTrue(pose.second > 900f)
    }

    @Test fun tenThousandPixelStripKeepsItsWidthAndStartsAtTheTop() {
        val screen = IntSize(1080, 2400)
        val image = IntSize(592, 10000)
        assertEquals(1, viewerStripSampleSize(image.width, image.height, 2048))
        val (zoom, offsetY) = requireNotNull(computeStripFillPose(screen, image))
        val displayedHeight = screen.height * zoom
        assertEquals(1080f, displayedHeight * image.width / image.height, 0.01f)
        assertEquals(0f, (screen.height - displayedHeight) / 2f + offsetY, 0.01f)
    }

    @Test fun normalPhotosAndAlreadySmallStripsKeepTheDefaultDecoder() {
        assertNull(viewerStripSampleSize(3000, 4000, 2048))
        assertNull(viewerStripSampleSize(1000, 2200, 2048))
        assertNull(viewerStripSampleSize(500, 2048, 2048))
        assertNull(viewerStripSampleSize(-1, -1, 2048))
    }

    @Test fun zoomingInAndBackOnAStripKeepsTheSamePanelUnderTheFinger() {
        val pose = requireNotNull(computeStripFillPose(IntSize(1080, 2400), IntSize(592, 10000)))
        val focus = 1000f - 1200f
        for (y in listOf(pose.second - 2200f, 0f, -pose.second + 2200f)) {
            val enlarged = viewerZoomOffset(y, focus, 1.8f)
            val restored = viewerZoomOffset(enlarged, focus, 1f / 1.8f)
                .coerceIn(-pose.second, pose.second)
            assertEquals(y, restored, 0.01f)
        }
    }

    @Test fun veryLargeStripsStayWithinThePixelBudgetIncludingPartialTiles() {
        assertEquals(1, viewerStripSampleSize(1024, 8192, 2048))
        assertEquals(2, viewerStripSampleSize(1024, 8193, 2048))
        assertEquals(4, viewerStripSampleSize(2049, 16384, 2048))
        assertEquals(16, viewerStripSampleSize(10000, 100000, 2048))
        assertEquals(2, viewerStripSampleSize(100, 65537, 2048))
    }
}
