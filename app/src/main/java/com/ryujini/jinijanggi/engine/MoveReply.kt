package com.ryujini.jinijanggi.engine

import com.ryujini.jinijanggi.game.Move
import com.ryujini.jinijanggi.game.parseUciMove

/**
 * 온디바이스 모델(Gemma 4)이 돌려준 **글에서 합법 수 하나를 골라내는** 작은 도구.
 *
 * 모델은 "b3c3" 처럼 깔끔하게 답하기도 하고 "정답은 b3c3 입니다" 처럼 말을 섞기도 합니다.
 * 답 안에서 합법 수 표기를 찾아 그중 처음 것을 쓰고, 없으면 null 을 돌려줍니다.
 * (v1.0.10 부터 Gemini 클라우드 호출을 걷어 내고, 이 읽기 도구만 남겼습니다.)
 *
 * 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */
object MoveReply {

    /** 답글에서 합법 수 하나를 골라냅니다. 못 찾으면 null. */
    fun chooseMove(reply: String, legalMoves: List<Move>): Move? {
        if (reply.isBlank() || legalMoves.isEmpty()) return null
        val byUci = legalMoves.associateBy { it.uci().lowercase() }
        for (m in UCI_TOKEN.findAll(reply.lowercase())) {
            byUci[m.value]?.let { return it }
        }
        // "차를 b3에서 e3로" 처럼 붙여 쓰지 않은 답도 한 번 더 살펴봅니다.
        val direct = parseUciMove(reply.trim())
        if (direct != null) {
            val match = legalMoves.firstOrNull { it.uci() == direct.uci() }
            if (match != null) return match
        }
        return null
    }

    private val UCI_TOKEN = Regex("[a-i](?:10|[1-9])[a-i](?:10|[1-9])")
}
