package com.ryujini.jinijanggi

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Move
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.parseUciMove
import com.ryujini.jinijanggi.ui.BoardStyle
import com.ryujini.jinijanggi.ui.CapturedRow
import com.ryujini.jinijanggi.ui.JanggiBoardView
import com.ryujini.jinijanggi.ui.JiniJanggiTheme
import com.ryujini.jinijanggi.ui.PieceStyle
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * 판·알 렌더링 미리보기를 실제 Compose 로 그려 PNG 로 남깁니다.
 *
 * 결과 파일: app/build/preview/jini-janggi-board-v1.0.5-preview.png
 * (참고 사진과 같은 원목 판·팔각 알, 선택한 알의 파란 발광, 이동 가능 칸의 붉은 [ ] 브래킷,
 *  마지막 둔 수의 굵은 검은 팔각 테두리, 커진 잡은 알을 한 화면에 담습니다.)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class BoardPreviewTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun boardPreviewRenders() {
        // 사진과 비슷한 초반 자세를 만듭니다(합법수만 적용).
        var board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        var turn = Side.CHO
        var lastMove: Move? = null
        for (uci in listOf("b1c3", "h10g8", "b8c8", "h1g3", "i10h8")) {
            val m = parseUciMove(uci) ?: continue
            if (Rules.legalMoves(board, turn).none { it == m }) continue
            board = board.moved(m)
            lastMove = m
            turn = turn.other
        }
        // 초 차례가 아니면 한의 합법수 하나를 두어 차례를 넘깁니다.
        while (turn != Side.CHO) {
            val reply = Rules.legalMoves(board, turn).firstOrNull() ?: break
            board = board.moved(reply)
            lastMove = reply
            turn = turn.other
        }
        // 왼쪽 졸을 한 칸 앞으로 — 판 가장자리 화점(×)이 드러나 사진과 같아집니다.
        parseUciMove("a4a5")?.let { m ->
            if (Rules.legalMoves(board, Side.CHO).any { it == m }) {
                board = board.moved(m)
                lastMove = m
                turn = Side.HAN
            }
        }

        println("PREVIEWPOS turn=" + turn + " at03=" + board.at(0, 3) + " at04=" + board.at(0, 4) + " last=" + lastMove)

        // 초의 포(포)를 골라 이동 가능 칸을 보여 줍니다.
        val cannonIndex = Rules.index(1, 2)
        val selected = if (board.at(1, 2)?.kind == Kind.CANNON) cannonIndex else null
        val targets = if (selected != null) {
            Rules.legalMoves(board, Side.CHO).filter { it.fx == 1 && it.fy == 2 }
        } else {
            emptyList()
        }

        rule.setContent {
            JiniJanggiTheme {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF0C1410), Color(0xFF17241C), Color(0xFF0B120E))
                            )
                        )
                ) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                        Text(
                            "지니장기 v1.0.5 — 판·알 미리보기",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color(0xFFF3EAD6)
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CapturedRow(
                                kinds = listOf(Kind.CANNON, Kind.HORSE, Kind.SOLDIER, Kind.ELEPHANT),
                                side = Side.HAN,
                                pieceStyle = PieceStyle.IVORY_3D
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        JanggiBoardView(
                            board = board,
                            selected = selected,
                            targets = targets,
                            lastMove = lastMove,
                            hint = null,
                            checkSide = null,
                            userSide = Side.CHO,
                            boardStyle = BoardStyle.PRESSED_WOOD,
                            pieceStyle = PieceStyle.IVORY_3D,
                            onTap = { },
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.9f)
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CapturedRow(
                                kinds = listOf(Kind.CHARIOT, Kind.ADVISOR, Kind.SOLDIER, Kind.SOLDIER, Kind.CANNON),
                                side = Side.CHO,
                                pieceStyle = PieceStyle.IVORY_3D
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "선택한 알 = 파란 발광 · 갈 수 있는 칸 = 주황-붉은 4모서리 브래킷 · 마지막 둔 수 = 은은한 원형 후광",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            fontSize = 11.sp,
                            color = Color(0xFFBFC7C0)
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        // Robolectric 에서는 화면 캐처리(captureToImage) 대신 화면 뷰를 직접 비트맵에 그립니다.
        val view: View = (rule.onRoot().fetchSemanticsNode().root as ViewRootForTest).view
        if (view.width <= 0 || view.height <= 0) {
            val metrics = view.resources.displayMetrics
            view.measure(
                View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
            rule.waitForIdle()
        }

        val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(image))
        val out = File("build/preview")
        out.mkdirs()
        val file = File(out, "jini-janggi-board-v1.0.5-preview.png")
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("PREVIEW " + file.absolutePath + " " + image.width + "x" + image.height)
        assertTrue("미리보기 파일이 만들어져야 합니다", file.isFile && file.length() > 10_000)
    }
}
