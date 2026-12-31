package com.mioo.dao.benchmark

import android.graphics.Rect
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * Generates an ART Baseline Profile covering cold startup, board scrolling
 * (short reading swipes + long flings), thread detail reading, Novel Reading Mode,
 * return-to-board fling, and MIUIX + Liquid Glass transitions.
 *
 * Run on a physical (or root/userdebug) device:
 *   ./gradlew :app:generateBetaBaselineProfile -Pandroid.testInstrumentationRunnerArguments.miooTargetPackage=com.mioo.dao.beta
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() {
        rule.collect(
            packageName = TARGET_PACKAGE,
            includeInStartupProfile = true
        ) {
            pressHome()
            startActivityAndWait()

            for (label in listOf("拒绝第三方服务", "同意并继续", "忽略")) {
                device.wait(Until.findObject(By.text(label)), 1_500)?.let {
                    it.click()
                    device.waitForIdle()
                }
            }

            waitForBoardContentReady()

            // Board short reading swipes + long flings
            val boardList = visibleList(BOARD_LIST_TAG)
            val boardBounds = boardList.visibleBounds
            repeat(3) { shortReadSwipe(boardBounds, fraction = 0.25f, steps = 20) }
            shortReadSwipe(boardBounds, fraction = 0.22f, steps = 20, reverse = true)
            repeat(2) { flingSwipe(boardBounds, steps = 10) }
            flingSwipe(boardBounds, steps = 12, reverse = true)
            device.waitForIdle()

            // Open a thread with >= 20 replies, read, exercise Novel Reading Mode, and return
            if (openScrollableThread()) {
                val detailBounds = visibleList(DETAIL_LIST_TAG).visibleBounds
                repeat(3) { shortReadSwipe(detailBounds, fraction = 0.26f, steps = 20) }
                shortReadSwipe(detailBounds, fraction = 0.22f, steps = 20, reverse = true)
                repeat(2) { flingSwipe(detailBounds, steps = 10) }
                flingSwipe(detailBounds, steps = 14, reverse = true)
                device.waitForIdle()

                exerciseNovelReaderMode()

                device.pressBack()
                visibleList(BOARD_LIST_TAG)
                flingSwipe(visibleList(BOARD_LIST_TAG).visibleBounds, steps = 10)
                device.waitForIdle()
            }

            // Cover Miuix + Liquid Glass & Settings multi-level transitions (read-only)
            exerciseSettingsAndMiuix()
        }
    }

    private fun MacrobenchmarkScope.exerciseNovelReaderMode() {
        device.wait(Until.findObject(By.desc("更多选项")), 2_000)?.let { overflowBtn ->
            overflowBtn.click()
            device.waitForIdle()

            val readerEntry = device.wait(Until.findObject(By.text("阅读模式")), 2_000)
                ?: device.wait(Until.findObject(By.text("小说模式")), 2_000)
            if (readerEntry == null) {
                device.pressBack()
                device.waitForIdle()
                return
            }

            readerEntry.click()
            device.waitForIdle()
            device.wait(Until.hasObject(By.text(NOVEL_HEADER_PAGE_PATTERN)), 2_000)

            val width = device.displayWidth
            val height = device.displayHeight
            val centerY = height / 2
            val leftX = (width * 0.22f).toInt()
            val rightX = (width * 0.78f).toInt()

            // Turn forward two pages, then back one page (avoid edge back-gesture zone)
            repeat(2) {
                device.swipe(rightX, centerY, leftX, centerY, 18)
                device.waitForIdle()
            }
            device.swipe(leftX, centerY, rightX, centerY, 18)
            device.waitForIdle()

            // Tap center to open immersive HUD
            device.click(width / 2, centerY)
            device.waitForIdle()
            if (device.wait(Until.findObject(By.desc("退出阅读模式")), 2_000) == null) {
                device.click(width / 2, centerY)
                device.waitForIdle()
            }

            // Open 排版 / 纸张(主题) / 目录 panels briefly if visible (read-only)
            device.wait(Until.findObject(By.text("排版")), 2_000)?.let {
                it.click()
                device.waitForIdle()
            }
            (device.wait(Until.findObject(By.text("纸张")), 2_000)
                ?: device.wait(Until.findObject(By.text("主题")), 2_000))?.let {
                it.click()
                device.waitForIdle()
            }
            device.wait(Until.findObject(By.text("目录")), 2_000)?.let {
                it.click()
                device.waitForIdle()
            }

            // Exit Novel Reading Mode cleanly back to ThreadScreen
            device.wait(Until.findObject(By.desc("退出阅读模式")), 2_000)?.let { exitBtn ->
                exitBtn.click()
                device.wait(Until.gone(By.desc("退出阅读模式")), 2_000)
                device.waitForIdle()
            }
            repeat(3) {
                if (!isNovelReaderOverlayActive()) return@repeat
                device.pressBack()
                device.waitForIdle()
            }
        }
    }

    private fun MacrobenchmarkScope.isNovelReaderOverlayActive(): Boolean =
        device.hasObject(By.desc("退出阅读模式")) ||
            device.hasObject(By.text(NOVEL_HEADER_PAGE_PATTERN))

    private fun MacrobenchmarkScope.exerciseSettingsAndMiuix() {
        device.wait(Until.findObject(By.text("更多")), 2_000)?.let { moreTab ->
            moreTab.click()
            device.waitForIdle()

            var switchedFromMaterialToMiuix = false
            device.wait(Until.findObject(By.text("应用设置")), 2_000)?.let { settingsEntry ->
                settingsEntry.click()
                device.waitForIdle()

                device.wait(Until.findObject(By.text("阅读与排版")), 2_000)?.let { readingEntry ->
                    readingEntry.click()
                    device.waitForIdle()
                    device.pressBack()
                    device.waitForIdle()
                }

                device.wait(Until.findObject(By.text("外观与主题")), 2_000)?.let { themeEntry ->
                    themeEntry.click()
                    device.waitForIdle()

                    val wasAlreadyMiuix =
                        device.wait(Until.findObject(By.text("外观与配色")), 2_000) != null ||
                            device.wait(Until.findObject(By.text("视觉与定时")), 2_000) != null

                    val miuixChoice = device.wait(Until.findObject(By.text("HyperOS (Miuix)")), 2_000)
                        ?: device.wait(Until.findObject(By.textContains("HyperOS")), 2_000)
                        ?: device.wait(Until.findObject(By.textContains("MIUIX")), 2_000)

                    miuixChoice?.let { pill ->
                        if (!wasAlreadyMiuix) {
                            pill.click()
                            device.waitForIdle()
                            switchedFromMaterialToMiuix = true
                        }
                        // Scroll Appearance settings so Miuix cards & 液态玻璃特效 switch are rendered
                        device.wait(Until.findObject(By.scrollable(true)), 2_000)?.let { settingsList ->
                            shortReadSwipe(settingsList.visibleBounds, fraction = 0.35f, steps = 18)
                            shortReadSwipe(settingsList.visibleBounds, fraction = 0.35f, steps = 18, reverse = true)
                        }
                    }

                    device.pressBack()
                    device.waitForIdle()
                }

                device.pressBack()
                device.waitForIdle()
            }

            // Browse Board + HyperLiquidGlassDock (Haze) while MIUIX is active
            device.wait(Until.findObject(By.text("板块")), 2_000)?.let { boardTab ->
                boardTab.click()
                device.waitForIdle()
                if (switchedFromMaterialToMiuix) {
                    device.wait(Until.findObject(By.res(BOARD_LIST_TAG).scrollable(true)), 2_000)?.let { miuixBoard ->
                        val bounds = miuixBoard.visibleBounds
                        shortReadSwipe(bounds, fraction = 0.25f, steps = 18)
                        flingSwipe(bounds, steps = 10)
                        flingSwipe(bounds, steps = 12, reverse = true)
                        shortReadSwipe(bounds, fraction = 0.22f, steps = 18, reverse = true)
                        device.waitForIdle()
                    }
                }
            }

            // Restore Material style if we switched away from it
            if (switchedFromMaterialToMiuix) {
                device.wait(Until.findObject(By.text("更多")), 2_000)?.let { restoreMoreTab ->
                    restoreMoreTab.click()
                    device.waitForIdle()
                    device.wait(Until.findObject(By.text("应用设置")), 2_000)?.let { restoreSettingsEntry ->
                        restoreSettingsEntry.click()
                        device.waitForIdle()
                        device.wait(Until.findObject(By.text("外观与主题")), 2_000)?.let { restoreThemeEntry ->
                            restoreThemeEntry.click()
                            device.waitForIdle()
                            val materialChoice = device.wait(Until.findObject(By.text("默认 (Material)")), 2_000)
                                ?: device.wait(Until.findObject(By.textContains("Material")), 2_000)
                            materialChoice?.let {
                                it.click()
                                device.waitForIdle()
                            }
                            device.pressBack()
                            device.waitForIdle()
                        }
                        device.pressBack()
                        device.waitForIdle()
                    }
                    device.wait(Until.findObject(By.text("板块")), 2_000)?.let { restoreBoardTab ->
                        restoreBoardTab.click()
                        device.waitForIdle()
                    }
                }
            }
        }
    }

    private fun MacrobenchmarkScope.waitForBoardContentReady() {
        device.wait(Until.hasObject(By.res(BOARD_LIST_TAG)), 8_000)
        val deadline = System.currentTimeMillis() + 12_000
        while (System.currentTimeMillis() < deadline) {
            if (device.hasObject(By.res(BOARD_LIST_TAG)) && device.hasObject(By.textContains("No."))) {
                device.waitForIdle()
                return
            }
            Thread.sleep(250)
        }
    }

    private fun MacrobenchmarkScope.visibleList(tag: String) =
        checkNotNull(device.wait(Until.findObject(By.res(tag).scrollable(true)), 8_000)) {
            "Expected scrollable list: $tag"
        }

    private fun MacrobenchmarkScope.openScrollableThread(): Boolean {
        val card = (0..4).firstNotNullOfOrNull { attempt ->
            val board = visibleList(BOARD_LIST_TAG)
            val candidate = board.findObjects(By.res("forum_long_thread_card")).firstOrNull {
                it.visibleBounds.height() >= board.visibleBounds.height() / 8
            }
            if (candidate == null && attempt < 4) {
                flingSwipe(board.visibleBounds, steps = 28)
                device.waitForIdle()
            }
            candidate
        } ?: return false
        val bounds = card.visibleBounds
        device.click(bounds.left + bounds.width() / 100, bounds.centerY())
        device.wait(Until.hasObject(By.res(DETAIL_LIST_TAG)), 8_000)
        device.waitForIdle()
        return device.hasObject(By.res(DETAIL_LIST_TAG))
    }

    private fun MacrobenchmarkScope.shortReadSwipe(
        bounds: Rect,
        fraction: Float,
        steps: Int,
        reverse: Boolean = false
    ) {
        val halfSpan = (bounds.height() * fraction / 2f).toInt().coerceAtLeast(1)
        val top = bounds.centerY() - halfSpan
        val bottom = bounds.centerY() + halfSpan
        val start = if (reverse) top else bottom
        val end = if (reverse) bottom else top
        device.swipe(bounds.centerX(), start, bounds.centerX(), end, steps)
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.flingSwipe(
        bounds: Rect,
        steps: Int,
        reverse: Boolean = false
    ) {
        val top = bounds.top + (bounds.height() * 0.22f).toInt()
        val bottom = bounds.top + (bounds.height() * 0.80f).toInt()
        val start = if (reverse) top else bottom
        val end = if (reverse) bottom else top
        device.swipe(bounds.centerX(), start, bounds.centerX(), end, steps)
        device.waitForIdle()
    }

    private companion object {
        val TARGET_PACKAGE: String = InstrumentationRegistry.getArguments()
            .getString("miooTargetPackage", "com.mioo.dao")
            .also { require(it == "com.mioo.dao" || it == "com.mioo.dao.beta") }
        const val BOARD_LIST_TAG = "forum_board_list"
        const val DETAIL_LIST_TAG = "thread_reading_list"
        val NOVEL_HEADER_PAGE_PATTERN: Pattern = Pattern.compile("^串 \\d+/\\d+$")
    }
}
