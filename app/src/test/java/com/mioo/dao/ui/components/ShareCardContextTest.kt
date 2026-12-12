package com.mioo.dao.ui.components

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class ShareCardContextTest {
    private fun post(id: String, content: String = "body") =
        PostData(id = id, userId = "cookie", createdAt = "", content = content)

    @Test fun htmlAndPlainReferencesKeepSourceOrderAndDeduplicate() {
        assertEquals(listOf("22", "33"), shareContextIds(
            post("44", "<a href='/t/22'>&gt;&gt;No.22</a><br>>>33<br>>>No.22"), true))
    }

    @Test fun ordinaryReplyNeverImplicitlyIncludesMain() {
        val main = post("11")
        assertTrue(shareContextIds(post("22"), true).isEmpty())
        assertTrue(shareContextIds(main, true).isEmpty())
    }

    @Test fun disablingContextLeavesNoImplicitMainOrReferences() {
        assertTrue(shareContextIds(post("22", ">>No.33"), false).isEmpty())
        assertTrue(shareContextIds(post("22"), true).isEmpty())
    }
    @Test fun quoteEdgeBreaksCannotAddAnEmptyTailBelowTheBar() {
        assertEquals("first<br>last", trimShareQuote("  <br>\nfirst<br>last<br />&nbsp;\n "))
        assertEquals("<b>body</b>", trimShareQuote("\n<b>body</b>\n"))
    }

    @Test fun shareQuotesRemainBetweenTheirOriginalTextSegments() {
        val upstream = post("11")
        val reply = post("22", "before<br>>>No.11<br>after<br>>>No.11<br>end")
        assertEquals(listOf(PostContentBlock.Text("before"), PostContentBlock.Quote(upstream),
            PostContentBlock.Text("after"), PostContentBlock.Quote(upstream), PostContentBlock.Text("end")),
            shareContentBlocks(reply, mapOf("11" to upstream), true))
    }

    @Test fun missingAndDisabledReferencesRemainInTheOriginalBody() {
        val reply = post("22", "before<br>>>No.99<br>after")
        assertEquals(listOf(PostContentBlock.Text(reply.content)), shareContentBlocks(reply, emptyMap(), true))
        assertEquals(listOf(PostContentBlock.Text(reply.content)), shareContentBlocks(reply, mapOf("99" to post("99")), false))
    }

    @Test fun greenIslandAndWebClassicThemesRemainHiddenUntilUnlocked() {
        assertEquals(
            listOf(ShareCardTheme.PAPER, ShareCardTheme.NIGHT, ShareCardTheme.APP),
            visibleShareCardThemes(greenIslandUnlocked = false, webClassicUnlocked = false)
        )
        assertEquals(
            listOf(ShareCardTheme.PAPER, ShareCardTheme.NIGHT, ShareCardTheme.APP, ShareCardTheme.GREEN_ISLAND),
            visibleShareCardThemes(greenIslandUnlocked = true, webClassicUnlocked = false)
        )
        assertEquals(
            listOf(ShareCardTheme.PAPER, ShareCardTheme.NIGHT, ShareCardTheme.APP, ShareCardTheme.WEB_CLASSIC),
            visibleShareCardThemes(greenIslandUnlocked = false, webClassicUnlocked = true)
        )
        assertEquals(
            listOf(
                ShareCardTheme.PAPER,
                ShareCardTheme.NIGHT,
                ShareCardTheme.APP,
                ShareCardTheme.GREEN_ISLAND,
                ShareCardTheme.WEB_CLASSIC
            ),
            visibleShareCardThemes(greenIslandUnlocked = true, webClassicUnlocked = true)
        )
        assertEquals("早苗绿", ShareCardTheme.GREEN_ISLAND.label)
        assertEquals("经典网页", ShareCardTheme.WEB_CLASSIC.label)
    }

    @Test fun paperAndNightPalettesIgnoreMismatchedAppContainerLuminance() {
        val paperFromDark = shareCardColorScheme(ShareCardTheme.PAPER, darkColorScheme())
        assertTrue(paperFromDark.secondaryContainer.luminance() > 0.5f)
        assertTrue(paperFromDark.onSecondaryContainer.luminance() < 0.5f)

        val nightFromLight = shareCardColorScheme(ShareCardTheme.NIGHT, lightColorScheme())
        assertTrue(nightFromLight.secondaryContainer.luminance() < 0.5f)
        assertTrue(nightFromLight.onSecondaryContainer.luminance() > 0.5f)

        val webClassic = shareCardColorScheme(ShareCardTheme.WEB_CLASSIC, lightColorScheme())
        assertEquals(Color(0xFFEBD0C1), webClassic.secondaryContainer)
        assertEquals(Color(0xFF6B1A15), webClassic.onSecondaryContainer)
    }

    @Test fun rememberedShareCardThemeRespectsUnlockStateAndFallsBackToPaper() {
        assertEquals(
            ShareCardTheme.NIGHT,
            resolveRememberedShareCardTheme(ShareCardTheme.NIGHT.name, greenIslandUnlocked = false, webClassicUnlocked = false)
        )
        assertEquals(
            ShareCardTheme.PAPER,
            resolveRememberedShareCardTheme(ShareCardTheme.GREEN_ISLAND.name, greenIslandUnlocked = false, webClassicUnlocked = false)
        )
        assertEquals(
            ShareCardTheme.GREEN_ISLAND,
            resolveRememberedShareCardTheme(ShareCardTheme.GREEN_ISLAND.name, greenIslandUnlocked = true, webClassicUnlocked = false)
        )
        assertEquals(
            ShareCardTheme.PAPER,
            resolveRememberedShareCardTheme("UNKNOWN_THEME", greenIslandUnlocked = true, webClassicUnlocked = true)
        )
        assertEquals(
            ShareCardTheme.PAPER,
            resolveRememberedShareCardTheme(null, greenIslandUnlocked = true, webClassicUnlocked = true)
        )
    }

    @Test fun quotedInThreadPostIdsFindsAvailableQuotedFloorsWithinLimit() {
        val available = (1..10).map { id ->
            val text = if (id == 5) ">>No.1<br>>>No.2<br>>>No.999<br>>>No.1" else "post $id"
            post(id.toString(), text)
        }
        assertEquals(
            listOf("1", "2"),
            quotedInThreadPostIds(
                selectedPosts = listOf(available[4]),
                availablePosts = available,
                selectedIds = listOf("5"),
                maxCount = 8
            )
        )
        assertEquals(
            listOf("2"),
            quotedInThreadPostIds(
                selectedPosts = listOf(available[4]),
                availablePosts = available,
                selectedIds = listOf("5", "1"),
                maxCount = 8
            )
        )
        assertEquals(
            listOf("1"),
            quotedInThreadPostIds(
                selectedPosts = listOf(available[4]),
                availablePosts = available,
                selectedIds = listOf("5", "3", "4", "6", "7", "8", "9"),
                maxCount = 8
            )
        )
    }

}
