package com.ryujini.jinijanggi.ui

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.ryujini.jinijanggi.game.GameRecord
import com.ryujini.jinijanggi.game.HistoryStore
import com.ryujini.jinijanggi.game.Outcome
import com.ryujini.jinijanggi.game.ReplayFrame
import com.ryujini.jinijanggi.game.Side
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 대국이력 — 끝난 대국을 최근 순으로 보여 주고, 하나를 고르면 복기 화면으로 넘깁니다.
 */
@Composable
fun HistoryScreen(
    game: GameController,
    onBack: () -> Unit,
    onReplay: (GameRecord) -> Unit
) {
    val records = game.records
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0A1310), Color(0xFF13241C), Color(0xFF0A120F)))
            )
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("‹ 홈", color = Ink.muted, fontSize = 14.sp)
                }
                Text(
                    "대국이력",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Ink.cream
                )
                Spacer(Modifier.width(56.dp))
            }
            Text(
                "끝난 대국을 눌러 한 수씩 되짚어 보세요",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                color = Ink.muted,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(8.dp))

            if (records.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("아직 끝난 대국이 없습니다", color = Ink.cream, fontSize = 15.sp)
                        Spacer(Modifier.height(6.dp))
                        Text("한 판을 끝내면 기보가 여기에 자동으로 쌓입니다.", color = Ink.muted, fontSize = 12.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(records, key = { it.id }) { rec ->
                        RecordCard(rec) { onReplay(rec) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordCard(rec: GameRecord, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val resultColor = when (rec.outcome) {
        Outcome.WIN -> Color(0xFF5FD3A8)
        Outcome.LOSE -> Color(0xFFE38C8A)
        Outcome.DRAW -> Ink.muted
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0x1AFFFFFF))
            .border(1.dp, Color(0x26FFFFFF), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 결과 배지
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(resultColor.copy(alpha = 0.18f))
                .border(1.2.dp, resultColor.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                rec.outcomeLabel,
                color = resultColor,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    rec.title.ifBlank { if (rec.outcome == Outcome.WIN) "승리" else if (rec.outcome == Outcome.LOSE) "패배" else "무승부" },
                    color = Ink.cream,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "${rec.mySide.korean} · AI ${rec.levelLabel}",
                    color = Ink.muted,
                    fontSize = 11.sp
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "${formatDate(rec.timeMs)} · ${rec.moveCount}수",
                color = Ink.muted.copy(alpha = 0.8f),
                fontSize = 11.sp
            )
        }
        Text("복기 ›", color = Ink.gold, fontSize = 12.sp)
    }
}

private fun formatDate(ms: Long): String =
    SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.KOREA).format(Date(ms))

/**
 * 복기 화면 — 처음 / 이전 수 / 다음 수 / 끝 버튼으로 한 수씩 넘겨 봅니다.
 */
@Composable
fun ReplayScreen(record: GameRecord, onBack: () -> Unit) {
    val frames: List<ReplayFrame> = remember(record) { HistoryStore.frames(record) }
    var index by remember(record) { mutableIntStateOf(0) }
    val frame = frames.getOrNull(index) ?: frames.first()
    val lastIndex = frames.size - 1

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0C1410), Color(0xFF17241C), Color(0xFF0B120E)))
            )
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("‹ 이력", color = Ink.muted, fontSize = 14.sp)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "복기",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = Ink.cream
                    )
                    Text(
                        "${formatDate(record.timeMs)} · ${record.mySide.korean} · AI ${record.levelLabel}",
                        color = Ink.muted,
                        fontSize = 10.sp
                    )
                }
                Spacer(Modifier.width(56.dp))
            }

            Text(
                text = "${record.title} · ${index} / ${record.moveCount}수",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                color = if (record.outcome == Outcome.WIN) Color(0xFF5FD3A8) else Ink.muted,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(4.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 8.dp)
            ) {
                val boardH = minOf(maxHeight, maxWidth / 0.9f)
                val boardW = boardH * 0.9f
                JanggiBoardView(
                    board = frame.board,
                    selected = null,
                    targets = emptyList(),
                    lastMove = frame.lastMove,
                    hint = null,
                    checkSide = null,
                    userSide = record.mySide,
                    boardStyle = BoardStyle.PRESSED_WOOD,
                    pieceStyle = PieceStyle.IVORY_3D,
                    onTap = { },
                    modifier = Modifier
                        .size(boardW, boardH)
                        .align(Alignment.Center)
                )
            }

            // 지금 장면의 수 설명
            Text(
                text = if (index == 0) "시작 자세"
                else describeMove(record, frames[index - 1].board, index - 1),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                color = Ink.cream,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                ReplayButton("처음", index > 0) { index = 0 }
                ReplayButton("이전 수", index > 0) { index = (index - 1).coerceAtLeast(0) }
                ReplayButton("다음 수", index < lastIndex) { index = (index + 1).coerceAtMost(lastIndex) }
                ReplayButton("끝", index < lastIndex) { index = lastIndex }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

private fun describeMove(record: GameRecord, before: com.ryujini.jinijanggi.game.Board, moveIndex: Int): String {
    val m = record.moves.getOrNull(moveIndex) ?: return ""
    if (m.isPass) return "${moveIndex + 1}. 한수쉼"
    val piece = before.at(m.fx, m.fy)
    val victim = before.at(m.tx, m.ty)
    val name = piece?.let { it.side.korean + " " + it.kind.korean } ?: "기물"
    val from = "" + ('a' + m.fx) + (m.fy + 1)
    val to = "" + ('a' + m.tx) + (m.ty + 1)
    val cap = if (victim != null) " (${victim.kind.korean} 잡음)" else ""
    return "${moveIndex + 1}. $name $from→$to$cap"
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ReplayButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .weight(1f)
            .height(42.dp)
            .clip(shape)
            .background(if (enabled) Color(0x22FFFFFF) else Color(0x0AFFFFFF))
            .border(1.dp, if (enabled) Color(0x44FFFFFF) else Color(0x14FFFFFF), shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (enabled) Ink.cream else Ink.muted.copy(alpha = 0.4f),
            fontSize = 13.sp,
            fontWeight = if (label == "처음" || label == "끝") FontWeight.Normal else FontWeight.SemiBold
        )
    }
}
