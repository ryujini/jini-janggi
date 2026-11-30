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
    fun levelsCoverEighteenGeupToNineDan() {
        val all = Level.ALL
        assertEquals(27, all.size)
        assertEquals("18급", all.first().grade)
        assertEquals("1급", all[17].grade)
        assertEquals("1단", all[18].grade)
        assertEquals("2단", all[19].grade)
        assertEquals("3단", all[20].grade)
        assertEquals("9단", all.last().grade)
        assertEquals(all.size, all.map { it.grade }.toSet().size)

        // 27단계 표 그대로인지 확인합니다(요청서의 Skill · nodes/movetime · MultiPV · 확률).
        assertEquals(0, Level.byGrade("18급").skill)
        assertEquals(25, Level.byGrade("18급").nodes)
        assertEquals(4, Level.byGrade("18급").multiPv)
        assertEquals(listOf(30, 30, 25, 15), Level.byGrade("18급").weights)
        assertEquals(2, Level.byGrade("10급").skill)
        assertEquals(650, Level.byGrade("10급").nodes)
        assertEquals(listOf(70, 20, 10), Level.byGrade("10급").weights)
        assertEquals(8, Level.byGrade("1급").skill)
        assertEquals(2, Level.byGrade("1급").multiPv)
        assertEquals(listOf(93, 7), Level.byGrade("1급").weights)
        assertEquals(10, Level.byGrade("1단").skill)
        assertEquals(25000, Level.byGrade("1단").nodes)
        assertEquals(14, Level.byGrade("4단").skill)
        assertEquals(100000, Level.byGrade("4단").nodes)
        assertEquals(15, Level.byGrade("5단").skill)
        assertEquals(300, Level.byGrade("5단").movetimeMs)
        assertEquals(null, Level.byGrade("5단").nodes)
        assertEquals(20, Level.byGrade("9단").skill)
        assertEquals(2000, Level.byGrade("9단").movetimeMs)
        assertEquals(1, Level.byGrade("9단").multiPv)

        // Skill 은 18급에서 9단으로 갈수록 줄지 않습니다.
        for (i in 1 until all.size) {
            assertTrue("${all[i].grade} 는 ${all[i - 1].grade} 보다 강해야 합니다", all[i].skill >= all[i - 1].skill)
        }
        // 같은 방식(nodes 구간 / movetime 구간) 안에서는 탐색 한도가 줄지 않습니다.
        for (i in 1 until all.size) {
            val prev = all[i - 1]
            val cur = all[i]
            if (prev.nodes != null && cur.nodes != null) assertTrue(cur.nodes!! >= prev.nodes!!)
            if (prev.movetimeMs != null && cur.movetimeMs != null) assertTrue(cur.movetimeMs!! >= prev.movetimeMs!!)
            assertTrue(cur.multiPv <= prev.multiPv)
        }
        // 확률 표는 후보 수와 길이가 같고 합이 100 입니다. 설명도 모두 있습니다.
        for (l in all) {
            assertEquals("${l.grade} 확률 개수", l.multiPv, l.weights.size)
            assertEquals("${l.grade} 확률 합", 100, l.weights.sum())
            assertTrue("${l.grade} 설명", l.blurb.isNotBlank())
            assertTrue(l.nodes != null || l.movetimeMs != null)
        }
    }

    @Test
    fun weightedPickFollowsLevelOdds() {
        val weak = Level.byGrade("18급")
        val candidates = listOf("a", "b", "c", "d")
        val rnd = kotlin.random.Random(1234)
        val counts = HashMap<String, Int>()
        repeat(20000) {
            val pick = weak.pick(candidates, rnd)!!
            counts[pick] = (counts[pick] ?: 0) + 1
        }
        // 1·2위가 가장 많고(각 30%), 4위도 15% 안팎으로 나와야 합니다.
        assertTrue(counts["a"]!! > counts["c"]!!)
        assertTrue(counts["b"]!! > counts["c"]!!)
        assertTrue(counts["c"]!! in 4200..5800)
        assertTrue(counts["d"]!! in 2400..3600)
        // 후보가 하나뿐이면 그것을 고릅니다.
        assertEquals("a", weak.pick(listOf("a"), rnd))
        assertEquals(null, weak.pick(emptyList<String>(), rnd))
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
