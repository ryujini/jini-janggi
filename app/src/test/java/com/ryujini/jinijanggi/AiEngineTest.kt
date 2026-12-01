package com.ryujini.jinijanggi

import com.ryujini.jinijanggi.engine.AiEngineKind
import com.ryujini.jinijanggi.engine.GeminiAi
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.Fen
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.parseUciMove
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 설정의 AI 엔진 선택 — 특히 'Google Gemini' 가 쓰는 프롬프트와 응답 읽기.
 * 네트워크 없이 순수 Kotlin 부분만 단위 테스트로 확인합니다.
 */
class AiEngineTest {

    private val board: Board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
    private val legal = Rules.legalMoves(board, Side.CHO)

    @Test
    fun defaultEngineIsFreeOnDevice() {
        assertEquals(AiEngineKind.ON_DEVICE_FREE, AiEngineKind.DEFAULT)
        assertEquals(AiEngineKind.ON_DEVICE_FREE, AiEngineKind.byName(null))
        assertEquals(AiEngineKind.ON_DEVICE_FREE, AiEngineKind.byName("없는엔진"))
        assertEquals(AiEngineKind.GEMINI, AiEngineKind.byName("GEMINI"))
        assertEquals(AiEngineKind.ON_DEVICE_GEMMA, AiEngineKind.byName("ON_DEVICE_GEMMA"))
    }

    @Test
    fun promptCarriesFenAndEveryLegalMove() {
        val text = GeminiAi.prompt(Fen.of(board, Side.CHO), Side.CHO, legal)
        assertTrue("판면이 들어가야 합니다", text.contains(Fen.of(board, Side.CHO)))
        assertTrue("차례가 들어가야 합니다", text.contains("초 차례"))
        for (m in legal) {
            assertTrue("합법 수 ${m.uci()} 가 빠지면 안 됩니다", text.contains(m.uci()))
        }
        assertTrue("UCI 한 수만 답하라고 해야 합니다", text.contains("UCI"))
    }

    @Test
    fun bodyIsValidLookingJsonWithEscapedPrompt() {
        val body = GeminiAi.body("줄1\n\"따옴표\" \\ 역슬래시")
        assertTrue(body.startsWith("{"))
        assertTrue(body.contains("\\n"))
        assertTrue(body.contains("\\\""))
        assertTrue(body.contains("generationConfig"))
    }

    @Test
    fun readsTheMoveOutOfGeminiReply() {
        val expected = legal.first().uci()
        val response = """
            {"candidates":[{"content":{"parts":[{"text":"$expected"}],"role":"model"}}],
             "usageMetadata":{"promptTokenCount":120}}
        """.trimIndent()
        val text = GeminiAi.extractText(response)
        assertEquals(expected, text)
        assertEquals(expected, GeminiAi.chooseMove(text, legal)?.uci())
    }

    @Test
    fun ignoresChatterAroundTheMove() {
        val expected = legal[legal.size / 2].uci()
        val reply = "최선은 \"$expected\" 입니다. 설명은 생략합니다."
        assertEquals(expected, GeminiAi.chooseMove(reply, legal)?.uci())
    }

    @Test
    fun rejectsMoveThatIsNotInTheLegalList() {
        // 판 위 어디에도 없는 수(a1a1 같은 제자리 수는 한수쉼이라 합법 목록에 없습니다)
        assertNull(GeminiAi.chooseMove("b1c3", emptyList()))
        assertNull(GeminiAi.chooseMove("아무 말", legal))
        assertNull(GeminiAi.chooseMove("", legal))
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
            val picked = GeminiAi.chooseMove(r, legal)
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
        assertNull(GeminiAi.chooseMove("e2e2", legal))
        assertEquals(pass.uci(), GeminiAi.chooseMove("e2e2", listOf(pass))?.uci())
    }
}
