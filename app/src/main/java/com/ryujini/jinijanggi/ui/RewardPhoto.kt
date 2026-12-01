package com.ryujini.jinijanggi.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipPath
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
import com.ryujini.jinijanggi.game.PhotoRegion
import com.ryujini.jinijanggi.game.RewardProgress
import com.ryujini.jinijanggi.game.RewardRegions
import com.ryujini.jinijanggi.game.RewardRules
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 5승 사진 보상.
 *
 * 사진 한 장을 **다섯 구역**으로 나누어, 이긴 만큼 아직 안 열린 구역 중 하나가 무작위로 걷힙니다.
 * 가려진 구역은 어두운 막이 아니라 **밝고 부드러운 구름·안개**로 덮여 있어,
 * 원본 사진이 흐릿하게 비쳐 보입니다.
 *
 * 화면에는 사진 개수·칸 수 같은 숫자를 쓰지 않습니다. 사진만 깔끔하게 보입니다.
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
    val sharp = remember(index, photo) { photo?.asImageBitmap() }
    val mask = RewardRules.currentMask(progress)
    val shape = RoundedCornerShape(corners)

    Box(
        modifier = modifier
            .clip(shape)
            .background(Ink.nightSoft)
            .border(1.dp, Ink.chipBorder, shape)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (sharp == null) {
                drawRect(Ink.nightSoft)
                return@Canvas
            }
            drawCover(sharp)
            // 그 위에 밝은 구름과 안개 (덮인 구역을 한 덩이로 이어서)
            drawAllClouds(mask)
            // 걷힌 구역과 구름 사이의 아주 옅은 빛 — 경계가 부드럽게 이어집니다.
            for (i in RewardRegions.ALL.indices) {
                if (mask and (1 shl i) == 0) continue
                drawClearedEdge(RewardRegions.ALL[i])
            }
            if (RewardRules.currentRevealed(progress) == 0 && showLockHint) {
                drawLockBadge()
            }
        }
    }
}

private fun loadRewardPhoto(res: android.content.res.Resources, index: Int): Bitmap? {
    val id = when (index) {
        0 -> R.drawable.reward_1
        1 -> R.drawable.reward_2
        else -> R.drawable.reward_3
    }
    return runCatching {
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        BitmapFactory.decodeResource(res, id, opts)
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
            dstSize = IntSize(w.roundToInt(), h.roundToInt()),
            filterQuality = FilterQuality.Low
        )
    }
}

/**
 * 가려진 구역 전체를 **하나의 안개 덩이**로 덮습니다.
 *
 * - 덮인 구역끼리 맞닿은 곳은 선 없이 이어지고,
 * - 사진이 드러난 쪽 경계는 바깥으로 갈수록 투명해져 구름처럼 스러집니다.
 * - 그 위에 몽글몽글한 구름 덩이를 얹습니다.
 * 안개는 불투명하지 않아 원본 사진이 흐릿하게 비칩니다.
 */
private fun DrawScope.drawAllClouds(mask: Int) {
    val covered = RewardRegions.ALL.indices.filter { mask and (1 shl it) == 0 }
    if (covered.isEmpty()) return
    val core = 0.56f
    val f = size.height * 0.075f
    val cool = Color(0xFFF3F8FB)
    val deep = Color(0xFFE6EFF3)

    data class Box(val l: Float, val t: Float, val r: Float, val b: Float, val seed: Int,
                   val openL: Boolean, val openR: Boolean, val openT: Boolean, val openB: Boolean)

    val boxes = covered.map { i ->
        val region = RewardRegions.ALL[i]
        val l = region.left * size.width
        val t = region.top * size.height
        val r = region.right * size.width
        val b = region.bottom * size.height
        Box(
            l = l, t = t, r = r, b = b, seed = i,
            openL = !isCovered(mask, region.left - 0.01f, region.centerY),
            openR = !isCovered(mask, region.right + 0.01f, region.centerY),
            openT = !isCovered(mask, region.centerX, region.top - 0.01f),
            openB = !isCovered(mask, region.centerX, region.bottom + 0.01f)
        )
    }

    // 1) 안개 몸통 — 덮인 구역을 한 덩이로 이어 그립니다(맞닿은 곳에 선이 생기지 않음).
    val body = Path()
    for (bx in boxes) {
        val l = if (bx.openL) bx.l + f else bx.l
        val r = if (bx.openR) bx.r - f else bx.r
        val t = if (bx.openT) bx.t + f else bx.t
        val b = if (bx.openB) bx.b - f else bx.b
        if (r > l && b > t) body.addRect(Rect(l, t, r, b))
    }
    if (!body.isEmpty) {
        clipPath(body) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = core * 0.96f),
                        cool.copy(alpha = core),
                        deep.copy(alpha = core * 0.98f)
                    ),
                    startY = 0f,
                    endY = size.height
                ),
                topLeft = Offset.Zero,
                size = size
            )
        }
    }

    // 2) 사진이 드러난 쪽 경계 — 바깥으로 갈수록 투명해지는 안개
    for (bx in boxes) {
        if (bx.openT) {
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = core)),
                    startY = bx.t, endY = bx.t + f
                ),
                topLeft = Offset(bx.l, bx.t),
                size = Size(bx.r - bx.l, f)
            )
        }
        if (bx.openB) {
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(deep.copy(alpha = core), deep.copy(alpha = 0f)),
                    startY = bx.b - f, endY = bx.b
                ),
                topLeft = Offset(bx.l, bx.b - f),
                size = Size(bx.r - bx.l, f)
            )
        }
        if (bx.openL) {
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = core)),
                    startX = bx.l, endX = bx.l + f
                ),
                topLeft = Offset(bx.l, bx.t),
                size = Size(f, bx.b - bx.t)
            )
        }
        if (bx.openR) {
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = core), Color.White.copy(alpha = 0f)),
                    startX = bx.r - f, endX = bx.r
                ),
                topLeft = Offset(bx.r - f, bx.t),
                size = Size(f, bx.b - bx.t)
            )
        }
    }

    // 3) 몽글몽글한 구름 덩이 — 덮인 구역마다 부풀어 오른 구름
    for (bx in boxes) {
        val rnd = Random(bx.seed * 977 + 31)
        val w = bx.r - bx.l
        val h = bx.b - bx.t
        for (row in 0 until 3) {
            for (col in 0 until 3) {
                val rad = minOf(w, h) * (0.24f + rnd.nextFloat() * 0.14f)
                val minX = bx.l + rad * 0.6f
                val maxX = (bx.r - rad * 0.6f).coerceAtLeast(minX)
                val minY = bx.t + rad * 0.6f
                val maxY = (bx.b - rad * 0.6f).coerceAtLeast(minY)
                val cx = minX + (maxX - minX) * ((col + 0.5f) / 3f + (rnd.nextFloat() - 0.5f) * 0.4f)
                val cy = minY + (maxY - minY) * ((row + 0.5f) / 3f + (rnd.nextFloat() - 0.5f) * 0.4f)
                val a = 0.22f + rnd.nextFloat() * 0.20f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = a),
                            cool.copy(alpha = a * 0.70f),
                            Color(0x00FFFFFF)
                        ),
                        center = Offset(cx, cy),
                        radius = rad
                    ),
                    radius = rad,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFAFC4CD).copy(alpha = 0.09f),
                            Color(0x00AFC4CD)
                        ),
                        center = Offset(cx, cy + rad * 0.45f),
                        radius = rad * 0.7f
                    ),
                    radius = rad * 0.7f,
                    center = Offset(cx, cy + rad * 0.45f)
                )
            }
        }
    }
}

/** 비율 좌표([x],[y]) 가 **덮인** 구역 안인가. */
private fun isCovered(mask: Int, x: Float, y: Float): Boolean {
    val cx = x.coerceIn(0f, 1f)
    val cy = y.coerceIn(0f, 1f)
    for (i in RewardRegions.ALL.indices) {
        if (mask and (1 shl i) != 0) continue
        val region = RewardRegions.ALL[i]
        if (cx >= region.left && cx <= region.right && cy >= region.top && cy <= region.bottom) return true
    }
    return false
}

/** 걷힌 구역의 가장자리에 아주 옅은 빛을 둘러 사진과 구름이 자연스럽게 이어지게 합니다. */
private fun DrawScope.drawClearedEdge(region: PhotoRegion) {
    val l = region.left * size.width
    val t = region.top * size.height
    val r = region.right * size.width
    val b = region.bottom * size.height
    val w = r - l
    val h = b - t
    if (w <= 0f || h <= 0f) return
    val glow = max(w, h) * 0.14f
    // 안쪽에서 바깥으로 옅어지는 빛 — 구름 경계에 스며듭니다.
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x00FFFFFF), Color.White.copy(alpha = 0.12f), Color(0x00FFFFFF)),
            center = Offset(l + w / 2f, t + h / 2f),
            radius = max(w, h) * 0.62f
        ),
        topLeft = Offset(l - glow, t - glow),
        size = Size(w + glow * 2f, h + glow * 2f)
    )
}

/** 아직 한 구역도 안 열렸을 때 가운데에 띄우는 자물쇠. */
private fun DrawScope.drawLockBadge() {
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = minOf(size.width, size.height) * 0.11f
    drawCircle(Color(0xE6FFFFFF), r * 1.5f, c)
    drawCircle(Ink.gold.copy(alpha = 0.55f), r * 1.5f, c, style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
    // 몸통
    drawRoundRect(
        color = Color(0xFF8A7434),
        topLeft = Offset(c.x - r * 0.55f, c.y - r * 0.05f),
        size = Size(r * 1.1f, r * 0.85f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.16f)
    )
    // 고리
    drawArc(
        color = Color(0xFF8A7434),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(c.x - r * 0.36f, c.y - r * 0.55f),
        size = Size(r * 0.72f, r * 0.72f),
        style = androidx.compose.ui.graphics.drawscope.Stroke(r * 0.14f, cap = StrokeCap.Round)
    )
}

/**
 * 이겼을 때 보상 사진만 단독으로 크게 띄우는 연출.
 * [alpha] 로 서서히 나타났다가 스르르 사라집니다.
 */
@Composable
fun RewardShowcase(progress: RewardProgress, alpha: Float, onTap: () -> Unit) {
    if (alpha <= 0.01f) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF04100C).copy(alpha = 0.90f * alpha))
            .clickable(onClick = onTap),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .graphicsAlpha(alpha),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "보상",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                letterSpacing = 4.sp,
                color = Color(0xFFFFE7A8)
            )
            Spacer(Modifier.height(12.dp))
            RewardPhotoView(
                progress = progress,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.78f),
                corners = 20.dp,
                showLockHint = false
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "화면을 누르면 넘어갑니다",
                color = Color(0xFFB9C6C0),
                fontSize = 11.sp
            )
        }
    }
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
                    "보상",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = Ink.cream
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "한 판 이길 때마다 구름이 한 구역씩 걷힙니다",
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
                // 완성한 사진은 숫자 없이 작은 점으로만 표시합니다.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 0 until RewardRules.PHOTO_COUNT) {
                        val done = i < RewardRules.completedPhotos(progress)
                        val now = i == RewardRules.currentPhoto(progress) && !RewardRules.allDone(progress)
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(
                                    when {
                                        done -> Ink.gold
                                        now -> Ink.gold.copy(alpha = 0.45f)
                                        else -> Ink.chipFill
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (done || now) Ink.gold.copy(alpha = 0.7f) else Ink.chipBorder,
                                    RoundedCornerShape(5.dp)
                                )
                        )
                    }
                }
                if (RewardRules.allDone(progress)) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "모든 사진을 열었습니다!",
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

/** 홈 화면 아래쪽 보상 버튼에 띄울 글자 — 숫자 없이 "보상" 만. */
@Composable
fun RewardBadge(progress: RewardProgress, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            "보상",
            color = Ink.cream,
            fontSize = 14.sp,
            lineHeight = 16.sp
        )
        Spacer(Modifier.width(5.dp))
        Text(
            if (RewardRules.allDone(progress)) "✦" else "❄",
            color = Ink.gold,
            fontSize = 13.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** 알파를 그대로 적용하는 그래픽 레이어. */
private fun Modifier.graphicsAlpha(alpha: Float): Modifier =
    this.graphicsLayer { this.alpha = alpha.coerceIn(0f, 1f) }
