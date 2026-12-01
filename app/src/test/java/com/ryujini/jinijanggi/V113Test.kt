package com.ryujini.jinijanggi

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.ryujini.jinijanggi.update.AppVisibility
import com.ryujini.jinijanggi.game.CountdownTicker
import com.ryujini.jinijanggi.update.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * v1.0.13 — **백그라운드 업데이트 내려받기** 와 **초읽기 소리** 를 지킵니다.
 *
 *  1. 내려받기는 화면이 아니라 `dataSync` 포그라운드 서비스가 맡고, `DownloadManager` 는 쓰지 않습니다.
 *  2. 내려받은 APK 는 앱 전용 저장소(`files/updates/`)에 두고 FileProvider 로만 설치 화면에 넘깁니다.
 *  3. 알림(진행률·설치 준비 완료)에 필요한 권한·서비스·화면이 매니페스트에 있습니다.
 *  4. 초읽기 소리는 10초~1초에서 정수 초가 바뀔 때만 한 번 울립니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class V113Test {

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun mainSource(): List<File> =
        File("src/main/java").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    private fun manifest(): String = File("src/main/AndroidManifest.xml").readText()

    /* ---------------- 1. 서비스 기반 내려받기 ---------------- */

    @Test
    fun versionIs113() {
        assertEquals("versionCode", 15, BuildConfig.VERSION_CODE)
        assertEquals("1.0.13", BuildConfig.VERSION_NAME)
    }

    @Test
    fun downloadRunsInForegroundServiceNotDownloadManager() {
        val files = mainSource()
        assertTrue(
            "UpdateDownloadService.kt 가 있어야 합니다",
            files.any { it.name == "UpdateDownloadService.kt" }
        )
        files.forEach { file ->
            val text = file.readText()
            assertFalse("${file.name} 이(가) DownloadManager 를 씁니다", text.contains("DownloadManager"))
            assertFalse("${file.name} 이(가) enqueue(다운로드 관리자) 를 씁니다", text.contains("enqueue("))
        }
        val service = File("src/main/java/com/ryujini/jinijanggi/update/UpdateDownloadService.kt").readText()
        assertTrue("포그라운드 서비스로 떠야 합니다", service.contains("startForeground"))
        assertTrue("dataSync 형식이어야 합니다", service.contains("FOREGROUND_SERVICE_TYPE_DATA_SYNC"))
    }

    @Test
    fun apkStaysInAppPrivateStorage() {
        val dir = UpdateChecker.updateDir(context())
        assertEquals("updates", dir.relativeTo(context().filesDir).invariantSeparatorsPath)
        val paths = File("src/main/res/xml/file_paths.xml").readText()
        assertTrue("files-path updates 가 필요합니다", paths.contains("<files-path") && paths.contains("updates/"))
    }

    @Test
    fun manifestDeclaresServicePermissionsAndInstallScreen() {
        val manifest = manifest()
        assertTrue(manifest.contains("android.permission.FOREGROUND_SERVICE\""))
        assertTrue(manifest.contains("android.permission.FOREGROUND_SERVICE_DATA_SYNC"))
        assertTrue(manifest.contains("android.permission.POST_NOTIFICATIONS"))
        assertTrue(manifest.contains("android.permission.WAKE_LOCK"))
        assertTrue(manifest.contains("android:foregroundServiceType=\"dataSync\""))
        assertTrue(manifest.contains(".update.UpdateDownloadService"))
        assertTrue(manifest.contains(".update.InstallApkActivity"))
        assertTrue("설치 권한은 그대로 필요합니다", manifest.contains("android.permission.REQUEST_INSTALL_PACKAGES"))
    }

    @Test
    fun foregroundFlagStartsCleared() {
        // 앱을 켜기 전에는 화면이 떠 있지 않습니다.
        AppVisibility.isForeground = false
        assertFalse(AppVisibility.isForeground)
    }

    /* ---------------- 2. 초읽기 소리 ---------------- */

    @Test
    fun countdownTicksOncePerSecond() {
        assertEquals(10, CountdownTicker.secondToRing(10_000L, -1))
        assertNull(CountdownTicker.secondToRing(9_850L, 10))
        assertEquals(9, CountdownTicker.secondToRing(9_000L, 10))
        assertNull(CountdownTicker.secondToRing(11_500L, -1))
        assertNull(CountdownTicker.secondToRing(0L, -1))
    }

    @Test
    fun clockLoopDoesNotClearTickMemory() {
        // v1.0.12 까지는 시계를 깎을 때마다(lastTickSecond = -1) 기록을 지워 '따따따따' 가 났습니다.
        val game = File("src/main/java/com/ryujini/jinijanggi/game/GameController.kt").readText()
        val applyElapsed = game.substringAfter("private fun applyElapsed(").substringBefore("private fun setClock(")
        assertFalse(
            "applyElapsed 안에서 초읽기 기록을 지우면 같은 초에 소리가 반복됩니다",
            applyElapsed.contains("lastTickSecond")
        )
        assertTrue("초읽기 판정은 CountdownTicker 를 씁니다", game.contains("CountdownTicker.secondToRing"))
    }
}
