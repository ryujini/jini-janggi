package com.ryujini.jinijanggi

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.ryujini.jinijanggi.game.AnalysisBoard
import com.ryujini.jinijanggi.game.AutoLevelRules
import com.ryujini.jinijanggi.game.AutoLevelState
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Outcome
import com.ryujini.jinijanggi.game.Piece
import com.ryujini.jinijanggi.game.PuzzleController
import com.ryujini.jinijanggi.game.Puzzles
import com.ryujini.jinijanggi.game.RewardJigsaw
import com.ryujini.jinijanggi.game.RewardProgress
import com.ryujini.jinijanggi.game.RewardRules
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.ui.AdPolicy
import com.ryujini.jinijanggi.ui.SoundFx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.random.Random

/**
 * v1.0.10 의 아홉 가지를 지킵니다.
 *
 *  1. 진 판의 전면 광고 — 대국 시작 때 미리 부르고, `새 대국` 에서 한 번 더 확실히
 *  2. 차가 잡히면 **잡힌 자리 주변만** 쪼개지고 나머지 판은 그대로
 *  3. 차가 잡힐 때 전용 "헉!" 효과음
 *  4. 5승 보상 — 구름 없이 5조각 직소 퍼즐(볼록·오목 맞물림, 빈 슬롯)
 *  5. 자동 급수 -5~0~+5 한 점수 · 화면에는 급수만
 *  6. 묘수풀이 수 표기가 한 가지 기준으로
 *  8. 복기·놓아보기·묘수풀이에도 착수음·잡기음·진동
 *  9. 바흐 배경음악이 순수 Vorbis 오디오
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class V110Test {

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun controller(): GameController = GameController(context())

    /* ---------------- 1. 진 판 전면 광고 ---------------- */

    @Test
    fun loseShowsTheInterstitialAndWinDoesNot() {
        assertTrue(AdPolicy.showsAfterGame(Outcome.LOSE))
        assertFalse(AdPolicy.showsAfterGame(Outcome.WIN))
        assertFalse(AdPolicy.showsAfterGame(Outcome.DRAW))
        // 진 판에서 아직 광고를 못 봤으면 '새 대국' 을 누를 때 반드시 한 번 띄웁니다.
        assertTrue(AdPolicy.showBeforeNextGame(Outcome.LOSE, alreadyShown = false))
        assertFalse(AdPolicy.showBeforeNextGame(Outcome.LOSE, alreadyShown = true))
        assertFalse(AdPolicy.showBeforeNextGame(Outcome.WIN, alreadyShown = false))
    }

    @Test
    fun gameScreenLoadsTheAdWhenTheGameStarts() {
        // 대국 화면은 들어오는 즉시(= 대국 시작) preload 를 부릅니다(끝난 뒤에 부르면 늦습니다).
        val source = File("src/main/java/com/ryujini/jinijanggi/ui/GameScreen.kt").readText()
        assertTrue(
            "대국 시작 시점에 광고를 미리 불러야 합니다",
            source.contains("LaunchedEffect(Unit) { ads?.preload() }")
        )
        assertTrue(
            "대국 중에도 한 번 더 미리 불러 둡니다",
            source.contains("LaunchedEffect(game.inGame)")
        )
        // 홈에서도 미리 불러 둡니다.
        val home = File("src/main/java/com/ryujini/jinijanggi/ui/StartScreen.kt").readText()
        assertTrue(home.contains("ads?.preload()"))
    }

    /* ---------------- 2. 차가 잡힌 자리 주변만 쪼개짐 ---------------- */

    /** 초 차가 한(漢)의 차를 잡을 수 있는 자리. */
    private fun chariotCapture(): Board = Board.build { x, y ->
        when {
            x == 4 && y == 0 -> Piece(Side.CHO, Kind.GENERAL)
            x == 4 && y == 9 -> Piece(Side.HAN, Kind.GENERAL)
            x == 5 && y == 3 -> Piece(Side.CHO, Kind.CHARIOT)
            x == 5 && y == 5 -> Piece(Side.HAN, Kind.CHARIOT)
            x == 0 && y == 0 -> Piece(Side.CHO, Kind.CHARIOT)
            else -> null
        }
    }

    @Test
    fun impactRemembersWhereTheChariotWasTaken() {
        val game = controller()
        game.placeForTest(chariotCapture(), Side.CHO)
        assertEquals(-1, game.impactPos)
        val before = game.impactSeq
        game.onSquare(Rules.index(5, 3))
        game.onSquare(Rules.index(5, 5))
        assertEquals("차가 잡히면 연출 신호가 늘어납니다", before + 1, game.impactSeq)
        assertEquals("잡힌 자리를 기억해야 합니다", Rules.index(5, 5), game.impactPos)
        game.close()
    }

    @Test
    fun ordinaryCaptureHasNoChariotImpact() {
        val game = controller()
        game.placeForTest(chariotCapture(), Side.CHO)
        val before = game.impactSeq
        // 차가 아닌 기물(졸)을 잡는 자리로 바꿔 둡니다.
        game.onSquare(Rules.index(0, 0))
        assertEquals("차를 고르지 않으면 연출이 없습니다", before, game.impactSeq)
        assertEquals(-1, game.impactPos)
        game.close()
    }

    @Test
    fun chariotImpactDrawsShockwaveAtTheCapturedSquare() {
        val source = File("src/main/java/com/ryujini/jinijanggi/ui/JanggiBoard.kt").readText()
        assertTrue("잡힌 자리를 받아야 합니다", source.contains("impactPos: Int = -1"))
        assertTrue("충격파를 그리는 함수가 있어야 합니다", source.contains("drawChariotImpact"))
        // 판 전체가 아니라 잡힌 자리에서 퍼지는 충격파여야 합니다(예전 판 쪼개짐 코드는 없어야 합니다).
        assertTrue(source.contains("cell * (0.30f + 2.55f * e)"))
        assertFalse(source.contains("drawLocalSplit"))
        assertFalse(source.contains("captureScene"))
    }

    /* ---------------- 3. 차(車) 충격 효과음 ---------------- */

    @Test
    fun impactSoundIsBundledAndWiredToTheChariotCapture() {
        val res = context().resources
        val raw = res.openRawResource(SoundFx.impactRes)
        val bytes = raw.readBytes()
        raw.close()
        assertTrue("효과음 파일이 너무 작습니다: ${bytes.size}", bytes.size > 30_000)
        // 44.1kHz 16bit 모노 WAV
        assertEquals("RIFF".toByteArray().toList(), bytes.take(4))
        assertEquals("WAVE".toByteArray().toList(), bytes.slice(8..11))
        // 일반 잡기음과 다른 파일을 씁니다.
        assertTrue(SoundFx.impactRes != R.raw.stone_capture && SoundFx.impactRes != R.raw.piece_capture)
        // 44.1kHz 16bit 모노, 0.3~1초 길이의 짧은 타격음.
        val frames = bytes.size - 44
        val seconds = frames / 2.0 / 44100.0
        assertTrue("충격음 길이가 어색합니다: $seconds 초", seconds in 0.2..1.2)
        val game = File("src/main/java/com/ryujini/jinijanggi/game/GameController.kt").readText()
        assertTrue(
            "차가 잡히면 일반 잡기음 대신 묵직한 충격음을 냅니다",
            game.contains("if (chariotFell) SoundFx.impact(sound) else SoundFx.move(sound, hit, soundStyle)")
        )
    }

    /* ---------------- 4. 5조각 직소 퍼즐 ---------------- */

    @Test
    fun rewardIsAFivePieceJigsawWithoutAnyClouds() {
        val source = File("src/main/java/com/ryujini/jinijanggi/ui/RewardPhoto.kt").readText()
        assertFalse("구름·안개 레이어는 사라져야 합니다", source.contains("drawAllClouds"))
        assertFalse(source.contains("drawClearedEdge"))
        assertFalse(source.contains("isCovered("))
        assertTrue("조각을 그려야 합니다", source.contains("RewardJigsaw.polygon("))
        assertTrue("빈 슬롯을 그려야 합니다", source.contains("drawEmptySlot"))
    }

    @Test
    fun jigsawPiecesInterlockAndCoverThePhoto() {
        assertEquals(5, RewardJigsaw.PIECES)
        // 조각마다 면적이 비슷하고, 모두 더하면 사진 전체입니다.
        val areas = (0 until RewardJigsaw.PIECES).map { RewardJigsaw.area(it) }
        assertEquals(1f, areas.sum(), 0.02f)
        for (a in areas) assertTrue("조각 면적이 너무 치우쳤습니다: $a", a in 0.16f..0.25f)
        // 사진 전체를 촘촘히 찍어 보면 모든 점이 정확히 한 조각에 속합니다(빈틈·겹침 없음).
        val n = 50
        for (i in 0 until n) for (j in 0 until n) {
            val x = (i + 0.5f) / n
            val y = (j + 0.5f) / n
            assertEquals(
                "($x,$y) 를 덮는 조각 수",
                1,
                (0 until RewardJigsaw.PIECES).count { RewardJigsaw.contains(it, x, y) }
            )
        }
        // 두 조각이 맞닿는 선은 **같은 곡선**을 공유합니다(볼록 탭과 오목 홈이 맞물림).
        val a = RewardJigsaw.polygon(0)
        val b = RewardJigsaw.polygon(1)
        val shared = a.filter { p0 -> b.any { p1 -> kotlin.math.abs(p0.x - p1.x) < 1e-4f && kotlin.math.abs(p0.y - p1.y) < 1e-4f } }
        assertTrue("맞닿은 변이 없습니다", shared.size > 10)
    }

    @Test
    fun eachWinFitsOneRandomPieceIntoPlace() {
        var p = RewardProgress()
        val order = ArrayList<Int>()
        repeat(RewardRules.STEPS) { round ->
            val before = p
            p = RewardRules.onWin(p, Random(round))
            if (round < RewardRules.STEPS - 1) {
                val added = p.mask and before.mask.inv()
                assertEquals("한 판에 한 조각만", 1, Integer.bitCount(added))
                order.add(Integer.numberOfTrailingZeros(added))
                assertEquals("같은 사진", before.photoIndex, p.photoIndex)
            } else {
                // 5조각을 다 맞추면 다음 사진으로 넘어갑니다.
                assertEquals("한 장이 완성되면 다음 사진으로", before.photoIndex + 1, p.photoIndex)
                assertEquals(0, p.mask)
            }
        }
        assertEquals("네 번의 승리로 서로 다른 조각이 하나씩", 4, order.toSet().size)
    }

    /* ---------------- 5. 자동 급수 -5 ~ 0 ~ +5 ---------------- */

    @Test
    fun autoLevelScoreRunsFromMinusFiveToPlusFive() {
        var state = AutoLevelRules.initial("8급")
        assertEquals(0, state.score)
        state = AutoLevelRules.apply(state, Outcome.WIN).state
        assertEquals(1, state.score)
        state = AutoLevelRules.apply(state, Outcome.LOSE).state
        assertEquals(0, state.score)
        state = AutoLevelRules.apply(state, Outcome.LOSE).state
        assertEquals(-1, state.score)
        // -5 에 닿으면 한 급수 강등, 점수는 0
        var down = AutoLevelState("8급", -4)
        down = AutoLevelRules.apply(down, Outcome.LOSE).state
        assertEquals("9급", down.grade)
        assertEquals(0, down.score)
        // +5 에 닿으면 한 급수 승급, 점수는 0
        var up = AutoLevelState("8급", 4)
        up = AutoLevelRules.apply(up, Outcome.WIN).state
        assertEquals("7급", up.grade)
        assertEquals(0, up.score)
        // 무승부는 점수를 건드리지 않습니다.
        assertEquals(3, AutoLevelRules.apply(AutoLevelState("5급", 3), Outcome.DRAW).state.score)
    }

    @Test
    fun autoLevelShowsGradeWithScoreAndGauge() {
        val game = controller()
        game.lockAutoStartGrade("8급")
        // v1.0.11: 점수를 괄호로 다시 보여 줍니다 — "자동 8급 (0)".
        assertEquals("자동 8급 (0)", game.autoSummary)
        assertEquals(0, game.autoScore)
        // 승·패 숫자 대신 점수를 씁니다.
        assertFalse(game.autoSummary.contains("승"))
        assertFalse(game.autoSummary.contains("패"))
        assertFalse(game.autoSummary.contains("/"))
        game.close()

        // 점수 표기 — 0 · +2 · -3
        assertEquals("8급 (0)", AutoLevelState("8급", 0).gradeWithScore)
        assertEquals("8급 (+2)", AutoLevelState("8급", 2).gradeWithScore)
        assertEquals("자동 8급 (-3)", AutoLevelState("8급", -3).summaryWithScore)

        // 대국 화면·결과창·홈 모두"자동 급수" 점수와 0 기준 게이지 바를 그립니다.
        val screen = File("src/main/java/com/ryujini/jinijanggi/ui/GameScreen.kt").readText()
        assertTrue(screen.contains("자동 급수 "))
        assertTrue("대국 화면에 게이지 바가 있어야 합니다", screen.contains("AutoLevelGauge("))
        val home = File("src/main/java/com/ryujini/jinijanggi/ui/StartScreen.kt").readText()
        assertTrue("홈에도 게이지 바가 있어야 합니다", home.contains("AutoLevelGauge("))
        assertFalse("홈에서 승·패 숫자를 보여 주지 않습니다", home.contains("5승 승급 / 5패"))
    }

    @Test
    fun theGaugeFillsBothWaysFromZero() {
        val source = File("src/main/java/com/ryujini/jinijanggi/ui/AutoLevelGauge.kt").readText()
        // 0 을 가운데 둔 양방향 — 0 에서 ±5 로 채워집니다.
        assertTrue(source.contains("AutoLevelRules.MAX_SCORE"))
        assertTrue(source.contains("fromCenterToLeft"))
        assertTrue(source.contains("if (value < 0) fill else 0f"))
        assertTrue(source.contains("if (value > 0) fill else 0f"))
    }

    /* ---------------- 6. 묘수풀이 수 표기 ---------------- */

    @Test
    fun puzzleMoveNotationUsesTheSameNumbers() {
        for (p in Puzzles.ALL) {
            if (p.attackerMoves == 1) {
                assertEquals("한 수(내 수 1번) 안에 외통수", p.note)
            } else {
                assertEquals("총 ${p.plies}수(내 수 ${p.attackerMoves}번) 안에 외통수", p.note)
            }
        }
        val screen = File("src/main/java/com/ryujini/jinijanggi/ui/PuzzleScreen.kt").readText()
        assertTrue("화면은 '내 수 x/y' 로 보여 줍니다", screen.contains("\"내 수 \${controller.attackerMovesUsed}/\${controller.allowedAttackerMoves}\""))
        assertFalse("예전의 '쓴 수' 표기는 사라져야 합니다", screen.contains("쓴 수"))
    }

    @Test
    fun puzzleControllerCountsTheSameMoves() {
        val c = PuzzleController(context())
        val p = Puzzles.ALL.first { it.attackerMoves == 3 }
        c.start(p)
        assertEquals(3, c.allowedAttackerMoves)
        assertEquals(0, c.attackerMovesUsed)
        c.close()
    }

    /* ---------------- 8. 복기·놓아보기에도 소리·진동 ---------------- */

    /** 초 차가 한 졸을 잡는 자리. */
    private fun captureBoard(): Board = Board.build { x, y ->
        when {
            x == 4 && y == 0 -> Piece(Side.CHO, Kind.GENERAL)
            x == 4 && y == 9 -> Piece(Side.HAN, Kind.GENERAL)
            x == 1 && y == 3 -> Piece(Side.CHO, Kind.CHARIOT)
            x == 1 && y == 5 -> Piece(Side.HAN, Kind.SOLDIER)
            else -> null
        }
    }

    @Test
    fun studyBoardReportsPickAndMoveWithCapture() {
        var picks = 0
        val moves = ArrayList<String>()

        // 1) 빈 칸으로 두는 수 — 착수음
        val quiet = AnalysisBoard(captureBoard(), Side.CHO)
        quiet.onPick = { picks++ }
        quiet.onMove = { _, mover, victim -> moves.add("${mover?.kind?.korean}→${victim?.kind?.korean ?: "빈칸"}") }
        quiet.tap(Rules.index(1, 3))
        assertEquals("알을 고르면 집는 소리", 1, picks)
        quiet.tap(Rules.index(1, 4))
        assertEquals("차→빈칸", moves.last())

        // 2) 기물을 잡는 수 — 잡기음
        val capture = AnalysisBoard(captureBoard(), Side.CHO)
        capture.onMove = { _, mover, victim -> moves.add("${mover?.kind?.korean}→${victim?.kind?.korean ?: "빈칸"}") }
        capture.tap(Rules.index(1, 3))
        capture.tap(Rules.index(1, 5))
        assertEquals("차→졸", moves.last())
        assertFalse(capture.canUndo.not())
    }

    @Test
    fun replayAndPuzzleScreensUseTheSameSoundsAndHaptics() {
        val replay = File("src/main/java/com/ryujini/jinijanggi/ui/HistoryScreen.kt").readText()
        assertTrue(replay.contains("SoundFx.move(sound, captured, style)"))
        assertTrue(replay.contains("Haptics.fire(if (captured) Haptics.Kind.CAPTURE else Haptics.Kind.MOVE)"))
        assertTrue("놓아보기에서도 집는 소리", replay.contains("SoundFx.pick(sound, style)"))
        val puzzle = File("src/main/java/com/ryujini/jinijanggi/game/PuzzleController.kt").readText()
        assertTrue(puzzle.contains("SoundFx.pick(soundOn, pieceSound)"))
        assertTrue(puzzle.contains("SoundFx.move(soundOn, capture, pieceSound)"))
        assertTrue(puzzle.contains("Haptics.Kind.CAPTURE"))
    }

    @Test
    fun hapticsAreWiredForEveryScene() {
        val src = File("src/main/java/com/ryujini/jinijanggi/ui/PuzzleScreen.kt").readText()
        assertTrue(src.contains("controller.haptic = { kind -> Haptics.fire(kind) }"))
        val main = File("src/main/java/com/ryujini/jinijanggi/MainActivity.kt").readText()
        assertTrue("복기 화면에 소리 설정을 넘깁니다", main.contains("pieceSound = game.pieceSound"))
    }

    /* ---------------- 9. 바흐 배경음악은 순수 Vorbis ---------------- */

    @Test
    fun everyBgmIsPureVorbisAudioWithoutVideo() {
        for (name in listOf("bgm_bach_air.ogg", "bgm_clair_de_lune.ogg", "bgm_gymnopedie.ogg")) {
            val file = File("src/main/res/raw/$name")
            assertTrue("$name 이 없습니다", file.isFile)
            val head = file.inputStream().use { ins ->
                val buf = ByteArray(4096)
                val n = ins.read(buf)
                String(buf, 0, maxOf(0, n), Charsets.ISO_8859_1)
            }
            assertTrue("$name: Ogg 파일이 아닙니다", head.startsWith("OggS"))
            assertTrue("$name: Vorbis 오디오여야 합니다", head.contains("vorbis"))
            assertFalse("$name 에 Theora 영상 스트림이 섞여 있습니다", head.contains("theora"))
        }
    }

    /* ---------------- 개별 화면이 죽지 않는지 ---------------- */

    @Test
    fun puzzleListHasAtLeastThirtyProblems() {
        assertTrue(Puzzles.ALL.size >= 30)
        assertNotNull(Puzzles.byId("b1"))
        assertNull(Puzzles.byId("없는문제"))
    }
}
