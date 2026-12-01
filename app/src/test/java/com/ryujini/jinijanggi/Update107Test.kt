package com.ryujini.jinijanggi

import com.ryujini.jinijanggi.game.AutoLevelRules
import com.ryujini.jinijanggi.game.AutoLevelState
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.ClockMath
import com.ryujini.jinijanggi.game.MateSearch
import com.ryujini.jinijanggi.game.Outcome
import com.ryujini.jinijanggi.game.PlayerClock
import com.ryujini.jinijanggi.game.Puzzle
import com.ryujini.jinijanggi.game.PuzzleStage
import com.ryujini.jinijanggi.game.Puzzles
import com.ryujini.jinijanggi.game.RewardProgress
import com.ryujini.jinijanggi.game.RewardRules
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.TimeControl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.0.7 에서 더한 네 가지를 지킵니다.
 *  - 자동 급수(-5~0~+5 한 점수 · 5점에서 승급/강등)
 *  - 5승 사진 보상(한 장에 5칸)
 *  - 앱을 닫아 둔 시간도 흐르는 시계
 *  - 사활 문제(모두 실제 장기 규칙에서 강제 외통수가 성립)
 */
class Update107Test {

    /* ---------------- 자동 급수 ---------------- */

    @Test
    fun fiveWinsPromoteOneGradeAndResetTheScore() {
        var state = AutoLevelRules.initial("8급")
        repeat(4) { state = AutoLevelRules.apply(state, Outcome.WIN).state }
        assertEquals("8급", state.grade)
        assertEquals(4, state.score)
        val change = AutoLevelRules.apply(state, Outcome.WIN)
        // 승급 = 더 강한 급수(숫자가 하나 작아짐)
        assertEquals("7급", change.state.grade)
        assertEquals(1, change.steps)
        assertEquals(0, change.state.score)
    }

    @Test
    fun fiveLossesDemoteOneGradeAndResetTheScore() {
        var state = AutoLevelRules.initial("8급")
        repeat(4) { state = AutoLevelRules.apply(state, Outcome.LOSE).state }
        assertEquals(-4, state.score)
        val change = AutoLevelRules.apply(state, Outcome.LOSE)
        assertEquals("9급", change.state.grade)
        assertEquals(-1, change.steps)
        assertEquals(0, change.state.score)
    }

    @Test
    fun drawChangesNothing() {
        val state = AutoLevelState("12급", -2)
        val change = AutoLevelRules.apply(state, Outcome.DRAW)
        assertEquals(state, change.state)
        assertEquals(0, change.steps)
    }

    @Test
    fun oneScoreMovesBackAndForth() {
        // 승 +1 · 패 -1 이 한 점씩 오르내립니다(0 을 사이에 두고).
        var state = AutoLevelRules.initial("6급")
        state = AutoLevelRules.apply(state, Outcome.WIN).state
        state = AutoLevelRules.apply(state, Outcome.WIN).state
        assertEquals(2, state.score)
        state = AutoLevelRules.apply(state, Outcome.LOSE).state
        assertEquals(1, state.score)
        assertEquals("6급", state.grade)
    }

    @Test
    fun gradeCannotGoBeyondEitherEnd() {
        assertEquals("9단", AutoLevelRules.raise("9단"))
        assertEquals("18급", AutoLevelRules.lower("18급"))
        var top = AutoLevelRules.initial("9단")
        repeat(5) { top = AutoLevelRules.apply(top, Outcome.WIN).state }
        assertEquals("9단", top.grade)
        assertEquals(0, top.score)
    }

    @Test
    fun autoStateRoundTripsThroughText() {
        val state = AutoLevelState("5급", -3)
        val back = AutoLevelRules.decode(AutoLevelRules.encode(state))
        assertNotNull(back)
        assertEquals(state, back)
        assertNull(AutoLevelRules.decode("이상한값"))
    }

    @Test
    fun oldAutoStateTextStillLoads() {
        // v1.0.9 까지의 "급수,승리,패배" 저장값을 이어받습니다.
        val back = AutoLevelRules.decode("8급,3,1")
        assertNotNull(back)
        assertEquals("8급", back!!.grade)
        assertEquals(2, back.score)
        // 범위를 벗어난 옛 값도 -5~+5 안으로 다듬습니다.
        assertEquals(5, AutoLevelRules.decode("8급,9,0")!!.score)
        assertEquals(-5, AutoLevelRules.decode("8급,0,9")!!.score)
    }

    /* ---------------- 5승 사진 보상 ---------------- */

    @Test
    fun fiveWinsOpenOnePhotoThenMoveToNext() {
        var p = RewardRules.INITIAL
        repeat(4) { p = RewardRules.onWin(p) }
        assertEquals(4, p.revealed)
        assertEquals("다섯 구역 중 하나만 남아 있어야 합니다", 1, (0 until RewardRules.STEPS).count { !RewardRules.isRegionRevealed(p, it) })
        p = RewardRules.onWin(p)
        assertEquals(1, p.photoIndex)
        assertEquals(0, p.revealed)
        assertEquals(1, RewardRules.completedPhotos(p))
    }

    @Test
    fun allThreePhotosCanBeCompleted() {
        var p = RewardRules.INITIAL
        repeat(RewardRules.PHOTO_COUNT * RewardRules.STEPS) { p = RewardRules.onWin(p) }
        assertTrue(RewardRules.allDone(p))
        assertEquals(RewardRules.PHOTO_COUNT, RewardRules.completedPhotos(p))
        // 다 열린 뒤에는 더 이겨도 그대로입니다.
        assertEquals(p, RewardRules.onWin(p))
        assertEquals(RewardRules.STEPS, RewardRules.currentRevealed(p))
    }

    @Test
    fun rewardProgressRoundTrips() {
        val p = RewardProgress(2, 0b10110)
        val back = RewardRules.decode(RewardRules.encode(p))
        assertEquals(p, back)
        assertEquals(RewardProgress(), RewardRules.decode(null))
    }

    /* ---------------- 앱을 닫아 둔 시간도 흐르는 시계 ---------------- */

    private val tc = TimeControl.byId("5+30x3")

    @Test
    fun elapsedTimeIsDeductedFromTheSideToMove() {
        val start = PlayerClock.fresh(tc)
        val after = ClockMath.consume(start, tc, 12_000L)
        assertNotNull(after)
        assertEquals(tc.mainMs - 12_000L, after!!.mainMs)
        assertFalse(after.inByoyomi)
    }

    @Test
    fun longAbsenceEatsByoyomiAndEndsInTimeout() {
        val start = PlayerClock.fresh(tc)
        // 제한시간 + 초읽기 3회를 모두 넘기는 시간 → 시간패(null)
        val tooLong = tc.mainMs + tc.byoyomiMs * (tc.byoyomiCount + 1)
        assertNull(ClockMath.consume(start, tc, tooLong))
    }

    @Test
    fun byoyomiPeriodsAreConsumedInOrder() {
        val start = PlayerClock.fresh(tc)
        // 제한시간 + 초읽기 한 번 + 5초 → 초읽기 2회 남고 25초 남음
        val elapsed = tc.mainMs + tc.byoyomiMs + 5_000L
        val after = ClockMath.consume(start, tc, elapsed)
        assertNotNull(after)
        assertEquals(0L, after!!.mainMs)
        assertTrue(after.inByoyomi)
        assertEquals(2, after.byoyomiLeft)
        assertEquals(tc.byoyomiMs - 5_000L, after.byoyomiMs)
    }

    @Test
    fun unlimitedClockNeverRuns() {
        val unlimited = TimeControl.byId("unlimited")
        val start = PlayerClock.fresh(unlimited)
        val after = ClockMath.consume(start, unlimited, 999_999_999L)
        assertEquals(start, after)
    }

    @Test
    fun savedGameRemembersWhenTheClockWasCaptured() {
        val board = Board.initial(
            com.ryujini.jinijanggi.game.Charim.MA_SANG_SANG_MA,
            com.ryujini.jinijanggi.game.Charim.MA_SANG_SANG_MA
        )
        val anchor = 1_800_000_000_000L
        val text = com.ryujini.jinijanggi.game.GameStore.encode(
            board = board,
            turn = Side.CHO,
            mySide = Side.CHO,
            myCharim = com.ryujini.jinijanggi.game.Charim.MA_SANG_SANG_MA,
            aiCharim = com.ryujini.jinijanggi.game.Charim.MA_SANG_SANG_MA,
            levelGrade = "10급",
            lastMove = null,
            passStreak = 0,
            choCaptured = emptyList(),
            hanCaptured = emptyList(),
            moves = emptyList(),
            timeControlId = tc.id,
            choClock = PlayerClock.fresh(tc),
            hanClock = PlayerClock.fresh(tc),
            clockAnchorAt = anchor
        )
        val g = com.ryujini.jinijanggi.game.GameStore.decode(text)
        assertNotNull(g)
        assertEquals(anchor, g!!.clockAnchorAt)
        // 2분 자리를 비웠다면 그만큼 시계가 줄어야 합니다.
        val left = ClockMath.consume(g.choClock!!, TimeControl.byId(g.timeControlId), 120_000L)
        assertNotNull(left)
        assertEquals(tc.mainMs - 120_000L, left!!.mainMs)
    }

    /* ---------------- 사활 문제 ---------------- */

    @Test
    fun everyPuzzleIsALegalPosition() {
        for (p in Puzzles.ALL) {
            val board = p.board()
            val pieces = p.pieces
            // 1) 같은 칸에 두 기물이 없습니다.
            assertEquals(pieces.size, pieces.map { it.x to it.y }.toSet().size)
            // 2) 판 안에 있습니다.
            for (pc in pieces) {
                assertTrue("${p.id}: 판 밖", pc.x in 0 until Board.WIDTH && pc.y in 0 until Board.HEIGHT)
            }
            // 3) 양쪽 궁이 정확히 하나씩 있고 각자 궁성 안에 있습니다.
            val choKing = pieces.filter { it.side == Side.CHO && it.kind == com.ryujini.jinijanggi.game.Kind.GENERAL }
            val hanKing = pieces.filter { it.side == Side.HAN && it.kind == com.ryujini.jinijanggi.game.Kind.GENERAL }
            assertEquals("${p.id}: 초 궁", 1, choKing.size)
            assertEquals("${p.id}: 한 궁", 1, hanKing.size)
            assertTrue("${p.id}: 초 궁이 궁성 밖", Rules.inPalace(Side.CHO, choKing[0].x, choKing[0].y))
            assertTrue("${p.id}: 한 궁이 궁성 밖", Rules.inPalace(Side.HAN, hanKing[0].x, hanKing[0].y))
            // 4) 빅장(두 궁이 마주 봄)이 아닙니다 — 그 자리라면 대국이 즉시 무승부입니다.
            assertFalse("${p.id}: 빅장", Rules.isBikjang(board))
            // 5) 공격 측(초) 차례로 시작하고, 수비가 이미 장군이거나 외통수가 아닙니다.
            assertFalse("${p.id}: 수비가 이미 장군", Rules.inCheck(board, Side.HAN))
            assertFalse("${p.id}: 이미 외통수", MateSearch.isMate(board, Side.HAN))
            assertTrue("${p.id}: 공격 측 둘 수 없음", Rules.hasLegalMove(board, Side.CHO))
        }
    }

    @Test
    fun everyPuzzleHasAForcedMateWithinItsLimit() {
        for (p in Puzzles.ALL) {
            val board = p.board()
            val line = MateSearch.forcedMate(board, p.attacker, p.plies)
            assertNotNull("${p.id} (${p.stage.label}): ${p.plies}수 안에 강제 외통수가 없습니다", line)
            // 정답 첫 수는 실제로 둘 수 있는 수여야 합니다.
            val first = line!!.first()
            assertTrue(
                "${p.id}: 첫 수가 불법",
                Rules.legalMoves(board, p.attacker).any {
                    it.fx == first.fx && it.fy == first.fy && it.tx == first.tx && it.ty == first.ty
                }
            )
        }
    }

    @Test
    fun puzzlesAreNotTrivialForHigherStages() {
        // 초급·중급 문제는 한 수 만에 끝나지 않아야 단계 구분이 의미가 있습니다.
        for (p in Puzzles.ALL.filter { it.stage != PuzzleStage.BEGINNER }) {
            assertNull("${p.id}: 한 수 외통수라 단계가 낮습니다", MateSearch.forcedMate(p.board(), p.attacker, 1))
        }
    }

    @Test
    fun stageLimitsMatchTheProblemCount() {
        assertEquals(1, PuzzleStage.BEGINNER.plies)
        assertEquals(3, PuzzleStage.NOVICE.plies)
        assertEquals(5, PuzzleStage.INTERMEDIATE.plies)
        assertEquals(7, PuzzleStage.ADVANCED.plies)
        assertTrue(Puzzles.byStage(PuzzleStage.BEGINNER).size >= 3)
        assertTrue(Puzzles.byStage(PuzzleStage.NOVICE).size >= 3)
        assertTrue(Puzzles.byStage(PuzzleStage.INTERMEDIATE).size >= 3)
        assertTrue(Puzzles.byStage(PuzzleStage.ADVANCED).size >= 12)
        assertEquals(Puzzles.ALL.size, Puzzles.ALL.map { it.id }.toSet().size)
    }

    @Test
    fun defenderGetsToughestDefense() {
        val p = Puzzles.byId("b1")!!
        val board = p.board()
        val reply = MateSearch.toughestDefense(board, Side.HAN, 1)
        assertNotNull(reply)
        assertTrue(
            Rules.legalMoves(board, Side.HAN).any {
                it.fx == reply!!.fx && it.fy == reply.fy && it.tx == reply.tx && it.ty == reply.ty
            }
        )
    }

    /* ---------------- 무르기 제거 확인 ---------------- */

    @Test
    fun everyPuzzleIsSolvableSymbolicPlay() {
        // 힌트를 따라 두고, 수비는 가장 질긴 응수를 두는 방식으로 끝까지 두어 봅니다.
        // 정해진 수 안에 실제로 외통수가 나와야 합니다(게임 화면의 진행과 같은 순서).
        for (p in Puzzles.ALL) {
            var board = p.board()
            var turn = p.attacker
            var used = 0
            var mated = false
            while (used < p.plies) {
                val remaining = p.plies - used
                if (turn == p.attacker) {
                    val move = MateSearch.firstWinningMove(board, p.attacker, remaining)
                    assertNotNull("${p.id}: ${used}수째에 이기는 수가 없습니다", move)
                    board = board.moved(move!!)
                    used += 1
                    if (MateSearch.isMate(board, p.defender)) {
                        mated = true
                        break
                    }
                    turn = p.defender
                } else {
                    val reply = MateSearch.toughestDefense(board, p.defender, remaining)
                    assertNotNull("${p.id}: 수비 합법수가 없습니다", reply)
                    board = board.moved(reply!!)
                    used += 1
                    turn = p.attacker
                }
            }
            assertTrue("${p.id}: 수비가 버텨서 ${p.plies}수 안에 외통수가 나지 않았습니다", mated)
        }
    }

    @Test
    fun puzzleStageLabelsAreKorean() {
        assertEquals("입문", PuzzleStage.BEGINNER.label)
        assertEquals("초급", PuzzleStage.NOVICE.label)
        assertEquals("중급", PuzzleStage.INTERMEDIATE.label)
        assertEquals("고급", PuzzleStage.ADVANCED.label)
        val p: Puzzle = Puzzles.ALL.first()
        assertEquals(Side.CHO, p.attacker)
        assertEquals(Side.HAN, p.defender)
    }
}
