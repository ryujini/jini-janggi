package com.ryujini.jinijanggi

import com.ryujini.jinijanggi.engine.UciEngine
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.Fen
import com.ryujini.jinijanggi.game.MateSearch
import com.ryujini.jinijanggi.game.Puzzles
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.parseUciMove
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * 사활 문제를 **Fairy-Stockfish 엔진**과 대조합니다.
 *
 * ENGINE_BIN 환경변수에 호스트 빌드 엔진 경로를 주면 돌아가고(CI 의 `Verify rules against engine`),
 * 없으면 건너뜁니다. 확인하는 것:
 *   ① 모든 문제의 **초기 배치**가 엔진 규칙에서도 같은 합법수를 갖는지(perft 1 집합 비교)
 *   ② 정답 수순을 끝까지 두었을 때, 수비가 엔진 기준으로도 **둘 곳이 없는 외통수**인지
 *   ③ 수순 가운데 매 장면도 양쪽 합법수가 우리 규칙과 정확히 같은지
 */
class PuzzleEngineTest {

    private val engineFile: File? = System.getenv("ENGINE_BIN")?.let { File(it) }?.takeIf { it.isFile }
    private var engine: UciEngine? = null

    @Before
    fun start() {
        assumeTrue("ENGINE_BIN 이 없어 엔진 대조를 건너뜁니다", engineFile != null)
        val e = UciEngine(engineFile!!)
        assertTrue("엔진을 띄우지 못했습니다", e.start())
        engine = e
    }

    @Test
    fun everyPuzzleStartPositionMatchesTheEngine() {
        val e = engine!!
        for (p in Puzzles.ALL) {
            val board = p.board()
            compareLegalMoves(e, board, Side.CHO, "${p.id} 시작 자세")
        }
    }

    @Test
    fun everyPuzzleSolutionEndsInAnEngineCheckmate() {
        val e = engine!!
        for (p in Puzzles.ALL) {
            var board = p.board()
            var turn = p.attacker
            var attackerMoves = 0
            var mate = false
            while (attackerMoves < p.attackerMoves) {
                val remaining = p.plies - (2 * attackerMoves)
                val move = MateSearch.firstWinningMove(board, p.attacker, remaining)
                assertNotNull("${p.id}: ${attackerMoves + 1}번째 수를 찾지 못했습니다", move)
                compareLegalMoves(e, board, turn, "${p.id} ${attackerMoves + 1}번째 수 앞")
                board = board.moved(move!!)
                attackerMoves++
                if (MateSearch.isMate(board, p.defender)) {
                    mate = true
                    break
                }
                val reply = MateSearch.toughestDefense(board, p.defender, remaining - 1)
                assertNotNull("${p.id}: 수비 응수를 찾지 못했습니다", reply)
                compareLegalMoves(e, board, p.defender, "${p.id} 수비 응수 앞")
                board = board.moved(reply!!)
            }
            assertTrue("${p.id}: 정해진 수 안에 외통수가 나오지 않았습니다", mate)
            // 마지막 자세 — 엔진도 '장군인데 둘 곳이 없음'으로 봐야 합니다.
            assertTrue("${p.id}: 엔진이 보기에 장군이 아닙니다", Rules.inCheck(board, p.defender))
            val perft = e.perft(Fen.of(board, p.defender), 1)
            assertEquals(
                "${p.id}: 엔진이 외통수로 보지 않습니다 (합법수 ${perft.keys})",
                0L,
                perft["_nodes"] ?: -1L
            )
        }
    }

    /** 우리 규칙과 엔진의 합법수 집합이 정확히 같은지 확인합니다. */
    private fun compareLegalMoves(e: UciEngine, board: Board, turn: Side, label: String) {
        val fen = Fen.of(board, turn)
        val perft = e.perft(fen, 1)
        val engineMoves = perft.keys.filter { it != "_nodes" && !isPassKey(it) }.map { it.trim() }.sorted()
        val ours = Rules.legalMoves(board, turn).map { it.uci() }.sorted()
        assertEquals("$label: 합법수가 다릅니다 ($fen)", ours, engineMoves)
        // 엔진이 읽은 수들도 우리가 같은 수로 읽는지 확인합니다.
        for (m in ours) assertNotNull("$label: 수 표기 해석 실패 $m", parseUciMove(m))
    }

    private fun isPassKey(key: String): Boolean {
        val k = key.trim()
        return k.length == 4 && k.substring(0, 2) == k.substring(2, 4)
    }

}
