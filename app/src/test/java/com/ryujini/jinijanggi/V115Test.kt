package com.ryujini.jinijanggi

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.EndKind
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Piece
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.TimeControl
import com.ryujini.jinijanggi.game.aiWaitMs
import com.ryujini.jinijanggi.net.NetworkPolicy
import com.ryujini.jinijanggi.update.UpdateChecker
import com.ryujini.jinijanggi.update.UpdateDownloadService
import com.ryujini.jinijanggi.update.UpdateDownloadState
import com.ryujini.jinijanggi.update.UpdateDownloadStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

/**
 * v1.0.15 — 공통 수정 3건 + 지니장기 전용 수정 6건을 지킵니다.
 *
 *  공통 1. 설정 › **외부 인터넷 연결 허용** (기본 켜짐, 끄면 업데이트·광고·모든 외부 통신 차단)
 *  공통 2. 앱 시작 자동 업데이트 확인·백그라운드 내려받기 완료 설치 알림이 스위치와 함께 움직임
 *  공통 3. Gemini·온디바이스 LLM 이 남아 있지 않음
 *  전용 1. 차(車) 잡힐 때 판 쪼개짐 → 충격파 임팩트로 교체
 *  전용 2. 마지막 수 강조를 알 위에 얹어 한눈에 띄게
 *  전용 3. AI 착수 템포 — 초반은 빠르게, 중반은 사용자 속도에 맞춰
 *  전용 4. 장군 임팩트가 끝난 뒤에 AI 가 다음 수를 둠
 *  전용 5. 남은 기물 점수가 10점 이하가 되면 자동 점수 계산으로 대국 종료
 *  전용 6. 차 잡힐 때 효과음도 묵직한 타격음으로 교체
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class V115Test {

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun prefs() = context().getSharedPreferences(NetworkPolicy.PREFS, Context.MODE_PRIVATE)

    private fun mainSource(): List<File> =
        File("src/main/java").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    private fun source(path: String): String =
        File("src/main/java/com/ryujini/jinijanggi/$path").readText()

    @After
    fun tearDown() {
        // 다른 시험에 스위치 값이 새지 않게 처음(켜짐)으로 돌려 둡니다.
        prefs().edit().clear().commit()
        NetworkPolicy.load(context())
        UpdateDownloadStore.reset()
    }

    /* ================= 공통 1. 외부 인터넷 연결 허용 ================= */

    @Test
    fun internetIsAllowedByDefault() {
        prefs().edit().clear().commit()
        NetworkPolicy.load(context())
        assertTrue("기본값은 켜짐이어야 합니다", NetworkPolicy.isAllowed())

        val game = GameController(context())
        assertTrue("대국 화면도 기본값을 켜짐으로 봅니다", game.internetAllowed)
        game.close()
    }

    @Test
    fun turningInternetOffIsSavedAndBlocksEveryOutsideCall() {
        val game = GameController(context())
        game.setInternetAllowed(false)

        assertFalse(game.internetAllowed)
        assertFalse("값이 저장되어야 합니다", prefs().getBoolean(NetworkPolicy.KEY, true))

        // 1) 업데이트 확인은 네트워크로 나가지 않고 곧바로 실패합니다.
        try {
            UpdateChecker.fetchLatest(500)
            fail("연결이 꺼져 있는데 업데이트를 확인했습니다")
        } catch (e: IOException) {
            assertTrue("이유를 알려 줘야 합니다: ${e.message}", e.message.orEmpty().contains("외부 인터넷"))
        }

        // 2) 내려받기 서비스도 시작하지 않습니다.
        UpdateDownloadService.start(context(), "9.9.9", "https://example.invalid/x.apk")
        assertTrue(
            "연결이 꺼져 있으면 내려받기 상태가 그대로여야 합니다",
            UpdateDownloadStore.state.value is UpdateDownloadState.Idle
        )

        // 다시 켜면 값이 바로 저장됩니다.
        game.setInternetAllowed(true)
        assertTrue(game.internetAllowed)
        assertTrue(prefs().getBoolean(NetworkPolicy.KEY, true))
        game.close()
    }

    @Test
    fun everyOutsideCallChecksTheSwitch() {
        // 앱 시작 확인·내려받기 서비스·광고·업데이트 권유가 모두 같은 값을 봅니다.
        assertTrue(source("update/UpdateAutoCheck.kt").contains("NetworkPolicy.isAllowed()"))
        assertTrue(source("update/UpdateDownloadService.kt").contains("NetworkPolicy.isAllowed()"))
        assertTrue(source("update/UpdateChecker.kt").contains("NetworkPolicy.isAllowed()"))
        assertTrue(source("ui/Ads.kt").contains("NetworkPolicy.isAllowed()"))
        assertTrue(source("ui/AutoUpdatePrompt.kt").contains("NetworkPolicy.isAllowed()"))
        // 광고 SDK 초기화도 켜져 있을 때만.
        assertTrue(File("src/main/java/com/ryujini/jinijanggi/MainActivity.kt").readText()
            .contains("initAdsIfAllowed"))
    }

    @Test
    fun settingsShowTheInternetSwitch() {
        val settings = source("ui/SettingsDialog.kt")
        assertTrue("스위치가 있어야 합니다", settings.contains("testTag(\"internetSwitch\")"))
        assertTrue(settings.contains("외부 인터넷 연결 허용"))
        assertTrue("안내 문구", settings.contains("대국·복기·사활·사진첩"))
        assertTrue("스위치를 게임 상태에 연결", settings.contains("game.setInternetAllowed(it)"))
        // 꺼져 있으면 업데이트 확인 버튼 대신 안내를 보여 줍니다.
        assertTrue(settings.contains("외부 인터넷 연결이 꺼져 있어 업데이트를 확인하지 않습니다"))
    }

    @Test
    fun fullResetTurnsTheSwitchBackOn() {
        NetworkPolicy.set(context(), false)
        val game = GameController(context())
        game.resetAll()

        assertTrue("전체 초기화 뒤에는 처음(켜짐)으로", NetworkPolicy.isAllowed())
        assertFalse("저장값도 지워져야 합니다", prefs().contains(NetworkPolicy.KEY))
        game.close()
    }

    /* ================= 공통 2. 자동 업데이트 · 설치 알림 ================= */

    @Test
    fun autoUpdateStopsWhenInternetIsOffAndRestartsWhenOn() {
        val auto = source("update/UpdateAutoCheck.kt")
        assertTrue("켜짐 값 확인", auto.contains("if (!NetworkPolicy.isAllowed()) return"))
        assertTrue("스위치를 다시 켜면 바로 확인하는 문", auto.contains("fun checkNow("))

        val main = File("src/main/java/com/ryujini/jinijanggi/MainActivity.kt").readText()
        assertTrue("스위치가 바뀌면 정리/재확인", main.contains("onInternetAllowedChanged"))
        assertTrue("켜짐 → 바로 확인", main.contains("UpdateAutoCheck.checkNow(this)"))
        assertTrue("꺼짐 → 내려받기 취소", main.contains("UpdateDownloadService.cancel(this)"))
    }

    @Test
    fun backgroundDownloadStillShowsAnInstallNotification() {
        val service = source("update/UpdateDownloadService.kt")
        // 다 받으면 '설치 준비 완료' 알림 + 설치 버튼(알림을 누르면 설치 화면).
        assertTrue(service.contains("설치 준비 완료"))
        assertTrue(service.contains("notifyReady("))
        assertTrue(service.contains("foregroundServiceType=\"dataSync\"") ||
            File("src/main/AndroidManifest.xml").readText().contains("foregroundServiceType=\"dataSync\""))
        // FileProvider 로 설치 화면에 넘깁니다.
        assertTrue(source("update/UpdateChecker.kt").contains("FileProvider.getUriForFile"))
    }

    /* ================= 공통 3. AI 모델(Gemini·Gemma·LLM) 없음 ================= */

    @Test
    fun noAiModelOrLlmCodeIsLeft() {
        val banned = listOf(
            "LlmInference", "tasks.genai", "mediapipe", "GenerativeModel", "GemmaRunner",
            "ON_DEVICE_GEMMA", "AiEngineKind", "gemini-", "gemma-"
        )
        mainSource().forEach { file ->
            val text = file.readText()
            banned.forEach { token ->
                assertFalse("${file.name} 에 '$token' 이(가) 남아 있습니다", text.contains(token))
            }
        }
        val gradle = File("build.gradle.kts").readText()
        assertFalse("AI 모델 의존성", gradle.contains("genai") || gradle.contains("mediapipe"))
        assertFalse("설정에 AI 엔진 항목이 없어야 합니다", source("ui/SettingsDialog.kt").contains("AI 엔진"))
    }

    /* ================= 전용 1·6. 차 임팩트 · 효과음 ================= */

    @Test
    fun boardSplittingCodeIsGoneAndImpactIsDrawnInstead() {
        assertFalse("쪼개짐 파일이 남아 있습니다", File("src/main/java/com/ryujini/jinijanggi/ui/SplitAnimation.kt").exists())
        val board = source("ui/JanggiBoard.kt")
        assertTrue(board.contains("drawChariotImpact"))
        assertFalse(board.contains("drawLocalSplit"))
        assertFalse(board.contains("SplitImageCache"))
        assertFalse("판 그림을 찍어 조각내지 않습니다", board.contains("captureScene"))
        // 충격파·섬광·불꽃이 함께 그려집니다.
        assertTrue(board.contains("충격파"))
        assertTrue(board.contains("flash"))
        // 묵직한 흔들림은 화면 쪽에서 만듭니다.
        assertTrue(source("ui/GameScreen.kt").contains("chariotShake"))
    }

    @Test
    fun newImpactSoundReplacesTheOldGasp() {
        val raw = File("src/main/res/raw").listFiles()?.map { it.name }.orEmpty()
        assertTrue("새 충격음이 있어야 합니다", raw.contains("chariot_impact.wav"))
        assertFalse("예전 '헉' 소리는 걷어 냅니다", raw.contains("chariot_gasp.wav"))
        val fx = source("ui/SoundFx.kt")
        assertTrue(fx.contains("fun impact("))
        assertFalse("예전 이름이 남지 않았는지", fx.contains("gasp"))
    }

    /* ================= 전용 2. 마지막 수 강조 ================= */

    @Test
    fun lastMoveMarkerIsDrawnOverThePiece() {
        val board = source("ui/JanggiBoard.kt")
        assertTrue("알 위에 얹는 강조", board.contains("drawLastMoveOver"))
        assertTrue("수가 떨어진 직후의 맥박", board.contains("landPulse"))
        assertTrue("금빛 테", board.contains("lastGold"))
        // 장면을 그린 뒤에 강조를 얹어야 알에 가리지 않습니다.
        val sceneCall = board.indexOf("        scene()")
        val marker = board.indexOf("drawLastMoveOver(geo, board, boardStyle, lastMove, userSide, landPulse)")
        assertTrue("장면 뒤에 그려야 합니다", sceneCall in 0 until marker)
    }

    /* ================= 전용 3. AI 착수 템포 ================= */

    @Test
    fun aiAnswersQuicklyAtTheOpening() {
        val game = GameController(context())
        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.placeForTest(Board.initial(com.ryujini.jinijanggi.game.Charim.MA_SANG_SANG_MA,
            com.ryujini.jinijanggi.game.Charim.MA_SANG_SANG_MA), Side.CHO)

        val opening = game.aiThinkTargetForTest(ply = 2)
        assertTrue("초반 응수는 짧아야 합니다: $opening ms", opening in 500..900)
        game.close()
    }

    @Test
    fun aiFollowsTheUsersPaceAfterTheOpening() {
        val game = GameController(context())
        game.placeForTest(Board.initial(com.ryujini.jinijanggi.game.Charim.MA_SANG_SANG_MA,
            com.ryujini.jinijanggi.game.Charim.MA_SANG_SANG_MA), Side.CHO)

        game.noteUserPaceForTest(400)
        val fast = game.aiThinkTargetForTest(ply = 30)
        game.noteUserPaceForTest(14_000)
        val slow = game.aiThinkTargetForTest(ply = 30)

        assertTrue("빠른 사용자에게는 빠르게: $fast ms", fast in 700..1_600)
        assertTrue("느린 사용자에게는 여유 있게: $slow ms", slow > fast + 1_000)
        assertTrue("아무리 느려도 멈춘 것처럼 보이면 안 됩니다: $slow ms", slow < 6_000)

        // 착수 시간 평균이 실제로 갱신됩니다.
        assertTrue("평균이 14초 쪽으로 올라와야 합니다: ${game.userPaceMsForTest}", game.userPaceMsForTest > 4_000)
        game.close()
    }

    /* ================= 전용 4. 장군 임팩트 뒤에 AI 착수 ================= */

    /** 초 차가 한 졸을 잡으며 장군을 거는 자리(외통수는 아님). */
    private fun checkPosition(): Board = Board.build { x, y ->
        when {
            x == 4 && y == 9 -> Piece(Side.HAN, Kind.GENERAL)
            x == 5 && y == 0 -> Piece(Side.CHO, Kind.GENERAL)
            x == 4 && y == 5 -> Piece(Side.HAN, Kind.SOLDIER)
            x == 4 && y == 1 -> Piece(Side.CHO, Kind.CHARIOT)
            x == 0 && y == 9 -> Piece(Side.HAN, Kind.SOLDIER)
            // 기물 점수 자동 종료(10점 이하)에 먼저 걸리지 않도록 한 쪽에 차를 하나 더 둡니다.
            x == 8 && y == 9 -> Piece(Side.HAN, Kind.CHARIOT)
            else -> null
        }
    }

    @Test
    fun aiWaitsForTheCheckImpactToFinish() {
        val game = GameController(context())
        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.placeForTest(checkPosition(), Side.CHO)
        game.onSquare(Rules.index(4, 1))
        game.onSquare(Rules.index(4, 5))

        assertEquals("장군이 울려야 합니다", 1, game.checkSeq)
        val until = game.checkImpactUntilForTest
        assertTrue("장군 임팩트가 끝나는 시각을 기억해야 합니다", until > System.currentTimeMillis())
        assertEquals(
            "장군 임팩트 전체 길이",
            GameController.CHECK_IMPACT_DELAY_MS + GameController.CHECK_BANNER_MS,
            GameController.CHECK_IMPACT_TOTAL_MS
        )
        assertTrue("배너가 떠 있는 동안은 AI 가 두지 않습니다", GameController.CHECK_IMPACT_TOTAL_MS >= 2_000)
        game.close()
    }

    @Test
    fun aiWaitTakesWhicheverIsLonger() {
        // 엔진이 빨리 답해도, 장군 연출이 남아 있으면 그때까지 기다립니다.
        assertEquals(2_000L, aiWaitMs(targetMs = 900L, elapsedMs = 100L, checkUntilMs = 5_000L, nowMs = 3_000L))
        // 연출이 끝났으면 원래 뜸들이는 시간만 남습니다.
        assertEquals(800L, aiWaitMs(targetMs = 900L, elapsedMs = 100L, checkUntilMs = 5_000L, nowMs = 6_000L))
        // 둘 다 지났으면 바로 둡니다.
        assertEquals(0L, aiWaitMs(targetMs = 500L, elapsedMs = 900L, checkUntilMs = 0L, nowMs = 9_000L))
    }

    /* ================= 전용 5. 남은 기물 10점 이하 자동 종료 ================= */

    /** 한(漢)의 남은 기물이 사(3)+졸(2)+졸(2)=7점 — 기준(10점) 이하인 자리. */
    private fun lowMaterialPosition(): Board = Board.build { x, y ->
        when {
            x == 3 && y == 0 -> Piece(Side.CHO, Kind.GENERAL)
            x == 0 && y == 4 -> Piece(Side.CHO, Kind.CHARIOT)
            x == 4 && y == 9 -> Piece(Side.HAN, Kind.GENERAL)
            x == 3 && y == 9 -> Piece(Side.HAN, Kind.ADVISOR)
            x == 0 && y == 9 -> Piece(Side.HAN, Kind.SOLDIER)
            x == 2 && y == 9 -> Piece(Side.HAN, Kind.SOLDIER)
            else -> null
        }
    }

    @Test
    fun gameEndsWithScoreWhenPiecesDropBelowTenPoints() {
        val game = GameController(context())
        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.placeForTest(lowMaterialPosition(), Side.CHO)
        assertEquals("한의 남은 기물", 7, Rules.material(game.board, Side.HAN))

        // 초 차가 한 칸 올라가는 평범한 수 — 이 수 뒤에 자동으로 점수 계산으로 끝납니다.
        game.onSquare(Rules.index(0, 4))
        game.onSquare(Rules.index(0, 7))

        assertTrue("대국이 끝나야 합니다", game.status.over)
        assertEquals("점수 계산으로 끝난다", EndKind.SCORE, game.status.kind)
        assertTrue("왜 끝났는지 알려 줘야 합니다: ${game.status.detail}", game.status.detail.contains("남은 기물"))
        assertEquals("기물 점수가 높은 초가 이깁니다", "초 승", game.status.title)
        game.close()
    }

    @Test
    fun fullMaterialGameDoesNotEndEarly() {
        val game = GameController(context())
        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.startGame()
        game.onSquare(Rules.index(1, 3))
        game.onSquare(Rules.index(1, 4))
        assertFalse("기물이 충분한 초반에는 끝나지 않습니다", game.status.over)
        game.close()
    }
}
