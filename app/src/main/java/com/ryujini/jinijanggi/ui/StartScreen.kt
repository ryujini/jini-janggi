package com.ryujini.jinijanggi.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Level
import com.ryujini.jinijanggi.game.Side

@Composable
fun StartScreen(game: GameController, onStart: () -> Unit) {
    var showInfo by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0B1310), Color(0xFF14231B), Color(0xFF0C1511))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 34.dp, bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PieceRow()
            Spacer(Modifier.height(14.dp))
            Text(
                text = "지니장기",
                style = androidx.compose.material3.MaterialTheme.typography.displaySmall,
                color = Ink.cream
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "한국 장기 · Fairy-Stockfish",
                color = Ink.muted,
                fontSize = 13.sp,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(26.dp))

            Section(title = "진영") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SideChip(Side.CHO, "초", "선공", game.mySide == Side.CHO) { game.selectSide(Side.CHO) }
                    SideChip(Side.HAN, "한", "후공 · 덤 1.5", game.mySide == Side.HAN) { game.selectSide(Side.HAN) }
                }
            }

            Section(title = "내 차림") {
                CharimRow(game.myCharim) { game.selectMyCharim(it) }
            }

            Section(title = "AI 차림") {
                CharimRow(game.aiCharim) { game.selectAiCharim(it) }
            }

            Section(title = "AI 급수") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(start = 2.dp, end = 2.dp)
                ) {
                    items(Level.ALL) { level ->
                        LevelChip(level, game.level == level) { game.selectLevel(level) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = levelCaption(game.level),
                    color = Ink.muted,
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Ink.gold,
                    contentColor = Color(0xFF211809)
                )
            ) {
                Text("대국 시작", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = { showInfo = true }) {
                Text("규칙 · 정보 · 라이선스", color = Ink.muted, fontSize = 13.sp)
            }
        }
    }

    if (showInfo) {
        InfoDialog(onClose = { showInfo = false })
    }
}

private fun levelCaption(level: Level): String {
    val strength = when {
        level.skill <= 2 -> "아주 쉽게"
        level.skill <= 6 -> "쉽게"
        level.skill <= 11 -> "보통"
        level.skill <= 15 -> "어렵게"
        else -> "아주 어렵게"
    }
    return "지금: ${level.label} · $strength · 생각 ${level.movetimeMs / 100 / 10.0}초"
}

@Composable
private fun PieceRow() {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        DecorPiece("楚", Side.CHO, 40.dp)
        DecorPiece("漢", Side.HAN, 40.dp)
        DecorPiece("車", Side.CHO, 34.dp)
        DecorPiece("包", Side.HAN, 34.dp)
        DecorPiece("馬", Side.CHO, 34.dp)
        DecorPiece("象", Side.HAN, 34.dp)
        DecorPiece("卒", Side.CHO, 30.dp)
        DecorPiece("兵", Side.HAN, 30.dp)
    }
}

@Composable
private fun DecorPiece(char: String, side: Side, size: androidx.compose.ui.unit.Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val r = this.size.minDimension * 0.46f
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val path = octagon(c, r)
        drawPath(
            path,
            Brush.linearGradient(
                listOf(Color(0xFFF7E7C8), Color(0xFFE6CBA0)),
                start = Offset(c.x - r, c.y - r),
                end = Offset(c.x + r, c.y + r)
            )
        )
        drawPath(path, Ink.woodEdge.copy(alpha = 0.85f), style = Stroke(width = r * 0.1f))
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = r * 1.15f
            color = (if (side == Side.CHO) Ink.cho else Ink.han).toArgb()
        }
        val fm = paint.fontMetrics
        drawIntoCanvas {
            it.nativeCanvas.drawText(char, c.x, c.y - (fm.ascent + fm.descent) / 2f, paint)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = Ink.gold,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.height(8.dp))
        content()
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun SideChip(side: Side, title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = Modifier
            .width(150.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = if (selected) Ink.card else Ink.nightSoft.copy(alpha = 0.6f),
        border = androidx.compose.foundation.BorderStroke(
            if (selected) 1.6.dp else 1.dp,
            if (selected) Ink.gold else Ink.cardLine
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = if (side == Side.CHO) Color(0xFF63B9A0) else Color(0xFFE08A87)
                )
                Spacer(Modifier.width(8.dp))
                Text(sub, color = Ink.muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun CharimRow(selected: Charim, onPick: (Charim) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (c in Charim.values()) {
            val isSel = c == selected
            val shape = RoundedCornerShape(12.dp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(if (isSel) Ink.card else Ink.nightSoft.copy(alpha = 0.55f))
                    .border(if (isSel) 1.6.dp else 1.dp, if (isSel) Ink.gold else Ink.cardLine, shape)
                    .clickable { onPick(c) }
                    .padding(vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CharimDiagram(c)
                Spacer(Modifier.height(6.dp))
                Text(
                    c.label,
                    fontSize = 11.sp,
                    color = if (isSel) Ink.cream else Ink.muted,
                    maxLines = 1
                )
                Text(
                    c.note,
                    fontSize = 9.sp,
                    color = if (isSel) Ink.gold else Ink.muted.copy(alpha = 0.7f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CharimDiagram(c: Charim) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (x in intArrayOf(1, 2, 6, 7)) {
            val kind = c.at(x) ?: Kind.HORSE
            val isElephant = kind == Kind.ELEPHANT
            Box(
                modifier = Modifier
                    .size(15.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (isElephant) Color(0xFF3C5E4A) else Color(0xFF5A4A2A)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (isElephant) "象" else "馬",
                    fontSize = 8.sp,
                    color = Color(0xFFF0E2C4),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun LevelChip(level: Level, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) Ink.gold else Ink.nightSoft.copy(alpha = 0.6f))
            .border(1.dp, if (selected) Ink.gold else Ink.cardLine, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp)
    ) {
        Text(
            level.grade,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Color(0xFF211809) else Ink.cream
        )
    }
}
