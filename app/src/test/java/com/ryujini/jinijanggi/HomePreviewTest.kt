package com.ryujini.jinijanggi

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.ui.JiniJanggiTheme
import com.ryujini.jinijanggi.ui.StartScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * 홈 화면을 실제 Compose 로 그려 PNG 로 남기고, **스크롤 없이 한 화면**에 들어오는지 확인합니다.
 *
 * 결과 파일: app/build/preview/jini-janggi-home-v1.0.5-preview.png
 *  · w393dp-h873dp-440dpi = 1080×2400 (일반 스마트폰 화면)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w393dp-h873dp-440dpi")
class HomePreviewTest {

    @get:Rule
    val rule = createComposeRule()

    private var scrollState: ScrollState? = null

    private fun renderHome(): Bitmap {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val game = GameController(ctx)
        scrollState = null
        rule.setContent {
            JiniJanggiTheme {
                StartScreen(
                    game,
                    onStart = {},
                    onResume = {},
                    onHistory = {}, onPuzzles = {},
                    onScrollState = { scrollState = it }
                )
            }
        }
        rule.waitForIdle()

        val view: View = (rule.onRoot().fetchSemanticsNode().root as ViewRootForTest).view
        if (view.width <= 0 || view.height <= 0) {
            val metrics = view.resources.displayMetrics
            view.measure(
                View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
            rule.waitForIdle()
        }
        val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(image))
        return image
    }

    @Test
    fun homePreviewRendersWithoutScroll() {
        val image = renderHome()
        val out = File("build/preview")
        out.mkdirs()
        val file = File(out, "jini-janggi-home-v1.0.5-preview.png")
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("PREVIEW " + file.absolutePath + " " + image.width + "x" + image.height)
        assertTrue("미리보기 파일이 만들어져야 합니다", file.isFile && file.length() > 10_000)

        val state = scrollState
        assertTrue("스크롤 상태를 받아야 합니다", state != null)
        assertEquals(
            "1080×2400 화면에서는 스크롤 없이 진영·차림·급수·시간·버튼이 모두 보여야 합니다",
            0, state!!.maxValue
        )
    }
}
