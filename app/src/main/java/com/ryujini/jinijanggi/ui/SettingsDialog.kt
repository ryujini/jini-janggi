package com.ryujini.jinijanggi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Side

/**
 * 대국 중에 여는 설정.
 * 장기판·장기알 테마와 소리·배경음악을 그 자리에서 바꿉니다.
 */
@Composable
fun SettingsDialog(
    game: GameController,
    onClose: () -> Unit,
    onOpenInfo: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Ink.card,
        titleContentColor = Ink.cream,
        title = {
            Text(
                "설정",
                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Label("장기판 테마")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BoardStyle.values().forEach { style ->
                        BoardThemeCard(
                            style = style,
                            selected = game.boardStyle == style,
                            modifier = Modifier.weight(1f)
                        ) { game.selectBoardStyle(style) }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Label("장기알 테마")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PieceStyle.values().forEach { style ->
                        PieceThemeCard(
                            style = style,
                            selected = game.pieceStyle == style,
                            modifier = Modifier.weight(1f)
                        ) { game.selectPieceStyle(style) }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Label("소리")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("착수 효과음", color = Ink.cream, fontSize = 13.sp)
                        Text(
                            "나무 장기알을 놓는 소리",
                            color = Ink.muted,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = game.soundOn,
                        onCheckedChange = { game.setSoundEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF211809),
                            checkedTrackColor = Ink.gold,
                            uncheckedThumbColor = Ink.muted,
                            uncheckedTrackColor = Ink.nightSoft
                        )
                    )
                }

                Spacer(Modifier.height(10.dp))
                Label("배경음악")
                Text(
                    "퍼블릭 도메인 클래식 · 기본값은 없음",
                    color = Ink.muted,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(6.dp))
                val tracks = MusicPlayer.Track.values().toList()
                tracks.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { track ->
                            BgmCard(
                                track = track,
                                selected = game.bgm == track,
                                modifier = Modifier.weight(1f)
                            ) { game.selectBgm(track) }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                }

                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onOpenInfo) {
                    Text("규칙 · 정보 · 라이선스", color = Ink.gold, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("닫기", color = Ink.gold) }
        }
    )
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        color = Ink.gold,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold
    )
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun BoardThemeCard(
    style: BoardStyle,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Ink.nightSoft.copy(alpha = if (selected) 1f else 0.55f))
            .border(
                BorderStroke(if (selected) 1.6.dp else 1.dp, if (selected) Ink.gold else Ink.cardLine),
                shape
            )
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.verticalGradient(style.face))
                .border(1.dp, style.heavyLine.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
        )
        Spacer(Modifier.height(5.dp))
        Text(
            style.label,
            color = if (selected) Ink.cream else Ink.muted,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Text(
            style.note,
            color = if (selected) Ink.gold else Ink.muted.copy(alpha = 0.65f),
            fontSize = 9.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun PieceThemeCard(
    style: PieceStyle,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Ink.nightSoft.copy(alpha = if (selected) 1f else 0.55f))
            .border(
                BorderStroke(if (selected) 1.6.dp else 1.dp, if (selected) Ink.gold else Ink.cardLine),
                shape
            )
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            contentAlignment = Alignment.Center
        ) {
            PieceToken(side = Side.HAN, kind = Kind.GENERAL, pieceStyle = style, tokenSize = 30.dp)
        }
        Spacer(Modifier.height(5.dp))
        Text(
            style.label,
            color = if (selected) Ink.cream else Ink.muted,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Text(
            style.note,
            color = if (selected) Ink.gold else Ink.muted.copy(alpha = 0.65f),
            fontSize = 9.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun BgmCard(
    track: MusicPlayer.Track,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) Ink.gold.copy(alpha = 0.16f) else Ink.nightSoft.copy(alpha = 0.55f))
            .border(
                BorderStroke(if (selected) 1.4.dp else 1.dp, if (selected) Ink.gold else Ink.cardLine),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                track.label,
                color = if (selected) Ink.cream else Ink.muted,
                fontSize = 12.sp,
                maxLines = 1
            )
            Text(
                track.note,
                color = if (selected) Ink.gold else Ink.muted.copy(alpha = 0.65f),
                fontSize = 9.sp,
                maxLines = 1
            )
        }
        if (selected) {
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Ink.gold)
            )
        }
    }
}
