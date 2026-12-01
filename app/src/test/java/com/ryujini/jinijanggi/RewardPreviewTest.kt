package com.ryujini.jinijanggi

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryujini.jinijanggi.game.RewardProgress
import com.ryujini.jinijanggi.game.RewardRules
import com.ryujini.jinijanggi.ui.JiniJanggiTheme
import com.ryujini.jinijanggi.ui.RewardPhotoView
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * v1.0.9 보상 사진 미리보기 — 가려진 구역이 **밝은 구름·안개**로 덮여 원본이 흐릿하게 비치는지,
 * 5개 구역이 무작위 순서로 걷히는지 눈으로 확인합니다.
 *
 * 결과 파일: app/build/preview/jini-janggi-reward-v1.0.9-preview.png
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class RewardPreviewTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun rewardPreviewRenders() {
        // 왼쪽부터: 아직 한 구역도 안 열림 · 두 구역 · 네 구역 · 완성(전부 공개)
        val states = listOf(
            RewardProgress(0, 0),
            RewardProgress(0, 0b00110),
            RewardProgress(0, 0b01111),
            RewardProgress(0, RewardRules.FULL_MASK)
        )

        rule.setContent {
            JiniJanggiTheme {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color(0xFF0C1410), Color(0xFF17241C))))
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Text(
                            "지니장기 v1.0.9 — 5승 보상(구름 가림막)",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = Color(0xFFF3EAD6)
                        )
                        Spacer(Modifier.height(8.dp))
                        states.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { p ->
                                    RewardPhotoView(
                                        progress = p,
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.78f),
                                        corners = 14.dp
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        Text(
                            "가려진 구역은 밝은 구름·안개 · 원본이 흐릿하게 비침 · 숫자 표기 없음",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            fontSize = 11.sp,
                            color = Color(0xFFBFC7C0)
                        )
                    }
                }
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
        val out = File("build/preview")
        out.mkdirs()
        val file = File(out, "jini-janggi-reward-v1.0.9-preview.png")
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("PREVIEW " + file.absolutePath + " " + image.width + "x" + image.height)
        assertTrue("미리보기 파일이 만들어져야 합니다", file.isFile && file.length() > 10_000)
    }
}
