package com.ryujini.jinijanggi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ryujini.jinijanggi.game.RewardProgress
import com.ryujini.jinijanggi.game.RewardRules
import com.ryujini.jinijanggi.ui.JiniJanggiTheme
import com.ryujini.jinijanggi.ui.RewardGalleryDialog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.random.Random

/**
 * v1.0.12 사진첩 화면 — 보상 창에서 `완성한 보상 (N장)` 탭을 열고, 사진을 눌러 전체 화면으로 봅니다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xhdpi")
class V112AlbumUiTest {

    @get:Rule
    val rule = createComposeRule()

    private fun progressAfterWins(count: Int): RewardProgress {
        var p = RewardProgress()
        val random = Random(11)
        repeat(count) { p = RewardRules.onWin(p, random) }
        return p
    }

    @Test
    fun albumTabShowsCompletedPhotoAndOpensFullScreen() {
        // 두 장을 다 맞춘 상태 — 사진첩에 두 장이 들어 있습니다.
        val progress = progressAfterWins(RewardRules.STEPS * 2)
        rule.setContent {
            JiniJanggiTheme {
                Box(Modifier.fillMaxSize().background(Color(0xFF0C1410))) {
                    RewardGalleryDialog(progress = progress, onClose = {})
                }
            }
        }
        rule.waitForIdle()

        // 지금 맞추는 사진 탭이 먼저 보입니다.
        rule.onNodeWithText("지금").assertIsDisplayed()

        // 완성한 보상 탭으로 — 두 장이 나옵니다.
        rule.onNodeWithText("완성한 보상 (2장)").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("1번째 사진").assertIsDisplayed()
        rule.onNodeWithText("2번째 사진").assertIsDisplayed()

        // 한 장을 누르면 전체 화면 감상.
        rule.onNodeWithText("2번째 사진").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("2번째 사진 — 보상").assertIsDisplayed()
        rule.onNodeWithText("화면을 누르면 닫힙니다").assertIsDisplayed()
    }

    @Test
    fun albumTabTellsYouWhenNothingIsCompletedYet() {
        rule.setContent {
            JiniJanggiTheme {
                Box(Modifier.fillMaxSize().background(Color(0xFF0C1410))) {
                    RewardGalleryDialog(progress = RewardProgress(), onClose = {})
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("완성한 보상 (0장)").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("아직 완성한 사진이 없습니다", substring = true).assertIsDisplayed()
    }
}
