package com.mioo.dao.ui.screens.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class AuthorEasterEggTest {

    @Test
    fun stageCyclesThroughKoishiAndSanaeAndBackToDefault() {
        val afterDefault = nextAuthorEasterEggStage(AuthorEasterEggStage.DEFAULT)
        assertEquals(AuthorEasterEggStage.KOISHI_VANISHING, afterDefault)

        // Tapping during the 1.2s vanish animation stays in KOISHI_VANISHING
        assertEquals(
            AuthorEasterEggStage.KOISHI_VANISHING,
            nextAuthorEasterEggStage(AuthorEasterEggStage.KOISHI_VANISHING)
        )

        val afterKoishi = nextAuthorEasterEggStage(AuthorEasterEggStage.KOISHI_REVEALED)
        assertEquals(AuthorEasterEggStage.SANAE_QUOTE, afterKoishi)

        val afterSanae = nextAuthorEasterEggStage(AuthorEasterEggStage.SANAE_QUOTE)
        assertEquals(AuthorEasterEggStage.DEFAULT, afterSanae)
    }

    @Test
    fun displayTextMatchesEachStage() {
        assertEquals("Sanae-Koishi", authorEasterEggDisplayText(AuthorEasterEggStage.DEFAULT))
        assertEquals("Sanae-Koishi", authorEasterEggDisplayText(AuthorEasterEggStage.KOISHI_VANISHING))
        assertEquals("刚才好像有谁路过… ᗜˬᗜ", authorEasterEggDisplayText(AuthorEasterEggStage.KOISHI_REVEALED))
        assertEquals("刷岛不要被常识束缚哦！", authorEasterEggDisplayText(AuthorEasterEggStage.SANAE_QUOTE))
    }
}
