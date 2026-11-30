package com.ryujini.jinijanggi

import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Move
import com.ryujini.jinijanggi.game.Piece
import com.ryujini.jinijanggi.game.PositionKey
import com.ryujini.jinijanggi.game.RepetitionState
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.0.4 반복수 규칙 검증.
 *
 *  - 같은 판면(기물 배치 + 차례)이 3회 반복되게 만드는 연속 장군은 둘 수 없다.
 *  - 장군이 아닌 3회 동수 반복은 무승부로 대국이 끝난다.
 */
class RepetitionTest {

    /** 판면 키는 기물 배치와 차례만 봅니다. */
    @Test
    fun positionKeySeesPiecesAndTurnOnly() {
        val board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        assertEquals(PositionKey.of(board, Side.CHO), PositionKey.of(board, Side.CHO))
        assertTrue(PositionKey.of(board, Side.CHO) != PositionKey.of(board, Side.HAN))
        assertTrue(
            PositionKey.of(board, Side.CHO) !=
                PositionKey.of(board.moved(parse("b1c3")!!), Side.CHO)
        )
    }

    private fun parse(uci: String) = com.ryujini.jinijanggi.game.parseUciMove(uci)

    /** 장군만 되풀이하는 차의 왕복 — 세 번째 반복이 되는 수는 금지되어야 합니다. */
    @Test
    fun continuousCheckRepetitionIsForbidden() {
        // 초: 궁(4,1), 차(2,4) / 한: 궁(3,8)
        var board = Board.build { x, y ->
            when {
                x == 4 && y == 1 -> Piece(Side.CHO, Kind.GENERAL)
                x == 2 && y == 4 -> Piece(Side.CHO, Kind.CHARIOT)
                x == 3 && y == 8 -> Piece(Side.HAN, Kind.GENERAL)
                else -> null
            }
        }
        var turn = Side.CHO
        val rep = RepetitionState()
        rep.reset(board, turn)

        /** 한 수를 두고 판면을 기록합니다(규칙 검사는 하지 않음 — 순서를 그대로 재현). */
        fun play(m: Move, mover: Side) {
            board = board.moved(m)
            turn = mover.other
            rep.record(board, turn, mover)
        }

        val first = Move(2, 4, 3, 4) // 차가 3줄로 — 장군
        assertTrue(Rules.inCheck(board.moved(first), Side.HAN))
        // 첫 번째 반복을 만드는 수는 아직 둘 수 있습니다.
        assertFalse(rep.isForbidden(board, Side.CHO, first))
        play(first, Side.CHO)
        play(Move(3, 8, 4, 8), Side.HAN) // 궁이 피함
        val second = Move(3, 4, 4, 4) // 다시 장군
        assertFalse(rep.isForbidden(board, Side.CHO, second))
        play(second, Side.CHO)
        play(Move(4, 8, 3, 8), Side.HAN)

        // 두 번째로 같은 판면을 만드는 장군 수 — 아직 허용.
        val again = Move(4, 4, 3, 4)
        assertFalse(rep.isForbidden(board, Side.CHO, again))
        play(again, Side.CHO)
        play(Move(3, 8, 4, 8), Side.HAN)
        play(Move(3, 4, 4, 4), Side.CHO)
        play(Move(4, 8, 3, 8), Side.HAN)

        // 이제 같은 판면이 이미 두 번 나왔습니다. 세 번째가 되는 장군 수는 금지.
        val third = Move(4, 4, 3, 4)
        assertTrue("연속 장군 3회 반복은 둘 수 없어야 합니다", rep.isForbidden(board, Side.CHO, third))
        assertTrue(rep.wouldRepeat(board, Side.CHO, third))
    }

    /** 장군이 아닌 단순 왕복이 3회 반복되면 무승부 판정 대상입니다. */
    @Test
    fun silentThreefoldRepetitionIsDrawn() {
        var board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        var turn = Side.CHO
        val rep = RepetitionState()
        rep.reset(board, turn)

        fun play(m: Move, mover: Side) {
            board = board.moved(m)
            turn = mover.other
            rep.record(board, turn, mover)
        }

        val cycle = listOf(
            Move(0, 0, 0, 2) to Side.CHO,   // 초 차 위로
            Move(8, 9, 8, 7) to Side.HAN,   // 한 차 아래로
            Move(0, 2, 0, 0) to Side.CHO,
            Move(8, 7, 8, 9) to Side.HAN
        )
        // 한 바퀴 — 시작 판면이 두 번째로 나옵니다.
        cycle.forEach { (m, s) -> play(m, s) }
        assertEquals(2, rep.occurrenceCount(board, turn))
        assertFalse(rep.isThirdRepetition(board, turn))

        // 두 바퀴 — 시작 판면이 세 번째, 무승부.
        cycle.forEach { (m, s) -> play(m, s) }
        assertEquals(3, rep.occurrenceCount(board, turn))
        assertTrue(rep.isThirdRepetition(board, turn))
    }

    /** 무르기(또는 이어하기)에서 판면 목록을 수순으로 되살립니다. */
    @Test
    fun replayAndTrimRestoreRepetitionState() {
        val initial = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        val moves = listOf(
            Move(0, 0, 0, 2), Move(8, 9, 8, 7),
            Move(0, 2, 0, 0), Move(8, 7, 8, 9),
            Move(0, 0, 0, 2), Move(8, 9, 8, 7),
            Move(0, 2, 0, 0), Move(8, 7, 8, 9)
        )
        val rep = RepetitionState()
        rep.replay(initial, moves)
        assertEquals(moves.size, rep.plyCount)

        var board = initial
        moves.forEach { board = board.moved(it) }
        assertTrue(rep.isThirdRepetition(board, Side.CHO))

        rep.trim(4)
        assertEquals(4, rep.plyCount)
        var four = initial
        moves.take(4).forEach { four = four.moved(it) }
        assertEquals(2, rep.occurrenceCount(four, Side.CHO))
        assertFalse(rep.isThirdRepetition(four, Side.CHO))
    }

    /** AI(대체 엔진)도 반복수를 피합니다 — 피할 수 있는 수가 있으면 그 수를 고릅니다. */
    @Test
    fun fallbackAiAvoidsRepetitionMoves() {
        var board = Board.build { x, y ->
            when {
                x == 4 && y == 1 -> Piece(Side.CHO, Kind.GENERAL)
                x == 2 && y == 4 -> Piece(Side.CHO, Kind.CHARIOT)
                x == 3 && y == 8 -> Piece(Side.HAN, Kind.GENERAL)
                else -> null
            }
        }
        var turn = Side.CHO
        val rep = RepetitionState()
        rep.reset(board, turn)

        fun play(m: Move, mover: Side) {
            board = board.moved(m)
            turn = mover.other
            rep.record(board, turn, mover)
        }

        play(Move(2, 4, 3, 4), Side.CHO)
        play(Move(3, 8, 4, 8), Side.HAN)
        play(Move(3, 4, 4, 4), Side.CHO)
        play(Move(4, 8, 3, 8), Side.HAN)
        play(Move(4, 4, 3, 4), Side.CHO)
        play(Move(3, 8, 4, 8), Side.HAN)
        play(Move(3, 4, 4, 4), Side.CHO)
        play(Move(4, 8, 3, 8), Side.HAN)

        val repeating = Move(4, 4, 3, 4)
        assertTrue(rep.wouldRepeat(board, Side.CHO, repeating))

        val level = com.ryujini.jinijanggi.game.Level.byGrade("9단")
        val chosen = com.ryujini.jinijanggi.engine.FallbackAi.choose(
            board = board,
            side = Side.CHO,
            level = level,
            avoid = { rep.wouldRepeat(board, Side.CHO, it) }
        )
        assertTrue("둘 수 있는 수가 있어야 합니다", chosen != null)
        assertTrue("반복수를 고르면 안 됩니다: $chosen", chosen != repeating)
    }

    /** 한수쉼도 판면(차례)을 바꾸므로 반복 기록에 들어갑니다. */
    @Test
    fun passingIsRecordedToo() {
        val board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        val rep = RepetitionState()
        rep.reset(board, Side.CHO)
        rep.record(board, Side.HAN, Side.CHO)
        assertEquals(1, rep.plyCount)
        assertFalse(rep.isThirdRepetition(board, Side.HAN))
    }
}
