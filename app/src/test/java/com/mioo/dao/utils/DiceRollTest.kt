package com.mioo.dao.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiceRollTest {
    @Test fun signedResultsAndBoundsAreRecognized() {
        val text = "骰点 -3[-10,5] 和 2[-5,10] 以及 4[0,9]"
        val matches = DiceRoll.findTokens(text)
        assertEquals(listOf(DiceRollToken(-3, -10, 5), DiceRollToken(2, -5, 10),
            DiceRollToken(4, 0, 9)), matches.map { it.token })
        assertEquals("-3[-10,5]", text.substring(matches.first().start, matches.first().end))
        assertTrue(DiceRoll.containsDice("<b>-3<small>[-10,5]</small></b>"))
        assertFalse(DiceRoll.containsDice("-12[-10,5]"))
    }

    @Test fun findHtmlRangesMapsPlainAndTaggedDiceAndIgnoresUnescapedLessThan() {
        val plain = "还有50132962[1,67676767]小时"
        val plainRanges = DiceRoll.findHtmlRanges(plain)
        assertEquals(1, plainRanges.size)
        assertEquals("50132962[1,67676767]", plain.substring(plainRanges[0]))

        val html = "还有<b>50132962<small>[1,67676767]</small></b>小时"
        val htmlRanges = DiceRoll.findHtmlRanges(html)
        assertEquals(1, htmlRanges.size)
        assertEquals("50132962<small>[1,67676767]", html.substring(htmlRanges[0]))

        val nbspHtml = "还有50132962&nbsp;[1,67676767]小时"
        val nbspRanges = DiceRoll.findHtmlRanges(nbspHtml)
        assertEquals(1, nbspRanges.size)
        assertEquals("50132962&nbsp;[1,67676767]", nbspHtml.substring(nbspRanges[0]))

        val mathHtml = "a < b 50132962[1,67676767] c > d"
        val mathRanges = DiceRoll.findHtmlRanges(mathHtml)
        assertEquals(1, mathRanges.size)
        assertEquals("50132962[1,67676767]", mathHtml.substring(mathRanges[0]))

        assertTrue(DiceRoll.findHtmlRanges("12345678[1,100]").isEmpty())
    }

    @Test fun clickablePostIdOnlyMatchesSevenOrEightDigitPositiveRolls() {
        assertEquals("1000000", DiceRollToken(1_000_000, 1, 9_999_999).clickablePostId)
        assertEquals("61426597", DiceRollToken(61_426_597, 60_000_000, 69_000_000).clickablePostId)
        assertNull(DiceRollToken(999_999, 1, 999_999).clickablePostId)
        assertNull(DiceRollToken(6, 1, 6).clickablePostId)
        assertNull(DiceRollToken(-3, -10, 5).clickablePostId)
        assertNull(DiceRollToken(100_000_000, 1, 100_000_000).clickablePostId)
    }
}
