package com.ryujini.jinijanggi

import com.ryujini.jinijanggi.game.CountdownTicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * v1.0.13 초읽기 소리 — 10초부터 1초까지, 1초에 한 번만 "딱".
 *
 * 예전에는 시계를 0.1초마다 깎을 때마다 기록이 지워져 같은 초 안에서도 '딱' 소리가
 * 계속(따따따따) 났습니다. 이제 남은 정수 초가 바뀔 때만 울립니다.
 */
class CountdownTickTest {

    @Test
    fun ticksExactlyOncePerSecondFromTenToOne() {
        var last = -1
        val rings = mutableListOf<Int>()
        var ms = 10_000L
        while (ms > 0L) {
            val sec = CountdownTicker.secondToRing(ms, last)
            if (sec != null) {
                last = sec
                rings += sec
            }
            ms -= 100L
        }
        assertEquals(listOf(10, 9, 8, 7, 6, 5, 4, 3, 2, 1), rings)
    }

    @Test
    fun sameSecondNeverRingsTwice() {
        assertEquals(10, CountdownTicker.secondToRing(10_000L, -1))
        assertNull(CountdownTicker.secondToRing(9_900L, 10))
        assertNull(CountdownTicker.secondToRing(9_001L, 10))
        assertEquals(9, CountdownTicker.secondToRing(8_900L, 10))
    }

    @Test
    fun doesNotRingWithMoreThanTenSecondsLeft() {
        assertNull(CountdownTicker.secondToRing(11_000L, -1))
        assertNull(CountdownTicker.secondToRing(10_001L, -1))
    }

    @Test
    fun doesNotRingWhenByoyomiIsGone() {
        assertNull(CountdownTicker.secondToRing(0L, -1))
        assertNull(CountdownTicker.secondToRing(-500L, -1))
    }

    @Test
    fun newByoyomiRingsTenAgain() {
        // 새 수를 두어 초읽기가 다시 채워지면 기록을 -1 로 되돌립니다.
        assertEquals(10, CountdownTicker.secondToRing(10_000L, -1))
    }
}
