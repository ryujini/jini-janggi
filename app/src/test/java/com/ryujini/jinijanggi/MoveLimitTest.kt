package com.ryujini.jinijanggi

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.EndKind
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Piece
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 200수 제한 — 정해 둔 수를 채우면 외통수가 아닌 한 기물 점수로 승패를 내야 합니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MoveLimitTest {

    /**
     * 초 차 하나가 더 있는 판. 두 궁은 같은 줄에 마주 보지 않게 둡니다(빅장 무승부 방지).
     * 초가 a1→a2 로 차를 한 칸 올리면 아직 승부가 나지 않은 채 한 수가 늘어납니다.
     */
    private fun position(choExtra: Boolean): Board = Board.build { x, y ->
        when {
            x == 3 && y == 1 -> Piece(Side.CHO, Kind.GENERAL)
            x == 4 && y == 9 -> Piece(Side.HAN, Kind.GENERAL)
            choExtra && x == 0 && y == 0 -> Piece(Side.CHO, Kind.CHARIOT)
            !choExtra && x == 0 && y == 9 -> Piece(Side.HAN, Kind.CHARIOT)
            // v1.0.14: 남은 기물 10점 이하 자동 종료에 먼저 걸리지 않도록 양쪽에 차를 하나씩 더 둡니다.
            x == 8 && y == 0 -> Piece(Side.CHO, Kind.CHARIOT)
            x == 8 && y == 9 -> Piece(Side.HAN, Kind.CHARIOT)
            else -> null
        }
    }

    private fun controller(): GameController =
        GameController(ApplicationProvider.getApplicationContext<Context>())

    private fun playOneMove(game: GameController) {
        if (game.mySide == Side.CHO) {
            game.onSquare(Rules.index(0, 0))
            game.onSquare(Rules.index(0, 1))
        } else {
            game.onSquare(Rules.index(0, 9))
            game.onSquare(Rules.index(0, 8))
        }
    }

    @Test
    fun limitConstantIsTwoHundred() {
        assertEquals(200, GameController.MOVE_LIMIT)
    }

    @Test
    fun reachingLimitJudgesByMaterial() {
        val game = controller()
        game.placeForTest(position(choExtra = true), Side.CHO)
        game.setMoveCountForTest(GameController.MOVE_LIMIT - 1)
        assertEquals(GameController.MOVE_LIMIT - 1, game.moveCount)

        playOneMove(game)

        assertEquals("200수를 채운 수에서 대국이 끝나야 합니다", GameController.MOVE_LIMIT, game.moveCount)
        assertTrue("대국이 끝난 상태여야 합니다", game.status.over)
        assertEquals(EndKind.SCORE, game.status.kind)
        assertEquals("기물이 많은 초가 이깁니다", Side.CHO, game.status.winner)
        assertEquals("초 승", game.status.title)
        assertTrue("200수 제한으로 판정했음을 알려야 합니다", game.status.detail.contains("200수 제한"))
        game.close()
    }

    @Test
    fun reachingLimitWithLessMaterialLosesOnScore() {
        val game = controller()
        game.placeForTest(position(choExtra = false), Side.HAN, user = Side.HAN)
        game.setMoveCountForTest(GameController.MOVE_LIMIT - 1)

        // 한 차례에는 한 쪽이 둡니다 — 여기서는 한이 차를 올려 200수를 채웁니다.
        playOneMove(game)

        assertEquals(GameController.MOVE_LIMIT, game.moveCount)
        assertEquals(EndKind.SCORE, game.status.kind)
        assertEquals("기물이 많은 한이 이깁니다", Side.HAN, game.status.winner)
        assertTrue(game.status.detail.contains("200수 제한"))
        game.close()
    }

    @Test
    fun oneMoveBeforeLimitTheGameGoesOn() {
        val game = controller()
        game.placeForTest(position(choExtra = true), Side.CHO)
        game.setMoveCountForTest(GameController.MOVE_LIMIT - 2)

        playOneMove(game)

        assertFalse("199수에서는 아직 끝나지 않습니다", game.status.over)
        assertEquals(GameController.MOVE_LIMIT - 1, game.moveCount)
        game.close()
    }
}
