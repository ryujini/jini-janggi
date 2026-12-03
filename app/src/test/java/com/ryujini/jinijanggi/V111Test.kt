package com.ryujini.jinijanggi

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Piece
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.TimeControl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * v1.0.11 — 온디바이스 Gemma 엔진을 앱에서 완전히 걷어 냈는지 지킵니다.
 *
 *  1. Gemma 추론·모델 파일·엔진 선택 코드가 남아 있지 않습니다(소스·의존성·매니페스트).
 *  2. 예전에 `ON_DEVICE_GEMMA` 를 골라 둔 저장값이 있어도 그대로 대국이 시작됩니다.
 *  3. 앱은 Fairy-Stockfish 한 엔진으로만 둡니다.
 *  4. 이전 판의 차(車) 임팩트 신호가 새 대국·이어하기에서 다시 터지지 않습니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class V111Test {

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun mainSource(): List<File> =
        File("src/main/java").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    /* ---------------- 1. Gemma 코드가 남아 있지 않습니다 ---------------- */

    @Test
    fun gemmaFilesAreGone() {
        val files = mainSource().map { it.name }
        listOf("GemmaRunner.kt", "MoveReply.kt", "AiEngineKind.kt", "JiniModel.kt", "JiniModelShareProvider.kt")
            .forEach { assertFalse("$it 이(가) 아직 있습니다", files.contains(it)) }
    }

    @Test
    fun noGemmaOrModelShareCodeInSources() {
        // 남아 있으면 안 되는 표기들 — 추론 호출, 엔진 선택값, 모델 공유 provider.
        val banned = listOf(
            "GemmaRunner",
            "tasks.genai",
            "LlmInference",
            "ON_DEVICE_GEMMA",
            "JINI_MODEL_SHARE",
            "modelshare",
            "ModelStore",
            "ModelShare",
            "gemma4.task"
        )
        mainSource().forEach { file ->
            val text = file.readText()
            banned.forEach { token ->
                assertFalse("${file.name} 에 '$token' 이(가) 남아 있습니다", text.contains(token))
            }
        }
    }

    @Test
    fun buildAndManifestHaveNoModelEngineLeftovers() {
        val gradle = File("build.gradle.kts").readText()
        assertFalse(
            "MediaPipe tasks-genai 의존성이 남아 있습니다",
            gradle.contains("tasks-genai") || gradle.contains("mediapipe")
        )
        assertEquals("versionCode", 17, BuildConfig.VERSION_CODE)
        assertEquals("1.0.15", BuildConfig.VERSION_NAME)

        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertFalse(manifest.contains("JINI_MODEL_SHARE"))
        assertFalse(manifest.contains("modelshare"))
        assertFalse(manifest.contains("JiniModelShareProvider"))
    }

    /* ---------------- 2. 예전 GEMMA 저장값이 있어도 그대로 둡니다 ---------------- */

    @Test
    fun savedGemmaSettingStillStartsAGame() {
        val prefs = context().getSharedPreferences("jini_janggi", Context.MODE_PRIVATE)
        prefs.edit().clear().putString("aiEngine", "ON_DEVICE_GEMMA").commit()

        val game = GameController(context())
        // 예전 저장값은 더 이상 읽지도 쓰지도 않습니다(다음에 켰을 때 남지 않게 지웁니다).
        assertFalse("예전 aiEngine 저장값이 남아 있습니다", prefs.contains("aiEngine"))

        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.startGame()
        assertTrue(game.inGame)

        // 같은 값을 다시 저장해도 앱은 그대로 동작하고, 키를 새로 쓰지 않습니다.
        prefs.edit().putString("aiEngine", "ON_DEVICE_GEMMA").commit()
        val again = GameController(context())
        again.selectTimeControl(TimeControl.byId("unlimited"))
        again.startGame()
        assertTrue(again.inGame)
        assertFalse(prefs.contains("aiEngine"))
    }

    /* ---------------- 3. 엔진은 하나 — 설정에 선택 항목이 없습니다 ---------------- */

    @Test
    fun settingsHaveNoEngineChoice() {
        val settings = File("src/main/java/com/ryujini/jinijanggi/ui/SettingsDialog.kt").readText()
        assertFalse(settings.contains("AiEngineSection"))
        assertFalse(settings.contains("AI 엔진"))
        assertFalse(settings.contains("Gemma"))
    }

    @Test
    fun aiTurnAsksOnlyTheBuiltInEngine() {
        // 대국 중 AI 수는 앱에 들어 있는 Fairy-Stockfish(UciEngine)로만 고릅니다.
        val controller = File("src/main/java/com/ryujini/jinijanggi/game/GameController.kt").readText()
        assertTrue(controller.contains("engineLock.withLock"))
        assertFalse(controller.contains("askCloudOrHub"))
    }

    /* ---------------- 4. 이전 판의 차 임팩트가 새 대국에 남지 않습니다 ---------------- */

    /** 초 차가 한의 차를 잡을 수 있는 자리(대국이 끝나지 않게 졸을 몇 개 더 둡니다). */
    private fun chariotCaptureBoard(): Board = Board.build { x, y ->
        when {
            x == 4 && y == 0 -> Piece(Side.CHO, Kind.GENERAL)
            x == 4 && y == 9 -> Piece(Side.HAN, Kind.GENERAL)
            x == 5 && y == 3 -> Piece(Side.CHO, Kind.CHARIOT)
            x == 5 && y == 5 -> Piece(Side.HAN, Kind.CHARIOT)
            x == 2 && y == 7 -> Piece(Side.HAN, Kind.SOLDIER)
            x == 6 && y == 2 -> Piece(Side.CHO, Kind.SOLDIER)
            else -> null
        }
    }

    private fun captureChariot(game: GameController) {
        game.placeForTest(chariotCaptureBoard(), Side.CHO)
        game.onSquare(Rules.index(5, 3))
        game.onSquare(Rules.index(5, 5))
        assertEquals("차가 잡히면 임팩트 신호가 올라갑니다", 1, game.impactSeq)
        assertEquals(Rules.index(5, 5), game.impactPos)
    }

    @Test
    fun newGameForgetsThePreviousChariotImpact() {
        val game = GameController(context())
        game.selectTimeControl(TimeControl.byId("unlimited"))
        captureChariot(game)

        game.startGame()
        assertEquals(
            "새 대국에서는 이전 판의 임팩트 신호가 남으면 안 됩니다",
            0,
            game.impactSeq
        )
        assertEquals("임팩트 자리도 처음으로 돌아갑니다", -1, game.impactPos)
        game.close()
    }

    @Test
    fun resumingAGameDoesNotReplayAnOldImpact() {
        // 저장된 판은 처음 자세에서 수순을 다시 두어 되살리므로, 시험용 판으로는 이어하기를 만들 수 없습니다.
        // 이어하기 코드가 임팩트 신호를 함께 처음으로 돌리는지 소스로 확인합니다.
        val controller = File("src/main/java/com/ryujini/jinijanggi/game/GameController.kt").readText()
        val resume = controller.substringAfter("fun resumeGame()").substringBefore("fun onSquare")
        assertTrue("이어하기에서도 임팩트 신호를 0 으로 돌려야 합니다", resume.contains("impactSeq = 0"))
        assertTrue("이어하기에서도 임팩트 자리를 -1 로 돌려야 합니다", resume.contains("impactPos = -1"))
        assertTrue(
            "대국을 여는 곳마다 두 값을 붙여서 함께 돌려야 합니다",
            Regex("impactSeq = 0\\s*\\n\\s*impactPos = -1").findAll(controller).count() >= 4
        )
    }

    @Test
    fun theScreenIgnoresAStaleImpactSignal() {
        val screen = File("src/main/java/com/ryujini/jinijanggi/ui/GameScreen.kt").readText()
        assertTrue(
            "임팩트 자리가 없으면(=-1) 연출을 실행하지 않아야 합니다",
            screen.contains("game.impactSeq <= 0 || game.impactPos < 0")
        )
        val controller = File("src/main/java/com/ryujini/jinijanggi/game/GameController.kt").readText()
        // 새 대국·이어하기·시험용 판 모두 신호와 자리를 함께 돌립니다.
        assertEquals(
            "신호를 처음으로 돌리는 곳이 4군데(새 대국·이어하기·시험용 판·전체 초기화)여야 합니다",
            4,
            Regex("impactSeq = 0").findAll(controller).count()
        )
    }
}
