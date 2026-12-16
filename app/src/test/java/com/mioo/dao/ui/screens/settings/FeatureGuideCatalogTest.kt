package com.mioo.dao.ui.screens.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureGuideCatalogTest {

    @Test
    fun catalogHasFiveOrderedSectionsWithUniqueIdsAndValidCopy() {
        val sections = FeatureGuideCatalog.sections
        assertEquals(5, sections.size)
        assertEquals(
            listOf("reading", "posting", "collections", "images", "personalization"),
            sections.map { it.id }
        )

        val allItems = sections.flatMap { it.items }
        assertEquals(allItems.size, allItems.map { it.id }.toSet().size)
        assertTrue(allItems.all { it.title.isNotBlank() && it.summary.isNotBlank() && it.triggerBadge.isNotBlank() })
    }

    @Test
    fun catalogCoversExpectedActionsAndSettingsSections() {
        val actions = FeatureGuideCatalog.sections.flatMap { it.items }.map { it.action }
        val settingsIds = actions.filterIsInstance<GuideAction.OpenSettings>().map { it.sectionId }.toSet()

        assertEquals(
            setOf("subscription", "blocks", "kaomoji", "cookies", "offline", "gestures", "appearance", "backup"),
            settingsIds
        )
        assertTrue(actions.contains(GuideAction.OpenNetworkDiagnostics))
        assertTrue(actions.contains(GuideAction.OpenDrafts))
        assertTrue(actions.contains(GuideAction.OpenSearch))
        assertTrue(actions.contains(GuideAction.None))
    }

    @Test
    fun blankQueryReturnsFullCatalog() {
        assertEquals(FeatureGuideCatalog.sections, filterGuideSections(""))
        assertEquals(FeatureGuideCatalog.sections, filterGuideSections("   "))
    }

    @Test
    fun filtersByTitleSummaryBadgeAndKeywords() {
        val byTitle = filterGuideSections("颜文字").flatMap { it.items }
        assertTrue(byTitle.any { it.id == "post_kaomoji_reorder" })

        val bySummary = filterGuideSections("全屏编辑器").flatMap { it.items }
        assertEquals(listOf("post_creator_mode"), bySummary.map { it.id })

        val byBadge = filterGuideSections("横滑").flatMap { it.items }
        assertTrue(byBadge.isNotEmpty())
        assertTrue(byBadge.any { it.triggerBadge == "横滑" })

        val byKeywordIgnoreCase = filterGuideSections("AMOLED").flatMap { it.items }
        assertEquals(listOf("pref_appearance"), byKeywordIgnoreCase.map { it.id })

        val byDnd = filterGuideSections("免打扰")
        assertEquals(listOf("collections"), byDnd.map { it.id })
        assertEquals(listOf("collect_subscription_dnd"), byDnd.first().items.map { it.id })
    }

    @Test
    fun multiTokenQueryNarrowsAndDropsEmptySections() {
        val matched = filterGuideSections("长按 屏蔽")
        assertEquals(listOf("reading"), matched.map { it.id })
        assertEquals(listOf("read_block_card"), matched.first().items.map { it.id })
    }

    @Test
    fun unmatchedQueryReturnsEmptyList() {
        assertTrue(filterGuideSections("不存在的功能XYZ").isEmpty())
    }

    @Test
    fun secretKeywordEasterEggsMatchExpectedCards() {
        assertTrue(matchGuideEasterEggs("").isEmpty())
        assertTrue(matchGuideEasterEggs("不存在的功能XYZ").isEmpty())

        val teapot = matchGuideEasterEggs("418")
        assertEquals(listOf("egg_418"), teapot.map { it.id })
        assertEquals(GuideAction.OpenFumoEasterEgg(418), teapot.first().action)
        assertEquals(listOf("egg_418"), matchGuideEasterEggs("茶壶").map { it.id })

        assertEquals(listOf("egg_fumo_about"), matchGuideEasterEggs("fumo").map { it.id })
        assertEquals(listOf("egg_fumo_about"), matchGuideEasterEggs("早苗").map { it.id })
        assertEquals(listOf("egg_fumo_about"), matchGuideEasterEggs("恋恋").map { it.id })

        assertEquals(listOf("egg_meow"), matchGuideEasterEggs("喵").map { it.id })
        assertEquals(listOf("egg_meow"), matchGuideEasterEggs("猫").map { it.id })

        val cookieEgg = matchGuideEasterEggs("碎饼")
        assertEquals(listOf("egg_broken_cookie"), cookieEgg.map { it.id })
        assertEquals(GuideAction.OpenSettings("cookies"), cookieEgg.first().action)
        assertEquals(listOf("egg_broken_cookie"), matchGuideEasterEggs("饼干").map { it.id })

        assertEquals(listOf("egg_web_classic"), matchGuideEasterEggs("nmbxd").map { it.id })
        assertEquals(listOf("egg_web_classic"), matchGuideEasterEggs("网页版").map { it.id })
        assertEquals(listOf("egg_web_classic"), matchGuideEasterEggs("网页端").map { it.id })
    }
}
