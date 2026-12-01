package com.ryujini.jinijanggi.engine

import com.ryujini.jinijanggi.game.Fen
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Move
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.parseUciMove
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Google Gemini 로 한 수를 고르는 창구.
 *
 * 판면(FEN)과 지금 둘 수 있는 합법 수 목록을 그대로 보내고, 그중 하나만 UCI 표기로 답하라고 합니다.
 * 네트워크·키·응답 문제는 모두 null 로 돌려주고, 부르는 쪽([com.ryujini.jinijanggi.game.GameController])이
 * 온디바이스 무료 엔진으로 안전하게 넘어갑니다.
 *
 * 프롬프트 만들기·응답 읽기는 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */
object GeminiAi {

    const val MODEL = "gemini-2.5-flash"
    const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"

    private const val TIMEOUT_MS = 12_000

    /* ---------------- 프롬프트 ---------------- */

    /** 판면·차례·합법 수를 Gemini 에 보낼 한 덩어기 글로. */
    fun prompt(fen: String, side: Side, legalMoves: List<Move>, history: List<Move> = emptyList()): String {
        val moves = legalMoves.joinToString(" ") { it.uci() }
        val recent = history.takeLast(6).joinToString(" ") { it.uci() }.ifEmpty { "(없음)" }
        return buildString {
            append("너는 한국 장기(9×10) 고수다. 지금 ").append(side.korean).append(" 차례에서 둘 최선의 한 수를 고른다.\n")
            append("FEN: ").append(fen).append('\n')
            append("최근 수순(UCI): ").append(recent).append('\n')
            append("둘 수 있는 수(UCI, 이 중에서만 고른다): ").append(moves).append('\n')
            append("\n규칙: 답은 위 목록에 있는 수 하나만 UCI 표기(예: h3e3)로 쓴다. ")
            append("설명·따옴표·목록·다른 말은 절대 쓰지 마라. 가장 좋은 수가 여럿이면 하나만 쓴다.")
        }
    }

    /** generateContent 요청 본문(JSON). */
    fun body(prompt: String, temperature: Double = 0.2): String = buildString {
        append("{\"contents\":[{\"parts\":[{\"text\":")
        append(quote(prompt))
        append("}]}],\"generationConfig\":{\"temperature\":").append(temperature)
        append(",\"maxOutputTokens\":32,\"thinkingConfig\":{\"thinkingBudget\":0}}}")
    }

    /* ---------------- 응답 읽기 ---------------- */

    /** Gemini 응답 JSON 에서 글자 조각(`"text"`)만 뽑아 잇습니다. */
    fun extractText(response: String): String {
        val out = StringBuilder()
        for (m in TEXT_FIELD.findAll(response)) {
            val piece = unescape(m.groupValues[1]).trim()
            if (piece.isEmpty()) continue
            if (out.isNotEmpty()) out.append(' ')
            out.append(piece)
        }
        return out.toString().trim()
    }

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

    /* ---------------- 실제 호출 ---------------- */

    /** 키가 비어 있으면 부르면 안 됩니다. 실패하면 [IOException] 또는 [IllegalStateException]. */
    fun requestMove(
        apiKey: String,
        fen: String,
        side: Side,
        legalMoves: List<Move>,
        history: List<Move> = emptyList(),
        timeoutMs: Int = TIMEOUT_MS
    ): Move? {
        val key = apiKey.trim()
        if (key.isEmpty()) throw IOException("Gemini 키가 없습니다")
        val text = prompt(fen, side, legalMoves, history)
        val url = URL(ENDPOINT + "?key=" + java.net.URLEncoder.encode(key, "UTF-8"))
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            conn.outputStream.use { it.write(body(text).toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val payload = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IOException("Gemini 응답 코드 $code")
            }
            return chooseMove(extractText(payload), legalMoves)
        } finally {
            conn.disconnect()
        }
    }

    /** 대국 화면에서 쓰는 편한 호출 — 판면은 [Fen] 으로 만듭니다. */
    fun requestMoveForBoard(
        apiKey: String,
        board: com.ryujini.jinijanggi.game.Board,
        side: Side,
        history: List<Move> = emptyList(),
        timeoutMs: Int = TIMEOUT_MS
    ): Move? {
        val legal = Rules.legalMoves(board, side)
        if (legal.isEmpty()) return null
        return requestMove(apiKey, Fen.of(board, side), side, legal, history, timeoutMs)
    }

    /** 기물 이름까지 붙여 읽기 좋게(설정 화면 안내용). */
    fun describe(move: Move, board: com.ryujini.jinijanggi.game.Board): String {
        val piece = board.at(move.fx, move.fy)
        val name = piece?.kind?.korean ?: Kind.SOLDIER.korean
        return "$name ${move.uci()}"
    }

    /* ---------------- 작은 도구들 ---------------- */

    private val TEXT_FIELD = Regex("\"text\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
    private val UCI_TOKEN = Regex("[a-i](?:10|[1-9])[a-i](?:10|[1-9])")

    private fun quote(s: String): String {
        val sb = StringBuilder(s.length + 16)
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) sb.append("\\u%04x".format(ch.code)) else sb.append(ch)
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun unescape(s: String): String {
        if (!s.contains('\\')) return s
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c != '\\' || i == s.length - 1) {
                sb.append(c)
                i++
                continue
            }
            when (val n = s[i + 1]) {
                'n' -> { sb.append('\n'); i += 2 }
                'r' -> { sb.append('\r'); i += 2 }
                't' -> { sb.append('\t'); i += 2 }
                '"' -> { sb.append('"'); i += 2 }
                '\\' -> { sb.append('\\'); i += 2 }
                '/' -> { sb.append('/'); i += 2 }
                'u' -> {
                    val hex = s.substring(i + 2, minOf(i + 6, s.length))
                    val code = hex.toIntOrNull(16)
                    if (code != null) {
                        sb.append(code.toChar())
                        i += 6
                    } else {
                        sb.append(n)
                        i += 2
                    }
                }
                else -> { sb.append(n); i += 2 }
            }
        }
        return sb.toString()
    }
}
