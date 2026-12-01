package com.ryujini.jinijanggi

import com.ryujini.jinijanggi.update.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 설정의 '업데이트 확인' 이 쓰는 GitHub 릴리스 읽기·버전 비교.
 * 순수 Kotlin 이라 안드로이드 없이 돌립니다.
 */
class UpdateCheckerTest {

    private val latestJson = """
        {
          "url": "https://api.github.com/repos/ryujini/jini-janggi/releases/4651",
          "tag_name": "v1.0.7",
          "name": "지니장기 v1.0.7",
          "draft": false,
          "prerelease": false,
          "assets": [
            {
              "name": "jini-janggi-v1.0.7.apk",
              "browser_download_url": "https://github.com/ryujini/jini-janggi/releases/download/v1.0.7/jini-janggi-v1.0.7.apk"
            }
          ]
        }
    """.trimIndent()

    @Test
    fun readsTagNameAndApkUrl() {
        val info = UpdateChecker.parseRelease(latestJson)!!
        assertEquals("v1.0.7", info.tag)
        assertEquals("1.0.7", info.version)
        assertEquals("지니장기 v1.0.7", info.name)
        assertEquals(
            "https://github.com/ryujini/jini-janggi/releases/download/v1.0.7/jini-janggi-v1.0.7.apk",
            info.apkUrl
        )
    }

    @Test
    fun releaseWithoutApkAssetHasNoUrl() {
        val json = """{"tag_name":"v1.1.0","name":"지니장기 v1.1.0","assets":[]}"""
        val info = UpdateChecker.parseRelease(json)!!
        assertEquals("1.1.0", info.version)
        assertNull("APK 가 없으면 설치 버튼을 띄우지 않습니다", info.apkUrl)
    }

    @Test
    fun garbageResponseIsRejected() {
        assertNull(UpdateChecker.parseRelease("<html>rate limited</html>"))
        assertNull(UpdateChecker.parseRelease("{}"))
    }

    @Test
    fun newerVersionIsDetected() {
        assertTrue(UpdateChecker.isNewer("1.0.7", "1.0.6"))
        assertTrue(UpdateChecker.isNewer("1.1.0", "1.0.9"))
        assertTrue(UpdateChecker.isNewer("2.0.0", "1.9.9"))
        assertTrue("두 자리 번호도 수로 비교합니다", UpdateChecker.isNewer("1.0.10", "1.0.9"))
    }

    @Test
    fun sameOrOlderVersionIsNotNewer() {
        assertFalse(UpdateChecker.isNewer("1.0.6", "1.0.6"))
        assertFalse(UpdateChecker.isNewer("1.0.5", "1.0.6"))
        assertFalse(UpdateChecker.isNewer("1.0.6", "1.0.6.1"))
    }

    @Test
    fun versionStringDropsLeadingV() {
        assertEquals("1.0.6", UpdateChecker.versionOf("v1.0.6"))
        assertEquals("1.0.6", UpdateChecker.versionOf(" V1.0.6 "))
    }
}
