package com.ryujini.jinijanggi

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.GameRecord
import com.ryujini.jinijanggi.game.Outcome
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.TimeControl
import com.ryujini.jinijanggi.game.parseUciMove
import com.ryujini.jinijanggi.ui.GameScreen
import com.ryujini.jinijanggi.ui.JiniJanggiTheme
import com.ryujini.jinijanggi.ui.ReplayScreen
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
                StartScreen(game, onStart = {}, onResume = {}, onHistory = {}, onPuzzles = {})
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("대국 시작").assertExists()
        rule.onNodeWithText("대국이력").assertExists()
        rule.onNodeWithText("내 차림").assertExists()
        // 사활 문제·5승 보상 입구도 홈에 있습니다.
        rule.onNodeWithText("사활 문제").assertExists()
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
        // 무르기는 v1.0.7 에서 완전히 빠졌습니다.
        rule.onNodeWithText("무르기").assertDoesNotExist()
        rule.onNodeWithText("한수쉼").assertExists()
        rule.onNodeWithText("기권").assertExists()
    }

    @Test
    fun boardRendersChariotImpactWithoutCrashing() {
        // 차가 잡힌 순간의 충격파 임팩트가 죽지 않는지 확인합니다.
        val board = com.ryujini.jinijanggi.game.Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        rule.setContent {
            JiniJanggiTheme {
                com.ryujini.jinijanggi.ui.JanggiBoardView(
                    board = board,
                    selected = null,
                    targets = emptyList(),
                    lastMove = null,
                    hint = null,
                    checkSide = null,
                    userSide = Side.CHO,
                    impact = 0.5f,
                    impactEvent = 1,
                    impactPos = com.ryujini.jinijanggi.game.Rules.index(5, 5),
                    onTap = {},
                    modifier = androidx.compose.ui.Modifier.size(360.dp, 400.dp)
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("지니장기").assertDoesNotExist()
    }

    @Test
    fun hudShowsCurrentMoveOutOfTwoHundred() {
        val game = controller()
        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.startGame()
        rule.setContent {
            JiniJanggiTheme { GameScreen(game = game, ads = null, onLeave = {}) }
        }
        rule.waitForIdle()
        rule.onNodeWithText("0 / 200수").assertExists()
    }

    @Test
    fun hudShowsAutoLevelScoreOutOfFiveWithGauge() {
        val game = controller()
        game.lockAutoStartGrade("8급")
        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.startGame()
        rule.setContent {
            JiniJanggiTheme { GameScreen(game = game, ads = null, onLeave = {}) }
        }
        rule.waitForIdle()
        // v1.0.10 의 -5~+5 점수를 "자동 8급 (0)" 처럼 괄호로 다시 보여 줍니다.
        rule.onNodeWithText("자동 8급 (0)").assertExists()
        // 0 을 가운데 둔 양방향 게이지 바.
        rule.onNodeWithTag("autoLevelGauge").assertExists()
    }

    @Test
    fun settingsShowUpdateAndNoAiEngineChoice() {
        val game = controller()
        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.startGame()
        rule.setContent {
            JiniJanggiTheme { GameScreen(game = game, ads = null, onLeave = {}) }
        }
        rule.waitForIdle()
        rule.onNodeWithText("설정").performClick()
        rule.waitForIdle()
        // v1.0.11: 상대 AI 는 Fairy-Stockfish 하나뿐이라 엔진 선택·Gemma 모델 항목이 없습니다.
        rule.onNodeWithText("AI 엔진").assertDoesNotExist()
        rule.onNodeWithText("온디바이스 Gemma 4").assertDoesNotExist()
        rule.onNodeWithText("업데이트 확인").assertExists()
        rule.onNodeWithText("지금 버전 v1.0.15 (versionCode 17)").assertExists()
    }

    @Test
    fun replayStudyModeAcceptsBoardTapsAndUndo() {
        // v1.0.8: 복기 화면의 '놓아보기'에서 판을 눌러 실제로 두고, 되돌리고, 기보로 돌아옵니다.
        val record = GameRecord(
            id = 1L,
            timeMs = 1_800_000_000_000L,
            mySide = Side.CHO,
            levelLabel = "10급",
            outcome = Outcome.WIN,
            title = "초 승",
            myCharim = Charim.MA_SANG_SANG_MA,
            aiCharim = Charim.MA_SANG_SANG_MA,
            moves = listOfNotNull(parseUciMove("b1c3"), parseUciMove("h10g8"))
        )
        rule.setContent {
            JiniJanggiTheme { ReplayScreen(record = record, onBack = {}) }
        }
        rule.waitForIdle()
        rule.onNodeWithText("놓아보기 — 이 자세에서 직접 둬 보기").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("직접 둔 수 0수", substring = true).assertExists()

        // 판 좌표(0,0)=초 차, (0,1)=그 위 칸 — 초는 화면 아래쪽에 그려집니다.
        val node = rule.onNodeWithTag("replayBoard").fetchSemanticsNode()
        val w = node.size.width.toFloat()
        val h = node.size.height.toFloat()
        val frame = minOf(w, h) * 0.010f
        val cell = minOf((w - 2f * frame) / 9f, (h - 2f * frame) / 10f)
        val ox = (w - 8f * cell) / 2f
        val oy = (h - 9f * cell) / 2f

        rule.onNodeWithTag("replayBoard").performTouchInput {
            click(Offset(ox, oy + 9f * cell))
        }
        rule.waitForIdle()
        rule.onNodeWithTag("replayBoard").performTouchInput {
            click(Offset(ox, oy + 8f * cell))
        }
        rule.waitForIdle()
        rule.onNodeWithText("직접 둔 수 1수", substring = true).assertExists()

        rule.onNodeWithText("되돌리기").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("직접 둔 수 0수", substring = true).assertExists()

        rule.onNodeWithText("원래 기보로").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("다음 수").assertExists()
    }

    @Test
    fun replayScreenOpensStudyModeAndReturns() {
        val record = GameRecord(
            id = 1L,
            timeMs = 1_800_000_000_000L,
            mySide = Side.CHO,
            levelLabel = "10급",
            outcome = Outcome.WIN,
            title = "초 승",
            myCharim = Charim.MA_SANG_SANG_MA,
            aiCharim = Charim.MA_SANG_SANG_MA,
            moves = listOfNotNull(parseUciMove("b1c3"), parseUciMove("h10g8"))
        )
        rule.setContent {
            JiniJanggiTheme { ReplayScreen(record = record, onBack = {}) }
        }
        rule.waitForIdle()
        rule.onNodeWithText("처음").assertExists()
        rule.onNodeWithText("다음 수").assertExists()

        // 놓아보기 켜기 → 직접 두는 판으로 바뀌고 '원래 기보로' 버튼이 나옵니다.
        rule.onNodeWithText("놓아보기 — 이 자세에서 직접 둬 보기").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("원래 기보로").assertExists()
        rule.onNodeWithText("되돌리기").assertExists()

        // 원래 기보로 돌아가기 → 복기 버튼들이 다시 나옵니다.
        rule.onNodeWithText("원래 기보로").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("다음 수").assertExists()
    }
}
