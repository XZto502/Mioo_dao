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

/**
 * Generates an ART Baseline Profile covering cold startup, board scrolling
 * (short reading swipes + long flings), thread detail reading, and return-to-board fling.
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

            // Open a thread with >= 20 replies, read, and return
            if (openScrollableThread()) {
                val detailBounds = visibleList(DETAIL_LIST_TAG).visibleBounds
                repeat(3) { shortReadSwipe(detailBounds, fraction = 0.26f, steps = 20) }
                shortReadSwipe(detailBounds, fraction = 0.22f, steps = 20, reverse = true)
                repeat(2) { flingSwipe(detailBounds, steps = 10) }
                flingSwipe(detailBounds, steps = 14, reverse = true)
                device.waitForIdle()

                device.pressBack()
                visibleList(BOARD_LIST_TAG)
                flingSwipe(visibleList(BOARD_LIST_TAG).visibleBounds, steps = 10)
                device.waitForIdle()
            }

            // Cover Miuix/Settings multi-level transitions (read-only)
            device.findObject(By.text("更多"))?.let { moreTab ->
                moreTab.click()
                device.waitForIdle()
                device.wait(Until.findObject(By.text("应用设置")), 2_000)?.let { settingsEntry ->
                    settingsEntry.click()
                    device.waitForIdle()
                    device.wait(Until.findObject(By.text("外观与主题")), 2_000)?.let { themeEntry ->
                        themeEntry.click()
                        device.waitForIdle()
                        device.pressBack()
                        device.waitForIdle()
                    }
                    device.wait(Until.findObject(By.text("阅读与排版")), 2_000)?.let { readingEntry ->
                        readingEntry.click()
                        device.waitForIdle()
                        device.pressBack()
                        device.waitForIdle()
                    }
                    device.pressBack()
                    device.waitForIdle()
                }
                device.findObject(By.text("板块"))?.let {
                    it.click()
                    device.waitForIdle()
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
    }
}
