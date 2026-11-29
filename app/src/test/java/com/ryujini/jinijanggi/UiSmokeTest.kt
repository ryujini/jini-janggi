package com.ryujini.jinijanggi

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.TimeControl
import com.ryujini.jinijanggi.ui.GameScreen
import com.ryujini.jinijanggi.ui.JiniJanggiTheme
import com.ryujini.jinijanggi.ui.StartScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 화면이 구성 단계에서 죽지 않는지 확인하는 스모크 테스트.
 * (실기기 대신 Robolectric 으로 Compose 트리를 실제로 그려 봅니다.)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xhdpi")
class UiSmokeTest {

    @get:Rule
    val rule = createComposeRule()

    private fun controller(): GameController {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        return GameController(ctx)
    }

    @Test
    fun homeScreenShowsStartButtonAndHistory() {
        val game = controller()
        rule.setContent {
            JiniJanggiTheme {
                StartScreen(game, onStart = {}, onResume = {}, onHistory = {})
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("대국 시작").assertExists()
        rule.onNodeWithText("대국이력").assertExists()
        rule.onNodeWithText("내 차림").assertExists()
    }

    @Test
    fun gameScreenRendersBoardClocksAndActions() {
        val game = controller()
        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.startGame()
        rule.setContent {
            JiniJanggiTheme { GameScreen(game = game, ads = null, onLeave = {}) }
        }
        rule.waitForIdle()
        rule.onNodeWithText("무르기").assertExists()
        rule.onNodeWithText("한수쉼").assertExists()
        rule.onNodeWithText("기권").assertExists()
    }
}
