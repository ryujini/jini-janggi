package com.ryujini.jinijanggi.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side

@Composable
fun GameScreen(game: GameController, ads: InterstitialHelper?, onLeave: () -> Unit) {
    val view = LocalView.current
    SideEffect {
        game.haptic = { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
    }
    var showInfo by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var askResign by remember { mutableStateOf(false) }

    // 판이 끝나면 다음에 보여 줄 전면 광고를 미리 불러 둡니다.
    LaunchedEffect(game.status.over) {
        if (game.status.over) ads?.preload()
    }

    // 알이 미끄러지는 애니메이션(사용자 수·AI 수 모두).
    val progress = remember { Animatable(1f) }
    LaunchedEffect(game.animSeq) {
        if (game.anim == null) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(
            1f,
            animationSpec = tween(GameController.ANIM_MS.toInt(), easing = FastOutSlowInEasing)
        )
    }
    val animUi = game.anim?.let {
        MoveAnimationUi(it.move, it.piece, it.captured, progress.value)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0C1410), Color(0xFF17241C), Color(0xFF0B120E))
                )
            )
    ) {
        Column(Modifier.fillMaxSize()) {
            TopBar(
                onLeave = onLeave,
                onSettings = { showSettings = true }
            )
            ScoreBar(game)

            // 상대가 잡아 간 내 알 (보드 위쪽 = 상대 진영)
            CapturedStrip(
                kinds = game.aiCaptured,
                side = game.mySide,
                pieceStyle = game.pieceStyle,
                label = "잡힌 내 알",
                alignEnd = false
            )

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                // 판 비율(9:10)을 지키면서 주어진 영역을 넘지 않게 계산합니다.
                val boardH = minOf(maxHeight, maxWidth / 0.9f)
                val boardW = boardH * 0.9f
                JanggiBoardView(
                    board = game.board,
                    selected = game.selected,
                    targets = game.legalTargets,
                    lastMove = game.lastMove,
                    hint = game.hint,
                    checkSide = game.checkSide,
                    userSide = game.mySide,
                    boardStyle = game.boardStyle,
                    pieceStyle = game.pieceStyle,
                    anim = animUi,
                    onTap = { game.onSquare(it) },
                    modifier = Modifier
                        .size(boardW, boardH)
                        .align(Alignment.Center)
                )
            }

            // 내가 잡은 상대 알 (보드 아래쪽 = 내 진영)
            CapturedStrip(
                kinds = game.myCaptured,
                side = game.mySide.other,
                pieceStyle = game.pieceStyle,
                label = "잡은 알",
                alignEnd = true
            )

            StatusBar(game)
            ActionBar(
                game = game,
                onResign = { askResign = true }
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (game.status.over) {
        AlertDialog(
            onDismissRequest = { },
            containerColor = Ink.card,
            titleContentColor = Ink.cream,
            textContentColor = Ink.muted,
            title = {
                Text(
                    game.status.title,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp
                )
            },
            text = {
                Column {
                    Text(game.status.detail, color = Ink.muted, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "초 %.1f점 · 한 %.1f점".format(
                            Rules.score(game.board, Side.CHO),
                            Rules.score(game.board, Side.HAN)
                        ),
                        color = Ink.muted,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { ads?.showThen { onLeave() } ?: onLeave() }) {
                    Text("새 대국", color = Ink.gold)
                }
            },
            dismissButton = {
                if (game.canUndo) {
                    TextButton(onClick = { game.undo() }) { Text("무르기", color = Ink.muted) }
                }
            }
        )
    }

    if (askResign) {
        AlertDialog(
            onDismissRequest = { askResign = false },
            containerColor = Ink.card,
            titleContentColor = Ink.cream,
            title = { Text("기권할까요?") },
            text = { Text("${game.mySide.korean} 진영이 기권하면 ${game.mySide.other.korean} 승이 됩니다.", color = Ink.muted) },
            confirmButton = {
                TextButton(onClick = {
                    askResign = false
                    game.resign()
                }) { Text("기권", color = Color(0xFFE38C8A)) }
            },
            dismissButton = {
                TextButton(onClick = { askResign = false }) { Text("더 두기", color = Ink.muted) }
            }
        )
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

    if (showInfo) {
        InfoDialog(onClose = { showInfo = false }, game = game)
    }
}

@Composable
private fun TopBar(onLeave: () -> Unit, onSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 6.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onLeave, contentPadding = PaddingValues(horizontal = 8.dp)) {
            Text("‹ 그만", color = Ink.muted, fontSize = 14.sp)
        }
        Text(
            "지니장기",
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            color = Ink.cream
        )
        TextButton(onClick = onSettings, contentPadding = PaddingValues(horizontal = 8.dp)) {
            Text("설정", color = Ink.muted, fontSize = 14.sp)
        }
    }
}

@Composable
private fun ScoreBar(game: GameController) {
    val choScore = Rules.score(game.board, Side.CHO)
    val hanScore = Rules.score(game.board, Side.HAN)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ScorePill("초", choScore, Color(0xFF63B9A0), game.mySide == Side.CHO)
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "AI ${game.level.label}",
                color = Ink.muted.copy(alpha = 0.9f),
                fontSize = 10.sp
            )
            if (game.passStreak > 0) {
                Text(
                    "한수쉼 ${game.passStreak}회",
                    color = Ink.gold.copy(alpha = 0.9f),
                    fontSize = 10.sp
                )
            }
        }
        Spacer(Modifier.weight(1f))
        ScorePill("한", hanScore, Color(0xFFE08A87), game.mySide == Side.HAN)
    }
}

@Composable
private fun ScorePill(label: String, score: Double, color: Color, isMine: Boolean) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            label,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = color
        )
        Spacer(Modifier.width(5.dp))
        Text(
            "%.1f".format(score),
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = Ink.cream
        )
        if (isMine) {
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Ink.gold)
            )
        }
    }
}

/** 잡은 알을 차례대로 쌓아 보여 주는 줄. */
@Composable
private fun CapturedStrip(
    kinds: List<com.ryujini.jinijanggi.game.Kind>,
    side: Side,
    pieceStyle: PieceStyle,
    label: String,
    alignEnd: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start
    ) {
        if (alignEnd) {
            CapturedRow(kinds = kinds, side = side, pieceStyle = pieceStyle)
            if (kinds.isNotEmpty()) Spacer(Modifier.width(6.dp))
            Text(
                label,
                color = Ink.muted.copy(alpha = 0.7f),
                fontSize = 10.sp,
                maxLines = 1
            )
        } else {
            Text(
                label,
                color = Ink.muted.copy(alpha = 0.7f),
                fontSize = 10.sp,
                maxLines = 1
            )
            if (kinds.isNotEmpty()) Spacer(Modifier.width(6.dp))
            CapturedRow(kinds = kinds, side = side, pieceStyle = pieceStyle)
        }
    }
}

@Composable
private fun StatusBar(game: GameController) {
    val main = when {
        game.status.over -> game.status.title
        game.thinking -> "상대가 생각 중…"
        game.turn == game.mySide -> "${game.turn.korean} 차례 — 두세요"
        else -> "${game.turn.korean} 차례"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                main,
                color = Ink.cream,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (game.checkSide != null) {
                Spacer(Modifier.width(8.dp))
                Text("장군!", color = Color(0xFFE24A45), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
        if (game.notice.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                game.notice,
                color = if (game.hintShowing) Color(0xFF6FE0C0) else Ink.muted,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun ActionBar(game: GameController, onResign: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        ActionButton("무르기", game.canUndo) { game.undo() }
        ActionButton("한수쉼", game.canPass) { game.pass() }
        ActionButton(
            label = if (game.hintShowing) "힌트 끄기" else "힌트",
            enabled = game.canHint,
            active = game.hintShowing
        ) { game.toggleHint() }
        ActionButton("기권", game.inGame && !game.status.over, danger = true, onClick = onResign)
    }
}

@Composable
private fun RowScope.ActionButton(
    label: String,
    enabled: Boolean,
    danger: Boolean = false,
    active: Boolean = false,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .weight(1f)
            .height(40.dp),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(0.dp),
        border = androidx.compose.foundation.BorderStroke(
            width = if (active) 1.4.dp else 1.dp,
            color = if (active) Color(0xFF4FD1AE) else Ink.cardLine
        )
    ) {
        Text(
            label,
            fontSize = 12.sp,
            color = when {
                !enabled -> Ink.muted.copy(alpha = 0.4f)
                active -> Color(0xFF7FE8C8)
                danger -> Color(0xFFE38C8A)
                else -> Ink.cream
            }
        )
    }
}

@Composable
fun InfoDialog(onClose: () -> Unit, game: GameController? = null) {
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Ink.card,
        titleContentColor = Ink.cream,
        textContentColor = Ink.muted,
        title = {
            Text(
                "지니장기",
                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("한국 장기 9×10, 초(楚)가 먼저 둡니다.", color = Ink.muted, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Text("규칙", color = Ink.gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "· 포는 기물 하나를 넘어야 하고, 포끼리는 넘거나 잡을 수 없습니다.\n" +
                        "· 마는 발목, 상은 길목이 막히면 못 갑니다.\n" +
                        "· 사·궁은 궁성 안에서 사선으로도 움직입니다.\n" +
                        "· 졸·병은 앞과 옆으로, 상대 궁성 사선에서는 대각선으로 잡습니다.\n" +
                        "· 한수쉼이 있고, 양쪽이 잇달아 쉬면 점수로 승부를 냅니다.\n" +
                        "· 빅장(두 궁이 마주 봄)은 무승부입니다.\n" +
                        "· 점수: 차13 · 포7 · 마5 · 상3 · 사3 · 졸병2, 한(漢)은 덤 1.5점.",
                    color = Ink.muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(10.dp))
                Text("AI 엔진", color = Ink.gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                val engineText = when {
                    game == null -> "Fairy-Stockfish (GPL v3)"
                    game.engineName.isNotEmpty() -> game.engineName
                    game.engineFallback -> "기본 엔진(간이) — Fairy-Stockfish 를 띄우지 못했습니다"
                    else -> "Fairy-Stockfish (GPL v3) · 시작 중"
                }
                Text(engineText, color = Ink.muted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    "이 앱은 Fairy-Stockfish(GPL v3, https://github.com/fairy-stockfish/Fairy-Stockfish)를 앱 안에서 실행합니다. " +
                        "앱 전체 소스와 빌드 방법은 https://github.com/ryujini/jini-janggi 에서 받을 수 있습니다.",
                    color = Ink.muted.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                Spacer(Modifier.height(10.dp))
                Text("배경음악", color = Ink.gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "바흐 G선상의 아리아, 사티 짐노페디 1번, 파헬벨 캐논은 작곡자 사후 70년이 지난 " +
                        "퍼블릭 도메인 곡으로, 앱 안에서 직접 합성해 넣었습니다(외부 음원 사용 없음).",
                    color = Ink.muted.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("닫기", color = Ink.gold) }
        }
    )
}
