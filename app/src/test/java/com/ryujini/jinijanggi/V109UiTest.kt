package com.ryujini.jinijanggi

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Piece
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.TimeControl
import com.ryujini.jinijanggi.ui.GameScreen
import com.ryujini.jinijanggi.ui.JiniJanggiTheme
import com.ryujini.jinijanggi.ui.StartScreen
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.0.9 화면 동작.
 *
 *  - 홈의 AI 급수 칸은 자동 급수가 시작되면 잠깁니다(눌러도 목록이 열리지 않음).
 *  - 보상은 숫자 없이 "보상" 으로만 보입니다.
 *  - 설정에 전체 초기화와 🎄 크리스마스 캐롤 스위치가 있습니다.
 *  - 이긴 판에서는 결과창에 사진이 들어가지 않고 "보상 보기" 만 있습니다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xhdpi")
class V109UiTest {

    @get:Rule
    val rule = createComposeRule()

    private fun controller(): GameController =
        GameController(ApplicationProvider.getApplicationContext<Context>())

    private fun texts(vararg labels: String): Boolean =
        labels.any { rule.onAllNodesWithText(it, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun lockedAutoLevelDoesNotOpenTheGradeList() {
        val game = controller()
        game.lockAutoStartGrade("8급")
        rule.setContent {
            JiniJanggiTheme {
                StartScreen(game, onStart = {}, onResume = {}, onHistory = {}, onPuzzles = {})
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("🔒 자동 8급").assertIsDisplayed()

        // 잠긴 칸을 눌러도 급수 목록(18급 등)이 열리지 않습니다.
        rule.onNodeWithText("🔒 자동 8급").performClick()
        rule.waitForIdle()
        assertFalse("잠긴 뒤에는 급수 목록이 열리지 않습니다", texts("18급", "9단", "변경 불가"))
    }

    @Test
    fun rewardShowsNoPhotoCounts() {
        val game = controller()
        game.lockAutoStartGrade("8급")
        rule.setContent {
            JiniJanggiTheme {
                StartScreen(game, onStart = {}, onResume = {}, onHistory = {}, onPuzzles = {})
            }
        }
        rule.waitForIdle()
        // 홈 아래 보상 버튼은 숫자 없이 "보상" 만.
        rule.onNodeWithText("보상").assertIsDisplayed()
        // 사진 개수("1/3")·칸 수("3/5")·"세 장 모두" 같은 표기가 사라져야 합니다.
        assertFalse("사진 표기가 없어야 합니다", texts("사진 1", "사진 2", "사진 3", "사진 ", "세 장"))
    }

    @Test
    fun settingsOfferFullResetAndChristmasCarol() {
        val game = controller()
        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.startGame()
        rule.setContent {
            JiniJanggiTheme { GameScreen(game = game, ads = null, onLeave = {}) }
        }
        rule.waitForIdle()
        rule.onNodeWithText("설정").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("🎄 크리스마스 캐롤 (12/24~25)").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("전체 초기화").performScrollTo().assertIsDisplayed()

        // 초기화는 확인을 한 번 더 받습니다.
        rule.onNodeWithText("전체 초기화").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("전체 초기화할까요?").assertIsDisplayed()
        rule.onNodeWithText("취소").performClick()
        rule.waitForIdle()
        assertTrue("취소하면 아무 것도 지워지지 않습니다", game.inGame)
    }

    @Test
    fun christmasSwitchTurnsTheCarolOff() {
        val game = controller()
        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.startGame()
        rule.setContent {
            JiniJanggiTheme { GameScreen(game = game, ads = null, onLeave = {}) }
        }
        rule.waitForIdle()
        rule.onNodeWithText("설정").performClick()
        rule.waitForIdle()
        assertTrue(game.christmasCarol)
        rule.onNodeWithTag("christmasSwitch").performScrollTo().performClick()
        rule.waitForIdle()
        assertFalse("스위치를 누르면 꺼지고 바로 저장됩니다", game.christmasCarol)
    }

    @Test
    fun winResultOffersRewardViewInsteadOfPhotoCounts() {
        val game = controller()
        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.placeForTest(mateInOne(), Side.CHO)
        rule.setContent {
            JiniJanggiTheme { GameScreen(game = game, ads = null, onLeave = {}) }
        }
        rule.waitForIdle()
        // 초 차로 한 졸을 잡으며 외통수 → 이긴 판
        game.onSquare(Rules.index(4, 1))
        game.onSquare(Rules.index(4, 5))

        // 보상 사진 단독 연출(약 2초) 뒤에 결과창이 뜹니다.
        rule.waitUntil(timeoutMillis = 12_000) {
            rule.onAllNodesWithText("보상 보기").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(texts("보상 보기"))
        assertFalse("결과창에 사진 개수 표기가 없어야 합니다", texts("/5", "사진 "))
        game.close()
    }

    /** 초 차가 한 졸을 잡으며 외통수를 만드는 자리. */
    private fun mateInOne(): Board = Board.build { x, y ->
        when {
            x == 4 && y == 9 -> Piece(Side.HAN, Kind.GENERAL)
            x == 5 && y == 0 -> Piece(Side.CHO, Kind.GENERAL)
            x == 4 && y == 5 -> Piece(Side.HAN, Kind.SOLDIER)
            x == 4 && y == 1 -> Piece(Side.CHO, Kind.CHARIOT)
            x == 3 && y == 1 -> Piece(Side.CHO, Kind.CHARIOT)
            x == 5 && y == 1 -> Piece(Side.CHO, Kind.CHARIOT)
            x == 0 && y == 8 -> Piece(Side.CHO, Kind.CHARIOT)
            else -> null
        }
    }
}
