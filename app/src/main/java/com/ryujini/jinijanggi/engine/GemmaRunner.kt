package com.ryujini.jinijanggi.engine

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.ryujini.jinijanggi.game.Move
import com.ryujini.jinijanggi.game.Side
import java.io.File

/**
 * 폰에 받아 둔 Gemma 모델로 한 수를 묻는 곳 (MediaPipe LLM Inference).
 *
 * 모델을 처음 열 때만 오래 걸리고(수 초), 그 뒤로는 열어 둔 엔진을 다시 씁니다.
 * 모델이 맞지 않거나 메모리가 모자라면 [chooseMove] 가 null 을 돌려주고,
 * 대국은 온디바이스 무료 엔진(Stockfish)으로 안전하게 이어집니다.
 */
object GemmaRunner {

    private var engine: LlmInference? = null
    private var loadedKey: String? = null
    private var lastError: String = ""

    /** 마지막 실패 이유(설정 화면 안내용). */
    fun error(): String = lastError

    fun isLoaded(): Boolean = engine != null

    @Synchronized
    fun release() {
        runCatching { engine?.close() }
        engine = null
        loadedKey = null
    }

    @Synchronized
    private fun engineFor(context: Context, model: File): LlmInference {
        val key = "${model.absolutePath}:${model.length()}"
        engine?.let { if (loadedKey == key) return it }
        release()
        val options = LlmInference.LlmInferenceOptions.builder()
            .setModelPath(model.absolutePath)
            .setMaxTokens(96)
            .setMaxTopK(32)
            .setPreferredBackend(LlmInference.Backend.CPU)
            .build()
        val created = LlmInference.createFromOptions(context.applicationContext, options)
        engine = created
        loadedKey = key
        return created
    }

    /** 판면·차례·합법 수를 주고 그중 한 수를 받습니다. 실패하면 null. */
    fun chooseMove(
        context: Context,
        model: File,
        fen: String,
        side: Side,
        legal: List<Move>
    ): Move? {
        if (legal.isEmpty() || !model.isFile) return null
        val prompt = prompt(fen, side, legal)
        val reply = try {
            engineFor(context, model).generateResponse(prompt)
        } catch (t: Throwable) {
            lastError = t.message ?: t.javaClass.simpleName
            // 다음 수에서 다시 열어 볼 수 있게 엔진을 놓아 둡니다.
            release()
            return null
        }
        lastError = ""
        return MoveReply.chooseMove(reply, legal)
    }

    /**
     * Gemma 에 보낼 물음. 짧게, 한 수만 답하도록 합니다.
     * (모델은 지시를 길게 따르지 못하므로 예시를 꼭 넣습니다.)
     */
    fun prompt(fen: String, side: Side, legal: List<Move>): String {
        val moves = legal.joinToString(" ") { it.uci() }
        val example = legal.first().uci()
        return buildString {
            append("You are a Korean janggi (9x10) engine playing ").append(side.korean).append(".\n")
            append("Position FEN: ").append(fen).append('\n')
            append("Legal moves: ").append(moves).append('\n')
            append("Pick the single best move from the legal moves list.\n")
            append("Answer with the move only, like this: ").append(example).append('\n')
            append("Answer:")
        }
    }
}
