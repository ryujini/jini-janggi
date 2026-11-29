package com.ryujini.jinijanggi

import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.BoardView
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.Fen
import com.ryujini.jinijanggi.game.GameStore
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Level
import com.ryujini.jinijanggi.game.Move
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.0.1 에서 더한 두 가지를 지킵니다.
 *  - 사용자가 고른 진영은 항상 화면 아래쪽
 *  - 대국 자동 저장/이어하기
 */
class BoardAndSaveTest {

    /* ---------- 1. 진영 배치 ---------- */

    @Test
    fun choPlayerSeesOwnRankAtBottom() {
        // 초의 진영은 판 번호 y=0. 화면에서는 맨 아래(9행)여야 합니다.
        assertEquals(9, BoardView.screenRow(0, Side.CHO))
        assertEquals(0, BoardView.screenRow(9, Side.CHO))
        // 한의 진영 y=9 는 화면 맨 아래.
        assertEquals(9, BoardView.screenRow(9, Side.HAN))
        assertEquals(0, BoardView.screenRow(0, Side.HAN))
    }

    @Test
    fun screenRowAndBoardRowAreInverse() {
        for (side in Side.values()) {
            for (y in 0 until Board.HEIGHT) {
                val row = BoardView.screenRow(y, side)
                assertEquals(y, BoardView.boardRow(row, side))
            }
        }
    }

    @Test
    fun everyUserSideKeepsHomeRankAtBottomRow() {
        for (side in Side.values()) {
            val home = if (side == Side.CHO) 0 else 9
            assertEquals(9, BoardView.screenRow(home, side))
        }
    }

    /* ---------- 2. 대국 저장/이어하기 ---------- */

    @Test
    fun savedGameRestoresBoardTurnAndCaptures() {
        var board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        val moves = ArrayList<Move>()

        fun play(m: Move) {
            board = board.moved(m)
            moves.add(m)
        }
        // 초 졸 e4→e5, 한 졸 e7→e6, 초 포 b3(포) 가 b6 졸을 잡는 수
        play(Move(4, 3, 4, 4))
        play(Move(4, 6, 4, 5))
        play(Move(1, 2, 1, 5))

        val text = GameStore.encode(
            board = board,
            turn = Side.HAN,
            mySide = Side.CHO,
            myCharim = Charim.MA_SANG_SANG_MA,
            aiCharim = Charim.MA_SANG_SANG_MA,
            levelGrade = Level.ALL[6].grade,
            lastMove = moves.last(),
            passStreak = 0,
            choCaptured = listOf(Kind.SOLDIER),
            hanCaptured = emptyList(),
            moves = moves
        )

        val restored = GameStore.decode(text)
        assertNotNull(restored)
        restored!!
        assertEquals(Fen.of(board, Side.HAN), Fen.of(restored.board, restored.turn))
        assertEquals(Side.HAN, restored.turn)
        assertEquals(Side.CHO, restored.mySide)
        assertEquals(3, restored.moves.size)
        assertEquals(3, restored.history.size)
        assertEquals(listOf(Kind.SOLDIER), restored.choCaptured)
        // 마지막 수(포가 졸을 잡음)의 도착 칸에는 포가 있어야 합니다.
        assertEquals(Kind.CANNON, restored.board.at(1, 5)?.kind)
    }

    @Test
    fun emptyOrBrokenSaveGivesNull() {
        assertNull(GameStore.decode(null))
        assertNull(GameStore.decode(""))
        assertNull(GameStore.decode("garbage"))
    }

    @Test
    fun boardTextRoundTrip() {
        val board = Board.initial(Charim.SANG_MA_MA_SANG, Charim.MA_SANG_SANG_MA)
        val text = GameStore.encodeBoard(board)
        assertEquals(Board.SQUARES * 2, text.length)
        val back = GameStore.decodeBoard(text)
        assertNotNull(back)
        assertEquals(Fen.of(board, Side.CHO), Fen.of(back!!, Side.CHO))
    }

    @Test
    fun savedTurnIsNotAlwaysTheUsersSide() {
        // 사용자가 한 진영일 때 저장해도 그대로 복원되어야 합니다.
        val board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        val text = GameStore.encode(
            board = board,
            turn = Side.CHO,
            mySide = Side.HAN,
            myCharim = Charim.MA_SANG_SANG_MA,
            aiCharim = Charim.SANG_MA_SANG_MA,
            levelGrade = "2단",
            lastMove = null,
            passStreak = 0,
            choCaptured = emptyList(),
            hanCaptured = emptyList(),
            moves = emptyList()
        )
        val restored = GameStore.decode(text)
        assertNotNull(restored)
        assertEquals(Side.HAN, restored!!.mySide)
        assertEquals(Charim.SANG_MA_SANG_MA, restored.aiCharim)
        assertEquals("2단", restored.levelGrade)
        assertTrue(restored.history.isEmpty())
    }

    @Test
    fun savedGameIsPlayable() {
        // 저장을 풀어 둔 판에서 바로 합법수를 둘 수 있어야 합니다.
        val board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        val restored = GameStore.decode(
            GameStore.encode(
                board = board,
                turn = Side.CHO,
                mySide = Side.CHO,
                myCharim = Charim.MA_SANG_SANG_MA,
                aiCharim = Charim.MA_SANG_SANG_MA,
                levelGrade = Level.ALL[6].grade,
                lastMove = null,
                passStreak = 0,
                choCaptured = emptyList(),
                hanCaptured = emptyList(),
                moves = emptyList()
            )
        )!!
        assertTrue(Rules.legalMoves(restored.board, restored.turn).isNotEmpty())
        assertFalse(Rules.inCheck(restored.board, restored.turn))
    }
}
