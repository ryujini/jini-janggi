package com.ryujini.jinijanggi.game

/**
 * 자동 급수 — 사용자가 정한 시작 급수에서 시작해 스스로 오르내립니다.
 *
 * - **5승**을 쌓으면 한 급수 승급하고, 승리 카운트가 0으로 돌아갑니다.
 * - **5패**가 쌓이면 한 급수 강등하고, 패배 카운트가 0으로 돌아갑니다.
 * - 무승부는 어느 쪽에도 세지 않습니다.
 * - 시작 급수는 최초 1회만 정할 수 있고 그 뒤로 잠깁니다([AutoLevelState] 를 만들 때 한 번).
 *
 * 이 파일은 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */
data class AutoLevelState(
    val grade: String,
    val wins: Int,
    val losses: Int
) {
    /** "2/5승" */
    val winLabel: String get() = "$wins/${AutoLevelRules.PROMOTE_AT}승"

    /** "1/5패" */
    val lossLabel: String get() = "$losses/${AutoLevelRules.DEMOTE_AT}패"

    /** 화면 어디에나 그대로 쓸 수 있는 한 줄 요약. */
    val summary: String get() = "$grade · $winLabel · $lossLabel"
}

/** 한 판의 결과를 반영한 뒤의 자동 급수 상태. [steps] 는 급수 변화(+1 승급 / -1 강등 / 0 그대로). */
data class AutoLevelChange(val state: AutoLevelState, val steps: Int)

object AutoLevelRules {

    /** 이만큼 이기면 한 급수 승급. */
    const val PROMOTE_AT = 5

    /** 이만큼 지면 한 급수 강등. */
    const val DEMOTE_AT = 5

    fun initial(grade: String): AutoLevelState = AutoLevelState(grade, 0, 0)

    /** 한 판의 결과를 자동 급수에 반영합니다. 무승부는 아무 것도 바꾸지 않습니다. */
    fun apply(state: AutoLevelState, outcome: Outcome): AutoLevelChange = when (outcome) {
        Outcome.WIN -> {
            val wins = state.wins + 1
            if (wins >= PROMOTE_AT) {
                val next = raise(state.grade)
                AutoLevelChange(AutoLevelState(next, 0, state.losses), if (next == state.grade) 0 else 1)
            } else {
                AutoLevelChange(state.copy(wins = wins), 0)
            }
        }

        Outcome.LOSE -> {
            val losses = state.losses + 1
            if (losses >= DEMOTE_AT) {
                val next = lower(state.grade)
                AutoLevelChange(AutoLevelState(next, state.wins, 0), if (next == state.grade) 0 else -1)
            } else {
                AutoLevelChange(state.copy(losses = losses), 0)
            }
        }

        Outcome.DRAW -> AutoLevelChange(state, 0)
    }

    /** 한 급수 위(더 강한 쪽). 9단이면 그대로. */
    fun raise(grade: String): String {
        val i = Level.ALL.indexOfFirst { it.grade == grade }
        if (i < 0 || i >= Level.ALL.lastIndex) return grade
        return Level.ALL[i + 1].grade
    }

    /** 한 급수 아래(더 쉬운 쪽). 18급이면 그대로. */
    fun lower(grade: String): String {
        val i = Level.ALL.indexOfFirst { it.grade == grade }
        if (i <= 0) return grade
        return Level.ALL[i - 1].grade
    }

    /** 저장된 글자에서 상태를 되살립니다(형식: "8급,2,1"). 잘못된 값이면 null. */
    fun decode(text: String?): AutoLevelState? {
        if (text.isNullOrBlank()) return null
        val f = text.split(',')
        if (f.size < 3) return null
        val grade = f[0].takeIf { g -> Level.ALL.any { it.grade == g } } ?: return null
        val wins = f[1].toIntOrNull() ?: return null
        val losses = f[2].toIntOrNull() ?: return null
        return AutoLevelState(grade, wins.coerceIn(0, PROMOTE_AT - 1), losses.coerceIn(0, DEMOTE_AT - 1))
    }

    fun encode(state: AutoLevelState): String = "${state.grade},${state.wins},${state.losses}"
}
