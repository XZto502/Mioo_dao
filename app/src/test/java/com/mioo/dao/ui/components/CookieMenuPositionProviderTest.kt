package com.mioo.dao.ui.components

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class CookieMenuPositionProviderTest {
    private val density = Density(density = 3f)
    private val provider = CookieMenuPositionProvider(density = density, gap = 8.dp, edgeMargin = 8.dp)
    private val windowSize = IntSize(width = 1080, height = 2400)
    private val popupSize = IntSize(width = 500, height = 720)
    private val expectedGapPx = with(density) { 8.dp.roundToPx() }

    @Test
    fun maintainsExactGapAboveAnchorAcrossBottomAndMidLayouts() {
        val anchorCases = listOf(
            // Bottom half-screen / full-screen reply bar near navigation bar
            IntRect(left = 48, top = 2160, right = 340, bottom = 2280),
            // Full-screen reply bar pushed up by kaomoji/tool panel
            IntRect(left = 48, top = 1480, right = 340, bottom = 1600),
            // Mid-screen anchor (e.g. report dialog)
            IntRect(left = 120, top = 1000, right = 412, bottom = 1120)
        )

        anchorCases.forEach { anchor ->
            val offset = provider.calculatePosition(
                anchorBounds = anchor,
                windowSize = windowSize,
                layoutDirection = LayoutDirection.Ltr,
                popupContentSize = popupSize
            )
            assertEquals(anchor.left, offset.x)
            assertEquals(expectedGapPx, anchor.top - (offset.y + popupSize.height))
        }
    }

    @Test
    fun fallsBackBelowAnchorWithExactGapWhenNearTop() {
        val topAnchor = IntRect(left = 48, top = 180, right = 340, bottom = 300)
        val offset = provider.calculatePosition(
            anchorBounds = topAnchor,
            windowSize = windowSize,
            layoutDirection = LayoutDirection.Ltr,
            popupContentSize = popupSize
        )
        assertEquals(topAnchor.left, offset.x)
        assertEquals(expectedGapPx, offset.y - topAnchor.bottom)
    }
}
