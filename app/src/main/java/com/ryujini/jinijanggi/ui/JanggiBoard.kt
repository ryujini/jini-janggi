package com.ryujini.jinijanggi.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Move
import com.ryujini.jinijanggi.game.Piece
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 나무 장기판과 팔각 장기알을 직접 그립니다.
 * - 원목 느낌 그라데이션 + 나뭇결
 * - 9×10 교차점, 굵은 외곽 테두리, 위아래 궁성 사선, 화점
 * - 선택/합법수/직전 수/힌트/장군 표시
 */
@Composable
fun JanggiBoardView(
    board: Board,
    selected: Int?,
    targets: List<Move>,
    lastMove: Move?,
    hint: Move?,
    checkSide: Side?,
    flipped: Boolean,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val pulse by rememberInfiniteTransition(label = "check").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(780), RepeatMode.Reverse),
        label = "pulse"
    )

    val targetIndexes = targets.map { Rules.index(it.tx, it.ty) }.toSet()
    val checkIndex = checkSide?.let { board.kingSquare(it) } ?: -1

    Canvas(
        modifier = modifier.pointerInput(flipped, board) {
            detectTapGestures { point ->
                val geo = geometry(size.width.toFloat(), size.height.toFloat())
                val hit = geo.hit(point, flipped)
                if (hit >= 0) onTap(hit)
            }
        }
    ) {
        val geo = geometry(size.width, size.height)
        drawBoardWood(geo)
        drawGrid(geo)
        drawPalaces(geo)
        drawFlowerDots(geo)
        drawLastMove(geo, lastMove, flipped)
        if (hint != null && !hint.isPass) drawHint(geo, hint, flipped)

        // 선택 표시(알 아래에 깔리는 빛)
        if (selected != null) {
            val c = geo.point(Rules.xOf(selected), Rules.yOf(selected), flipped)
            drawCircle(Ink.gold.copy(alpha = 0.20f), geo.cell * 0.60f, c)
            drawCircle(Ink.gold.copy(alpha = 0.45f), geo.cell * 0.52f, c, style = Stroke(2f))
        }

        drawPieces(geo, board, selected, flipped, targetIndexes)

        // 장군 표시
        if (checkIndex >= 0) {
            val c = geo.point(Rules.xOf(checkIndex), Rules.yOf(checkIndex), flipped)
            val r = geo.cell * (0.50f + 0.06f * pulse)
            drawCircle(
                Color(0xFFE24A45).copy(alpha = 0.25f + 0.45f * pulse),
                r,
                c,
                style = Stroke(width = geo.cell * 0.05f)
            )
        }
    }
}

/* ---------------- 판 그리기 ---------------- */

private class Geo(val w: Float, val h: Float) {
    val frame = min(w, h) * 0.045f
    val face = Rect(frame, frame, w - frame, h - frame)
    private val inner = frame * 0.55f
    val cell = min(
        (face.width - 2 * inner) / 8f,
        (face.height - 2 * inner) / 9f
    )
    val ox = face.left + (face.width - 8 * cell) / 2f
    val oy = face.top + (face.height - 9 * cell) / 2f

    fun point(x: Int, y: Int, flipped: Boolean): Offset {
        val sx = if (flipped) 8 - x else x
        val sy = if (flipped) 9 - y else y
        return Offset(ox + sx * cell, oy + sy * cell)
    }

    /** 화면 좌표를 판 번호(0..89)로. 가까운 교차점에서 너무 멀면 -1. */
    fun hit(p: Offset, flipped: Boolean): Int {
        val sx = ((p.x - ox) / cell).roundToInt()
        val sy = ((p.y - oy) / cell).roundToInt()
        if (sx !in 0..8 || sy !in 0..9) return -1
        val cx = ox + sx * cell
        val cy = oy + sy * cell
        if (abs(p.x - cx) > cell * 0.62f || abs(p.y - cy) > cell * 0.62f) return -1
        val x = if (flipped) 8 - sx else sx
        val y = if (flipped) 9 - sy else sy
        return Rules.index(x, y)
    }
}

private fun geometry(w: Float, h: Float) = Geo(w, h)

private fun DrawScope.drawBoardWood(geo: Geo) {
    // 바깥 원목 테
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF7A5231), Color(0xFF5B3A20), Color(0xFF3F2714)),
            start = Offset(0f, 0f),
            end = Offset(geo.w, geo.h)
        ),
        cornerRadius = CornerRadius(geo.frame * 0.9f)
    )
    drawRoundRect(
        color = Color(0xFF2A1A0D).copy(alpha = 0.55f),
        topLeft = Offset(1.2f, 1.2f),
        size = Size(geo.w - 2.4f, geo.h - 2.4f),
        cornerRadius = CornerRadius(geo.frame * 0.9f),
        style = Stroke(width = 1.4f)
    )
    // 판면
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Ink.woodLight,
                Ink.woodFace,
                Ink.woodFace,
                Ink.woodFaceDark
            )
        ),
        topLeft = geo.face.topLeft,
        size = geo.face.size,
        cornerRadius = CornerRadius(geo.frame * 0.35f)
    )
    // 나뭇결
    clipRect(geo.face.left, geo.face.top, geo.face.right, geo.face.bottom) {
        val rnd = Random(20261129)
        val light = Color(0xFFFFFFFF)
        val dark = Color(0xFF8A5A28)
        repeat(34) {
            val y0 = geo.face.top + rnd.nextFloat() * geo.face.height
            val amp = geo.cell * (0.05f + rnd.nextFloat() * 0.22f)
            val path = Path()
            path.moveTo(geo.face.left - 4f, y0)
            var x = geo.face.left - 4f
            var up = rnd.nextBoolean()
            while (x < geo.face.right + 4f) {
                val nx = x + geo.face.width / 5f
                val ny = y0 + (if (up) -amp else amp) * rnd.nextFloat()
                path.quadraticBezierTo((x + nx) / 2f, ny + amp * 0.6f, nx, ny)
                x = nx
                up = !up
            }
            val isLight = rnd.nextBoolean()
            drawPath(
                path,
                color = (if (isLight) light else dark).copy(alpha = 0.035f + rnd.nextFloat() * 0.045f),
                style = Stroke(width = geo.cell * (0.02f + rnd.nextFloat() * 0.03f), cap = StrokeCap.Round)
            )
        }
        // 가장자리 어둡게(비네팅)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color(0x1F4A2C10)),
                center = Offset(geo.w / 2f, geo.h / 2f),
                radius = geo.w * 0.72f
            ),
            topLeft = geo.face.topLeft,
            size = geo.face.size
        )
    }
    // 판면 테두리
    drawRoundRect(
        color = Color(0xFF6B451F).copy(alpha = 0.55f),
        topLeft = geo.face.topLeft,
        size = geo.face.size,
        cornerRadius = CornerRadius(geo.frame * 0.35f),
        style = Stroke(width = 1.6f)
    )
}

private fun DrawScope.drawGrid(geo: Geo) {
    val line = Color(0xFF6B4A26)
    val thin = geo.cell * 0.028f
    for (i in 0..8) {
        drawLine(
            color = line,
            start = Offset(geo.ox + i * geo.cell, geo.oy),
            end = Offset(geo.ox + i * geo.cell, geo.oy + 9 * geo.cell),
            strokeWidth = thin
        )
    }
    for (j in 0..9) {
        drawLine(
            color = line,
            start = Offset(geo.ox, geo.oy + j * geo.cell),
            end = Offset(geo.ox + 8 * geo.cell, geo.oy + j * geo.cell),
            strokeWidth = thin
        )
    }
    // 굵은 외곽
    drawRect(
        color = Color(0xFF4E331A),
        topLeft = Offset(geo.ox, geo.oy),
        size = Size(8 * geo.cell, 9 * geo.cell),
        style = Stroke(width = geo.cell * 0.075f)
    )
}

private fun DrawScope.drawPalaces(geo: Geo) {
    val color = Color(0xFF6B4A26)
    val width = geo.cell * 0.028f
    for (cy in intArrayOf(1, 8)) {
        val top = geo.oy + (cy - 1) * geo.cell
        val bottom = geo.oy + (cy + 1) * geo.cell
        val left = geo.ox + 3 * geo.cell
        val right = geo.ox + 5 * geo.cell
        drawLine(color, Offset(left, top), Offset(right, bottom), width)
        drawLine(color, Offset(right, top), Offset(left, bottom), width)
    }
}

private fun DrawScope.drawFlowerDots(geo: Geo) {
    val color = Color(0xFF5C3E1D).copy(alpha = 0.65f)
    val r = geo.cell * 0.07f
    for (x in intArrayOf(1, 7)) for (y in intArrayOf(2, 7)) {
        drawCircle(color, r, Offset(geo.ox + x * geo.cell, geo.oy + y * geo.cell))
    }
}

private fun DrawScope.drawLastMove(geo: Geo, m: Move?, flipped: Boolean) {
    if (m == null || m.isPass) return
    val gold = Ink.goldDeep
    val from = geo.point(m.fx, m.fy, flipped)
    val to = geo.point(m.tx, m.ty, flipped)
    drawCircle(gold.copy(alpha = 0.35f), geo.cell * 0.17f, from, style = Stroke(geo.cell * 0.035f))
    drawCircle(gold.copy(alpha = 0.55f), geo.cell * 0.24f, to, style = Stroke(geo.cell * 0.04f))
}

private fun DrawScope.drawHint(geo: Geo, m: Move, flipped: Boolean) {
    val from = geo.point(m.fx, m.fy, flipped)
    val to = geo.point(m.tx, m.ty, flipped)
    val color = Color(0xFF1F7A66).copy(alpha = 0.85f)
    val dash = PathEffect.dashPathEffect(floatArrayOf(geo.cell * 0.16f, geo.cell * 0.12f), 0f)
    drawLine(color, from, to, geo.cell * 0.055f, cap = StrokeCap.Round, pathEffect = dash)
    drawCircle(color.copy(alpha = 0.16f), geo.cell * 0.30f, to)
    drawCircle(color, geo.cell * 0.30f, to, style = Stroke(geo.cell * 0.045f))
}

private fun DrawScope.drawPieces(
    geo: Geo,
    board: Board,
    selected: Int?,
    flipped: Boolean,
    targets: Set<Int>
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    // 알 밑에 깔리는 합법수 표시
    for (i in targets) {
        val p = geo.point(Rules.xOf(i), Rules.yOf(i), flipped)
        if (board.at(Rules.xOf(i), Rules.yOf(i)) == null) {
            drawCircle(Ink.cho.copy(alpha = 0.42f), geo.cell * 0.13f, p)
        }
    }

    for (y in 0 until Board.HEIGHT) {
        for (x in 0 until Board.WIDTH) {
            val piece = board.at(x, y) ?: continue
            if (selected == Rules.index(x, y)) continue
            drawPiece(geo, piece, geo.point(x, y, flipped), geo.cell, paint)
        }
    }

    // 선택한 알은 맨 위에
    if (selected != null) {
        val x = Rules.xOf(selected)
        val y = Rules.yOf(selected)
        val piece = board.at(x, y)
        if (piece != null) drawPiece(geo, piece, geo.point(x, y, flipped), geo.cell, paint)
    }

    // 잡을 수 있는 알 위의 표시
    for (i in targets) {
        val x = Rules.xOf(i)
        val y = Rules.yOf(i)
        if (board.at(x, y) != null) {
            val p = geo.point(x, y, flipped)
            drawCircle(
                Ink.cho.copy(alpha = 0.75f),
                geo.cell * 0.50f,
                p,
                style = Stroke(geo.cell * 0.055f)
            )
        }
    }
}

private fun DrawScope.drawPiece(geo: Geo, piece: Piece, center: Offset, cell: Float, paint: Paint) {
    val scale = when (piece.kind) {
        Kind.GENERAL -> 1f
        Kind.CHARIOT, Kind.CANNON, Kind.HORSE, Kind.ELEPHANT -> 0.93f
        Kind.ADVISOR, Kind.SOLDIER -> 0.86f
    }
    val r = cell * 0.44f * scale
    val path = octagon(center, r)

    // 그림자
    drawPath(octagon(Offset(center.x, center.y + r * 0.10f), r * 1.01f), Color(0x33000000))
    drawPath(octagon(Offset(center.x, center.y + r * 0.16f), r * 0.98f), Color(0x1F000000))

    // 나무 알몸
    drawPath(
        path,
        Brush.linearGradient(
            colors = if (piece.side == Side.CHO) {
                listOf(Color(0xFFF8EACD), Color(0xFFEEDAB2), Color(0xFFDDBE8E))
            } else {
                listOf(Color(0xFFF7E4C6), Color(0xFFEDD3A9), Color(0xFFDCB889))
            },
            start = Offset(center.x - r, center.y - r),
            end = Offset(center.x + r, center.y + r)
        )
    )
    // 테두리와 안쪽 홈
    drawPath(path, Ink.woodEdge.copy(alpha = 0.95f), style = Stroke(width = r * 0.09f))
    drawPath(octagon(center, r * 0.80f), Color(0xFFB08A55).copy(alpha = 0.55f), style = Stroke(width = r * 0.035f))

    // 장군(궁)은 금빛 테
    if (piece.kind == Kind.GENERAL) {
        drawPath(octagon(center, r * 0.99f), Ink.gold.copy(alpha = 0.85f), style = Stroke(width = r * 0.05f))
    }

    // 한자
    val hanja = piece.kind.hanja(piece.side)
    paint.textSize = r * 1.12f
    val fm = paint.fontMetrics
    val baseline = center.y - (fm.ascent + fm.descent) / 2f

    paint.color = Color(0x66FFFFFF).toArgb()
    drawIntoCanvas { it.nativeCanvas.drawText(hanja, center.x, baseline + r * 0.05f, paint) }

    paint.color = if (piece.side == Side.CHO) Ink.cho.toArgb() else Ink.han.toArgb()
    drawIntoCanvas { it.nativeCanvas.drawText(hanja, center.x, baseline, paint) }
}

internal fun octagon(c: Offset, r: Float): Path {
    val k = 0.42f
    val path = Path()
    path.moveTo(c.x + r, c.y - r * k)
    path.lineTo(c.x + r, c.y + r * k)
    path.lineTo(c.x + r * k, c.y + r)
    path.lineTo(c.x - r * k, c.y + r)
    path.lineTo(c.x - r, c.y + r * k)
    path.lineTo(c.x - r, c.y - r * k)
    path.lineTo(c.x - r * k, c.y - r)
    path.lineTo(c.x + r * k, c.y - r)
    path.close()
    return path
}
