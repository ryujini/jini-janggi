package com.ryujini.jinijanggi

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.ryujini.jinijanggi.game.AnalysisBoard
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.EndKind
import com.ryujini.jinijanggi.game.Fen
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.GameRecord
import com.ryujini.jinijanggi.game.GameStore
import com.ryujini.jinijanggi.game.HistoryStore
import com.ryujini.jinijanggi.game.Outcome
import com.ryujini.jinijanggi.game.PlayerClock
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.TimeControl
import com.ryujini.jinijanggi.game.parseUciMove
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * v1.0.8 에서 고친 두 가지를 지킵니다.
 *
 *  1. 시간패(그리고 모든 대국 종료)로 끝난 한 판은 복기 이력에 **단 한 건**만 남습니다.
 *  2. 복기 화면의 '놓아보기' 판에서는 양쪽 말을 직접 두고, 되돌리고, 원래 기보로 돌아갈 수 있습니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class V108Test {

    private val tc = TimeControl.byId("3+30x3")

    /** 제한시간 + 초읽기를 모두 넘기는 시간. */
    private fun timeoutMs(): Long = tc.mainMs + tc.byoyomiMs * (tc.byoyomiCount + 1L) + 1_000L

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun controller(): GameController = GameController(context())

    /* ---------------- 1. 시간패는 한 판에 한 건 ---------------- */

    @Test
    fun timeOutLeavesExactlyOneHistoryEntry() {
        val game = controller()
        game.selectTimeControl(tc)
        game.startGame()
        assertEquals(0, game.records.size)

        game.elapseForTest(timeoutMs())

        assertEquals(EndKind.TIMEOUT, game.status.kind)
        assertEquals("시간패가 한 판을 끝냅니다", 1, game.records.size)
        assertEquals("한 승 (시간패)", game.records.first().title)

        // 시간이 더 흘러도, 시계를 다시 불러도 같은 판이 또 쌓이지 않습니다.
        game.elapseForTest(60_000L)
        game.resumeClock()
        game.pauseClock()
        game.resumeClock()
        assertEquals(1, game.records.size)
        game.close()
    }

    @Test
    fun timeOutAfterAnExpiredSavedGameIsRecordedOncePerGame() {
        val ctx = context()
        val prefs = ctx.getSharedPreferences("jini_janggi", Context.MODE_PRIVATE)
        val anchor = System.currentTimeMillis() - timeoutMs() - 60_000L

        fun savedGame(): String = GameStore.encode(
            board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA),
            turn = Side.CHO,
            mySide = Side.CHO,
            myCharim = Charim.MA_SANG_SANG_MA,
            aiCharim = Charim.MA_SANG_SANG_MA,
            levelGrade = "10급",
            lastMove = null,
            passStreak = 0,
            choCaptured = emptyList(),
            hanCaptured = emptyList(),
            moves = emptyList(),
            timeControlId = tc.id,
            choClock = PlayerClock.fresh(tc),
            hanClock = PlayerClock.fresh(tc),
            clockAnchorAt = anchor,
            gameId = 20_261_201L
        )

        // 앱을 닫아 둔 사이에 시간이 다 되어, 켜자마자 시간패가 되는 판.
        prefs.edit().putString("savedGame", savedGame()).commit()
        val first = GameController(ctx)
        assertTrue(first.resumeGame())
        assertEquals(EndKind.TIMEOUT, first.status.kind)
        assertEquals(1, first.records.size)
        assertEquals(20_261_201L, first.gameIdForTest())
        first.close()

        // 앱이 곧바로 꺼져 '저장된 대국'이 지워지지 못하고 남아 있던 경우.
        // 예전에는 켤 때마다 같은 판이 또 시간패로 끝나 이력이 3개까지 쌓였습니다.
        prefs.edit().putString("savedGame", savedGame()).commit()
        val second = GameController(ctx)
        assertTrue(second.resumeGame())
        assertEquals(EndKind.TIMEOUT, second.status.kind)
        assertEquals("같은 판은 다시 쌓이지 않습니다", 1, second.records.size)

        // 새 판은 제대로 한 건씩 쌓입니다.
        second.selectTimeControl(tc)
        second.startGame()
        second.elapseForTest(timeoutMs())
        assertEquals(2, second.records.size)
        assertNotEquals(
            "판마다 번호가 다릅니다",
            second.records[0].gameId,
            second.records[1].gameId
        )
        second.close()
    }

    @Test
    fun historyKeepsTheGameIdAndStillReadsOlderRecords() {
        val record = GameRecord(
            id = 11L,
            timeMs = 1_800_000_000_000L,
            mySide = Side.CHO,
            levelLabel = "10급",
            outcome = Outcome.WIN,
            title = "초 승",
            myCharim = Charim.MA_SANG_SANG_MA,
            aiCharim = Charim.MA_SANG_SANG_MA,
            moves = listOfNotNull(parseUciMove("b1c3")),
            gameId = 777L
        )
        val back = HistoryStore.decode(HistoryStore.encode(listOf(record)))
        assertEquals(1, back.size)
        assertEquals(777L, back.first().gameId)
        assertEquals(record.moves, back.first().moves)
        assertTrue(HistoryStore.hasGame(back, 777L))
        assertFalse(HistoryStore.hasGame(back, 778L))

        // v1.0.7 까지의 기록 — 판 번호 칸이 없습니다.
        val legacy = "JINIH1\n" +
            "5|1800000000000|CHO|10급|WIN|초 승|MA_SANG_SANG_MA|MA_SANG_SANG_MA|b1c3\n"
        val old = HistoryStore.decode(legacy)
        assertEquals(1, old.size)
        assertEquals(0L, old.first().gameId)
        assertFalse("판 번호가 없는 기록은 견주지 않습니다", HistoryStore.hasGame(old, 0L))
    }

    /* ---------------- 2. 복기 '놓아보기' ---------------- */

    @Test
    fun studyBoardLetsBothSidesPlaceMovesAndUndo() {
        val start = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        val draft = AnalysisBoard(start, Side.CHO)

        // 초 차를 한 칸 올립니다.
        draft.tap(Rules.index(0, 0))
        assertEquals(Rules.index(0, 0), draft.selected)
        assertTrue("갈 곳이 표시되어야 합니다", draft.targets.isNotEmpty())
        draft.tap(Rules.index(0, 1))

        assertEquals(1, draft.moveCount)
        assertEquals(Side.HAN, draft.sideToMove)
        assertNotEquals(Fen.of(start, Side.CHO), Fen.of(draft.board, draft.turn))

        // 이제는 한 진영 말도 직접 둘 수 있습니다.
        draft.tap(Rules.index(0, 9))
        assertNotNull(draft.selected)
        draft.tap(Rules.index(0, 8))
        assertEquals(2, draft.moveCount)
        assertEquals(Side.CHO, draft.sideToMove)

        // 되돌리기 — 직접 둔 수가 하나씩 사라집니다.
        assertTrue(draft.undo())
        assertEquals(1, draft.moveCount)
        assertTrue(draft.undo())
        assertEquals(0, draft.moveCount)
        assertFalse(draft.canUndo)
        assertEquals("되돌리면 처음 자세로 돌아옵니다", Fen.of(start, Side.CHO), Fen.of(draft.board, draft.turn))
    }

    @Test
    fun studyBoardFromAReplayFrameKeepsThatPositionsTurn() {
        val record = GameRecord(
            id = 1L,
            timeMs = 1_800_000_000_000L,
            mySide = Side.CHO,
            levelLabel = "10급",
            outcome = Outcome.WIN,
            title = "초 승",
            myCharim = Charim.MA_SANG_SANG_MA,
            aiCharim = Charim.MA_SANG_SANG_MA,
            moves = listOfNotNull(parseUciMove("b1c3"), parseUciMove("h10g8"), parseUciMove("a1a2"))
        )
        val frames = HistoryStore.frames(record)
        assertEquals(4, frames.size)

        // 2수를 둔 장면은 한 차례입니다 — 그 자세에서 그대로 놓아볼 수 있어야 합니다.
        val frame = frames[2]
        val draft = AnalysisBoard(frame.board, frame.turn)
        assertEquals(Side.CHO, draft.sideToMove)
        assertEquals(Fen.of(frame.board, frame.turn), Fen.of(draft.board, draft.turn))
        assertFalse("이 자세에서 둘 수 있는 수가 있어야 합니다", draft.stuck)
    }
}
