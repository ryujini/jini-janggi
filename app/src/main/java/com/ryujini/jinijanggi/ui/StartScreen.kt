package com.ryujini.jinijanggi.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Level
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.TimeControl

/**
 * 홈(초기) 화면.
 *
 * - 어두운 원목·에메랄드 빛 번짐 위에 반투명 유리 카드(글래스모피즘)로 구성했습니다.
 * - 위쪽 설정 영역만 스크롤되고, **'대국 시작'은 화면 맨 아래 고정 바**에 있어
 *   어떤 화면 크기·글꼴 배율에서도 잘리지 않습니다.
 */
@Composable
fun StartScreen(
    game: GameController,
    onStart: () -> Unit,
    onResume: () -> Unit,
    onHistory: () -> Unit,
    onScrollState: (ScrollState) -> Unit = {}
) {
    var showInfo by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    // 화면에 다 들어오면 maxValue 가 0 — 미리보기 테스트가 스크롤 필요 여부를 확인합니다.
    SideEffect { onScrollState(scroll) }

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBackground()

        Column(modifier = Modifier.fillMaxSize()) {
            // ── 스크롤되는 설정 영역 ──
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scroll)
                    .padding(horizontal = 12.dp)
                    .padding(top = 2.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HomeHeader()
                Spacer(Modifier.height(6.dp))

                GlassCard {
                    SectionTitle("진영")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SideChip(Side.CHO, "초", "선공", game.mySide == Side.CHO, Modifier.weight(1f)) {
                            game.selectSide(Side.CHO)
                        }
                        SideChip(Side.HAN, "한", "후공 · 덤 1.5", game.mySide == Side.HAN, Modifier.weight(1f)) {
                            game.selectSide(Side.HAN)
                        }
                    }
                }

                Spacer(Modifier.height(5.dp))
                GlassCard {
                    SectionTitle("내 차림")
                    CharimGrid(game.myCharim) { game.selectMyCharim(it) }
                }

                Spacer(Modifier.height(5.dp))
                GlassCard {
                    SectionTitle("AI 차림")
                    CharimGrid(game.aiCharim) { game.selectAiCharim(it) }
                }

                Spacer(Modifier.height(5.dp))
                GlassCard {
                    SectionTitle("AI 급수")
                    LevelDropdown(game)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        levelCaption(game.level),
                        color = Ink.muted,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        maxLines = 1
                    )
                    Text(
                        game.level.blurb,
                        color = Ink.gold.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        maxLines = 1
                    )
                }

                Spacer(Modifier.height(5.dp))
                GlassCard {
                    SectionTitle("대국 시간")
                    TimeControlGrid(game)
                }

                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { showInfo = true },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text("규칙 · 정보", color = Ink.muted, fontSize = 12.sp, lineHeight = 13.sp)
                    }
                    Text("·", color = Ink.muted.copy(alpha = 0.6f), fontSize = 12.sp, lineHeight = 13.sp)
                    TextButton(
                        onClick = { showSettings = true },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text("보기 설정", color = Ink.muted, fontSize = 12.sp, lineHeight = 13.sp)
                    }
                }
            }

            // ── 화면 맨 아래 고정 바 (대국 시작은 절대 잘리지 않음) ──
            BottomActionBar(
                hasSaved = game.hasSaved,
                historyCount = game.records.size,
                onStart = onStart,
                onResume = onResume,
                onHistory = onHistory
            )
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

/* ------------------------------------------------------------ 배경 */

@Composable
private fun GlassBackground() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
            Brush.verticalGradient(
                listOf(Color(0xFF07110E), Color(0xFF0F231B), Color(0xFF07120F))
            )
        )
        // 에메랄드·금빛·청록 번짐
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF1E7A5E).copy(alpha = 0.45f), Color(0x00000000)),
                center = Offset(size.width * 0.12f, size.height * 0.10f),
                radius = size.width * 0.85f
            ),
            radius = size.width * 0.85f,
            center = Offset(size.width * 0.12f, size.height * 0.10f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF8A6A2A).copy(alpha = 0.28f), Color(0x00000000)),
                center = Offset(size.width * 0.95f, size.height * 0.55f),
                radius = size.width * 0.75f
            ),
            radius = size.width * 0.75f,
            center = Offset(size.width * 0.95f, size.height * 0.55f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF2A9C86).copy(alpha = 0.22f), Color(0x00000000)),
                center = Offset(size.width * 0.4f, size.height * 0.95f),
                radius = size.width * 0.9f
            ),
            radius = size.width * 0.9f,
            center = Offset(size.width * 0.4f, size.height * 0.95f)
        )
        // 아주 옅은 세로 나뭇결
        for (i in 0 until 26) {
            val x = size.width * i / 25f
            drawLine(
                Color.White.copy(alpha = 0.012f),
                Offset(x, 0f),
                Offset(x, size.height),
                strokeWidth = size.width * 0.01f
            )
        }
    }
}

/** 반투명 유리 카드 — 얇은 하이라이트 테두리와 위쪽 광. */
@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x26FFFFFF), Color(0x0DFFFFFF), Color(0x14FFFFFF))
                )
            )
            .border(
                BorderStroke(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(Color(0x59FFFFFF), Color(0x1AFFFFFF), Color(0x0DFFFFFF))
                    )
                ),
                shape
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) { content() }
    }
}

/* ------------------------------------------------------------ 머리말 */

@Composable
private fun HomeHeader() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PieceRow()
        Spacer(Modifier.height(2.dp))
        Text(
            text = "지니장기",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 27.sp,
            letterSpacing = 2.sp,
            color = Ink.cream
        )
        Text(
            text = "한국 장기 · Fairy-Stockfish",
            color = Ink.muted,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            letterSpacing = 0.6.sp
        )
    }
}

@Composable
private fun PieceRow() {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        MiniPiece(Kind.GENERAL, 24.dp, Side.CHO)
        MiniPiece(Kind.GENERAL, 24.dp, Side.HAN)
        MiniPiece(Kind.CHARIOT, 20.dp, Side.CHO)
        MiniPiece(Kind.CANNON, 20.dp, Side.HAN)
        MiniPiece(Kind.HORSE, 20.dp, Side.CHO)
        MiniPiece(Kind.ELEPHANT, 20.dp, Side.HAN)
        MiniPiece(Kind.SOLDIER, 18.dp, Side.CHO)
        MiniPiece(Kind.SOLDIER, 18.dp, Side.HAN)
    }
}

/* ------------------------------------------------------------ 차림 */

/**
 * 차림 4가지 — 두 개씩 두 줄.
 * 글자는 모두 걷어 내고, 실제 팔각 장기알 馬·象 네 개만 크게 가운데에 보여 줍니다.
 * (고른 차림은 금빛 테두리·배경으로 표시합니다.)
 */
@Composable
private fun CharimGrid(selected: Charim, onPick: (Charim) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Charim.values().toList().chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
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
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .heightIn(min = 46.dp)
            .clip(shape)
            .background(
                if (selected) Color(0x33D9B56E) else Color(0x14FFFFFF)
            )
            .border(
                if (selected) 1.6.dp else 1.dp,
                if (selected) Ink.gold else Color(0x26FFFFFF),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        // 馬 象  象 馬 — 글자 없이 알 네 개의 자리만. 車는 빼고 크게.
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniPiece(c.at(1) ?: Kind.HORSE, 31.dp, Side.CHO)
            Spacer(Modifier.width(2.dp))
            MiniPiece(c.at(2) ?: Kind.ELEPHANT, 31.dp, Side.CHO)
            Spacer(Modifier.width(8.dp))
            MiniPiece(c.at(6) ?: Kind.ELEPHANT, 31.dp, Side.CHO)
            Spacer(Modifier.width(2.dp))
            MiniPiece(c.at(7) ?: Kind.HORSE, 31.dp, Side.CHO)
        }
    }
}

/**
 * 작은 팔각 장기알 아이콘. 기물마다 알 색을 달리해 배치를 한눈에 읽게 합니다.
 * (車 = 상아, 馬 = 호박, 象 = 옥빛, 그 밖 = 회백)
 */
@Composable
fun MiniPiece(kind: Kind, size: Dp, side: Side) {
    val face = when (kind) {
        Kind.CHARIOT -> listOf(Color(0xFFFFFBF0), Color(0xFFF0E4CB))
        Kind.HORSE -> listOf(Color(0xFFF6DCA4), Color(0xFFE0B971))
        Kind.ELEPHANT -> listOf(Color(0xFFA9D9C4), Color(0xFF6FAE96))
        Kind.GENERAL -> if (side == Side.CHO) listOf(Color(0xFFB9D3F5), Color(0xFF7FA6D8))
        else listOf(Color(0xFFF3BDB8), Color(0xFFD08B85))
        Kind.CANNON -> listOf(Color(0xFFF0E6D2), Color(0xFFD6C4A2))
        Kind.ADVISOR -> listOf(Color(0xFFEFEFE6), Color(0xFFCFCFBF))
        Kind.SOLDIER -> listOf(Color(0xFFE7E1D2), Color(0xFFC4BCA6))
    }
    val textColor = when (kind) {
        Kind.ELEPHANT -> Color(0xFF0C3A2C)
        Kind.HORSE -> Color(0xFF4A2C08)
        else -> if (side == Side.CHO) Color(0xFF10307F) else Color(0xFF8E1414)
    }
    Canvas(modifier = Modifier.size(size)) {
        val r = this.size.minDimension * 0.44f
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val path: Path = octagonPath(c, r)
        drawCircle(Color.Black.copy(alpha = 0.18f), r * 0.96f, Offset(c.x, c.y + r * 0.16f))
        drawPath(
            path,
            Brush.linearGradient(face, start = Offset(c.x - r, c.y - r), end = Offset(c.x + r, c.y + r))
        )
        drawPath(path, Color(0xFF7E786D).copy(alpha = 0.9f), style = Stroke(width = r * 0.14f))
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = r * 1.12f
            color = textColor.toArgb()
        }
        val fm = paint.fontMetrics
        drawIntoCanvas {
            it.nativeCanvas.drawText(kind.hanja(side), c.x, c.y - (fm.ascent + fm.descent) / 2f, paint)
        }
    }
}

private fun octagonPath(c: Offset, r: Float): Path {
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

/* ------------------------------------------------------------ 급수 */

@Composable
private fun LevelDropdown(game: GameController) {
    var expanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Color(0x1FFFFFFF))
                .border(1.dp, Color(0x33FFFFFF), shape)
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    game.level.label,
                    color = Ink.cream,
                    fontSize = 14.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "18급부터 9단까지 27단계",
                    color = Ink.muted,
                    fontSize = 10.sp,
                    lineHeight = 12.sp
                )
            }
            Text("▾", color = Ink.gold, fontSize = 16.sp, lineHeight = 18.sp)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .heightIn(max = 360.dp)
                .background(Ink.card)
        ) {
            Level.ALL.forEach { l ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                l.label,
                                color = if (l == game.level) Ink.gold else Ink.cream,
                                fontSize = 14.sp,
                                lineHeight = 16.sp,
                                fontWeight = if (l == game.level) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.width(44.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text(
                                    l.blurb,
                                    color = if (l == game.level) Ink.cream else Ink.muted,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    maxLines = 2
                                )
                                Text(
                                    if (l.multiPv > 1) "후보 ${l.multiPv} · ${l.oddsLabel} · ${l.searchLabel}"
                                    else "풀파워 · ${l.searchLabel}",
                                    color = Ink.muted.copy(alpha = 0.75f),
                                    fontSize = 9.sp,
                                    lineHeight = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    },
                    onClick = {
                        game.selectLevel(l)
                        expanded = false
                    }
                )
            }
        }
    }
}

private fun levelCaption(level: Level): String {
    val strength = when (level.skill) {
        in 0..2 -> "아주 쉽게"
        in 3..6 -> "쉽게"
        in 7..11 -> "보통"
        in 12..15 -> "어렵게"
        else -> "아주 어렵게"
    }
    return "지금: ${level.label} · $strength · ${level.oddsLabel} · ${level.searchLabel}"
}

/* ------------------------------------------------------------ 시간 */

@Composable
private fun TimeControlGrid(game: GameController) {
    // 네 가지를 한 줄에 — 화면을 아끼고 한눈에 고르게
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        TimeControl.OPTIONS.forEach { tc ->
            TimeChip(tc, game.timeControl.id == tc.id, Modifier.weight(1f)) {
                game.selectTimeControl(tc)
            }
        }
    }
    Spacer(Modifier.height(4.dp))
    Text(
        "3·5·10분은 초읽기 30초 3회",
        color = Ink.muted.copy(alpha = 0.8f),
        fontSize = 9.sp,
        lineHeight = 11.sp,
        maxLines = 1
    )
}

@Composable
private fun TimeChip(tc: TimeControl, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(if (selected) Color(0x33D9B56E) else Color(0x14FFFFFF))
            .border(
                if (selected) 1.6.dp else 1.dp,
                if (selected) Ink.gold else Color(0x26FFFFFF),
                shape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            tc.label,
            color = if (selected) Ink.cream else Ink.muted,
            fontSize = 12.5.sp,
            lineHeight = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/* ------------------------------------------------------------ 아래 고정 바 */

@Composable
private fun BottomActionBar(
    hasSaved: Boolean,
    historyCount: Int,
    onStart: () -> Unit,
    onResume: () -> Unit,
    onHistory: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xE60A1512), Color(0xFF060D0B))
                )
            )
            .border(BorderStroke(1.dp, Color(0x1FFFFFFF)))
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Button(
            onClick = onStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(15.dp),
            contentPadding = PaddingValues(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Ink.gold,
                contentColor = Color(0xFF211809)
            )
        ) {
            Text("대국 시작", fontSize = 18.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (hasSaved) {
                OutlinedButton(
                    onClick = onResume,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.4.dp, Ink.gold.copy(alpha = 0.8f)),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("이어하기", color = Ink.gold, fontSize = 14.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            OutlinedButton(
                onClick = onHistory,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0x4DFFFFFF)),
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(
                    if (historyCount > 0) "대국이력 ($historyCount)" else "대국이력",
                    color = Ink.cream,
                    fontSize = 14.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

/* ------------------------------------------------------------ 작은 조각들 */

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        color = Ink.gold,
        fontSize = 12.sp,
        lineHeight = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp
    )
    Spacer(Modifier.height(3.dp))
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
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier
            .height(36.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = if (selected) Color(0x33D9B56E) else Color(0x14FFFFFF),
        border = BorderStroke(
            if (selected) 1.6.dp else 1.dp,
            if (selected) Ink.gold else Color(0x26FFFFFF)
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
                fontSize = 21.sp,
                lineHeight = 23.sp,
                color = if (side == Side.CHO) Color(0xFF7FB2F0) else Color(0xFFE88B84)
            )
            Spacer(Modifier.width(6.dp))
            Text(sub, color = Ink.muted, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1)
        }
    }
}
