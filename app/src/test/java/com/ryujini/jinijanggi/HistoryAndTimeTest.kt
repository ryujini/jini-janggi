package com.ryujini.jinijanggi

import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.GameRecord
import com.ryujini.jinijanggi.game.GameStatus
import com.ryujini.jinijanggi.game.GameStore
import com.ryujini.jinijanggi.game.HistoryStore
import com.ryujini.jinijanggi.game.Level
import com.ryujini.jinijanggi.game.Move
import com.ryujini.jinijanggi.game.Outcome
import com.ryujini.jinijanggi.game.PlayerClock
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.TimeControl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.0.2 에서 늘어난 급수·대국 시간·대국이력이 저장/복원에서 어긋나지 않는지 확인합니다. */
class HistoryAndTimeTest {

    @Test
    fun levelsCoverEighteenGeupToThreeDan() {
        val all = Level.ALL
        assertEquals(21, all.size)
        assertEquals("18급", all.first().grade)
        assertEquals("1급", all[17].grade)
        assertEquals("초단", all[18].grade)
        assertEquals("2단", all[19].grade)
        assertEquals("3단", all[20].grade)
        assertEquals(all.size, all.map { it.grade }.toSet().size)

        // 18급 → 1급 으로 갈수록 조금씩 강해져야 합니다.
        for (i in 1 until 18) {
            assertTrue("${all[i].grade} 는 ${all[i - 1].grade} 보다 강해야 합니다", all[i].skill >= all[i - 1].skill)
            assertTrue(all[i].movetimeMs >= all[i - 1].movetimeMs)
        }
        for (i in 0 until 18) assertTrue(all[i].limitStrength)
        for (i in 18 until 21) assertFalse(all[i].limitStrength)
    }

    @Test
    fun defaultTimeControlIsThreeMinutesWithThreeByoyomi() {
        assertEquals(3 * 60_000L, TimeControl.DEFAULT.mainMs)
        assertEquals(30_000L, TimeControl.DEFAULT.byoyomiMs)
        assertEquals(3, TimeControl.DEFAULT.byoyomiCount)
        assertEquals(4, TimeControl.OPTIONS.size)
        assertEquals(TimeControl.DEFAULT, TimeControl.byId(null))
        assertTrue(TimeControl.byId("unlimited").unlimited)
        assertEquals(TimeControl.DEFAULT, TimeControl.byId("없는값"))
    }

    @Test
    fun clockFormatAndDisplay() {
        assertEquals("3:00", PlayerClock.format(180_000L))
        assertEquals("0:09", PlayerClock.format(9_000L))
        assertEquals("0:00", PlayerClock.format(-500L))
        assertEquals("0:01", PlayerClock.format(1L))
        val inByo = PlayerClock(0L, 2, 23_000L, true)
        assertEquals(23_000L, inByo.displayMs)
        val fresh = PlayerClock.fresh(TimeControl.DEFAULT)
        assertEquals(180_000L, fresh.displayMs)
        assertEquals(3, fresh.byoyomiLeft)
        assertFalse(fresh.inByoyomi)
    }

    @Test
    fun outcomeFollowsMySide() {
        val choWin = GameStatus(com.ryujini.jinijanggi.game.EndKind.CHECKMATE, Side.CHO, "초 승", "")
        assertEquals(Outcome.WIN, choWin.outcome(Side.CHO))
        assertEquals(Outcome.LOSE, choWin.outcome(Side.HAN))
        val draw = GameStatus(com.ryujini.jinijanggi.game.EndKind.BIKJANG, null, "무승부", "")
        assertEquals(Outcome.DRAW, draw.outcome(Side.CHO))
        assertTrue(choWin.over)
        assertFalse(GameStatus.PLAYING.over)
    }

    private fun sampleRecord(id: Long): GameRecord {
        val moves = listOf(
            Move(4, 3, 4, 4),   // 초 졸 앞으로
            Move(4, 6, 4, 5),   // 한 졸 앞으로
            Move(1, 2, 1, 5)    // 초 포가 한 졸을 잡음
        )
        return GameRecord(
            id = id,
            timeMs = 1_800_000_000_000L + id,
            mySide = Side.CHO,
            levelLabel = "10급",
            outcome = Outcome.WIN,
            title = "초 승",
            myCharim = Charim.MA_SANG_SANG_MA,
            aiCharim = Charim.SANG_MA_SANG_MA,
            moves = moves
        )
    }

    @Test
    fun historyRoundTrip() {
        val a = sampleRecord(1)
        val b = sampleRecord(2).copy(outcome = Outcome.LOSE, title = "한 승", mySide = Side.HAN)
        val text = HistoryStore.encode(listOf(a, b))

        val back = HistoryStore.decode(text)
        assertEquals(2, back.size)
        val first = back.first { it.id == 1L }
        assertEquals(Side.CHO, first.mySide)
        assertEquals("10급", first.levelLabel)
        assertEquals(Outcome.WIN, first.outcome)
        assertEquals(Charim.SANG_MA_SANG_MA, first.aiCharim)
        assertEquals(3, first.moveCount)
        assertEquals(a.moves.map { it.uci() }, first.moves.map { it.uci() })
        assertEquals(1_800_000_000_001L, first.timeMs)

        val second = back.first { it.id == 2L }
        assertEquals(Outcome.LOSE, second.outcome)
        assertEquals(Side.HAN, second.mySide)
    }

    @Test
    fun brokenHistoryGivesEmptyList() {
        assertTrue(HistoryStore.decode(null).isEmpty())
        assertTrue(HistoryStore.decode("").isEmpty())
        assertTrue(HistoryStore.decode("garbage").isEmpty())
        assertTrue(HistoryStore.decode("JINIH1\nbroken|line").isEmpty())
    }

    @Test
    fun historyKeepsNewestFirstAndIsCapped() {
        var list = emptyList<GameRecord>()
        for (i in 1..130) list = HistoryStore.prepend(sampleRecord(i.toLong()), list)
        assertEquals(100, list.size)
        assertEquals(130L, list.first().id)
        assertEquals(31L, list.last().id)
    }

    @Test
    fun replayFramesWalkFromStartToFinalPosition() {
        val record = sampleRecord(7)
        val frames = HistoryStore.frames(record)
        assertEquals(record.moveCount + 1, frames.size)

        // 0번은 시작 판
        assertEquals(
            com.ryujini.jinijanggi.game.Fen.of(Board.initial(record.myCharim, record.aiCharim), Side.CHO),
            com.ryujini.jinijanggi.game.Fen.of(frames[0].board, frames[0].turn)
        )
        assertNull(frames[0].lastMove)

        // 마지막 장면은 세 수를 둔 판 — 포가 한 졸을 잡았습니다.
        val last = frames.last()
        assertEquals(com.ryujini.jinijanggi.game.Kind.CANNON, last.board.at(1, 5)?.kind)
        assertEquals(record.moves.last().uci(), last.lastMove?.uci())
        assertEquals(Side.HAN, last.turn)
    }

    @Test
    fun savedGameCarriesTimeControlAndClocks() {
        val board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        val text = GameStore.encode(
            board = board,
            turn = Side.CHO,
            mySide = Side.CHO,
            myCharim = Charim.MA_SANG_SANG_MA,
            aiCharim = Charim.MA_SANG_SANG_MA,
            levelGrade = "5급",
            lastMove = null,
            passStreak = 0,
            choCaptured = emptyList(),
            hanCaptured = emptyList(),
            moves = emptyList(),
            timeControlId = "5+30x3",
            choClock = PlayerClock(120_000L, 3, 30_000L, false),
            hanClock = PlayerClock(0L, 1, 12_500L, true)
        )
        val restored = GameStore.decode(text)!!
        assertEquals("5+30x3", restored.timeControlId)
        assertEquals(120_000L, restored.choClock?.mainMs)
        assertEquals(3, restored.choClock?.byoyomiLeft)
        assertEquals(0L, restored.hanClock?.mainMs)
        assertEquals(1, restored.hanClock?.byoyomiLeft)
        assertEquals(12_500L, restored.hanClock?.byoyomiMs)
        assertTrue(restored.hanClock!!.inByoyomi)
    }

    @Test
    fun oldSaveWithoutClockStillLoads() {
        val board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        val text = GameStore.encode(
            board = board,
            turn = Side.CHO,
            mySide = Side.CHO,
            myCharim = Charim.MA_SANG_SANG_MA,
            aiCharim = Charim.MA_SANG_SANG_MA,
            levelGrade = Level.ALL[6].grade,
            lastMove = null,
            passStreak = 0,
            choCaptured = emptyList(),
            hanCaptured = emptyList(),
            moves = emptyList()
        ).lines().filterNot { it.startsWith("time=") || it.startsWith("choClock=") || it.startsWith("hanClock=") }
            .joinToString("\n")

        val restored = GameStore.decode(text)!!
        assertEquals(TimeControl.DEFAULT.id, restored.timeControlId)
        assertNull(restored.choClock)
        assertNull(restored.hanClock)
    }
}
