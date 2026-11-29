package com.ryujini.jinijanggi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Level
import com.ryujini.jinijanggi.game.Side

@Composable
fun StartScreen(
    game: GameController,
    onStart: () -> Unit,
    onResume: () -> Unit
) {
    var showInfo by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0B1310), Color(0xFF14231B), Color(0xFF0C1511))
                )
            )
    ) {
        // 작은 폰(높이 640dp 미만)에서는 장식 줄을 접어 '대국 시작'까지 한 화면에 넣습니다.
        val compact = maxHeight < 640.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = if (compact) 6.dp else 10.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!compact) {
                PieceRow()
                Spacer(Modifier.height(4.dp))
            }
            Text(
                text = "지니장기",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 26.sp else 30.sp,
                letterSpacing = 2.sp,
                color = Ink.cream
            )
            Text(
                text = "한국 장기 · Fairy-Stockfish",
                color = Ink.muted,
                fontSize = 11.sp,
                letterSpacing = 0.6.sp
            )
            Spacer(Modifier.height(10.dp))

            Section("진영") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SideChip(Side.CHO, "초", "선공", game.mySide == Side.CHO, Modifier.weight(1f)) {
                        game.selectSide(Side.CHO)
                    }
                    SideChip(Side.HAN, "한", "후공 · 덤 1.5", game.mySide == Side.HAN, Modifier.weight(1f)) {
                        game.selectSide(Side.HAN)
                    }
                }
            }

            Section("내 차림") {
                CharimGrid(game.myCharim) { game.selectMyCharim(it) }
            }

            Section("AI 차림") {
                CharimGrid(game.aiCharim) { game.selectAiCharim(it) }
            }

            Section("AI 급수") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 1.dp)
                ) {
                    items(Level.ALL) { level ->
                        LevelChip(level, game.level == level) { game.selectLevel(level) }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = levelCaption(game.level),
                    color = Ink.muted,
                    fontSize = 11.sp
                )
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Ink.gold,
                    contentColor = Color(0xFF211809)
                )
            ) {
                Text("대국 시작", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }

            if (game.hasSaved) {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.4.dp, Ink.gold.copy(alpha = 0.75f)),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("이어하기", color = Ink.gold, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { showInfo = true },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("규칙 · 정보", color = Ink.muted, fontSize = 12.sp)
                }
                Text("·", color = Ink.muted.copy(alpha = 0.6f), fontSize = 12.sp)
                TextButton(
                    onClick = { showSettings = true },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("보기 설정", color = Ink.muted, fontSize = 12.sp)
                }
            }
        }
    }

    if (showInfo) {
        InfoDialog(onClose = { showInfo = false })
    }

    if (showSettings) {
        SettingsDialog(
            game = game,
            onClose = { showSettings = false },
            onOpenInfo = {
                showSettings = false
                showInfo = true
            }
        )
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
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        DecorPiece("楚", Side.CHO, 30.dp)
        DecorPiece("漢", Side.HAN, 30.dp)
        DecorPiece("車", Side.CHO, 26.dp)
        DecorPiece("包", Side.HAN, 26.dp)
        DecorPiece("馬", Side.CHO, 26.dp)
        DecorPiece("象", Side.HAN, 26.dp)
        DecorPiece("卒", Side.CHO, 23.dp)
        DecorPiece("兵", Side.HAN, 23.dp)
    }
}

@Composable
private fun DecorPiece(char: String, side: Side, size: Dp) {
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
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp
        )
        Spacer(Modifier.height(4.dp))
        content()
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun SideChip(
    side: Side,
    title: String,
    sub: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = if (selected) Ink.card else Ink.nightSoft.copy(alpha = 0.6f),
        border = BorderStroke(
            if (selected) 1.6.dp else 1.dp,
            if (selected) Ink.gold else Ink.cardLine
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                title,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = if (side == Side.CHO) Color(0xFF63B9A0) else Color(0xFFE08A87)
            )
            Spacer(Modifier.width(6.dp))
            Text(sub, color = Ink.muted, fontSize = 10.sp, maxLines = 1)
        }
    }
}

/** 차림 4가지 — 두 개씩 두 줄. 알 모양 아이콘을 크게 그려 마·상 배치가 한눈에 보이게. */
@Composable
private fun CharimGrid(selected: Charim, onPick: (Charim) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Charim.values().toList().chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { c ->
                    CharimCard(c, c == selected, Modifier.weight(1f)) { onPick(c) }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CharimCard(
    c: Charim,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(11.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) Ink.card else Ink.nightSoft.copy(alpha = 0.55f))
            .border(if (selected) 1.6.dp else 1.dp, if (selected) Ink.gold else Ink.cardLine, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (x in intArrayOf(1, 2, 6, 7)) {
                val kind = c.at(x) ?: Kind.HORSE
                CharimToken(kind, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            c.label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Ink.cream else Ink.muted,
            maxLines = 1
        )
        Text(
            c.note,
            fontSize = 9.sp,
            color = if (selected) Ink.gold else Ink.muted.copy(alpha = 0.7f),
            maxLines = 1
        )
    }
}

@Composable
private fun CharimToken(kind: Kind, modifier: Modifier = Modifier) {
    val isElephant = kind == Kind.ELEPHANT
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(5.dp))
            .background(if (isElephant) Color(0xFF3F6B53) else Color(0xFF6B4A2A))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(5.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (isElephant) "象" else "馬",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFFBF0D8),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun LevelChip(level: Level, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) Ink.gold else Ink.nightSoft.copy(alpha = 0.6f))
            .border(1.dp, if (selected) Ink.gold else Ink.cardLine, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    ) {
        Text(
            level.grade,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Color(0xFF211809) else Ink.cream
        )
    }
}
