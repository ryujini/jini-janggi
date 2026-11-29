package com.ryujini.jinijanggi.game

/**
 * 급수(난이도). Fairy-Stockfish 의 Skill Level 과 생각 시간으로 체감 강도를 만듭니다.
 *
 * 18급(입문)부터 1급까지 18단계, 이어서 초단·2단·3단까지 모두 21단계를
 * 빠짐없이 고를 수 있습니다.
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
        /** 급수 18→1 을 부드럽게 이어 붙입니다. */
        private val GEUP: List<Level> = run {
            val out = ArrayList<Level>(18)
            val count = 18
            for (i in 0 until count) {
                val g = 18 - i
                val t = i.toDouble() / (count - 1)
                val skill = (t * 16.0).toInt()
                val movetime = (120 + t * 430).toInt()
                val elo = (500 + t * 1100).toInt()
                val tier = when (g) {
                    18 -> "입문"
                    5 -> "중급"
                    1 -> "고수"
                    else -> ""
                }
                out.add(
                    Level(
                        grade = "${g}급",
                        tier = tier,
                        skill = skill,
                        movetimeMs = movetime,
                        limitStrength = true,
                        elo = elo
                    )
                )
            }
            out
        }

        private val DAN: List<Level> = listOf(
            Level("초단", "", 18, 700, false, null),
            Level("2단", "", 20, 1000, false, null),
            Level("3단", "고단", 20, 1600, false, null)
        )

        /** 21단계 전체: 18급 … 1급, 초단, 2단, 3단. */
        val ALL: List<Level> = GEUP + DAN

        val DEFAULT: Level get() = ALL.first { it.grade == "10급" }

        fun byGrade(grade: String): Level = ALL.firstOrNull { it.grade == grade } ?: DEFAULT
    }
}

enum class EndKind { NONE, CHECKMATE, STALEMATE, RESIGN, SCORE, BIKJANG, TIMEOUT }

data class GameStatus(
    val kind: EndKind = EndKind.NONE,
    val winner: Side? = null,
    val title: String = "",
    val detail: String = ""
) {
    val over: Boolean get() = kind != EndKind.NONE

    /** 내(사용자) 진영 기준 결과. */
    fun outcome(mySide: Side): Outcome = when {
        winner == null -> Outcome.DRAW
        winner == mySide -> Outcome.WIN
        else -> Outcome.LOSE
    }

    companion object {
        val PLAYING = GameStatus()
        fun draw(kind: EndKind, title: String, detail: String) = GameStatus(kind, null, title, detail)
    }
}

/** 대국 결과(내 진영 기준). */
enum class Outcome { WIN, LOSE, DRAW }
