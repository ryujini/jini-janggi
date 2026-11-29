package com.ryujini.jinijanggi

import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.Fen
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Piece
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 엔진 없이도 도는 규칙 자체 점검. */
class RulesSanityTest {

    @Test
    fun standardSetupMatchesEngineStartFen() {
        val board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        assertEquals(
            "rnba1abnr/4k4/1c5c1/p1p1p1p1p/9/9/P1P1P1P1P/1C5C1/4K4/RNBA1ABNR w - - 0 1",
            Fen.of(board, Side.CHO)
        )
    }

    @Test
    fun charimsPlaceHorseAndElephantCorrectly() {
        assertEquals("RNBA1ABNR", backRank(Charim.MA_SANG_SANG_MA))
        assertEquals("RNBA1ANBR", backRank(Charim.MA_SANG_MA_SANG))
        assertEquals("RBNA1ABNR", backRank(Charim.SANG_MA_SANG_MA))
        assertEquals("RBNA1ANBR", backRank(Charim.SANG_MA_MA_SANG))
    }

    @Test
    fun materialScoresFollowJanggiPoints() {
        val board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        // 차26 + 포14 + 마10 + 상6 + 사6 + 졸10 = 72
        assertTrue("초 기물 점수 ${Rules.material(board, Side.CHO)}", Rules.material(board, Side.CHO) == 72)
        assertTrue("한 기물 점수 ${Rules.material(board, Side.HAN)}", Rules.material(board, Side.HAN) == 72)
        assertEquals(72.0, Rules.score(board, Side.CHO), 0.001)
        assertEquals(73.5, Rules.score(board, Side.HAN), 0.001)
    }

    @Test
    fun everySideHasMovesAtStart() {
        val board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        val cho = Rules.legalMoves(board, Side.CHO).size
        val han = Rules.legalMoves(board, Side.HAN).size
        assertTrue("초 합법수 $cho", cho in 20..45)
        assertTrue("초 $cho / 한 $han", cho == han)
        assertFalse(Rules.inCheck(board, Side.CHO))
    }

    @Test
    fun cannonNeedsAScreenAndCannotLandOnIt() {
        val board = Board.build { x, y ->
            when {
                x == 1 && y == 2 -> Piece(Side.CHO, Kind.CANNON)
                x == 1 && y == 4 -> Piece(Side.HAN, Kind.SOLDIER)
                else -> null
            }
        }
        val moves = Rules.movesFor(board, 1, 2).map { it.uci() }.toSet()
        // b5의 졸을 넘어 b6까지 갈 수 있다
        assertTrue("b3b6 이 있어야 합니다: $moves", moves.contains("b3b6"))
        // 넘는 기물 자리(b5)에는 설 수 없고, 그 앞(b4)도 아직 장애물이 없어 넘을 수 없다
        assertFalse(moves.contains("b3b5"))
        assertFalse(moves.contains("b3b4"))
    }

    @Test
    fun cannonCannotJumpAnotherCannon() {
        val board = Board.build { x, y ->
            when {
                x == 1 && y == 2 -> Piece(Side.CHO, Kind.CANNON)
                x == 1 && y == 3 -> Piece(Side.CHO, Kind.CANNON)
                x == 1 && y == 5 -> Piece(Side.HAN, Kind.CHARIOT)
                else -> null
            }
        }
        val moves = Rules.movesFor(board, 1, 2).map { it.uci() }.toSet()
        assertFalse(moves.contains("b3b6"))
        assertFalse(moves.contains("b3b4"))
    }

    @Test
    fun horseAndElephantAreBlockedByLegAndPath() {
        val horseBoard = Board.build { x, y ->
            when {
                x == 4 && y == 4 -> Piece(Side.CHO, Kind.HORSE)
                x == 5 && y == 4 -> Piece(Side.HAN, Kind.SOLDIER) // 발목
                else -> null
            }
        }
        assertFalse(Rules.movesFor(horseBoard, 4, 4).any { it.tx == 6 && it.ty == 5 })

        val elephantBoard = Board.build { x, y ->
            when {
                x == 4 && y == 4 -> Piece(Side.CHO, Kind.ELEPHANT)
                x == 6 && y == 5 -> Piece(Side.HAN, Kind.SOLDIER) // 길목
                else -> null
            }
        }
        assertFalse(Rules.movesFor(elephantBoard, 4, 4).any { it.tx == 7 && it.ty == 6 })
        assertTrue(Rules.movesFor(elephantBoard, 4, 4).any { it.tx == 2 && it.ty == 7 })
    }

    @Test
    fun generalMovesAlongPalaceLines() {
        val center = Board.build { x, y ->
            if (x == 4 && y == 1) Piece(Side.CHO, Kind.GENERAL) else null
        }
        assertEquals(8, Rules.movesFor(center, 4, 1).size)

        // 궁성 아래 가운데(e1)에서는 사선이 없어 대각선으로 못 갑니다.
        val bottom = Board.build { x, y ->
            if (x == 4 && y == 0) Piece(Side.CHO, Kind.GENERAL) else null
        }
        assertEquals(
            setOf("e1d1", "e1f1", "e1e2"),
            Rules.movesFor(bottom, 4, 0).map { it.uci() }.toSet()
        )
    }

    @Test
    fun advisorMovesAlongPalaceLines() {
        val board = Board.build { x, y ->
            when {
                x == 3 && y == 0 -> Piece(Side.CHO, Kind.ADVISOR)
                x == 4 && y == 0 -> Piece(Side.CHO, Kind.GENERAL)
                else -> null
            }
        }
        // 직선 d2, 사선 e2. e1 은 궁이 있어 막힙니다.
        assertEquals(
            setOf("d1d2", "d1e2"),
            Rules.movesFor(board, 3, 0).map { it.uci() }.toSet()
        )
    }

    @Test
    fun chariotUsesPalaceDiagonal() {
        val board = Board.build { x, y ->
            if (x == 3 && y == 0) Piece(Side.CHO, Kind.CHARIOT) else null
        }
        val moves = Rules.movesFor(board, 3, 0).map { it.uci() }.toSet()
        assertTrue("d1a1 이 있어야 합니다: $moves", moves.contains("d1a1"))
        assertTrue("d1e2 (궁성 사선) 이 있어야 합니다: $moves", moves.contains("d1e2"))
        assertTrue("d1f3 (궁성 사선 끝) 이 있어야 합니다: $moves", moves.contains("d1f3"))
        assertFalse(moves.contains("d1g4"))
    }

    @Test
    fun bikjangIsDetected() {
        val board = Board.build { x, y ->
            when {
                x == 4 && y == 1 -> Piece(Side.CHO, Kind.GENERAL)
                x == 4 && y == 8 -> Piece(Side.HAN, Kind.GENERAL)
                else -> null
            }
        }
        assertTrue(Rules.isBikjang(board))
        val blocked = Board.build { x, y ->
            when {
                x == 4 && y == 1 -> Piece(Side.CHO, Kind.GENERAL)
                x == 4 && y == 8 -> Piece(Side.HAN, Kind.GENERAL)
                x == 4 && y == 5 -> Piece(Side.CHO, Kind.SOLDIER)
                else -> null
            }
        }
        assertFalse(Rules.isBikjang(blocked))
    }

    @Test
    fun soldierMovesForwardAndSidewaysOnly() {
        val board = Board.build { x, y ->
            if (x == 4 && y == 4) Piece(Side.CHO, Kind.SOLDIER) else null
        }
        val moves = Rules.movesFor(board, 4, 4).map { it.uci() }.toSet()
        assertEquals(setOf("e5e6", "e5d5", "e5f5"), moves)
    }

    private fun backRank(charim: Charim): String {
        val board = Board.initial(charim, charim)
        val sb = StringBuilder()
        for (x in 0 until 9) {
            val p = board.at(x, 0)
            sb.append(if (p == null) "1" else p.kind.fen.uppercaseChar())
        }
        return sb.toString()
    }
}
