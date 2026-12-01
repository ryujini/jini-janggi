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
 *   ② 정답 수순을 끝까지 두었을 때의 자세가 엔진 기준으로도 **외통수(둘 곳 없음)** 인지
 *   ③ 정답 수순의 수들이 모두 양쪽 규칙에서 합법인지
 *
 * 두 규칙이 어긋나는 자리는 한 번에 모아서 알려 줍니다(한 문제씩 고치지 않도록).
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

    private fun engineMoves(e: UciEngine, board: Board, turn: Side): List<String> {
        val perft = e.perft(Fen.of(board, turn), 1)
        return perft.keys.filter { it != "_nodes" && !isPassKey(it) }.map { it.trim() }.sorted()
    }

    private fun isPassKey(key: String): Boolean {
        val k = key.trim()
        return k.length == 4 && k.substring(0, 2) == k.substring(2, 4)
    }

    @Test
    fun everyPuzzleStartPositionMatchesTheEngine() {
        val e = engine!!
        val problems = ArrayList<String>()
        for (p in Puzzles.ALL) {
            val board = p.board()
            val fen = Fen.of(board, p.attacker)
            val ours = Rules.legalMoves(board, p.attacker).map { it.uci() }.sorted()
            val theirs = engineMoves(e, board, p.attacker)
            if (ours != theirs) problems.add("${p.id} 시작 자세 합법수 불일치\n  fen=$fen\n  ours=$ours\n  engine=$theirs")
            for (m in ours) {
                if (parseUciMove(m) == null) problems.add("${p.id}: 수 표기 해석 실패 $m")
            }
        }
        assertEquals("엔진과 어긋난 문제:\n" + problems.joinToString("\n"), "", problems.joinToString("\n"))
    }

    @Test
    fun everyPuzzleSolutionIsMateForTheEngineToo() {
        val e = engine!!
        val problems = ArrayList<String>()
        for (p in Puzzles.ALL) {
            var board = p.board()
            var attackerMoves = 0
            var mate = false
            while (attackerMoves < p.attackerMoves) {
                val remaining = p.plies - (2 * attackerMoves)
                val move = MateSearch.firstWinningMove(board, p.attacker, remaining)
                if (move == null) {
                    problems.add("${p.id}: ${attackerMoves + 1}번째 정답 수를 찾지 못했습니다")
                    break
                }
                // 정답 수도 엔진의 합법수 안에 있어야 합니다.
                val fenBefore = Fen.of(board, p.attacker)
                if (!engineMoves(e, board, p.attacker).contains(move.uci())) {
                    problems.add(
                        "${p.id}: 엔진이 정답 수 ${move.uci()} 를 합법수로 보지 않습니다 (fen=$fenBefore)\n" +
                            "  ours=${Rules.legalMoves(board, p.attacker).map { it.uci() }.sorted()}\n" +
                            "  engine=${engineMoves(e, board, p.attacker)}"
                    )
                }
                board = board.moved(move)
                attackerMoves++
                if (MateSearch.isMate(board, p.defender)) {
                    mate = true
                    break
                }
                val reply = MateSearch.toughestDefense(board, p.defender, remaining - 1)
                if (reply == null) {
                    problems.add("${p.id}: 수비 응수를 찾지 못했습니다 (fen=${Fen.of(board, p.defender)})")
                    break
                }
                board = board.moved(reply)
            }
            if (!mate) {
                problems.add("${p.id}: 정해진 수 안에 외통수가 나오지 않았습니다")
                continue
            }
            // 마지막 자세 — 우리 규칙으로도, 엔진으로도 '장군인데 둘 곳 없음'이어야 합니다.
            if (!Rules.inCheck(board, p.defender)) {
                problems.add("${p.id}: 마지막 자세가 장군이 아닙니다")
            }
            val fen = Fen.of(board, p.defender)
            val perft = e.perft(fen, 1)
            val nodes = perft["_nodes"] ?: -1L
            if (nodes != 0L) {
                val moves = perft.keys.filter { it != "_nodes" }
                problems.add("${p.id}: 엔진이 외통수로 보지 않습니다\n  fen=$fen\n  engine moves=$moves")
            }
        }
        assertEquals("엔진과 어긋난 문제:\n" + problems.joinToString("\n"), "", problems.joinToString("\n"))
    }
}
