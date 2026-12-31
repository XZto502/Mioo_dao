package com.mioo.dao.ui.screens.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchIndexTest {
    @Test
    fun bothGlassEffectNamesFindAppearanceAndSwitch() {
        for (name in listOf("液态玻璃", "毛玻璃")) {
            assertTrue(name, SettingsSectionIds.APPEARANCE in matchSettingSections(name))
            assertTrue(name, matchSettingOptions(name).any { it.option.id == SettingsOptionIds.GLASS_EFFECT })
        }
    }

    @Test
    fun displayTitleReflectsMiuixRenamedOptions() {
        val glassOption = SETTINGS_OPTIONS.first { it.id == SettingsOptionIds.GLASS_EFFECT }
        assertEquals("液态玻璃特效", glassOption.displayTitle(isMiuix = true))
        assertEquals("毛玻璃特效", glassOption.displayTitle(isMiuix = false))

        val fontOption = SETTINGS_OPTIONS.first { it.id == SettingsOptionIds.CUSTOM_FONT }
        assertEquals("全局字体", fontOption.displayTitle(isMiuix = true))
        assertEquals("自定义字体", fontOption.displayTitle(isMiuix = false))

        val subtitleOption = SETTINGS_OPTIONS.first { it.id == SettingsOptionIds.THREAD_TOP_BAR_SUBTITLE }
        assertEquals("顶栏副标题显示", subtitleOption.displayTitle(isMiuix = true))
        assertEquals("详情页顶栏副标题", subtitleOption.displayTitle(isMiuix = false))

        val themeModeOption = SETTINGS_OPTIONS.first { it.id == SettingsOptionIds.THEME_MODE }
        assertEquals("显示模式", themeModeOption.displayTitle(isMiuix = true))
        assertEquals("显示模式", themeModeOption.displayTitle(isMiuix = false))

        assertTrue(
            matchSettingOptions("顶栏副标题显示").any { it.option.id == SettingsOptionIds.THREAD_TOP_BAR_SUBTITLE }
        )
        assertTrue(
            matchSettingOptions("全局字体").any { it.option.id == SettingsOptionIds.CUSTOM_FONT }
        )
    }

    @Test
    fun blankQueryReturnsEmptySet() {
        assertEquals(emptySet<String>(), matchSettingSections(""))
        assertEquals(emptySet<String>(), matchSettingSections("   "))
        assertEquals(emptySet<String>(), matchSettingSections("\t\n"))
    }

    @Test
    fun noMatchQueryReturnsEmptySet() {
        assertEquals(emptySet<String>(), matchSettingSections("完全不存在的设置项xyz123"))
    }

    @Test
    fun allExpectedSectionIdsAreRegisteredAndUnique() {
        val ids = SETTINGS_SECTIONS.map { it.id }
        val expected = setOf(
            "cookies",
            "appearance",
            "reading",
            "subscription",
            "blocks",
            "network",
            "backup",
            "gestures",
            "offline",
            "kaomoji",
            "open_source"
        )
        assertEquals(expected.size, ids.size)
        assertEquals(expected, ids.toSet())
    }

    @Test
    fun networkAliasesMatch() {
        listOf("卡", "连不上", "诊断", "兼容", "网络", "DNS").forEach { query ->
            assertTrue("Expected network to match '$query'", SettingsSectionIds.NETWORK in matchSettingSections(query))
        }
    }

    @Test
    fun subscriptionAliasesMatch() {
        listOf("通知", "提醒", "免打扰", "间隔", "后台", "UUID").forEach { query ->
            assertTrue(
                "Expected subscription to match '$query'",
                SettingsSectionIds.SUBSCRIPTION in matchSettingSections(query)
            )
        }
    }

    @Test
    fun cookiesAliasesMatch() {
        listOf("饼干", "确认", "鉴权", "UserHash", "草稿", "草稿箱", "用户系统", "登录", "领饼干", "同步饼干").forEach { query ->
            assertTrue("Expected cookies to match '$query'", SettingsSectionIds.COOKIES in matchSettingSections(query))
        }
        assertTrue(
            "Expected COOKIES_MANAGE option to match '用户系统'",
            matchSettingOptions("用户系统").any { it.option.id == SettingsOptionIds.COOKIES_MANAGE }
        )
    }

    @Test
    fun blocksAliasesMatch() {
        listOf("屏蔽", "拉黑", "关键词", "关键字", "时间线", "板块筛选").forEach { query ->
            assertTrue("Expected blocks to match '$query'", SettingsSectionIds.BLOCKS in matchSettingSections(query))
        }
        assertTrue(
            "Expected TIMELINE_FORUM_FILTER option to match '时间线'",
            matchSettingOptions("时间线").any { it.option.id == SettingsOptionIds.TIMELINE_FORUM_FILTER }
        )
    }

    @Test
    fun gesturesAliasesMatch() {
        listOf("预测返回", "手势", "防误触").forEach { query ->
            assertTrue("Expected gestures to match '$query'", SettingsSectionIds.GESTURES in matchSettingSections(query))
        }
    }

    @Test
    fun appearanceAliasesMatch() {
        listOf("主题", "头图", "模糊", "AMOLED", "早苗绿", "绿岛").forEach { query ->
            assertTrue(
                "Expected appearance to match '$query'",
                SettingsSectionIds.APPEARANCE in matchSettingSections(query)
            )
        }
    }

    @Test
    fun readingAliasesMatch() {
        listOf("阅读", "排版", "字号", "字体", "行距", "引用", "骰点").forEach { query ->
            assertTrue("Expected reading to match '$query'", SettingsSectionIds.READING in matchSettingSections(query))
        }
    }

    @Test
    fun backupAliasesMatch() {
        listOf("备份", "恢复", "导入", "导出", "换机", "JSON").forEach { query ->
            assertTrue("Expected backup to match '$query'", SettingsSectionIds.BACKUP in matchSettingSections(query))
        }
    }

    @Test
    fun offlineAliasesMatch() {
        listOf("离线", "缓存", "清理", "WiFi").forEach { query ->
            assertTrue("Expected offline to match '$query'", SettingsSectionIds.OFFLINE in matchSettingSections(query))
        }
    }

    @Test
    fun kaomojiAliasesMatch() {
        listOf("颜文字", "快捷输入", "创作者", "涂鸦").forEach { query ->
            assertTrue("Expected kaomoji to match '$query'", SettingsSectionIds.KAOMOJI in matchSettingSections(query))
        }
    }

    @Test
    fun openSourceAliasesMatch() {
        listOf("开源", "致谢", "license").forEach { query ->
            assertTrue("Expected open_source to match '$query'", SettingsSectionIds.OPEN_SOURCE in matchSettingSections(query))
        }
    }

    @Test
    fun singleAsciiLetterDoesNotSpamMatches() {
        listOf("a", "e", "o", "c", "s").forEach { single ->
            assertEquals("Expected empty match for '$single'", emptySet<String>(), matchSettingSections(single))
        }
        assertEquals(setOf(SettingsSectionIds.APPEARANCE), matchSettingSections("am"))
        assertEquals(setOf(SettingsSectionIds.COOKIES), matchSettingSections("co"))
        assertEquals(setOf(SettingsSectionIds.OFFLINE), matchSettingSections("wi"))
        assertEquals(setOf(SettingsSectionIds.READING), matchSettingSections("字号"))
    }

    @Test
    fun trimmedAndCaseInsensitiveQueriesMatch() {
        assertTrue(SettingsSectionIds.COOKIES in matchSettingSections("  饼干  "))
        assertTrue(SettingsSectionIds.NETWORK in matchSettingSections("  NETWORK  "))
    }

    @Test
    fun everySectionHasValidLazyScrollTarget() {
        SETTINGS_SECTIONS.forEach { section ->
            val target = SETTINGS_SECTION_SCROLL_TARGETS[section.id]
            assertNotNull("Missing scroll target for ${section.id}", target)
            val resolved = resolveSettingsSectionScrollTarget(section.id, SETTINGS_LAZY_ITEM_KEYS)
            assertNotNull("Target key not in SETTINGS_LAZY_ITEM_KEYS for ${section.id}", resolved)
            assertTrue("Expected non-negative index for ${section.id}", resolved!!.first >= 0)
            assertTrue("Expected non-negative offsetDp for ${section.id}", resolved.second >= 0)
        }
    }

    @Test
    fun secretKeywordEasterEggsMatchInSettingsSearch() {
        assertTrue(matchSettingsSearchEasterEggs("").isEmpty())
        assertTrue(matchSettingsSearchEasterEggs("完全不存在xyz").isEmpty())
        // Normal "饼干" search should keep clean section auto-jump without extra easter egg clutter
        assertTrue(matchSettingsSearchEasterEggs("饼干").isEmpty())

        val teapot = matchSettingsSearchEasterEggs("418")
        assertEquals(listOf("egg_418"), teapot.map { it.id })
        assertEquals(SettingsEasterEggAction.OpenFumo(418), teapot.first().action)
        assertEquals(listOf("egg_418"), matchSettingsSearchEasterEggs("茶壶").map { it.id })

        assertEquals(listOf("egg_fumo_about"), matchSettingsSearchEasterEggs("fumo").map { it.id })
        assertEquals(listOf("egg_fumo_about"), matchSettingsSearchEasterEggs("早苗").map { it.id })
        assertEquals(listOf("egg_fumo_about"), matchSettingsSearchEasterEggs("恋恋").map { it.id })
        assertEquals(listOf("egg_meow"), matchSettingsSearchEasterEggs("喵").map { it.id })

        val brokenCookie = matchSettingsSearchEasterEggs("碎饼")
        assertEquals(listOf("egg_broken_cookie"), brokenCookie.map { it.id })
        assertEquals(
            SettingsEasterEggAction.JumpToSection(SettingsSectionIds.COOKIES),
            brokenCookie.first().action
        )

        assertEquals(listOf("egg_web_classic"), matchSettingsSearchEasterEggs("nmbxd").map { it.id })
        assertEquals(listOf("egg_web_classic"), matchSettingsSearchEasterEggs("网页版").map { it.id })
        assertEquals(listOf("egg_web_classic"), matchSettingsSearchEasterEggs("网页端").map { it.id })
    }

    @Test
    fun allOptionsHaveUniqueIdsValidSectionsAndScrollTargets() {
        val ids = SETTINGS_OPTIONS.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        val validSections = SETTINGS_SECTIONS.map { it.id }.toSet()
        SETTINGS_OPTIONS.forEach { option ->
            assertTrue("Invalid sectionId for ${option.id}", option.sectionId in validSections)
            assertTrue("Blank title for ${option.id}", option.title.isNotBlank())
            val resolved = resolveSettingsOptionScrollTarget(option.id, SETTINGS_LAZY_ITEM_KEYS)
            assertNotNull("Missing scroll target for ${option.id}", resolved)
            assertTrue("Expected non-negative index for ${option.id}", resolved!!.first >= 0)
            assertTrue("Expected non-negative offsetDp for ${option.id}", resolved.second >= 0)
        }
    }

    @Test
    fun everySectionResolvesToValidDefaultOption() {
        val optionIds = SETTINGS_OPTIONS.map { it.id }.toSet()
        SETTINGS_SECTIONS.forEach { section ->
            val defaultId = defaultOptionIdForSection(section.id)
            assertNotNull("Missing default option for ${section.id}", defaultId)
            assertTrue("Unknown default option $defaultId for ${section.id}", defaultId in optionIds)
        }
    }

    @Test
    fun singleChineseCharacterMatchesSpecificDetailedOptions() {
        val fontMatches = matchSettingOptions("字")
        assertTrue(fontMatches.any { it.option.id == SettingsOptionIds.FONT_SIZE })
        assertTrue(fontMatches.any { it.option.id == SettingsOptionIds.CUSTOM_FONT })
        assertTrue(fontMatches.any { it.option.id == SettingsOptionIds.CUSTOM_KAOMOJI })

        val imageMatches = matchSettingOptions("图")
        assertTrue(imageMatches.any { it.option.id == SettingsOptionIds.HEADER_IMAGE })
        assertTrue(imageMatches.any { it.option.id == SettingsOptionIds.OFFLINE_CACHE_CLEAR })

        val notifyMatches = matchSettingOptions("通")
        assertTrue(notifyMatches.any { it.option.id == SettingsOptionIds.SUBSCRIPTION_NOTIFY })
        assertTrue(notifyMatches.any { it.option.id == SettingsOptionIds.NOTIFICATION_SCOPE })
        assertTrue(notifyMatches.any { it.option.id == SettingsOptionIds.NETWORK_DIAGNOSTICS })

        val networkMatches = matchSettingOptions("卡")
        assertTrue(networkMatches.any { it.option.id == SettingsOptionIds.NETWORK_COMPATIBILITY })
        assertTrue(networkMatches.any { it.option.id == SettingsOptionIds.NETWORK_DIAGNOSTICS })

        val guardMatches = matchSettingOptions("防")
        assertTrue(guardMatches.any { it.option.id == SettingsOptionIds.SCROLL_TOUCH_GUARD })
    }

    @Test
    fun optionRankingPrioritizesTitleMatchesAndSetsMatchedAliasOnlyWhenNeeded() {
        val fontSizeMatches = matchSettingOptions("字体大小")
        assertEquals(SettingsOptionIds.FONT_SIZE, fontSizeMatches.first().option.id)
        assertEquals(null, fontSizeMatches.first().matchedAlias)

        val lagMatches = matchSettingOptions("卡")
        val compatMatch = lagMatches.first { it.option.id == SettingsOptionIds.NETWORK_COMPATIBILITY }
        assertEquals("卡", compatMatch.matchedAlias)

        val singleAscii = listOf("a", "e", "o", "c", "s")
        singleAscii.forEach { query ->
            assertTrue("Expected empty option matches for '$query'", matchSettingOptions(query).isEmpty())
        }
    }

    @Test
    fun settingsCategoryGroupsCoverAllNineCategoriesInExpectedStructure() {
        assertEquals(listOf(1, 3, 2, 3), SETTINGS_CATEGORY_GROUPS.map { it.size })
        val flattened = SETTINGS_CATEGORY_GROUPS.flatten()
        assertEquals(SettingsCategory.entries.size, flattened.size)
        assertEquals(flattened.size, flattened.map { it.id }.toSet().size)
        assertEquals(SettingsCategory.entries.toSet(), flattened.toSet())
    }

    @Test
    fun everySectionAndOptionMapsToValidCategoryAndScrollTarget() {
        SETTINGS_SECTIONS.forEach { section ->
            val category = settingsCategoryForSection(section.id)
            assertNotNull("Missing category for section ${section.id}", category)
        }
        SETTINGS_OPTIONS.forEach { option ->
            val category = settingsCategoryForOption(option.id)
            assertNotNull("Missing category for option ${option.id}", category)
            val resolved = resolveSettingsOptionScrollTargetInCategory(category!!, option.id)
            assertNotNull("Missing category scroll target for ${option.id} in ${category.id}", resolved)
            assertTrue("Expected non-negative index for ${option.id}", resolved!!.first >= 0)
            assertTrue("Expected non-negative offsetDp for ${option.id}", resolved.second >= 0)
        }
    }

    @Test
    fun themeScheduleOptionMatchesScheduleQueries() {
        listOf("定时", "定时切换").forEach { query ->
            val matches = matchSettingOptions(query)
            assertTrue(
                "Expected THEME_SCHEDULE to match '$query'",
                matches.any { it.option.id == SettingsOptionIds.THEME_SCHEDULE }
            )
        }
        assertEquals(
            SettingsCategory.APPEARANCE,
            settingsCategoryForOption(SettingsOptionIds.THEME_SCHEDULE)
        )
    }

    @Test
    fun swipeBackOptionMatchesQueriesAndMapsToSystemCategory() {
        listOf("手势返回", "滑动返回", "右滑", "左滑").forEach { query ->
            val matches = matchSettingOptions(query)
            assertTrue(
                "Expected SWIPE_BACK to match '$query'",
                matches.any { it.option.id == SettingsOptionIds.SWIPE_BACK }
            )
            assertTrue(
                "Expected gestures section to match '$query'",
                SettingsSectionIds.GESTURES in matchSettingSections(query)
            )
        }
        assertEquals(
            SettingsCategory.SYSTEM,
            settingsCategoryForOption(SettingsOptionIds.SWIPE_BACK)
        )
        assertNotNull(
            resolveSettingsOptionScrollTargetInCategory(
                SettingsCategory.SYSTEM,
                SettingsOptionIds.SWIPE_BACK
            )
        )
    }

    @Test
    fun threadTopBarSubtitleOptionMatchesQueriesAndMapsToReadingCategory() {
        listOf("顶栏", "副标题", "所属板块", "页数").forEach { query ->
            val matches = matchSettingOptions(query)
            assertTrue(
                "Expected THREAD_TOP_BAR_SUBTITLE to match '$query'",
                matches.any { it.option.id == SettingsOptionIds.THREAD_TOP_BAR_SUBTITLE }
            )
            assertTrue(
                "Expected reading section to match '$query'",
                SettingsSectionIds.READING in matchSettingSections(query)
            )
        }
        assertEquals(
            SettingsCategory.READING,
            settingsCategoryForOption(SettingsOptionIds.THREAD_TOP_BAR_SUBTITLE)
        )
        assertNotNull(
            resolveSettingsOptionScrollTargetInCategory(
                SettingsCategory.READING,
                SettingsOptionIds.THREAD_TOP_BAR_SUBTITLE
            )
        )
    }

    @Test
    fun threadTopBarSubtitleModeDefaultsToForumNameAndParsesStoredValues() {
        assertEquals(
            com.mioo.dao.data.model.ThreadTopBarSubtitleMode.FORUM_NAME,
            com.mioo.dao.data.model.ThreadTopBarSubtitleMode.fromStored(null)
        )
        assertEquals(
            com.mioo.dao.data.model.ThreadTopBarSubtitleMode.FORUM_NAME,
            com.mioo.dao.data.model.ThreadTopBarSubtitleMode.fromStored("")
        )
        assertEquals(
            com.mioo.dao.data.model.ThreadTopBarSubtitleMode.FORUM_NAME,
            com.mioo.dao.data.model.ThreadTopBarSubtitleMode.fromStored("unknown")
        )
        assertEquals(
            com.mioo.dao.data.model.ThreadTopBarSubtitleMode.PAGE_NUMBER,
            com.mioo.dao.data.model.ThreadTopBarSubtitleMode.fromStored("PAGE_NUMBER")
        )
        assertEquals(
            com.mioo.dao.data.model.ThreadTopBarSubtitleMode.PAGE_NUMBER,
            com.mioo.dao.data.model.ThreadTopBarSubtitleMode.fromStored("page_number")
        )
        assertEquals(
            com.mioo.dao.data.model.ThreadTopBarSubtitleMode.FORUM_NAME,
            com.mioo.dao.data.model.ThreadTopBarSubtitleMode.fromStored("FORUM_NAME")
        )
    }

    @Test
    fun uiStyleOptionMatchesQueriesAndMapsToAppearanceCategory() {
        listOf("界面风格", "miuix", "hyperos", "澎湃").forEach { query ->
            val matches = matchSettingOptions(query)
            assertTrue(
                "Expected UI_STYLE to match '$query'",
                matches.any { it.option.id == SettingsOptionIds.UI_STYLE }
            )
            assertTrue(
                "Expected appearance section to match '$query'",
                SettingsSectionIds.APPEARANCE in matchSettingSections(query)
            )
        }
        assertEquals(
            SettingsCategory.APPEARANCE,
            settingsCategoryForOption(SettingsOptionIds.UI_STYLE)
        )
        assertNotNull(
            resolveSettingsOptionScrollTargetInCategory(
                SettingsCategory.APPEARANCE,
                SettingsOptionIds.UI_STYLE
            )
        )
    }

    @Test
    fun uiStyleDefaultsToMaterialAndParsesStoredValues() {
        assertEquals(
            com.mioo.dao.data.model.UiStyle.MATERIAL,
            com.mioo.dao.data.model.UiStyle.fromStored(null)
        )
        assertEquals(
            com.mioo.dao.data.model.UiStyle.MATERIAL,
            com.mioo.dao.data.model.UiStyle.fromStored("unknown")
        )
        assertEquals(
            com.mioo.dao.data.model.UiStyle.MIUIX,
            com.mioo.dao.data.model.UiStyle.fromStored("MIUIX")
        )
        assertEquals(
            com.mioo.dao.data.model.UiStyle.MIUIX,
            com.mioo.dao.data.model.UiStyle.fromStored("miuix")
        )
        assertEquals(
            com.mioo.dao.data.model.UiStyle.MATERIAL,
            com.mioo.dao.data.model.UiStyle.fromStored("MATERIAL")
        )
    }
}
