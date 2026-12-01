package com.ryujini.jinijanggi

import com.ryujini.jinijanggi.game.MateSearch
import com.ryujini.jinijanggi.game.PuzzleStage
import com.ryujini.jinijanggi.game.Puzzles
import com.ryujini.jinijanggi.game.RewardProgress
import com.ryujini.jinijanggi.game.RewardRules
import com.ryujini.jinijanggi.game.Rules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

/**
 * v1.0.12 — **고급 사활(묘수풀이)** 과 **완성한 보상 사진 다시 보기(사진첩)** 를 지킵니다.
 *
 *  1. 버전이 1.0.13(versionCode 15)입니다.
 *  2. `고급` 단계는 총 7수(내 수 4번)이고, 문제가 12개 이상입니다.
 *     - 모든 고급 문제는 정확히 7수에 외통수, 5수로 줄이면 외통수가 사라집니다(깊이가 정확).
 *     - 힌트를 따라 두고 수비가 **가장 오래 버티는** 응수를 둬도 내 수 4번을 다 써서 외통수가 됩니다.
 *     - 차·포·마·졸을 골고루 쓰고, 마후포·외길·졸 희생 같은 주제가 들어 있습니다.
 *  3. 보상 사진첩 — 완성한 사진만 꺼내 볼 수 있고, 지금 맞추는 사진은 사진첩에 들어가지 않습니다.
 *     저장·불러오기를 거쳐도 사진첩 목록이 그대로입니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class V112Test {

    /* ---------------- 1. 버전 ---------------- */

    @Test
    fun versionIs112() {
        assertEquals("versionCode", 15, BuildConfig.VERSION_CODE)
        assertEquals("1.0.13", BuildConfig.VERSION_NAME)
    }

    /* ---------------- 2. 고급 사활 ---------------- */

    @Test
    fun advancedStageIsSevenPlies() {
        assertEquals("고급", PuzzleStage.ADVANCED.label)
        assertEquals(7, PuzzleStage.ADVANCED.plies)
        assertTrue(
            "고급 안내문에 7수·내 수 4번이 보여야 합니다: " + PuzzleStage.ADVANCED.note,
            PuzzleStage.ADVANCED.note.contains("7수") && PuzzleStage.ADVANCED.note.contains("4번")
        )
    }

    @Test
    fun atLeastTwelveAdvancedPuzzles() {
        val advanced = Puzzles.byStage(PuzzleStage.ADVANCED)
        assertTrue("고급 문제가 12개 미만입니다: ${advanced.size}", advanced.size >= 12)
        assertEquals("고급 문제 id 가 겹칩니다", advanced.size, advanced.map { it.id }.toSet().size)
        for (p in advanced) {
            assertEquals("${p.id}: 고급인데 단계가 다릅니다", PuzzleStage.ADVANCED, p.stage)
            assertEquals("${p.id}: 내 수 횟수", 4, p.attackerMoves)
            assertTrue("${p.id}: '총 7수(내 수 4번)' 로 보여야 합니다", p.note.contains("7수") && p.note.contains("4번"))
        }
    }

    @Test
    fun advancedPuzzleDepthIsExact() {
        for (p in Puzzles.byStage(PuzzleStage.ADVANCED)) {
            val board = p.board()
            assertNotNull(
                "${p.id}: 7수 안에 강제 외통수가 없습니다",
                MateSearch.forcedMate(board, p.attacker, 7)
            )
            assertNull(
                "${p.id}: 5수 만에 끝나므로 고급이 아닙니다",
                MateSearch.forcedMate(board, p.attacker, 5)
            )
        }
    }

    /**
     * 수비가 가장 오래 버티는 응수를 고르는지 — 모든 문제가 **정해 둔 내 수를 꽉 채워** 외통수가 됩니다.
     * (예전에는 오히려 빨리 지는 응수를 골라서, 중급·고급 문제가 안내한 수보다 짧게 끝났습니다.)
     */
    @Test
    fun everyPuzzleUsesEveryAttackerMove() {
        for (p in Puzzles.ALL) {
            var board = p.board()
            var used = 0
            var attackerMoves = 0
            var mated = false
            while (used < p.plies) {
                val move = MateSearch.firstWinningMove(board, p.attacker, p.plies - used)
                assertNotNull("${p.id}: ${used + 1}수째에 이기는 수가 없습니다", move)
                board = board.moved(move!!)
                used += 1
                attackerMoves += 1
                if (MateSearch.isMate(board, p.defender)) {
                    mated = true
                    break
                }
                val reply = MateSearch.toughestDefense(board, p.defender, p.plies - used)
                assertNotNull("${p.id}: 수비 합법수가 없습니다", reply)
                board = board.moved(reply!!)
                used += 1
            }
            assertTrue("${p.id}: 정해 둔 수 안에 외통수가 나오지 않았습니다", mated)
            assertEquals(
                "${p.id}: 수비가 일찍 무너져 내 수 ${p.attackerMoves}번을 다 쓰지 않습니다",
                p.attackerMoves,
                attackerMoves
            )
        }
    }

    @Test
    fun advancedPuzzlesCoverTheHardThemes() {
        val advanced = Puzzles.byStage(PuzzleStage.ADVANCED)
        val titles = advanced.joinToString(" ") { it.title }
        for (keyword in listOf("마후포", "외길", "졸 희생", "대기수", "사냥", "차")) {
            assertTrue("고급 주제 '$keyword' 문제가 없습니다", titles.contains(keyword))
        }
        // 네 가지 기물(차·포·마·졸)이 모두 공격에 등장합니다.
        val kinds = advanced.flatMap { p -> p.pieces.filter { it.side == p.attacker }.map { it.kind } }.toSet()
        for (kind in listOf(
            com.ryujini.jinijanggi.game.Kind.CHARIOT,
            com.ryujini.jinijanggi.game.Kind.CANNON,
            com.ryujini.jinijanggi.game.Kind.HORSE,
            com.ryujini.jinijanggi.game.Kind.SOLDIER
        )) {
            assertTrue("고급 문제에 ${kind.korean} 이(가) 없습니다", kinds.contains(kind))
        }
        // 사를 베는 문제가 최소 둘은 됩니다 — 차·포로 사를 떼어 내는 맛.
        val advisorKills = advanced.count { p ->
            var board = p.board()
            var used = 0
            var killed = false
            while (used < p.plies) {
                val move = MateSearch.firstWinningMove(board, p.attacker, p.plies - used) ?: break
                val target = board.at(move.tx, move.ty)
                if (target != null && target.side == p.defender &&
                    target.kind == com.ryujini.jinijanggi.game.Kind.ADVISOR
                ) {
                    killed = true
                }
                board = board.moved(move)
                used += 1
                if (MateSearch.isMate(board, p.defender)) break
                val reply = MateSearch.toughestDefense(board, p.defender, p.plies - used) ?: break
                board = board.moved(reply)
                used += 1
            }
            killed
        }
        assertTrue("고급 문제에 사를 베는 문제가 둘 이상이어야 합니다: $advisorKills", advisorKills >= 2)
    }

    @Test
    fun advancedPuzzlesAreLegalPositions() {
        for (p in Puzzles.byStage(PuzzleStage.ADVANCED)) {
            val board = p.board()
            assertEquals("${p.id}: 같은 칸에 두 기물", p.pieces.size, p.pieces.map { it.x to it.y }.toSet().size)
            assertEquals("${p.id}: 궁은 둘", 2, p.pieces.count { it.kind == com.ryujini.jinijanggi.game.Kind.GENERAL })
            for (k in p.pieces.filter { it.kind == com.ryujini.jinijanggi.game.Kind.GENERAL }) {
                assertTrue("${p.id}: 궁이 궁성 밖", Rules.inPalace(k.side, k.x, k.y))
            }
            assertTrue("${p.id}: 빅장", !Rules.isBikjang(board))
            assertTrue("${p.id}: 수비가 이미 장군", !Rules.inCheck(board, p.defender))
            assertTrue("${p.id}: 공격이 이미 장군", !Rules.inCheck(board, p.attacker))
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
                        "${p.id}: ${side.korean} ${kind.korean} 이(가) 너무 많습니다",
                        p.pieces.count { it.side == side && it.kind == kind } <= max
                    )
                }
            }
        }
    }

    /* ---------------- 3. 보상 사진첩 ---------------- */

    private fun afterWins(count: Int, seed: Int = 7): RewardProgress {
        var p = RewardProgress()
        val random = Random(seed)
        repeat(count) { p = RewardRules.onWin(p, random) }
        return p
    }

    @Test
    fun albumIsEmptyUntilTheFirstPhotoIsComplet() {
        val start = RewardProgress()
        assertEquals(emptyList<Int>(), RewardRules.completedPhotoIndices(start))
        assertEquals("완성한 보상 (0장)", RewardRules.albumLabel(start))
        assertNull("아직 안 끝난 사진은 사진첩에 없습니다", RewardRules.albumPhoto(start, 0))
        assertNull(RewardRules.albumPhoto(start, -1))
    }

    @Test
    fun albumHoldsOnlyCompletedPhotos() {
        // 네 판 이기면 아직 첫 사진이 완성되기 전입니다(조각 4개).
        val four = afterWins(4)
        assertEquals(0, RewardRules.completedPhotos(four))
        assertEquals(emptyList<Int>(), RewardRules.completedPhotoIndices(four))
        assertNull("지금 맞추는 사진은 사진첩에 넣지 않습니다", RewardRules.albumPhoto(four, 0))

        // 다섯 판 — 첫 사진 완성.
        val five = afterWins(5)
        assertEquals(listOf(0), RewardRules.completedPhotoIndices(five))
        assertEquals("완성한 보상 (1장)", RewardRules.albumLabel(five))
        val first = RewardRules.albumPhoto(five, 0)
        assertNotNull(first)
        assertEquals(0, RewardRules.currentPhoto(first!!))
        assertEquals(RewardRules.FULL_MASK, RewardRules.currentMask(first))
        assertEquals(5, RewardRules.currentRevealed(first))
        assertNull("두 번째 사진은 아직입니다", RewardRules.albumPhoto(five, 1))

        // 열 판 — 두 장.
        val ten = afterWins(10)
        assertEquals(listOf(0, 1), RewardRules.completedPhotoIndices(ten))
        assertEquals("완성한 보상 (2장)", RewardRules.albumLabel(ten))
        assertNotNull(RewardRules.albumPhoto(ten, 1))

        // 열다섯 판 — 세 장 모두.
        val all = afterWins(15)
        assertTrue(RewardRules.allDone(all))
        assertEquals(listOf(0, 1, 2), RewardRules.completedPhotoIndices(all))
        assertEquals("완성한 보상 (3장)", RewardRules.albumLabel(all))
        for (i in 0 until RewardRules.PHOTO_COUNT) {
            val photo = RewardRules.albumPhoto(all, i)
            assertNotNull("${i + 1}번째 사진이 사진첩에 없습니다", photo)
            assertEquals(5, RewardRules.currentRevealed(photo!!))
        }
        assertNull("없는 사진은 꺼낼 수 없습니다", RewardRules.albumPhoto(all, RewardRules.PHOTO_COUNT))
    }

    @Test
    fun albumSurvivesSaveAndLoad() {
        val ten = afterWins(10)
        val back = RewardRules.decode(RewardRules.encode(ten))
        assertEquals(ten, back)
        assertEquals(RewardRules.completedPhotoIndices(ten), RewardRules.completedPhotoIndices(back))
        assertEquals(RewardRules.albumLabel(ten), RewardRules.albumLabel(back))
    }

    @Test
    fun albumLabelsReadNaturally() {
        assertEquals("1번째 사진", RewardRules.photoLabel(0))
        assertEquals("2번째 사진", RewardRules.photoLabel(1))
        assertEquals("3번째 사진", RewardRules.photoLabel(2))
    }
}
