package com.ryujini.jinijanggi

import com.ryujini.jinijanggi.engine.UciEngine
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.Fen
import com.ryujini.jinijanggi.game.Move
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * 앱의 장기 규칙이 Fairy-Stockfish 의 장기 규칙과 정확히 같은지 확인합니다.
 *
 * ENGINE_BIN 환경변수에 Fairy-Stockfish 실행 파일(호스트 빌드) 경로를 주면 돌아가고,
 * 없으면 건너뜁니다. (GitHub Actions 의 verify 워크플로가 이 경로를 넣어 줍니다.)
 */
class EngineRulesTest {

    private val engineFile: File? = System.getenv("ENGINE_BIN")?.let { File(it) }?.takeIf { it.isFile }

    @Before
    fun needEngine() {
        assumeTrue("ENGINE_BIN 이 없어 엔진 대조를 건너뜁니다", engineFile != null)
    }

    @Test
    fun perftMatchesAllCharims() {
        val engine = UciEngine(engineFile!!)
        assertTrue(engine.start(), "engine start")
        try {
            for (cho in Charim.values()) {
                for (han in Charim.values()) {
                    comparePerft(engine, Board.initial(cho, han), Side.CHO, 2, "초=${cho.label} 한=${han.label}")
                }
            }
        } finally {
            engine.close()
        }
    }

    @Test
    fun engineMovesAreLegalInOurRules() {
        val engine = UciEngine(engineFile!!)
        assertTrue(engine.start(), "engine start")
        try {
            var checked = 0
            for (g in 0 until 3) {
                var board = Board.initial(Charim.values()[g], Charim.values()[(g + 1) % 4])
                var turn = Side.CHO
                var ply = 0
                while (ply < 40) {
                    val fen = Fen.of(board, turn)
                    val legal = Rules.legalMoves(board, turn)
                    val best = engine.bestMove(fen, 60, skill = 4, limitStrength = true, elo = 900)
                    assertNotNull(best, "bestmove at ply $ply (fen=$fen)")
                    val mv = parseUci(best!!)
                    if (mv == null || mv.isPass) {
                        assertTrue(!Rules.inCheck(board, turn), "엔진이 장군 상태에서 한수쉼을 했습니다 (fen=$fen)")
                        turn = turn.other
                    } else {
                        assertTrue(
                            legal.any { it.uci() == mv.uci() },
                            "엔진 수 ${mv.uci()} 가 우리 규칙에 없습니다. fen=$fen, 우리 합법수=${legal.map { it.uci() }}"
                        )
                        board = board.moved(mv)
                        turn = turn.other
                        checked++
                    }
                    ply++
                    if (Rules.isBikjang(board) || (Rules.inCheck(board, turn) && !Rules.hasLegalMove(board, turn))) break
                }
            }
            assertTrue(checked > 40, "확인한 수가 너무 적습니다: $checked")
        } finally {
            engine.close()
        }
    }

    private fun comparePerft(engine: UciEngine, board: Board, turn: Side, depth: Int, label: String) {
        val fen = Fen.of(board, turn)
        val perft = engine.perft(fen, depth)
        val nodes = perft["_nodes"]
        assertNotNull(nodes, "perft 결과 없음 ($label, $fen)")

        val engineMoves = perft.filterKeys { it != "_nodes" && !isPassKey(it) }
        val ours = Rules.legalMoves(board, turn)
        assertEquals(
            engineMoves.keys.map { it.trim() }.sorted(),
            ours.map { it.uci() }.sorted(),
            "합법수 집합이 다릅니다 ($label, $fen)"
        )

        // 수마다 이어지는 합법수 개수(=perft 2)까지 맞춰 봅니다.
        for (m in ours) {
            val child = board.moved(m)
            val childTurn = turn.other
            val passInChild = if (!Rules.inCheck(child, childTurn)) 1 else 0
            val expected = Rules.legalMoves(child, childTurn).size + passInChild
            val actual = engineMoves[m.uci()]?.toInt()
            assertEquals(expected, actual, "perft2 불일치 ${m.uci()} ($label, $fen)")
        }
    }

    private fun isPassKey(key: String): Boolean {
        val k = key.trim()
        return k.length == 4 && k.substring(0, 2) == k.substring(2, 4)
    }

    private fun parseUci(text: String): Move? {
        val s = text.trim()
        if (s.length < 4) return null
        if (isPassKey(s)) {
            val x = s[0] - 'a'
            val y = s.substring(1, 2).toInt() - 1
            return Move.pass(x, y)
        }
        val fx = s[0] - 'a'
        val fy = s.substring(1, 2).toInt() - 1
        val tx = s[2] - 'a'
        val ty = s.substring(3, 4).toInt() - 1
        return Move(fx, fy, tx, ty)
    }
}
