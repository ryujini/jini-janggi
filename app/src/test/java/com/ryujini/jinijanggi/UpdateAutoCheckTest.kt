package com.ryujini.jinijanggi

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.ryujini.jinijanggi.update.UpdateAutoCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * v1.0.13 — 앱을 켤 때 미리 받아 둔 새 버전을 "나중에" 로 미룰 때의 기억.
 */
@RunWith(RobolectricTestRunner::class)
class UpdateAutoCheckTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun clearPrefs() {
        context.getSharedPreferences("jini_update", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun nothingIsSnoozedFirst() {
        assertNull(UpdateAutoCheck.skippedVersion(context))
        assertFalse(UpdateAutoCheck.isSnoozed(context, "1.0.13"))
    }

    @Test
    fun snoozeRemembersThatVersion() {
        UpdateAutoCheck.snooze(context, "1.0.13")
        assertEquals("1.0.13", UpdateAutoCheck.skippedVersion(context))
        assertTrue("v 접두사가 붙어도 같은 버전으로 봅니다", UpdateAutoCheck.isSnoozed(context, "v1.0.13"))
    }

    @Test
    fun snoozeDoesNotSilenceNextVersion() {
        UpdateAutoCheck.snooze(context, "1.0.13")
        assertFalse(UpdateAutoCheck.isSnoozed(context, "1.0.14"))
    }
}
