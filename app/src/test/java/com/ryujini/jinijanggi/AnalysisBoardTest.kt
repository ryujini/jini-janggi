package com.ryujini.jinijanggi

import com.ryujini.jinijanggi.game.AnalysisBoard
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.Kind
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
 * 복기 화면 '놓아보기' 판 검증.
 * - 기보의 장면을 그대로 복사해 시작하는지
 * - 차례인 진영의 알만 골라지고, 합법수만 둘 수 있는지
 * - 한 수 두면 차례가 넘어가고 양쪽 말을 모두 둘 수 있는지
 * - 되돌리기·다시 시작이 판을 정확히 되돌리는지
 */
class AnalysisBoardTest {

    private fun start(side: Side = Side.CHO) =
        AnalysisBoard(Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA), side)

    @Test
    fun startsFromGivenPosition() {
        val board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        val a = AnalysisBoard(board, Side.HAN)
        assertEquals(Side.HAN, a.sideToMove)
        assertEquals(0, a.moveCount)
        assertFalse(a.canUndo)
        assertNull(a.selected)
        // 판을 건드리지 않고 그대로 복사해서 시작합니다.
        assertEquals(board.at(4, 1)?.kind, a.board.at(4, 1)?.kind)
    }

    @Test
    fun selectingOwnPieceShowsLegalTargets() {
        val a = start()
        val horse = Rules.index(1, 0)          // 초의 마 — 시작 자세에서도 갈 곳이 있습니다
        a.tap(horse)
        assertEquals(horse, a.selected)
        assertTrue("마는 갈 수 있는 칸이 있어야 합니다", a.targets.isNotEmpty())
        assertTrue(a.targets.all { it.fx == 1 && it.fy == 0 })
        // 합법수만 들어 있습니다.
        val legal = Rules.legalMoves(a.board, Side.CHO)
        assertTrue(a.targets.all { t -> legal.any { it == t } })
    }

    @Test
    fun tappingSelectedPieceAgainDeselects() {
        val a = start()
        val horse = Rules.index(1, 0)
        a.tap(horse)
        a.tap(horse)
        assertNull(a.selected)
        assertTrue(a.targets.isEmpty())
    }

    @Test
    fun cannotSelectOpponentPieceOnYourTurn() {
        val a = start()
        val enemy = Rules.index(1, 7)   // 한의 포
        a.tap(enemy)
        assertNull(a.selected)
        assertTrue(a.targets.isEmpty())
    }

    @Test
    fun moveFlipsTurnAndBothSidesCanPlay() {
        val a = start()
        val mine = a.targetsAfterSelecting(Rules.index(1, 0))      // 초의 마
        assertNotNull(mine)
        val first = mine!!.first()
        assertTrue(a.play(first))
        assertEquals(Side.HAN, a.sideToMove)
        assertEquals(1, a.moveCount)
        assertNull(a.selected)
        assertEquals(a.board.at(first.tx, first.ty)?.side, Side.CHO)

        // 이제 한 진영 알을 골라 되돌려 둘 수 있습니다.
        val reply = a.targetsAfterSelecting(Rules.index(1, 9))     // 한의 마
        assertNotNull(reply)
        assertTrue(a.play(reply!!.first()))
        assertEquals(Side.CHO, a.sideToMove)
        assertEquals(2, a.moveCount)
    }

    @Test
    fun illegalMoveIsRejected() {
        val a = start()
        val before = a.board
        // 초 차(0,0)를 대각선 멀리로 — 합법수가 아닙니다.
        assertFalse(a.play(Move(0, 0, 4, 4)))
        assertEquals(before, a.board)
        assertEquals(Side.CHO, a.sideToMove)
    }

    @Test
    fun undoRestoresBoardAndTurn() {
        val a = start()
        val startBoard = a.board
        val targets = a.targetsAfterSelecting(Rules.index(1, 0))!!
        a.play(targets.first())
        assertTrue(a.canUndo)
        assertTrue(a.undo())
        assertEquals(startBoard, a.board)
        assertEquals(Side.CHO, a.sideToMove)
        assertEquals(0, a.moveCount)
        assertFalse(a.undo())
    }

    @Test
    fun canPlaySeveralMovesThenUndoAll() {
        val a = start()
        var moves = 0
        var guard = 0
        while (guard++ < 6) {
            val side = a.sideToMove
            val candidate = a.board.pieces(side)
                .flatMap { (idx, _) -> a.movesFrom(Rules.xOf(idx), Rules.yOf(idx)) }
                .firstOrNull() ?: break
            if (!a.play(candidate)) break
            moves++
        }
        assertTrue("여러 수를 둘 수 있어야 합니다", moves >= 4)
        assertEquals(moves, a.moveCount)
        repeat(moves) { assertTrue(a.undo()) }
        assertEquals(0, a.moveCount)
        assertEquals(Side.CHO, a.sideToMove)
    }

    @Test
    fun capturedPieceIsRemovedFromTargets() {
        // 초 차가 한의 졸을 잡는 자리를 만듭니다.
        val board = Board.build { x, y ->
            when {
                x == 0 && y == 0 -> com.ryujini.jinijanggi.game.Piece(Side.CHO, Kind.CHARIOT)
                x == 0 && y == 4 -> com.ryujini.jinijanggi.game.Piece(Side.HAN, Kind.SOLDIER)
                x == 4 && y == 1 -> com.ryujini.jinijanggi.game.Piece(Side.CHO, Kind.GENERAL)
                x == 4 && y == 9 -> com.ryujini.jinijanggi.game.Piece(Side.HAN, Kind.GENERAL)
                else -> null
            }
        }
        val a = AnalysisBoard(board, Side.CHO)
        a.tap(Rules.index(0, 0))
        val capture = a.targets.firstOrNull { it.tx == 0 && it.ty == 4 }
        assertNotNull("한 졸을 잡는 수가 있어야 합니다", capture)
        assertTrue(a.play(capture!!))
        val landed = a.board.at(0, 4)
        assertEquals(Kind.CHARIOT, landed?.kind)
        assertEquals(Side.CHO, landed?.side)
    }

    @Test
    fun enemyGeneralIsNotCaptured() {
        // 초 차가 한 궁을 바로 앞에서 보고 있는 자리 — 궁을 잡는 수는 내지 않습니다.
        val board = Board.build { x, y ->
            when {
                x == 4 && y == 5 -> com.ryujini.jinijanggi.game.Piece(Side.CHO, Kind.CHARIOT)
                x == 4 && y == 9 -> com.ryujini.jinijanggi.game.Piece(Side.HAN, Kind.GENERAL)
                x == 3 && y == 0 -> com.ryujini.jinijanggi.game.Piece(Side.CHO, Kind.GENERAL)
                else -> null
            }
        }
        val a = AnalysisBoard(board, Side.CHO)
        a.tap(Rules.index(4, 5))
        assertTrue(a.targets.none { it.tx == 4 && it.ty == 9 })
        assertFalse(a.play(Move(4, 5, 4, 9)))
    }

    @Test
    fun versionChangesOnEveryChange() {
        val a = start()
        val v0 = a.version
        a.tap(Rules.index(1, 0))
        assertTrue(a.version > v0)
        val v1 = a.version
        val targets = a.targets
        a.play(targets.first())
        assertTrue(a.version > v1)
    }

    /** 알을 골라 두었을 때의 합법수(고를 수 없으면 null). */
    private fun AnalysisBoard.targetsAfterSelecting(index: Int): List<Move>? {
        tap(index)
        if (selected == null) return null
        return targets.ifEmpty { null }
    }
}
