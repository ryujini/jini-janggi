package com.ryujini.jinijanggi

import com.ryujini.jinijanggi.game.MateSearch
import com.ryujini.jinijanggi.game.Puzzles
import com.ryujini.jinijanggi.game.Rules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 사활 문제집 자체의 검증 — 엔진 없이 도는 규칙 검사입니다.
 *
 *  ① 정해진 반수 안에 강제 외통수가 있고, 한 수 줄이면 사라지는지(정확한 깊이)
 *  ② 배치가 장기 규칙에 맞는지(궁성·빅장·중복·기물 수·수비가 이미 장군이 아님)
 *  ③ 단계별 문제 수와 주제(차포 협공·마후포·귀마·중포·사 유인·졸 마무리)가 골고루 있는지
 */
class PuzzleSetTest {

    @Test
    fun puzzleDepthIsExact() {
        for (p in Puzzles.ALL) {
            val board = p.board()
            val line = MateSearch.forcedMate(board, p.attacker, p.plies)
            assertNotNull("${p.id}: ${p.plies}수 안에 강제 외통수가 없습니다", line)
            if (p.plies > 1) {
                assertEquals(
                    "${p.id}: ${p.plies - 2}수 만에 끝나므로 한 단계 어렵게 적혀 있습니다",
                    null,
                    MateSearch.forcedMate(board, p.attacker, p.plies - 2)
                )
            }
        }
    }

    @Test
    fun enoughPuzzlesForEveryStage() {
        assertTrue("문제가 30개 이상이어야 합니다: ${Puzzles.ALL.size}", Puzzles.ALL.size >= 30)
        for (stage in com.ryujini.jinijanggi.game.PuzzleStage.entries) {
            assertTrue("${stage.label} 문제가 너무 적습니다", Puzzles.byStage(stage).size >= 8)
        }
        assertEquals(Puzzles.ALL.size, Puzzles.ALL.map { it.id }.toSet().size)
        val titles = Puzzles.ALL.joinToString(" ") { it.title }
        for (keyword in listOf("차포 협공", "마후포", "귀마", "중포", "사 유인", "졸")) {
            assertTrue("주제 '$keyword' 문제가 없습니다", titles.contains(keyword))
        }
    }

    @Test
    fun everyPuzzleIsALegalJanggiPosition() {
        for (p in Puzzles.ALL) {
            val board = p.board()
            // 같은 칸에 두 기물이 없습니다.
            assertEquals(p.pieces.size, p.pieces.map { it.x to it.y }.toSet().size)
            // 양쪽 궁이 하나씩, 각자 궁성 안에 있습니다.
            val kings = p.pieces.filter { it.kind == com.ryujini.jinijanggi.game.Kind.GENERAL }
            assertEquals("${p.id}: 궁은 둘", 2, kings.size)
            for (k in kings) assertTrue("${p.id}: 궁이 궁성 밖", Rules.inPalace(k.side, k.x, k.y))
            // 빅장이 아니고, 수비가 이미 장군도 아닙니다.
            assertFalse("${p.id}: 빅장", Rules.isBikjang(board))
            assertFalse("${p.id}: 수비가 이미 장군", Rules.inCheck(board, p.defender))
            assertFalse("${p.id}: 공격 측이 이미 장군", Rules.inCheck(board, p.attacker))
            // 장기에서 쓸 수 있는 기물 수를 넘지 않습니다.
            for (side in com.ryujini.jinijanggi.game.Side.entries) {
                for ((kind, max) in listOf(
                    com.ryujini.jinijanggi.game.Kind.CHARIOT to 2,
                    com.ryujini.jinijanggi.game.Kind.CANNON to 2,
                    com.ryujini.jinijanggi.game.Kind.HORSE to 2,
                    com.ryujini.jinijanggi.game.Kind.ELEPHANT to 2,
                    com.ryujini.jinijanggi.game.Kind.ADVISOR to 2,
                    com.ryujini.jinijanggi.game.Kind.SOLDIER to 5
                )) {
                    assertTrue(
                        "${p.id}: ${side.korean} ${kind.korean} 이 너무 많습니다",
                        p.pieces.count { it.side == side && it.kind == kind } <= max
                    )
                }
            }
        }
    }

    @Test
    fun puzzleNotesUseTheSameNumbersAsTheLimit() {
        for (p in Puzzles.ALL) {
            val expected = if (p.attackerMoves == 1) "한 수(내 수 1번) 안에 외통수"
            else "총 ${p.plies}수(내 수 ${p.attackerMoves}번) 안에 외통수"
            assertEquals("${p.id}: 표기 불일치", expected, p.note)
            assertEquals("${p.id}: (수+1)/2", (p.plies + 1) / 2, p.attackerMoves)
        }
    }
}
