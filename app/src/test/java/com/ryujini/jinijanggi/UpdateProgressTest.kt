package com.ryujini.jinijanggi

import com.ryujini.jinijanggi.update.DownloadProgress
import com.ryujini.jinijanggi.update.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * v1.0.13 업데이트 내려받기 — 알림바·설정 화면에 쓰는 진행률 표기.
 * 순수 Kotlin 이라 안드로이드 없이 돌립니다.
 */
class UpdateProgressTest {

    @Test
    fun percentIsRoundedDownAndCapped() {
        assertEquals(0, DownloadProgress(0, 1000).percent)
        assertEquals(42, DownloadProgress(425, 1000).percent)
        assertEquals(100, DownloadProgress(1000, 1000).percent)
        assertEquals("전체보다 많이 받아도 100% 를 넘지 않습니다", 100, DownloadProgress(1200, 1000).percent)
    }

    @Test
    fun unknownTotalHasNoPercent() {
        assertNull(DownloadProgress(500, -1).percent)
        assertNull("전체가 0 이면 알 수 없음으로 봅니다", DownloadProgress(500, 0).percent)
        assertEquals("0.5MB", DownloadProgress(500_000, -1).short())
    }

    @Test
    fun shortTextIsPercentWhenTotalKnown() {
        assertEquals("42%", DownloadProgress(425, 1000).short())
    }

    @Test
    fun detailShowsBothSizesAndPercent() {
        assertEquals("3.2MB / 12.4MB(25%)", DownloadProgress(3_200_000, 12_400_000).detail())
        assertEquals("3.2MB", DownloadProgress(3_200_000, -1).detail())
    }

    @Test
    fun startValueIsUnknownTotal() {
        assertEquals(0L, DownloadProgress.START.done)
        assertEquals(-1L, DownloadProgress.START.total)
        assertNull(DownloadProgress.START.percent)
    }

    @Test
    fun apkNameAlwaysCarriesVersionWithoutV() {
        assertEquals("jini-janggi-v1.0.13.apk", UpdateChecker.apkName("1.0.13"))
        assertEquals("v 접두사가 붙어도 같은 이름", "jini-janggi-v1.0.13.apk", UpdateChecker.apkName("v1.0.13"))
    }
}
