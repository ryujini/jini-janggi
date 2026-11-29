package com.ryujini.jinijanggi.game

/**
 * 급수(난이도). Fairy-Stockfish 의 Skill Level 과 생각 시간으로 체감 강도를 만듭니다.
 */
data class Level(
    val grade: String,
    val tier: String,
    val skill: Int,
    val movetimeMs: Int,
    val limitStrength: Boolean,
    val elo: Int?
) {
    val label: String get() = if (tier.isEmpty()) grade else "$grade $tier"

    companion object {
        val ALL: List<Level> = listOf(
            Level("18급", "입문", 0, 120, true, 500),
            Level("15급", "", 0, 200, true, 600),
            Level("12급", "", 1, 200, true, 700),
            Level("10급", "", 2, 250, true, 800),
            Level("8급", "", 3, 250, true, 900),
            Level("6급", "", 5, 300, true, 1000),
            Level("5급", "중급", 7, 300, true, 1100),
            Level("4급", "", 9, 350, true, 1200),
            Level("3급", "", 11, 400, true, 1300),
            Level("2급", "", 13, 450, true, 1400),
            Level("1급", "고수", 15, 500, true, 1500),
            Level("초단", "", 18, 650, false, null),
            Level("2단", "", 20, 900, false, null),
            Level("3단", "고단", 20, 1400, false, null)
        )

        fun byGrade(grade: String): Level = ALL.firstOrNull { it.grade == grade } ?: ALL[6]
    }
}

enum class EndKind { NONE, CHECKMATE, STALEMATE, RESIGN, SCORE, BIKJANG }

data class GameStatus(
    val kind: EndKind = EndKind.NONE,
    val winner: Side? = null,
    val title: String = "",
    val detail: String = ""
) {
    val over: Boolean get() = kind != EndKind.NONE

    companion object {
        val PLAYING = GameStatus()
        fun draw(kind: EndKind, title: String, detail: String) = GameStatus(kind, null, title, detail)
    }
}
