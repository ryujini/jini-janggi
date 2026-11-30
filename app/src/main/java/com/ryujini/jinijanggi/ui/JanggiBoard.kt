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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.BoardView
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Move
import com.ryujini.jinijanggi.game.Piece
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/** 대국 화면에서 지금 움직이고 있는 알. */
data class MoveAnimationUi(
    val move: Move,
    val piece: Piece,
    val captured: Piece?,
    val progress: Float
)

/**
 * 나무 장기판과 팔각 장기알을 직접 그립니다.
 * - 테마 3종(판·알)을 골라 그 자리에서 바꿀 수 있습니다.
 * - 사용자가 고른 진영은 항상 화면 아래쪽에 옵니다.
 * - 알은 옆면 두께·바닥 그림자·윗면 하이라이트로 도톰한 나무 알처럼 그립니다.
 */
@Composable
fun JanggiBoardView(
    board: Board,
    selected: Int?,
    targets: List<Move>,
    lastMove: Move?,
    hint: Move?,
    checkSide: Side?,
    userSide: Side,
    boardStyle: BoardStyle = BoardStyle.PRESSED_WOOD,
    pieceStyle: PieceStyle = PieceStyle.IVORY_3D,
    anim: MoveAnimationUi? = null,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val pulse by rememberInfiniteTransition(label = "check").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(780), RepeatMode.Reverse),
        label = "pulse"
    )

    // 참고 사진과 같은 원목 텍스처와 팔각 알 스프라이트(없으면 예전처럼 직접 그립니다).
    val res = LocalContext.current.resources
    val sprites = remember(res) { PieceSprites.get(res) }
    val wood = remember(res) { WoodTexture.get(res) }

    val targetIndexes = targets.map { Rules.index(it.tx, it.ty) }.toSet()
    val checkIndex = checkSide?.let { board.kingSquare(it) } ?: -1
    val onDark = boardStyle.face[1].luminance() < 0.42f
    // 이동 가능한 빈 칸은 붉은 [ ] 모서리 브래킷, 잡을 수 있는 알은 붉은 링.
    val targetColor = if (onDark) Color(0xFFFF6B5E) else Color(0xFFC4241C)
    val pickColor = targetColor

    Canvas(
        modifier = modifier.pointerInput(userSide, board) {
            detectTapGestures { point ->
                val geo = Geo(size.width.toFloat(), size.height.toFloat())
                val hit = geo.hit(point, userSide)
                if (hit >= 0) onTap(hit)
            }
        }
    ) {
        val geo = Geo(size.width, size.height)
        drawBoardWood(geo, boardStyle, wood)
        drawGrid(geo, boardStyle)
        drawPalaces(geo, boardStyle)
        drawFlowerDots(geo, boardStyle)
        drawLastMoveUnder(geo, boardStyle, lastMove, userSide)
        if (hint != null && !hint.isPass) drawHint(geo, hint, userSide)

        // 선택한 알의 발광 — 사진처럼 알 둘레로 파란 빛이 번지게
        if (selected != null) {
            val c = geo.point(Rules.xOf(selected), Rules.yOf(selected), userSide)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF3D7BFF).copy(alpha = 0.50f),
                        Color(0xFF3D7BFF).copy(alpha = 0.22f),
                        Color(0x00000000)
                    ),
                    center = c,
                    radius = geo.cell * 1.02f
                ),
                radius = geo.cell * 1.02f,
                center = c
            )
            if (!boardStyle.photo) {
                drawCircle(Ink.gold.copy(alpha = 0.85f), geo.cell * 0.545f, c, style = Stroke(geo.cell * 0.05f))
                drawCircle(Color(0xFF8FB6FF).copy(alpha = 0.55f), geo.cell * 0.60f, c, style = Stroke(geo.cell * 0.022f))
            }
        }

        val animTo = anim?.let { Rules.index(it.move.tx, it.move.ty) } ?: -1
        val animating = anim != null && anim.progress < 1f

        drawPieces(
            geo = geo,
            board = board,
            selected = selected,
            userSide = userSide,
            targets = targetIndexes,
            pieceStyle = pieceStyle,
            sprites = sprites,
            pickColor = pickColor,
            skipIndex = if (animating) animTo else -1
        )

        // 미끄러져 가는 알
        if (animating && anim != null) {
            val t = easeInOut(anim.progress)
            val from = geo.point(anim.move.fx, anim.move.fy, userSide)
            val to = geo.point(anim.move.tx, anim.move.ty, userSide)
            val pos = Offset(
                from.x + (to.x - from.x) * t,
                from.y + (to.y - from.y) * t - kotlin.math.sin(Math.PI * t).toFloat() * geo.cell * 0.13f
            )
            if (anim.captured != null) {
                drawPiece(geo, anim.captured, to, geo.cell, pieceStyle, sprites, alpha = (1f - t) * 0.7f)
            }
            drawPiece(geo, anim.piece, pos, geo.cell, pieceStyle, sprites)
        }

        // 직전 수 — 마지막으로 둔 알 둘레에 굵은 검은 팔각 테두리
        drawLastMoveOver(geo, board, boardStyle, lastMove, userSide)

        // 장군 표시
        if (checkIndex >= 0) {
            val c = geo.point(Rules.xOf(checkIndex), Rules.yOf(checkIndex), userSide)
            val r = geo.cell * (0.52f + 0.06f * pulse)
            drawCircle(
                Color(0xFFE24A45).copy(alpha = 0.22f + 0.45f * pulse),
                r,
                c,
                style = Stroke(width = geo.cell * 0.055f)
            )
        }
    }
}

private fun easeInOut(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/* ---------------- 판 그리기 ---------------- */

private class Geo(val w: Float, val h: Float) {
    /** 판 바깥 원목 여백 — 알이 잘리지 않을 만큼만 아주 얇게 남깁니다. */
    val frame = min(w, h) * 0.010f
    val face = Rect(frame, frame, w - frame, h - frame)

    /**
     * 한 칸 크기.
     * 가장자리 알은 교차점에서 반 칸(0.5) 바깥까지 차지하므로
     * 가로 8칸 + 양옆 반 칸 = 9칸, 세로 9칸 + 위아래 반 칸 = 10칸으로 계산해
     * 판과 알이 화면에 최대한 꽉 차면서도 잘리지 않게 합니다.
     */
    val cell = min((w - 2f * frame) / 9f, (h - 2f * frame) / 10f)
    val ox = (w - 8f * cell) / 2f
    val oy = (h - 9f * cell) / 2f

    fun point(x: Int, y: Int, userSide: Side): Offset {
        val sx = BoardView.screenCol(x, userSide)
        val sy = BoardView.screenRow(y, userSide)
        return Offset(ox + sx * cell, oy + sy * cell)
    }

    /** 화면 좌표를 판 번호(0..89)로. 가까운 교차점에서 너무 멀면 -1. */
    fun hit(p: Offset, userSide: Side): Int {
        val col = ((p.x - ox) / cell).roundToInt()
        val row = ((p.y - oy) / cell).roundToInt()
        if (col !in 0..8 || row !in 0..9) return -1
        val cx = ox + col * cell
        val cy = oy + row * cell
        if (abs(p.x - cx) > cell * 0.62f || abs(p.y - cy) > cell * 0.62f) return -1
        val x = BoardView.boardCol(col, userSide)
        val y = BoardView.boardRow(row, userSide)
        return Rules.index(x, y)
    }
}

private fun DrawScope.drawBoardWood(geo: Geo, style: BoardStyle, wood: ImageBitmap?) {
    if (style.photo && wood != null) {
        // 사진과 같은 원목 텍스처 한 장을 판 전체에 깝니다(격자는 그 위에 그립니다).
        val radius = CornerRadius(geo.frame * 0.9f)
        val outline = Path().apply {
            addRoundRect(RoundRect(0f, 0f, geo.w, geo.h, radius, radius))
        }
        clipPath(outline) {
            drawImage(
                image = wood,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(wood.width, wood.height),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(geo.w.roundToInt(), geo.h.roundToInt()),
                filterQuality = FilterQuality.High
            )
        }
        drawPath(
            outline,
            style.frameEdge.copy(alpha = 0.85f),
            style = Stroke(width = 2.2f)
        )
        return
    }

    // 바깥 원목 테
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = style.frame,
            start = Offset(0f, 0f),
            end = Offset(geo.w, geo.h)
        ),
        cornerRadius = CornerRadius(geo.frame * 0.9f)
    )
    drawRoundRect(
        color = style.frameEdge.copy(alpha = 0.6f),
        topLeft = Offset(1.2f, 1.2f),
        size = Size(geo.w - 2.4f, geo.h - 2.4f),
        cornerRadius = CornerRadius(geo.frame * 0.9f),
        style = Stroke(width = 1.4f)
    )
    // 판면
    drawRoundRect(
        brush = Brush.verticalGradient(colors = style.face),
        topLeft = geo.face.topLeft,
        size = geo.face.size,
        cornerRadius = CornerRadius(geo.frame * 0.35f)
    )
    // 나뭇결
    clipRect(geo.face.left, geo.face.top, geo.face.right, geo.face.bottom) {
        val rnd = Random(20261129)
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
                color = (if (isLight) style.grainLight else style.grainDark)
                    .copy(alpha = 0.03f + rnd.nextFloat() * 0.05f),
                style = Stroke(width = geo.cell * (0.02f + rnd.nextFloat() * 0.03f), cap = StrokeCap.Round)
            )
        }
        // 가장자리 어둡게(비네팅)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color(0x224A2C10)),
                center = Offset(geo.w / 2f, geo.h / 2f),
                radius = geo.w * 0.72f
            ),
            topLeft = geo.face.topLeft,
            size = geo.face.size
        )
    }
    // 판면 테두리
    drawRoundRect(
        color = style.border.copy(alpha = 0.55f),
        topLeft = geo.face.topLeft,
        size = geo.face.size,
        cornerRadius = CornerRadius(geo.frame * 0.35f),
        style = Stroke(width = 1.6f)
    )
}

private fun DrawScope.drawGrid(geo: Geo, style: BoardStyle) {
    val line = style.line
    val thin = geo.cell * (if (style.photo) 0.017f else 0.028f)
    val alpha = if (style.photo) 0.92f else 0.8f
    for (i in 0..8) {
        drawLine(
            color = line.copy(alpha = alpha),
            start = Offset(geo.ox + i * geo.cell, geo.oy),
            end = Offset(geo.ox + i * geo.cell, geo.oy + 9 * geo.cell),
            strokeWidth = thin
        )
    }
    for (j in 0..9) {
        drawLine(
            color = line.copy(alpha = alpha),
            start = Offset(geo.ox, geo.oy + j * geo.cell),
            end = Offset(geo.ox + 8 * geo.cell, geo.oy + j * geo.cell),
            strokeWidth = thin
        )
    }
    // 굵은 외곽 — 사진 속 판은 격자선 굵기가 모두 같습니다.
    if (!style.photo) {
        drawRect(
            color = style.heavyLine.copy(alpha = 0.9f),
            topLeft = Offset(geo.ox, geo.oy),
            size = Size(8 * geo.cell, 9 * geo.cell),
            style = Stroke(width = geo.cell * 0.075f)
        )
    }
}

private fun DrawScope.drawPalaces(geo: Geo, style: BoardStyle) {
    val color = style.line.copy(alpha = if (style.photo) 0.92f else 0.8f)
    val width = geo.cell * (if (style.photo) 0.017f else 0.028f)
    for (cy in intArrayOf(1, 8)) {
        val top = geo.oy + (cy - 1) * geo.cell
        val bottom = geo.oy + (cy + 1) * geo.cell
        val left = geo.ox + 3 * geo.cell
        val right = geo.ox + 5 * geo.cell
        drawLine(color, Offset(left, top), Offset(right, bottom), width)
        drawLine(color, Offset(right, top), Offset(left, bottom), width)
    }
}

private fun DrawScope.drawFlowerDots(geo: Geo, style: BoardStyle) {
    if (style.photo) {
        // 사진처럼 화점은 동그라미가 아니라 작은 × 표시입니다(졸·병 줄 양 끝).
        val color = style.dot.copy(alpha = 0.9f)
        val w = geo.cell * 0.017f
        val arm = geo.cell * 0.085f
        for (x in intArrayOf(0, 8)) for (y in intArrayOf(3, 6)) {
            val c = Offset(geo.ox + x * geo.cell, geo.oy + y * geo.cell)
            drawLine(color, Offset(c.x - arm, c.y - arm), Offset(c.x + arm, c.y + arm), w, cap = StrokeCap.Round)
            drawLine(color, Offset(c.x - arm, c.y + arm), Offset(c.x + arm, c.y - arm), w, cap = StrokeCap.Round)
        }
        return
    }
    val color = style.dot.copy(alpha = 0.7f)
    val r = geo.cell * 0.07f
    for (x in intArrayOf(1, 7)) for (y in intArrayOf(2, 7)) {
        drawCircle(color, r, Offset(geo.ox + x * geo.cell, geo.oy + y * geo.cell))
    }
}

/* ---------------- 직전 수 표시 ---------------- */

private val lastGold = Color(0xFFFFC95E)

private fun DrawScope.drawLastMoveUnder(geo: Geo, style: BoardStyle, m: Move?, userSide: Side) {
    if (m == null || m.isPass) return
    val from = geo.point(m.fx, m.fy, userSide)
    val to = geo.point(m.tx, m.ty, userSide)
    if (style.photo) {
        // 사진 모양 판에서는 알 밑의 금빛 빛무리를 걷어 내고 검은 테를 알 위에 그립니다.
        drawCircle(Color(0xFF111111).copy(alpha = 0.10f), geo.cell * 0.50f, to)
        return
    }
    // 출발지: 은은한 원판 + 점
    drawCircle(lastGold.copy(alpha = 0.22f), geo.cell * 0.42f, from)
    // 도착지: 알 밑에서 새어 나오는 빛
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(lastGold.copy(alpha = 0.55f), lastGold.copy(alpha = 0.0f)),
            center = to,
            radius = geo.cell * 0.72f
        ),
        radius = geo.cell * 0.72f,
        center = to
    )
}

/**
 * 직전 수 표시.
 * 알 밝은 판(기본)에서는 마지막으로 둔 알 둘레를 선명하고 굵은 검은 팔각 테두리로 감싸
 * 한눈에 띄게 하고, 알이 어두운 판에서는 같은 테를 흰빛으로 그립니다.
 */
private fun DrawScope.drawLastMoveOver(geo: Geo, board: Board, style: BoardStyle, m: Move?, userSide: Side) {
    if (m == null || m.isPass) return
    val from = geo.point(m.fx, m.fy, userSide)
    val to = geo.point(m.tx, m.ty, userSide)

    val darkBoard = style.face.firstOrNull()?.luminance()?.let { it < 0.45f } ?: false
    val ink = if (darkBoard) Color(0xFFF4F6F8) else Color(0xFF111111)

    if (style.photo) {
        val pieceAt = board.at(m.tx, m.ty)
        val scale = pieceAt?.let { pieceScale(it.kind) } ?: 0.9f
        val r = geo.cell * 0.5f * scale
        // 굵은 팔각 테 — 알 가장자리 바로 바깥을 감셉니다.
        drawPath(
            octagon(to, r * 1.06f),
            ink.copy(alpha = 0.96f),
            style = Stroke(width = geo.cell * 0.055f)
        )
        // 안쪽에 한 줄 더 었어 밝은 알 위에서도 또렷하게
        drawPath(
            octagon(to, r * 1.16f),
            ink.copy(alpha = 0.30f),
            style = Stroke(width = geo.cell * 0.012f)
        )
        // 출발지 — 작은 검은 링과 점
        drawCircle(ink.copy(alpha = 0.55f), geo.cell * 0.20f, from, style = Stroke(geo.cell * 0.028f))
        drawCircle(ink.copy(alpha = 0.55f), geo.cell * 0.058f, from)
        return
    }

    // 출발지: 굵은 링 + 가운데 점 (빈 칸이라도 한눈에 보이게)
    drawCircle(lastGold.copy(alpha = 0.95f), geo.cell * 0.19f, from, style = Stroke(geo.cell * 0.055f))
    drawCircle(lastGold, geo.cell * 0.07f, from)
    drawCircle(Color(0xFFF3E0B5).copy(alpha = 0.9f), geo.cell * 0.19f, from, style = Stroke(geo.cell * 0.018f))

    // 도착지: 이중 링 + 네 모서리 표시
    drawCircle(lastGold.copy(alpha = 0.95f), geo.cell * 0.50f, to, style = Stroke(geo.cell * 0.065f))
    drawCircle(Color(0xFFFFF3D6).copy(alpha = 0.85f), geo.cell * 0.44f, to, style = Stroke(geo.cell * 0.018f))

    val d = geo.cell * 0.63f
    val arm = geo.cell * 0.16f
    val w = geo.cell * 0.05f
    for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
        val cx = to.x + sx * d
        val cy = to.y + sy * d
        drawLine(
            lastGold.copy(alpha = 0.9f),
            Offset(cx - sx * arm, cy),
            Offset(cx, cy),
            w,
            cap = StrokeCap.Round
        )
        drawLine(
            lastGold.copy(alpha = 0.9f),
            Offset(cx, cy),
            Offset(cx, cy - sy * arm),
            w,
            cap = StrokeCap.Round
        )
    }
}

/** 이동 가능한 빈 칸에 붉은 [ ] 모서리 브래킷을 그립니다. */
private fun DrawScope.drawTargetBrackets(c: Offset, cell: Float, color: Color) {
    val d = cell * 0.40f
    val arm = cell * 0.19f
    val w = cell * 0.052f
    for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
        val cx = c.x + sx * d
        val cy = c.y + sy * d
        drawLine(
            color.copy(alpha = 0.95f),
            Offset(cx - sx * arm, cy),
            Offset(cx, cy),
            w,
            cap = StrokeCap.Round
        )
        drawLine(
            color.copy(alpha = 0.95f),
            Offset(cx, cy),
            Offset(cx, cy - sy * arm),
            w,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawHint(geo: Geo, m: Move, userSide: Side) {
    val from = geo.point(m.fx, m.fy, userSide)
    val to = geo.point(m.tx, m.ty, userSide)
    val color = Color(0xFF22A98A)
    val dash = PathEffect.dashPathEffect(floatArrayOf(geo.cell * 0.16f, geo.cell * 0.12f), 0f)
    drawLine(color, from, to, geo.cell * 0.055f, cap = StrokeCap.Round, pathEffect = dash)
    drawCircle(color.copy(alpha = 0.18f), geo.cell * 0.32f, to)
    drawCircle(color, geo.cell * 0.32f, to, style = Stroke(geo.cell * 0.05f))
    drawCircle(color.copy(alpha = 0.85f), geo.cell * 0.09f, from)
}

/* ---------------- 알 그리기 ---------------- */

/**
 * 칸 너비에 대한 알 지름 비율 — 참고 사진처럼 판을 꽉 채우게 크게 잡았습니다.
 * 궁은 칸의 96%, 차·포·마·상은 90%, 사·졸/병은 68%.
 */
private fun pieceScale(kind: Kind): Float = when (kind) {
    Kind.GENERAL -> 0.96f
    Kind.CHARIOT, Kind.CANNON, Kind.HORSE, Kind.ELEPHANT -> 0.90f
    Kind.ADVISOR, Kind.SOLDIER -> 0.68f
}

private fun DrawScope.drawPieces(
    geo: Geo,
    board: Board,
    selected: Int?,
    userSide: Side,
    targets: Set<Int>,
    pieceStyle: PieceStyle,
    sprites: PieceSprites?,
    pickColor: Color,
    skipIndex: Int
) {
    // 알 밑에 깔리는 합법수 표시
    for (i in targets) {
        val x = Rules.xOf(i)
        val y = Rules.yOf(i)
        val p = geo.point(x, y, userSide)
        if (board.at(x, y) == null) {
            drawTargetBrackets(p, geo.cell, pickColor)
        }
    }

    for (y in 0 until Board.HEIGHT) {
        for (x in 0 until Board.WIDTH) {
            val piece = board.at(x, y) ?: continue
            val idx = Rules.index(x, y)
            if (selected == idx || idx == skipIndex) continue
            drawPiece(geo, piece, geo.point(x, y, userSide), geo.cell, pieceStyle, sprites)
        }
    }

    // 선택한 알은 맨 위에
    if (selected != null) {
        val x = Rules.xOf(selected)
        val y = Rules.yOf(selected)
        val piece = board.at(x, y)
        if (piece != null) {
            val c = geo.point(x, y, userSide)
            drawPiece(geo, piece, c, geo.cell, pieceStyle, sprites)
            // 알 몸통에 가렸던 파란 발광이 알 둘레로 보이게 한 겹 더 그립니다.
            val r = geo.cell * 0.5f * pieceScale(piece.kind)
            drawCircle(
                Color(0xFF3D7BFF).copy(alpha = 0.34f),
                r * 1.32f,
                c,
                style = Stroke(geo.cell * 0.12f)
            )
            drawCircle(
                Color(0xFF4D8BFF).copy(alpha = 0.80f),
                r * 1.06f,
                c,
                style = Stroke(geo.cell * 0.032f)
            )
        }
    }

    // 잡을 수 있는 알 위의 표시
    for (i in targets) {
        val x = Rules.xOf(i)
        val y = Rules.yOf(i)
        if (board.at(x, y) != null) {
            val p = geo.point(x, y, userSide)
            drawCircle(pickColor.copy(alpha = 0.90f), geo.cell * 0.55f, p, style = Stroke(geo.cell * 0.055f))
            drawCircle(Color.White.copy(alpha = 0.35f), geo.cell * 0.49f, p, style = Stroke(geo.cell * 0.016f))
        }
    }
}

private val piecePaint by lazy {
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
}

private fun DrawScope.drawPiece(
    geo: Geo,
    piece: Piece,
    center: Offset,
    cell: Float,
    style: PieceStyle,
    sprites: PieceSprites? = null,
    alpha: Float = 1f
) {
    val a = alpha.coerceIn(0f, 1f)
    if (a <= 0.01f) return

    // 참고 사진과 같은 팔각 알 스프라이트가 있으면 그것을 그립니다.
    val sprite = if (style.photo) sprites?.of(piece.side, piece.kind) else null
    if (sprite != null) {
        val diameter = cell * pieceScale(piece.kind)
        val box = diameter / PieceSprites.SPRITE_PIECE_FRACTION
        val left = center.x - box / 2f
        val top = center.y - box / 2f
        drawImage(
            image = sprite,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(sprite.width, sprite.height),
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(box.roundToInt(), box.roundToInt()),
            alpha = a,
            filterQuality = FilterQuality.High
        )
        return
    }

    val r = cell * 0.5f * pieceScale(piece.kind) * 0.98f
    val thick = r * 0.20f

    // 1) 바닥 그림자 — 도톰한 알이 판에 닿는 부분
    val sy = center.y + thick * 1.05f
    drawOval(
        color = Color.Black.copy(alpha = 0.20f * a),
        topLeft = Offset(center.x - r * 1.10f, sy - r * 0.34f),
        size = Size(r * 2.20f, r * 0.92f)
    )
    drawOval(
        color = Color.Black.copy(alpha = 0.26f * a),
        topLeft = Offset(center.x - r * 0.90f, sy - r * 0.24f),
        size = Size(r * 1.80f, r * 0.68f)
    )

    // 2) 옆면(두께) — 아래로 내려 그린 어두운 나무 단면
    drawPath(
        octagon(Offset(center.x, center.y + thick), r * 0.998f),
        Brush.verticalGradient(
            colors = listOf(
                style.wall[0].copy(alpha = a),
                style.wall[1].copy(alpha = a)
            ),
            startY = center.y - r + thick,
            endY = center.y + r + thick
        )
    )
    // 옆면 아래 어두운 테
    drawPath(
        octagon(Offset(center.x, center.y + thick), r * 0.99f),
        style.edge.copy(alpha = 0.55f * a),
        style = Stroke(width = r * 0.03f)
    )

    // 3) 윗면 — 빛이 왼쪽 위에서 드는 나무 알
    drawPath(
        octagon(center, r),
        Brush.radialGradient(
            colors = style.face.map { it.copy(alpha = a) },
            center = Offset(center.x - r * 0.34f, center.y - r * 0.40f),
            radius = r * 1.85f
        )
    )

    // 4) 테두리 — 두꺼운 회색 입체 테(옆면이 도드라지게)
    drawPath(octagon(center, r * 0.985f), style.edge.copy(alpha = 0.95f * a), style = Stroke(width = r * 0.115f))
    // 테 안쪽의 밝은 사면(빛 받는 윗면 → 회색 테로 이어지는 단면)
    drawPath(octagon(center, r * 0.905f), Color.White.copy(alpha = 0.30f * a), style = Stroke(width = r * 0.045f))
    drawPath(octagon(center, r * 0.83f), style.innerRing.copy(alpha = 0.55f * a), style = Stroke(width = r * 0.022f))

    // 5) 윗면 하이라이트(왼쪽 위)와 그늘(오른쪽 아래)
    drawArc(
        color = Color.White.copy(alpha = 0.32f * a),
        startAngle = 196f,
        sweepAngle = 96f,
        useCenter = false,
        topLeft = Offset(center.x - r * 0.86f, center.y - r * 0.86f),
        size = Size(r * 1.72f, r * 1.72f),
        style = Stroke(width = r * 0.05f, cap = StrokeCap.Round)
    )
    drawArc(
        color = Color.Black.copy(alpha = 0.18f * a),
        startAngle = 20f,
        sweepAngle = 80f,
        useCenter = false,
        topLeft = Offset(center.x - r * 0.90f, center.y - r * 0.90f),
        size = Size(r * 1.80f, r * 1.80f),
        style = Stroke(width = r * 0.045f)
    )

    // 6) 궁은 금빛 테를 한 겹 더
    if (piece.kind == Kind.GENERAL) {
        drawPath(octagon(center, r * 0.995f), Ink.gold.copy(alpha = 0.8f * a), style = Stroke(width = r * 0.055f))
    }

    // 7) 한자 — 음각처럼 아래에 그림자, 위에 글자
    val hanja = piece.kind.hanja(piece.side)
    val paint = piecePaint
    paint.textSize = r * 1.10f
    val fm = paint.fontMetrics
    val baseline = center.y - (fm.ascent + fm.descent) / 2f

    paint.color = Color.Black.copy(alpha = 0.35f * a).toArgb()
    drawIntoCanvas {
        it.nativeCanvas.drawText(hanja, center.x + r * 0.018f, baseline + r * 0.030f, paint)
    }
    paint.color = Color.White.copy(alpha = 0.14f * a).toArgb()
    drawIntoCanvas {
        it.nativeCanvas.drawText(hanja, center.x - r * 0.012f, baseline - r * 0.020f, paint)
    }
    paint.color = (if (piece.side == Side.CHO) style.choText else style.hanText)
        .copy(alpha = a).toArgb()
    drawIntoCanvas {
        it.nativeCanvas.drawText(hanja, center.x, baseline, paint)
    }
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

/**
 * 잡은 기물을 알 아이콘으로 보여 주는 칸.
 * (대국 화면 위·아래쪽에 잡힌 순서대로 쌓입니다. 알을 크게 그리고, 많으면 다음 줄로 넘깁니다.)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CapturedRow(
    kinds: List<Kind>,
    side: Side,
    pieceStyle: PieceStyle,
    tokenSize: Dp = 30.dp,
    maxVisible: Int = 24,
    maxPerRow: Int = 12,
    modifier: Modifier = Modifier
) {
    if (kinds.isEmpty()) return
    val shown = kinds.take(maxVisible)
    val rest = kinds.size - shown.size
    FlowRow(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(1.dp),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
        maxItemsInEachRow = maxPerRow
    ) {
        shown.forEach { kind ->
            PieceToken(side = side, kind = kind, pieceStyle = pieceStyle, tokenSize = tokenSize)
        }
        if (rest > 0) {
            Text("+$rest", color = Ink.muted, fontSize = 12.sp)
        }
    }
}

/** 장기알 하나를 작게 그린 아이콘(잡은 알 표시·테마 미리보기). */
@Composable
fun PieceToken(
    side: Side,
    kind: Kind,
    pieceStyle: PieceStyle,
    tokenSize: Dp = 24.dp
) {
    val res = LocalContext.current.resources
    val sprites = remember(res) { PieceSprites.get(res) }
    Canvas(modifier = Modifier.size(tokenSize)) {
        // 알 지름이 이 작은 칸의 86% 가 되도록 맞춥니다(테두리·그림자 여백 확보).
        val cell = size.width * 0.86f / pieceScale(kind)
        drawPiece(
            geo = Geo(size.width, size.height),
            piece = Piece(side, kind),
            center = Offset(size.width / 2f, size.height / 2f - size.height * 0.04f),
            cell = cell,
            style = pieceStyle,
            sprites = sprites
        )
    }
}
