package com.ryujini.jinijanggi

import com.ryujini.jinijanggi.engine.AiEngineKind
import com.ryujini.jinijanggi.engine.MoveReply
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.parseUciMove
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AI 엔진 선택과, 온디바이스 모델의 답에서 수를 읽어 내는 부분.
 *
 * v1.0.10 부터 클라우드 AI(Google Gemini) 선택지는 없앴습니다 — 남은 선택지는
 * 무료 온디바이스(Fairy-Stockfish)와 온디바이스 Gemma 4 뿐이고,
 * 예전에 Gemini 를 골라 둔 저장값은 안전하게 기본 엔진으로 돌아옵니다.
 */
class MoveReplyTest {

    private val board: Board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
    private val legal = Rules.legalMoves(board, Side.CHO)

    @Test
    fun defaultEngineIsFreeOnDeviceAndGeminiIsGone() {
        assertEquals(AiEngineKind.ON_DEVICE_FREE, AiEngineKind.DEFAULT)
        assertEquals(AiEngineKind.ON_DEVICE_FREE, AiEngineKind.byName(null))
        assertEquals(AiEngineKind.ON_DEVICE_FREE, AiEngineKind.byName("없는엔진"))
        assertEquals(AiEngineKind.ON_DEVICE_GEMMA, AiEngineKind.byName("ON_DEVICE_GEMMA"))
        // 예전 저장값("GEMINI")은 기본 엔진으로 받아 줍니다.
        assertEquals(AiEngineKind.ON_DEVICE_FREE, AiEngineKind.byName("GEMINI"))
        assertFalse(
            "Gemini 선택지는 사라져야 합니다",
            AiEngineKind.entries.any { it.name.contains("GEMINI") }
        )
        assertTrue(AiEngineKind.entries.none { it.label.contains("Gemini") })
    }

    @Test
    fun readsTheMoveOutOfAModelReply() {
        val expected = legal.first().uci()
        assertEquals(expected, MoveReply.chooseMove(expected, legal)?.uci())
        assertEquals(expected, MoveReply.chooseMove("Answer: $expected", legal)?.uci())
    }

    @Test
    fun ignoresChatterAroundTheMove() {
        val expected = legal[legal.size / 2].uci()
        val reply = "최선은 \"$expected\" 입니다. 설명은 생략합니다."
        assertEquals(expected, MoveReply.chooseMove(reply, legal)?.uci())
    }

    @Test
    fun rejectsAnswersWithoutALegalMove() {
        assertNull(MoveReply.chooseMove("b1c3", emptyList()))
        assertNull(MoveReply.chooseMove("아무 말", legal))
        assertNull(MoveReply.chooseMove("", legal))
    }

    @Test
    fun pickAlwaysComesFromTheLegalList() {
        val replies = listOf(
            "e2e2",
            "처음에는 h3e3 이 좋겠습니다",
            "h3e3",
            "{\"move\":\"a1a2\"}"
        )
        for (r in replies) {
            val picked = MoveReply.chooseMove(r, legal)
            if (picked != null) {
                assertTrue(
                    "합법 수 목록 밖의 수를 고르면 안 됩니다: ${picked.uci()}",
                    legal.any { it.uci() == picked.uci() }
                )
            }
        }
    }

    @Test
    fun passIsOnlyAllowedWhenLegalListHasIt() {
        val pass = parseUciMove("e2e2")!!
        assertNull(MoveReply.chooseMove("e2e2", legal))
        assertEquals(pass.uci(), MoveReply.chooseMove("e2e2", listOf(pass))?.uci())
    }
}
