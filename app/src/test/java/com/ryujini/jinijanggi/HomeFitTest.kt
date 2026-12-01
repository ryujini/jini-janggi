package com.ryujini.jinijanggi

import android.content.Context
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.ui.JiniJanggiTheme
import com.ryujini.jinijanggi.ui.StartScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 상태바·내비게이션 바까지 차지하는 실제 화면 높이에서도 홈이 스크롤 없이 들어오는지 확인합니다.
 * w360dp-h800dp = 1080×2400 폰에서 시스템 바를 뺀 정도의 높이.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w360dp-h800dp-xxhdpi")
class HomeFitTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun homeFitsWithoutScrollOnRealHeight() {
        var state: ScrollState? = null
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        rule.setContent {
            JiniJanggiTheme {
                StartScreen(
                    GameController(ctx),
                    onStart = {},
                    onResume = {},
                    onHistory = {}, onPuzzles = {},
                    onScrollState = { state = it }
                )
            }
        }
        rule.waitForIdle()
        assertNotNull("스크롤 상태를 받아야 합니다", state)
        assertEquals("시스템 바를 뺀 높이에서도 스크롤이 필요 없어야 합니다", 0, state!!.maxValue)
    }
}
