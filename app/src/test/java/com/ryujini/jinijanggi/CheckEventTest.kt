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
 * 마지막 수가 외통수(승부를 내는 장군)일 때는 '장군!' 연출이 울리지 않아야 합니다.
 *
 * 대국 화면은 [GameController.checkSeq] 가 늘어나는 순간에만 장군 배너·흔들림·소리를 냅니다.
 * 그래서 외통수로 끝난 수 뒤에 checkSeq 가 그대로 0 인지, 그리고 이어지는 판의 보통 장군은
 * 여전히 1 이 되는지를 함께 확인합니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CheckEventTest {

    /**
     * 초 차(車)가 한 졸(兵)을 잡으면서 b5→e5 로 올라가 장군을 겁니다.
     *
     * @param mate true 면 초 차 세 개가 궁의 퇴로를 모두 막아 외통수가 되고,
     *             false 면 한 졸이 하나 남아 있어 장군일 뿐 대국은 이어집니다.
     */
    private fun position(mate: Boolean): Board = Board.build { x, y ->
        when {
            // 한 궁 (아래에서 두 번째 줄 오른쪽? — 한 진영은 y=7..9 궁성)
            x == 4 && y == 9 -> Piece(Side.HAN, Kind.GENERAL)
            // 초 궁
            x == 5 && y == 0 -> Piece(Side.CHO, Kind.GENERAL)
            // 장군을 가리고 있는 한 졸 — 차가 이 졸을 잡으면 장군이 됩니다.
            x == 4 && y == 5 -> Piece(Side.HAN, Kind.SOLDIER)
            // 장군을 거는 초 차
            x == 4 && y == 1 -> Piece(Side.CHO, Kind.CHARIOT)
            // 외통수가 아닐 때는 한이 둘 수 있는 수를 하나 남겨 둡니다.
            // (v1.0.14: 남은 기물이 10점 이하면 자동으로 점수 계산으로 끝나므로, 차를 하나 더 둡니다.)
            !mate && x == 0 && y == 9 -> Piece(Side.HAN, Kind.SOLDIER)
            !mate && x == 8 && y == 8 -> Piece(Side.HAN, Kind.CHARIOT)
            // 외통수일 때는 궁의 퇴로를 모두 막습니다.
            mate && x == 3 && y == 1 -> Piece(Side.CHO, Kind.CHARIOT)
            mate && x == 5 && y == 1 -> Piece(Side.CHO, Kind.CHARIOT)
            mate && x == 0 && y == 8 -> Piece(Side.CHO, Kind.CHARIOT)
            else -> null
        }
    }

    private fun controller(): GameController {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        return GameController(ctx)
    }

    /** 차를 골라 한 졸을 잡는 수(장군). */
    private fun playCheckingMove(game: GameController) {
        game.onSquare(Rules.index(4, 1))
        game.onSquare(Rules.index(4, 5))
    }

    @Test
    fun checkmateMoveDoesNotAnnounceCheck() {
        val game = controller()
        game.placeForTest(position(mate = true), Side.CHO)
        playCheckingMove(game)

        assertEquals("외통수로 끝나야 합니다", EndKind.CHECKMATE, game.status.kind)
        assertTrue("대국이 끝난 상태여야 합니다", game.status.over)
        assertEquals("외통수로 끝난 수에는 장군 연출이 울리지 않아야 합니다", 0, game.checkSeq)
        game.close()
    }

    @Test
    fun ordinaryCheckStillAnnouncesOnce() {
        val game = controller()
        game.placeForTest(position(mate = false), Side.CHO)
        playCheckingMove(game)

        assertFalse("대국은 이어져야 합니다", game.status.over)
        assertEquals("이어지는 판의 장군은 한 번 울려야 합니다", 1, game.checkSeq)
        assertEquals("장군을 당한 쪽이 표시되어야 합니다", Side.HAN, game.checkSide)
        game.close()
    }
}
