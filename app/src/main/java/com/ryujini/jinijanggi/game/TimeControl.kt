package com.ryujini.jinijanggi.game

/**
 * 대국 시간(초읽기) 설정.
 *
 * 기본은 **제한시간 3분 + 초읽기 30초 3회**입니다.
 * 제한시간을 다 쓰면 초읽기 30초 안에 한 수를 두어야 하고,
 * 초읽기 30초를 넘기면 횟수가 하나 줄어듭니다. 3회를 다 쓰면 시간패입니다.
 */
data class TimeControl(
    val id: String,
    val label: String,
    val note: String,
    val mainMs: Long,
    val byoyomiMs: Long,
    val byoyomiCount: Int
) {
    val unlimited: Boolean get() = mainMs <= 0L

    val summary: String
        get() = if (unlimited) "무제한" else "${label} / ${byoyomiMs / 1000}초 ${byoyomiCount}회"

    companion object {
        val OPTIONS: List<TimeControl> = listOf(
            TimeControl("3+30x3", "3분", "초읽기 30초 3회", 3 * 60_000L, 30_000L, 3),
            TimeControl("5+30x3", "5분", "초읽기 30초 3회", 5 * 60_000L, 30_000L, 3),
            TimeControl("10+30x3", "10분", "초읽기 30초 3회", 10 * 60_000L, 30_000L, 3),
            TimeControl("unlimited", "무제한", "시간 제한 없음", 0L, 0L, 0)
        )

        val DEFAULT: TimeControl = OPTIONS[0]

        fun byId(id: String?): TimeControl = OPTIONS.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** 한 진영의 남은 시간과 초읽기 상태. */
data class PlayerClock(
    val mainMs: Long,
    val byoyomiLeft: Int,
    val byoyomiMs: Long,
    val inByoyomi: Boolean
) {
    /** 화면에 크게 보여 줄 시간(ms). 초읽기 중이면 이번 초읽기 남은 시간. */
    val displayMs: Long get() = if (inByoyomi) byoyomiMs else mainMs

    companion object {
        fun fresh(tc: TimeControl) = PlayerClock(tc.mainMs, tc.byoyomiCount, tc.byoyomiMs, false)

        /** "2:58" 또는 초읽기 "0:23". */
        fun format(ms: Long): String {
            val total = (ms.coerceAtLeast(0L) + 999) / 1000
            val m = total / 60
            val s = total % 60
            return "%d:%02d".format(m, s)
        }
    }
}
