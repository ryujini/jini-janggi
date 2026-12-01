package com.ryujini.jinijanggi.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ryujini.jinijanggi.R
import com.ryujini.jinijanggi.game.RewardProgress
import com.ryujini.jinijanggi.game.RewardRules
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 5승 사진 보상.
 *
 * 사진 한 장을 다섯 칸으로 나누어, 이긴 만큼 위에서부터 한 칸씩 가림막이 걷힙니다.
 * 다 걷히면(5승) 다음 사진으로 넘어갑니다.
 */
@Composable
fun RewardPhotoView(
    progress: RewardProgress,
    modifier: Modifier = Modifier,
    corners: Dp = 14.dp,
    showLockHint: Boolean = true
) {
    val res = LocalContext.current.resources
    val index = RewardRules.currentPhoto(progress)
    val photo = remember(index) { loadRewardPhoto(res, index) }
    val revealed = RewardRules.currentRevealed(progress)
    val shape = RoundedCornerShape(corners)

    Box(
        modifier = modifier
            .clip(shape)
            .background(Ink.nightSoft)
            .border(1.dp, Ink.chipBorder, shape)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (photo == null) {
                drawRect(Ink.nightSoft)
                return@Canvas
            }
            drawCover(photo)
            val bandH = size.height / RewardRules.STEPS
            for (i in 0 until RewardRules.STEPS) {
                val top = i * bandH
                if (i < revealed) {
                    drawSeam(top, bandH, i == revealed - 1)
                } else {
                    drawFrostedBand(top, bandH)
                }
            }
            if (revealed == 0 && showLockHint) {
                drawLockBadge()
            }
        }
        // 왼쪽 위 사진 번호
        Box(
            modifier = Modifier
                .padding(8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x99000000))
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                "사진 ${index + 1}/${RewardRules.PHOTO_COUNT} · ${RewardRules.stepLabel(progress)}",
                color = Color(0xFFF3E3BC),
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun loadRewardPhoto(res: android.content.res.Resources, index: Int): ImageBitmap? {
    val id = when (index) {
        0 -> R.drawable.reward_1
        1 -> R.drawable.reward_2
        else -> R.drawable.reward_3
    }
    return runCatching {
        val opts = BitmapFactory.Options().apply { inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888 }
        BitmapFactory.decodeResource(res, id, opts)?.asImageBitmap()
    }.getOrNull()
}

/** 사진을 잘리지 않게(가운데 기준) 꽉 채워 그립니다. */
private fun DrawScope.drawCover(photo: ImageBitmap) {
    val srcW = photo.width.toFloat()
    val srcH = photo.height.toFloat()
    if (srcW <= 0f || srcH <= 0f) return
    val scale = max(size.width / srcW, size.height / srcH)
    val w = srcW * scale
    val h = srcH * scale
    val left = (size.width - w) / 2f
    val top = (size.height - h) / 2f
    clipRect(0f, 0f, size.width, size.height) {
        drawImage(
            image = photo,
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(w.roundToInt(), h.roundToInt())
        )
    }
}

/** 아직 가려진 한 칸 — 흐린 유리처럼 덮습니다. */
private fun DrawScope.drawFrostedBand(top: Float, bandH: Float) {
    val rnd = Random((top * 31f).roundToInt())
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xF00A120E), Color(0xF2142018), Color(0xF00A120E)),
            startY = top,
            endY = top + bandH
        ),
        topLeft = Offset(0f, top),
        size = Size(size.width, bandH)
    )
    // 흐린 유리 결 — 비스듬한 가는 선
    var x = -size.height
    while (x < size.width) {
        drawLine(
            color = Color.White.copy(alpha = 0.05f),
            start = Offset(x, top),
            end = Offset(x + bandH * 0.7f, top + bandH),
            strokeWidth = 1.2f
        )
        x += 9f
    }
    // 군데군데 반짝이는 물방울
    repeat(10) {
        val cx = rnd.nextFloat() * size.width
        val cy = top + rnd.nextFloat() * bandH
        drawCircle(Color.White.copy(alpha = 0.05f + rnd.nextFloat() * 0.05f), 1.8f + rnd.nextFloat() * 2.6f, Offset(cx, cy))
    }
    drawLine(
        color = Color.Black.copy(alpha = 0.55f),
        start = Offset(0f, top),
        end = Offset(size.width, top),
        strokeWidth = 2f
    )
}

/** 걷힌 칸의 경계 — 어디까지 열렸는지 금빛 선으로 표시합니다. */
private fun DrawScope.drawSeam(top: Float, bandH: Float, last: Boolean) {
    if (!last) return
    val y = top + bandH
    drawLine(
        color = Color(0xFFFFD98A).copy(alpha = 0.85f),
        start = Offset(0f, y),
        end = Offset(size.width, y),
        strokeWidth = 2.5f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color.White.copy(alpha = 0.25f),
        start = Offset(0f, y + 3f),
        end = Offset(size.width, y + 3f),
        strokeWidth = 1.2f
    )
}

/** 아직 한 칸도 안 열렸을 때 가운데에 띄우는 자물쇠. */
private fun DrawScope.drawLockBadge() {
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = minOf(size.width, size.height) * 0.11f
    drawCircle(Color(0xCC0A120E), r * 1.5f, c)
    drawCircle(Ink.gold.copy(alpha = 0.7f), r * 1.5f, c, style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
    // 몸통
    drawRoundRect(
        color = Color(0xFFF3E3BC),
        topLeft = Offset(c.x - r * 0.55f, c.y - r * 0.05f),
        size = Size(r * 1.1f, r * 0.85f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.16f)
    )
    // 고리
    drawArc(
        color = Color(0xFFF3E3BC),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(c.x - r * 0.36f, c.y - r * 0.55f),
        size = Size(r * 0.72f, r * 0.72f),
        style = androidx.compose.ui.graphics.drawscope.Stroke(r * 0.14f, cap = StrokeCap.Round)
    )
}

/** 결과창에 곁들이는 작은 보상 사진. */
@Composable
fun RewardPhotoThumb(progress: RewardProgress, height: Dp = 132.dp) {
    RewardPhotoView(
        progress = progress,
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        corners = 10.dp,
        showLockHint = false
    )
}

/** 보상 갤러리 — 홈에서 언제든 열어 지금까지 열린 사진을 봅니다. */
@Composable
fun RewardGalleryDialog(progress: RewardProgress, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(20.dp)),
            color = Ink.card,
            border = androidx.compose.foundation.BorderStroke(1.dp, Ink.chipBorder)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "5승 보상",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = Ink.cream
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "한 판 이길 때마다 흐린 칸이 하나씩 걷힙니다 · 한 장에 5승",
                    color = Ink.muted,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                RewardPhotoView(
                    progress = progress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.78f),
                    corners = 14.dp
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 0 until RewardRules.PHOTO_COUNT) {
                        val current = RewardRules.currentPhoto(progress)
                        val done = i < RewardRules.completedPhotos(progress)
                        val now = i == current && !RewardRules.allDone(progress)
                        Box(
                            modifier = Modifier
                                .size(width = 46.dp, height = 22.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    when {
                                        done -> Ink.gold.copy(alpha = 0.18f)
                                        now -> Ink.selectedFill
                                        else -> Ink.chipFill
                                    }
                                )
                                .border(
                                    1.dp,
                                    when {
                                        done || now -> Ink.gold.copy(alpha = 0.8f)
                                        else -> Ink.chipBorder
                                    },
                                    RoundedCornerShape(7.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                when {
                                    done -> "${i + 1} 완성"
                                    now -> "${i + 1} · ${RewardRules.stepLabel(progress)}"
                                    else -> "${i + 1} 잠김"
                                },
                                color = if (done || now) Ink.cream else Ink.muted.copy(alpha = 0.7f),
                                fontSize = 9.sp,
                                lineHeight = 10.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (RewardRules.allDone(progress)) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "세 장을 모두 열었습니다!",
                        color = Ink.gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onClose) { Text("닫기", color = Ink.gold) }
                }
            }
        }
    }
}

/** 홈 화면 아래쪽 보상 버튼에 띄울 짧은 진행도(예: "3/5"). */
@Composable
fun RewardBadge(progress: RewardProgress, modifier: Modifier = Modifier) {
    val done = RewardRules.completedPhotos(progress)
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (RewardRules.allDone(progress)) "보상 완성" else "보상 ${done + 1}/${RewardRules.PHOTO_COUNT}",
            color = Ink.cream,
            fontSize = 14.sp,
            lineHeight = 16.sp
        )
        Spacer(Modifier.width(5.dp))
        Text(
            RewardRules.stepLabel(progress),
            color = Ink.gold,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
