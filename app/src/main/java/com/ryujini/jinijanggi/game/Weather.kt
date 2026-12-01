package com.ryujini.jinijanggi.game

import kotlin.random.Random

/**
 * 대국 중 가끔 찾아오는 날씨 연출.
 *
 * - [SNOW] 눈 — 하얀 눈송이가 내리고, 장기판 가장자리에 눈이 살짝 쌓였다가 서서히 녹습니다.
 * - [RAIN] 비 — 빗줄기가 내리고, 판 위에 맑은 물방울·물기가 은은하게 맺혔다가 마릅니다.
 *
 * 연출은 판의 선이나 알을 가리지 않을 만큼만 옅게 깔립니다.
 *
 * 이 파일은 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */
enum class WeatherKind { NONE, SNOW, RAIN }

object WeatherRules {

    /** 날씨가 한 번 찾아오기까지의 쉼(ms). */
    const val MIN_GAP_MS = 45_000L
    const val MAX_GAP_MS = 95_000L

    /** 한 번 찾아왔을 때 이어지는 시간(ms) — 15~25초. */
    const val MIN_DURATION_MS = 15_000L
    const val MAX_DURATION_MS = 25_000L

    /** 눈·물기가 스며드는 시간(ms). */
    const val RAMP_IN_MS = 4_000L

    /** 녹아 없어지는 시간(ms). */
    const val MELT_MS = 6_000L

    /** 다음 날씨까지의 쉼 — 게임이 길어져도 1~2분에 한 번은 찾아옵니다. */
    fun gapMs(random: Random = Random.Default): Long =
        MIN_GAP_MS + random.nextLong(0L, MAX_GAP_MS - MIN_GAP_MS + 1L)

    /** 이번 날씨가 이어지는 시간(15~25초). */
    fun durationMs(random: Random = Random.Default): Long =
        MIN_DURATION_MS + random.nextLong(0L, MAX_DURATION_MS - MIN_DURATION_MS + 1L)

    /** 눈인지 비인지 — 반반. */
    fun pick(random: Random = Random.Default): WeatherKind =
        if (random.nextBoolean()) WeatherKind.SNOW else WeatherKind.RAIN

    /**
     * 날씨가 시작되고 [elapsedMs] 가 지났을 때 **판에 묻은 정도**(0~1).
     * 스며들 듯 올라가 한동안 머물다가, 끝나기 전에 서서히 녹습니다.
     */
    fun wetness(elapsedMs: Long, durationMs: Long): Float {
        if (elapsedMs <= 0L || durationMs <= 0L) return 0f
        if (elapsedMs >= durationMs) return 0f
        val inMs = minOf(RAMP_IN_MS, durationMs / 3L)
        val outMs = minOf(MELT_MS, durationMs / 2L)
        return when {
            elapsedMs < inMs -> (elapsedMs.toFloat() / inMs).coerceIn(0f, 1f)
            elapsedMs > durationMs - outMs -> ((durationMs - elapsedMs).toFloat() / outMs).coerceIn(0f, 1f)
            else -> 1f
        }
    }
}
