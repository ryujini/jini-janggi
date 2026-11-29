package com.ryujini.jinijanggi.engine

import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Level
import com.ryujini.jinijanggi.game.Move
import com.ryujini.jinijanggi.game.Piece
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import kotlin.random.Random

/**
 * Fairy-Stockfish 를 쓸 수 없을 때를 위한 아주 작은 대체 AI.
 * (엔진 실행이 막힌 기기에서도 대국이 멈추지 않게 하는 안전장치입니다.)
 */
object FallbackAi {

    private const val NODE_LIMIT = 24000

    fun choose(board: Board, side: Side, level: Level): Move? {
        val moves = Rules.legalMoves(board, side)
        if (moves.isEmpty()) {
            if (Rules.inCheck(board, side)) return null
            return Move.pass(4, if (side == Side.CHO) 1 else 8)
        }
        val depth = when {
            level.skill >= 14 -> 3
            level.skill >= 4 -> 2
            else -> 1
        }
        var nodes = 0
        val overLimit: () -> Boolean = {
            nodes++
            nodes > NODE_LIMIT
        }
        val scored = ArrayList<Pair<Move, Int>>(moves.size)
        for (m in moves) {
            val nb = board.moved(m)
            val score = -search(nb, side.other, depth - 1, side, Int.MIN_VALUE / 2, Int.MAX_VALUE / 2, overLimit)
            scored.add(m to score)
        }
        val best = scored.maxOf { it.second }
        val margin = when {
            level.skill >= 14 -> 0
            level.skill >= 8 -> 6
            level.skill >= 3 -> 25
            else -> 90
        }
        val pool = scored.filter { it.second >= best - margin }
        return pool[Random.nextInt(pool.size)].first
    }

    private fun search(
        board: Board,
        side: Side,
        depth: Int,
        root: Side,
        alphaIn: Int,
        betaIn: Int,
        overLimit: () -> Boolean
    ): Int {
        if (overLimit() || depth <= 0) return evaluate(board, root)
        val moves = Rules.legalMoves(board, side)
        if (moves.isEmpty()) {
            return if (Rules.inCheck(board, side)) {
                if (side == root) -30000 - depth else 30000 + depth
            } else evaluate(board, root)
        }
        var alpha = alphaIn
        var best = Int.MIN_VALUE / 2
        for (m in moves) {
            val v = -search(board.moved(m), side.other, depth - 1, root, -betaIn, -alpha, overLimit)
            if (v > best) best = v
            if (v > alpha) alpha = v
            if (alpha >= betaIn) break
        }
        return best
    }

    private fun evaluate(board: Board, root: Side): Int {
        var score = 0
        for (y in 0 until Board.HEIGHT) {
            for (x in 0 until Board.WIDTH) {
                val p: Piece = board.at(x, y) ?: continue
                val value = pieceValue(p, x, y)
                score += if (p.side == root) value else -value
            }
        }
        score += if (root == Side.HAN) 15 else 0
        return score
    }

    private fun pieceValue(p: Piece, x: Int, y: Int): Int {
        val base = p.kind.score * 10
        val bonus = when (p.kind) {
            Kind.SOLDIER -> if (p.side == Side.CHO) (y - 3).coerceAtLeast(0) * 2 else (6 - y).coerceAtLeast(0) * 2
            Kind.CHARIOT -> if (x in 3..5) 2 else 0
            Kind.CANNON -> if (x in 2..6) 2 else 0
            else -> 0
        }
        return base + bonus
    }
}
