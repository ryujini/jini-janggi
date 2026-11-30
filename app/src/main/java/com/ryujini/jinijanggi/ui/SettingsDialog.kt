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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Side

/**
 * 대국 중에 여는 설정.
 * 화면 테마(다크·일반·클래식), 장기판·장기알 테마, 착수음 종류, 소리·배경음악을
 * 그 자리에서 바꿉니다. 고른 값은 모두 저장되어 앱을 껐다 켜도 그대로입니다.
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
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Label("화면 테마")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        ThemeModeCard(
                            mode = mode,
                            selected = game.theme == mode,
                            modifier = Modifier.weight(1f)
                        ) { game.selectTheme(mode) }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Label("장기판 테마")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BoardStyle.entries.forEach { style ->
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
                    PieceStyle.entries.forEach { style ->
                        PieceThemeCard(
                            style = style,
                            selected = game.pieceStyle == style,
                            modifier = Modifier.weight(1f)
                        ) { game.selectPieceStyle(style) }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Label("착수음")
                Text(
                    "알을 놓을 때 나는 소리 · 눌러서 미리 들어보세요",
                    color = Ink.muted,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PieceSound.entries.forEach { style ->
                        SoundCard(
                            style = style,
                            selected = game.pieceSound == style,
                            modifier = Modifier.weight(1f)
                        ) {
                            game.selectPieceSound(style)
                            SoundFx.preview(style)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Label("소리")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("착수 효과음 · 장군 · 초읽기", color = Ink.cream, fontSize = 13.sp)
                        Text(
                            "끄면 대국 소리만 조용해집니다",
                            color = Ink.muted,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = game.soundOn,
                        onCheckedChange = { game.setSoundEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Ink.onAccent,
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
                val tracks = MusicPlayer.Track.entries.toList()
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

/** 카드 하나의 공통 겉모양(고르면 금빛 테). */
@Composable
private fun SelectableCard(
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) Ink.selectedFill else Ink.chipFill)
            .border(
                BorderStroke(if (selected) 1.6.dp else 1.dp, if (selected) Ink.gold else Ink.chipBorder),
                shape
            )
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
}

@Composable
private fun CardTitle(label: String, note: String, selected: Boolean) {
    Spacer(Modifier.height(5.dp))
    Text(
        label,
        color = if (selected) Ink.cream else Ink.muted,
        fontSize = 11.sp,
        textAlign = TextAlign.Center,
        maxLines = 1
    )
    Text(
        note,
        color = if (selected) Ink.gold else Ink.muted.copy(alpha = 0.65f),
        fontSize = 9.sp,
        maxLines = 1
    )
}

/** 화면 테마 미리보기 — 그 테마의 바탕색과 강조색을 작게 보여 줍니다. */
@Composable
private fun ThemeModeCard(
    mode: AppThemeMode,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val p = mode.palette
    SelectableCard(selected = selected, modifier = modifier, onClick = onClick) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.verticalGradient(p.bg))
                .border(1.dp, p.cardLine, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(p.gold)
            )
        }
        CardTitle(mode.label, mode.note, selected)
    }
}

@Composable
private fun BoardThemeCard(
    style: BoardStyle,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SelectableCard(selected = selected, modifier = modifier, onClick = onClick) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.verticalGradient(style.face))
                .border(1.dp, style.heavyLine.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
        )
        CardTitle(style.label, style.note, selected)
    }
}

@Composable
private fun PieceThemeCard(
    style: PieceStyle,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SelectableCard(selected = selected, modifier = modifier, onClick = onClick) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            contentAlignment = Alignment.Center
        ) {
            PieceToken(side = Side.HAN, kind = Kind.GENERAL, pieceStyle = style, tokenSize = 30.dp)
        }
        CardTitle(style.label, style.note, selected)
    }
}

/** 착수음 카드 — 고르면 그 소리를 바로 들려줍니다. */
@Composable
private fun SoundCard(
    style: PieceSound,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SelectableCard(selected = selected, modifier = modifier, onClick = onClick) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp),
            contentAlignment = Alignment.Center
        ) {
            // 소리를 상징하는 작은 표시 — 돌은 또렷한 원, 나무는 둥근 나뭇결.
            val dot = if (style == PieceSound.STONE) Color(0xFF8B9096) else Color(0xFFB98B52)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(dot)
                        .border(1.dp, Ink.chipBorder, RoundedCornerShape(7.dp))
                )
                Spacer(Modifier.width(5.dp))
                Text("♪", color = if (selected) Ink.gold else Ink.muted, fontSize = 13.sp)
            }
        }
        CardTitle(style.label, style.note, selected)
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
            .background(if (selected) Ink.selectedFill else Ink.chipFill)
            .border(
                BorderStroke(if (selected) 1.4.dp else 1.dp, if (selected) Ink.gold else Ink.chipBorder),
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
