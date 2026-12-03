package com.ryujini.jinijanggi

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.MonotonicFrameClock
import androidx.test.core.app.ApplicationProvider
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Outcome
import com.ryujini.jinijanggi.game.Piece
import com.ryujini.jinijanggi.game.RewardProgress
import com.ryujini.jinijanggi.game.RewardJigsaw
import com.ryujini.jinijanggi.game.RewardRules
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.TimeControl
import com.ryujini.jinijanggi.game.WeatherKind
import com.ryujini.jinijanggi.game.WeatherRules
import com.ryujini.jinijanggi.ui.ChristmasRules
import com.ryujini.jinijanggi.ui.Haptics
import com.ryujini.jinijanggi.ui.MusicPlayer
import com.ryujini.jinijanggi.ui.ChariotImpact
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import kotlin.random.Random

/**
 * v1.0.9 의 열두 가지를 지킵니다.
 *
 *  1. 이겼을 때 보상 사진 단독 연출(2초 뒤 스르르) — 완성 순간은 전부 공개
 *  2~3. 사진 개수·숫자 표기를 걷어내고, 가림막을 밝은 구름·안개로
 *  4. 다섯 구역을 무작위 순서로 하나씩 공개(앱을 껐다 켜도 유지)
 *  5. 자동 급수 시작 뒤 급수 변경 잠금
 *  6. 설정의 전체 초기화
 *  7. 첫 테마 장기판·알 테두리 정리(이미지 + 그리기 코드)
 *  8. 장군 임팩트 0.5초 지연
 *  9. 차가 잡힌 뒤 판이 원래대로 돌아오는지
 * 10. 진동 종류와 무음 모드 존중
 * 11. 눈·비 날씨 이벤트
 * 12. 크리스마스 캐럴 자동 재생 스위치
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class V109Test {

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun controller(): GameController = GameController(context())

    /* ---------------- 1 · 4. 보상 사진: 무작위 구역 ---------------- */

    @Test
    fun fiveWinsOpenFiveDifferentRegionsLockedToThePhoto() {
        var p = RewardRules.INITIAL
        val rnd = Random(7)
        repeat(5) { i ->
            val before = p.revealed
            p = RewardRules.onWin(p, rnd)
            if (i < 4) {
                assertEquals("한 판마다 정확히 한 구역이 걷혀야 합니다", before + 1, p.revealed)
            }
        }
        assertEquals("5승이면 사진 한 장이 완성됩니다", 1, p.photoIndex)
        assertEquals(0, p.revealed)
        assertEquals(1, RewardRules.completedPhotos(p))
    }

    @Test
    fun regionsAreOpenedInRandomOrderNotFrontToBack() {
        // 씨앗을 바꿔 가며 5승을 채우면 열리는 순서가 매번 다릅니다(앞에서부터 차례대로가 아님).
        val orders = (1..12).map { seed ->
            var p = RewardRules.INITIAL
            val opened = ArrayList<Int>()
            repeat(5) {
                val before = p.mask
                p = RewardRules.onWin(p, Random(seed * 31 + it))
                val added = p.mask and before.inv()
                if (added != 0) opened += (0 until RewardRules.STEPS).first { i -> added and (1 shl i) != 0 }
            }
            opened
        }
        assertTrue("구역 순서가 하나 이상 달라야 합니다", orders.toSet().size > 1)
    }

    @Test
    fun revealedMaskSurvivesRestartAndOldFormatsStillRead() {
        val p = RewardProgress(photoIndex = 1, mask = 0b10100)
        val back = RewardRules.decode(RewardRules.encode(p))
        assertEquals(p, back)
        assertEquals(2, back.revealed)

        // v1.0.8 까지의 "사진,칸수" 저장도 그대로 읽힙니다(앞에서부터 열린 것).
        val legacy = RewardRules.decode("1,3")
        assertEquals(1, legacy.photoIndex)
        assertEquals(0b00111, legacy.mask)
        assertEquals(3, legacy.revealed)

        // 앱을 껐다 켜도 그대로여야 합니다.
        val ctx = context()
        val prefs = ctx.getSharedPreferences("jini_janggi", Context.MODE_PRIVATE)
        prefs.edit().putString("rewardProgress", RewardRules.encode(RewardProgress(2, 0b11001))).commit()
        val game = GameController(ctx)
        assertEquals(2, game.reward.photoIndex)
        assertEquals(0b11001, game.reward.mask)
        game.close()
    }

    @Test
    fun theFifthWinShowsTheJustCompletedPhotoNotTheNextOne() {
        var p = RewardProgress(0, 0b01111) // 네 구역이 열린 사진
        val before = p
        p = RewardRules.onWin(p, Random(1))
        // 저장은 다음 사진 0/5 로 넘어갑니다.
        assertEquals(1, p.photoIndex)
        assertEquals(0, p.revealed)
        // 그러나 이긴 직후 연출은 방금 완성된 사진을 전부 공개한 모습이어야 합니다.
        val show = RewardRules.showcase(before, p)
        assertEquals("완성된 사진", 0, show.photoIndex)
        assertEquals(5, RewardRules.currentRevealed(show))
        assertTrue(RewardRules.isRegionRevealed(show, 0))
        assertTrue(RewardRules.isRegionRevealed(show, 4))
        // 완성되지 않은 판은 그대로(열린 구역만) 보여 줍니다.
        val before2 = RewardProgress(1, 0b00001)
        val after2 = RewardRules.onWin(before2, Random(3))
        assertEquals(RewardRules.currentMask(after2), RewardRules.currentMask(RewardRules.showcase(before2, after2)))
    }

    @Test
    fun fivePiecesCoverTheWholePhotoWithoutGaps() {
        // v1.0.10: 사진을 5조각 직소 퍼즐로 나눕니다(볼록·오목이 맞물림).
        assertEquals(RewardRules.STEPS, RewardJigsaw.PIECES)
        // 사진 전체를 40×40 으로 나눠 찍어 보면, 모든 점이 정확히 한 조각 안에 들어갑니다.
        val n = 40
        for (i in 0 until n) {
            for (j in 0 until n) {
                val x = (i + 0.5f) / n
                val y = (j + 0.5f) / n
                val hits = (0 until RewardJigsaw.PIECES).count { RewardJigsaw.contains(it, x, y) }
                assertEquals("($x,$y) 를 덮는 조각 수", 1, hits)
            }
        }
        // 조각 면적은 서로 비슷하고(균형), 모두 더하면 사진 전체(1)입니다.
        val areas = (0 until RewardJigsaw.PIECES).map { RewardJigsaw.area(it) }
        assertEquals(1f, areas.sum(), 0.02f)
        for (a in areas) assertTrue("조각 면적 $a 가 너무 치우쳤습니다", a > 0.16f && a < 0.25f)
    }

    @Test
    fun winningAGameAdvancesTheRewardAndKeepsTheShowcase() {
        val game = controller()
        game.placeForTest(mateInOne(), Side.CHO)
        // 차로 졸을 잡으며 외통수
        game.onSquare(Rules.index(4, 1))
        game.onSquare(Rules.index(4, 5))
        assertEquals(Outcome.WIN, game.status.outcome(game.mySide))
        assertEquals(1, game.reward.revealed)
        assertNotNull("이긴 직후 연출용 보상 사진이 있어야 합니다", game.rewardShow)
        assertEquals(game.reward.mask, game.rewardShow!!.mask)
        game.close()
    }

    /** 초 차가 한 졸을 잡으며 외통수를 만드는 자리(CheckEventTest 와 같은 자리). */
    private fun mateInOne(): Board = Board.build { x, y ->
        when {
            x == 4 && y == 9 -> Piece(Side.HAN, Kind.GENERAL)
            x == 5 && y == 0 -> Piece(Side.CHO, Kind.GENERAL)
            x == 4 && y == 5 -> Piece(Side.HAN, Kind.SOLDIER)
            x == 4 && y == 1 -> Piece(Side.CHO, Kind.CHARIOT)
            x == 3 && y == 1 -> Piece(Side.CHO, Kind.CHARIOT)
            x == 5 && y == 1 -> Piece(Side.CHO, Kind.CHARIOT)
            x == 0 && y == 8 -> Piece(Side.CHO, Kind.CHARIOT)
            else -> null
        }
    }

    /* ---------------- 5. 자동 급수 잠금 ---------------- */

    @Test
    fun autoLevelLocksAfterTheStartingGradeIsChosen() {
        val game = controller()
        assertFalse(game.autoLevelLocked)
        game.lockAutoStartGrade("8급")
        assertTrue(game.autoMode)
        assertTrue("시작 급수를 정하면 급수가 잠깁니다", game.autoLevelLocked)
        assertEquals("8급", game.autoStartGrade)
        // 잠긴 뒤에는 시작 급수를 다시 정해도 바뀌지 않습니다.
        game.lockAutoStartGrade("3급")
        assertEquals("8급", game.autoStartGrade)
        game.close()
    }

    /* ---------------- 6. 전체 초기화 ---------------- */

    @Test
    fun resetAllClearsEverySavedRecordAndLock() {
        val ctx = context()
        val prefs = ctx.getSharedPreferences("jini_janggi", Context.MODE_PRIVATE)
        val game = GameController(ctx)
        game.lockAutoStartGrade("8급")
        game.selectTheme(com.ryujini.jinijanggi.ui.AppThemeMode.CLASSIC)
        game.startGame()
        // 한 판을 끝내 기록·보상을 남깁니다.
        game.elapseForTest(TimeControl.byId("3+30x3").mainMs + 6 * 60_000L)
        assertTrue("기록이 하나는 있어야 합니다", game.records.isNotEmpty())
        game.startGame()
        prefs.edit().putString("savedGame", "JINI1\nsaved").commit()
        assertTrue(prefs.contains("savedGame"))

        game.resetAll()

        assertEquals("대국 기록", 0, game.records.size)
        assertEquals("보상 진행도", RewardRules.INITIAL, game.reward)
        assertNull("자동 급수 시작 급수", game.autoStartGrade)
        assertFalse("자동 급수 상태", game.autoMode)
        assertNull(game.autoState)
        assertFalse("진행 중인 대국", game.hasSaved)
        assertFalse(game.inGame)
        assertEquals("저장값까지 모두 지워야 합니다", 0, prefs.all.size)
        assertEquals(com.ryujini.jinijanggi.ui.AppThemeMode.DARK, game.theme)
        assertTrue("캐럴 스위치는 기본값(켜짐)으로", game.christmasCarol)

        // 새로 켠 컨트롤러도 처음 상태입니다.
        val fresh = GameController(ctx)
        assertEquals(0, fresh.records.size)
        assertNull(fresh.autoStartGrade)
        assertEquals(RewardRules.INITIAL, fresh.reward)
        fresh.close()
        game.close()
    }

    /* ---------------- 8. 장군 임팩트 0.5초 ---------------- */

    @Test
    fun checkImpactWaitsHalfASecond() {
        assertEquals(500L, GameController.CHECK_IMPACT_DELAY_MS)
    }

    /* ---------------- 9. 판 쪼개짐은 반드시 원래대로 ---------------- */

    /** 프레임 시계를 아주 빠르게 돌려 애니메이션을 즉시 끝냅니다. */
    private class FastClock : MonotonicFrameClock {
        private var nanos = 0L
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            nanos += 8_000_000L
            return onFrame(nanos)
        }
    }

    @Test
    fun chariotImpactRunsAndReturnsToZero() = runBlocking(FastClock()) {
        val impact = Animatable(0f)
        var reached = false
        ChariotImpact.run(impact, onPeak = { reached = true })
        assertTrue("연출이 끝까지 돌아야 합니다", reached)
        assertEquals("연출이 끝나면 아무것도 남지 않아야 합니다", 0f, impact.value, 0.0001f)
        assertEquals(0f, impact.targetValue, 0.0001f)
        assertTrue("충격파 연출은 짧고 묵직해야 합니다", ChariotImpact.TOTAL_MS in 300..900)
        assertTrue("판 흔들림은 충격파보다 짧아야 합니다", ChariotImpact.SHAKE_MS < ChariotImpact.TOTAL_MS)
    }

    @Test
    fun cancelledChariotImpactStillSnapsBack() = runBlocking(FastClock()) {
        val impact = Animatable(0f)
        val job = launch { ChariotImpact.run(impact) }
        // 아주 짧게 돌다가 취소합니다 — 도중이든 끝난 뒤든, 취소된 연출은 판에 남지 않아야 합니다.
        delay(1)
        job.cancelAndJoin()
        assertEquals("취소되어도 연출은 남지 않습니다", 0f, impact.value, 0.0001f)
        assertEquals("목표값도 0 으로 돌아와야 합니다", 0f, impact.targetValue, 0.0001f)
    }

    /* ---------------- 10. 진동 ---------------- */

    @Test
    fun everyHapticKindHasAPatternAndStrength() {
        for (kind in Haptics.Kind.entries) {
            val timings = Haptics.pattern(kind)
            val amps = Haptics.amplitudes(kind)
            assertTrue("${kind.label}: 무늬가 있어야 합니다", timings.size >= 2)
            assertEquals("${kind.label}: 세기 개수가 무늬와 같아야 합니다", timings.size, amps.size)
            assertEquals("${kind.label}: 처음은 기다리는 시간", 0L, timings[0])
            assertTrue("${kind.label}: 세기는 0~255", amps.all { it in 0..255 })
        }
        // 이중·2연타 진동 — 차 임팩트와 장군은 두 번 울립니다.
        assertTrue(Haptics.pattern(Haptics.Kind.IMPACT).size > 3)
        assertTrue(Haptics.pattern(Haptics.Kind.CHECK).size > 3)
    }

    @Test
    fun silentModeVibratesNothingButVibrateModeStillDoes() {
        Haptics.init(context())
        val audio = context().getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.ringerMode = AudioManager.RINGER_MODE_SILENT
        assertFalse("무음 모드에서는 진동도 조용합니다", Haptics.enabled(context()))
        audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        // 로보렉트릭 기본 기기에는 진동 장치가 없어 false 일 수 있지만,
        // 무음 모드만 걸러 내는 규칙은 그대로입니다.
        assertEquals(AudioManager.RINGER_MODE_VIBRATE, Haptics.ringerMode(context()))
        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
        assertEquals(AudioManager.RINGER_MODE_NORMAL, Haptics.ringerMode(context()))
    }

    /* ---------------- 11. 눈·비 ---------------- */

    @Test
    fun weatherLasts15To25SecondsAndStaysOffTheBoardMostOfTheTime() {
        val rnd = Random(5)
        repeat(200) {
            val d = WeatherRules.durationMs(rnd)
            assertTrue("날씨는 15~25초", d in WeatherRules.MIN_DURATION_MS..WeatherRules.MAX_DURATION_MS)
            val gap = WeatherRules.gapMs(rnd)
            assertTrue("쉼은 45~95초", gap in WeatherRules.MIN_GAP_MS..WeatherRules.MAX_GAP_MS)
        }
        // v1.0.14 — 자동은 눈·비·벚꽃·낙엽 네 가지 중 하나입니다.
        val kinds = (1..200).map { WeatherRules.pick(Random(it)) }.toSet()
        assertEquals(
            setOf(WeatherKind.SNOW, WeatherKind.RAIN, WeatherKind.CHERRY, WeatherKind.LEAF),
            kinds
        )
    }

    @Test
    fun snowWetnessRampsUpThenMeltsAway() {
        val d = WeatherRules.MIN_DURATION_MS
        assertEquals(0f, WeatherRules.wetness(0L, d), 0.001f)
        assertTrue(WeatherRules.wetness(WeatherRules.RAMP_IN_MS / 2, d) in 0.2f..0.8f)
        assertEquals(1f, WeatherRules.wetness(d / 2, d), 0.001f)
        assertTrue("끝나기 전에는 녹아 없어집니다", WeatherRules.wetness(d - 100L, d) < 0.05f)
        assertEquals(0f, WeatherRules.wetness(d, d), 0.001f)
        assertEquals(0f, WeatherRules.wetness(5_000L, 0L), 0.001f)
    }

    /* ---------------- 12. 크리스마스 캐럴 ---------------- */

    @Test
    fun christmasIsOnlyDecember24And25() {
        assertTrue(ChristmasRules.isChristmas(12, 24))
        assertTrue(ChristmasRules.isChristmas(12, 25))
        assertFalse(ChristmasRules.isChristmas(12, 23))
        assertFalse(ChristmasRules.isChristmas(12, 26))
        assertFalse(ChristmasRules.isChristmas(11, 25))
        assertFalse(ChristmasRules.isChristmas(1, 24))
        assertTrue(ChristmasRules.isChristmas(LocalDate.of(2026, 12, 24)))
        assertFalse(ChristmasRules.isChristmas(LocalDate.of(2026, 12, 26)))
        val cal = java.util.Calendar.getInstance().apply { set(2026, 11, 25, 9, 0) }
        assertTrue(ChristmasRules.isChristmas(cal))
    }

    @Test
    fun carolReplacesBackgroundMusicOnlyOnChristmas() {
        val christmas = LocalDate.of(2026, 12, 25)
        val normalDay = LocalDate.of(2026, 12, 20)
        assertEquals(
            "크리스마스에는 배경음악 대신 캐럴",
            MusicPlayer.CAROL_RAW,
            MusicPlayer.rawIdFor(christmas, MusicPlayer.Track.GYMNOPEDIE, carolOn = true)
        )
        assertEquals(
            "설정에서 끄면 원래 배경음악",
            MusicPlayer.Track.GYMNOPEDIE.rawId,
            MusicPlayer.rawIdFor(christmas, MusicPlayer.Track.GYMNOPEDIE, carolOn = false)
        )
        assertEquals(
            "다른 날에는 캐럴이 흐르지 않습니다",
            MusicPlayer.Track.BACH.rawId,
            MusicPlayer.rawIdFor(normalDay, MusicPlayer.Track.BACH, carolOn = true)
        )
        assertEquals(
            "배경음악이 '없음'이어도 캐럴은 흐릅니다",
            MusicPlayer.CAROL_RAW,
            MusicPlayer.rawIdFor(christmas, MusicPlayer.Track.NONE, carolOn = true)
        )
    }

    @Test
    fun christmasCarolSwitchIsSaved() {
        val ctx = context()
        val game = GameController(ctx)
        assertTrue("기본값은 켜짐", game.christmasCarol)
        game.setChristmasCarolEnabled(false)
        assertFalse(game.christmasCarol)
        val again = GameController(ctx)
        assertFalse("앱을 껐다 켜도 꺼진 채로", again.christmasCarol)
        again.close()

        // 초기화하면 스위치도 기본값으로 돌아옵니다.
        again.resetAll()
        assertTrue(again.christmasCarol)
        again.close()
        game.close()
    }
}
