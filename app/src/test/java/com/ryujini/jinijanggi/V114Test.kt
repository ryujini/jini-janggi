package com.ryujini.jinijanggi

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.TimeControl
import com.ryujini.jinijanggi.game.WeatherChoice
import com.ryujini.jinijanggi.game.WeatherKind
import com.ryujini.jinijanggi.game.WeatherRules
import com.ryujini.jinijanggi.ui.BoardStyle
import com.ryujini.jinijanggi.ui.GameScreen
import com.ryujini.jinijanggi.ui.JanggiBoardView
import com.ryujini.jinijanggi.ui.JiniJanggiTheme
import com.ryujini.jinijanggi.ui.PieceStyle
import com.ryujini.jinijanggi.ui.WeatherOverlay
import com.ryujini.jinijanggi.ui.boardDepth
import com.ryujini.jinijanggi.ui.pieceLift
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.random.Random

/**
 * v1.0.14 — **3D 판·알** 과 **배경 효과(눈·비·벚꽃·낙엽) 고르기** 를 지킵니다.
 *
 *  1. 장기판·장기알 테마에 3D 옵션이 하나씩 늘고, 정면 각도·칸 간격·글자 크기는 그대로입니다.
 *  2. 배경 효과를 설정에서 **자동·없음·눈·비·벚꽃·나뭇잎** 중에 고를 수 있고, 고른 효과는
 *     랜덤을 기다리지 않고 대국 화면에 **바로** 나옵니다.
 *  3. 고른 값은 저장되어 앱을 껐다 켜도 그대로입니다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xhdpi")
class V114Test {

    @get:Rule
    val rule = createComposeRule()

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun controller(): GameController = GameController(context())

    private fun mainSources(): List<File> =
        File("src/main/java").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    /* ---------------- 1. 버전 ---------------- */

    @Test
    fun versionIs114() {
        assertEquals("versionCode", 17, BuildConfig.VERSION_CODE)
        assertEquals("1.0.15", BuildConfig.VERSION_NAME)
    }

    /* ---------------- 2. 배경 효과 선택지 ---------------- */

    @Test
    fun backgroundEffectsCanBeChosenInSettingsOrder() {
        // 요청한 순서 그대로 — 자동(랜덤) · 없음 · 눈 · 비 · 벚꽃 · 나뭇잎
        assertEquals(
            listOf("자동(랜덤)", "없음", "눈", "비", "벚꽃", "나뭇잎"),
            WeatherChoice.entries.map { it.label }
        )
        assertNull("자동은 랜덤이라 고정 효과가 없습니다", WeatherChoice.AUTO.kind)
        assertEquals(WeatherKind.NONE, WeatherChoice.NONE.kind)
        assertEquals(WeatherKind.SNOW, WeatherChoice.SNOW.kind)
        assertEquals(WeatherKind.RAIN, WeatherChoice.RAIN.kind)
        assertEquals(WeatherKind.CHERRY, WeatherChoice.CHERRY.kind)
        assertEquals(WeatherKind.LEAF, WeatherChoice.LEAF.kind)

        // 자동·없음만 '고정 효과'가 아니고, 나머지 넷은 대국 내내 이어집니다.
        assertFalse(WeatherChoice.AUTO.isFixed)
        assertFalse(WeatherChoice.NONE.isFixed)
        listOf(WeatherChoice.SNOW, WeatherChoice.RAIN, WeatherChoice.CHERRY, WeatherChoice.LEAF)
            .forEach { assertTrue("${it.label} 은 골랐을 때 바로 이어져야 합니다", it.isFixed) }

        // 저장값을 읽을 때 모르는 글자는 자동으로 돌아옵니다.
        assertEquals(WeatherChoice.AUTO, WeatherChoice.byName(null))
        assertEquals(WeatherChoice.AUTO, WeatherChoice.byName("METEOR"))
        assertEquals(WeatherChoice.CHERRY, WeatherChoice.byName("CHERRY"))
    }

    @Test
    fun autoStillPicksOnlyTheFourEffects() {
        val rnd = Random(20261214)
        val kinds = (1..600).map { WeatherRules.pick(rnd) }.toSet()
        assertEquals(
            setOf(WeatherKind.SNOW, WeatherKind.RAIN, WeatherKind.CHERRY, WeatherKind.LEAF),
            kinds
        )
        assertFalse("자동은 '없음'을 고르지 않습니다", kinds.contains(WeatherKind.NONE))
        repeat(200) {
            assertTrue(
                WeatherRules.durationMs(rnd) in WeatherRules.MIN_DURATION_MS..WeatherRules.MAX_DURATION_MS
            )
            assertTrue(WeatherRules.gapMs(rnd) in WeatherRules.MIN_GAP_MS..WeatherRules.MAX_GAP_MS)
        }
    }

    @Test
    fun fixedEffectAppearsRightAwayAndNeverMelts() {
        // 고른 효과는 4초에 걸쳐 스며든 뒤, 대국이 끝날 때까지 그대로 이어집니다.
        assertEquals(0f, WeatherRules.fixedWetness(0L), 0.001f)
        assertTrue(WeatherRules.fixedWetness(WeatherRules.RAMP_IN_MS / 2) in 0.4f..0.6f)
        assertEquals(1f, WeatherRules.fixedWetness(WeatherRules.RAMP_IN_MS), 0.001f)
        assertEquals("한 시간이 지나도 그대로", 1f, WeatherRules.fixedWetness(3_600_000L), 0.001f)

        // 자동은 시작·끝에 스르르 나타나고 사라집니다.
        assertEquals(0f, WeatherRules.envelope(0f), 0.001f)
        assertEquals(1f, WeatherRules.envelope(0.5f), 0.001f)
        assertEquals(0f, WeatherRules.envelope(1f), 0.001f)
        assertTrue(WeatherRules.envelope(0.04f) in 0.4f..0.6f)
    }

    /* ---------------- 3. 3D 테마 ---------------- */

    @Test
    fun boardAndPieceThemesAddOneThreeDOption() {
        assertEquals("장기판 테마는 5가지", 5, BoardStyle.entries.size)
        assertEquals("장기알 테마도 5가지", 5, PieceStyle.entries.size)

        val wood3d = BoardStyle.WOOD_3D
        assertEquals("3D 원목", wood3d.label)
        assertTrue("3D 판은 입체 그리기를 씁니다", wood3d.threeD)
        assertTrue("첫 번째 원목 판처럼 나무 텍스처를 바탕으로 씁니다", wood3d.photo)
        assertEquals(BoardStyle.PRESSED_WOOD.face, wood3d.face)
        assertEquals(BoardStyle.PRESSED_WOOD.line, wood3d.line)

        val piece3d = PieceStyle.PIECE_3D
        assertEquals("3D 입체", piece3d.label)
        assertTrue("3D 알은 입체 그리기를 씁니다", piece3d.threeD)
        assertFalse("3D 알은 스프라이트가 아니라 직접 두껍게 그립니다", piece3d.photo)
        assertEquals(PieceStyle.IVORY_3D.face, piece3d.face)
        assertEquals(PieceStyle.IVORY_3D.choText, piece3d.choText)
        assertEquals(PieceStyle.IVORY_3D.hanText, piece3d.hanText)

        // 나머지 테마는 예전 그대로입니다.
        BoardStyle.entries.filter { it != wood3d }.forEach { assertFalse(it.name, it.threeD) }
        PieceStyle.entries.filter { it != piece3d }.forEach { assertFalse(it.name, it.threeD) }
    }

    @Test
    fun threeDBoardKeepsTheSameGridAndLiftsOnlyTheSelectedPiece() {
        // 3D 판은 아래·오른쪽에 옆면 두께만큼 자리를 비우고, 그 안에서 칸을 다시 계산합니다.
        val w = 1080f
        val h = 1200f
        assertEquals(0f, boardDepth(BoardStyle.PRESSED_WOOD, w, h), 0.001f)
        val depth = boardDepth(BoardStyle.WOOD_3D, w, h)
        assertTrue("3D 판은 두께가 있어야 합니다", depth > 0f)
        assertTrue("두께는 판 크기에 비례합니다", depth < minOf(w, h) * 0.05f)

        // 3D 알은 선택했을 때만 공중으로 떠오르고, 나머지는 판에 붙어 있습니다.
        assertEquals(0f, pieceLift(PieceStyle.PIECE_3D, 100f, selected = false), 0.001f)
        val lift = pieceLift(PieceStyle.PIECE_3D, 100f, selected = true, pulse = 0f)
        assertTrue("선택한 3D 알은 살짝 떠야 합니다", lift in 5f..20f)
        assertTrue(
            "숨 쉬는 동안 조금 더 떠오릅니다",
            pieceLift(PieceStyle.PIECE_3D, 100f, selected = true, pulse = 1f) > lift
        )
        assertEquals(0f, pieceLift(PieceStyle.IVORY_3D, 100f, selected = true), 0.001f)
    }

    @Test
    fun weatherRenderingKnowsAllFourEffects() {
        val fx = File("src/main/java/com/ryujini/jinijanggi/ui/WeatherFx.kt").readText()
        listOf("SNOW", "RAIN", "CHERRY", "LEAF").forEach { kind ->
            assertTrue("WeatherFx 가 $kind 를 그려야 합니다", fx.contains("WeatherKind.$kind ->"))
        }
        val board = File("src/main/java/com/ryujini/jinijanggi/ui/JanggiBoard.kt").readText()
        assertTrue("판 위에도 벚꽃이 내려앉아야 합니다", board.contains("WeatherKind.CHERRY ->"))
        assertTrue("판 위에도 낙엽이 놓여야 합니다", board.contains("WeatherKind.LEAF ->"))
    }

    /* ---------------- 4. 설정 화면에서 바로 고르기 ---------------- */

    @Test
    fun settingsComboChangesEffectAndStoresIt() {
        val game = controller()
        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.startGame()
        rule.setContent {
            JiniJanggiTheme { GameScreen(game = game, ads = null, onLeave = {}) }
        }
        rule.waitForIdle()
        rule.onNodeWithText("설정").performClick()
        rule.waitForIdle()

        // 설정에 배경 효과 콤보와 미리보기가 있습니다.
        rule.onNodeWithText("배경 효과").assertIsDisplayed()
        rule.onNodeWithTag("weatherChoiceCombo").assertIsDisplayed()
        rule.onNodeWithTag("weatherEffectPreview").assertIsDisplayed()

        // 콤보를 열어 '비'를 고릅니다 — 랜덤과 상관없이 바로 그 효과로 바뀝니다.
        rule.onNodeWithTag("weatherChoiceCombo").performTouchInput { click() }
        rule.waitForIdle()
        rule.onNodeWithTag("weatherChoice_RAIN").performClick()
        rule.waitForIdle()
        assertEquals(WeatherChoice.RAIN, game.weatherChoice)

        // 고른 값은 저장되어, 앱을 다시 열어도 그대로입니다.
        val reopened = controller()
        assertEquals(WeatherChoice.RAIN, reopened.weatherChoice)
    }

    @Test
    fun chosenEffectShowsOnBoardRightAwayWithoutWaiting() {
        // 비를 고르면 45~95초를 기다리지 않고 첫 화면부터 빗줄기가 나옵니다.
        val game = controller()
        game.selectWeatherChoice(WeatherChoice.RAIN)
        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.startGame()
        rule.setContent {
            JiniJanggiTheme { GameScreen(game = game, ads = null, onLeave = {}) }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("weatherOverlay").assertExists()
    }

    @Test
    fun noneTurnsWeatherOff() {
        val game = controller()
        game.selectWeatherChoice(WeatherChoice.NONE)
        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.startGame()
        rule.setContent {
            JiniJanggiTheme { GameScreen(game = game, ads = null, onLeave = {}) }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("weatherOverlay").assertDoesNotExist()
    }

    @Test
    fun resetAllReturnsToRandomWeather() {
        val game = controller()
        game.selectWeatherChoice(WeatherChoice.LEAF)
        assertEquals(WeatherChoice.LEAF, controller().weatherChoice)
        game.resetAll()
        assertEquals(WeatherChoice.AUTO, game.weatherChoice)
        assertEquals(WeatherChoice.AUTO, controller().weatherChoice)
    }

    /* ---------------- 4-2. 설정 창 미리보기 ---------------- */

    @Test
    fun settingsDialogPreviewRendersWithoutOverlap() {
        val game = controller()
        game.selectWeatherChoice(WeatherChoice.CHERRY)
        game.selectBoardStyle(BoardStyle.WOOD_3D)
        game.selectPieceStyle(PieceStyle.PIECE_3D)
        game.selectTimeControl(TimeControl.byId("unlimited"))
        game.startGame()
        rule.setContent {
            JiniJanggiTheme { GameScreen(game = game, ads = null, onLeave = {}) }
        }
        rule.waitForIdle()
        rule.onNodeWithText("설정").performClick()
        rule.waitForIdle()

        // 다섯 가지 테마와 배경 효과가 모두 보입니다(잘리거나 겹치지 않게 세 개씩 줄을 나눔).
        listOf("사진 원목", "비자나무", "호두나무", "대나무·청자", "3D 원목")
            .forEach { rule.onNodeWithText(it).assertExists() }
        listOf("사진 상아", "전통 나무알", "상아·옥색", "흑단·옻칠", "3D 입체")
            .forEach { rule.onNodeWithText(it).assertExists() }
        rule.onNodeWithText("배경 효과").assertExists()
        rule.onNodeWithText("벚꽃").assertExists()

        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()
        assertTrue("설정 창이 떠 있어야 합니다", dialog != null && dialog.isShowing)
        val decor = dialog!!.window!!.decorView
        decor.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.AT_MOST)
        )
        decor.layout(0, 0, decor.measuredWidth, decor.measuredHeight)
        rule.waitForIdle()
        assertTrue("설정 창이 그려져야 합니다", decor.width > 0 && decor.height > 0)
        val image = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(image))
        val out = File("build/preview")
        out.mkdirs()
        val file = File(out, "jini-janggi-v1.0.14-settings-preview.png")
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("PREVIEW " + file.absolutePath + " " + image.width + "x" + image.height)
        assertTrue("설정 미리보기 파일이 만들어져야 합니다", file.isFile && file.length() > 5_000)
    }

    /* ---------------- 5. 3D 판·알과 네 가지 효과 미리보기 ---------------- */

    @Test
    fun threeDAndEffectsPreviewRenders() {
        val board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        val cannon = Rules.index(1, 2)
        val selected = if (board.at(1, 2)?.kind == Kind.CANNON) cannon else null
        val targets = if (selected != null) {
            Rules.legalMoves(board, Side.CHO).filter { it.fx == 1 && it.fy == 2 }
        } else {
            emptyList()
        }

        rule.setContent {
            JiniJanggiTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0xFF0C1410), Color(0xFF17241C))))
                        .padding(8.dp)
                ) {
                    Text(
                        "지니장기 v1.0.14 — 3D 원목 판 · 3D 입체 알 · 배경 효과",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color(0xFFF3EAD6)
                    )
                    Spacer(Modifier.height(6.dp))
                    JanggiBoardView(
                        board = board,
                        selected = selected,
                        targets = targets,
                        lastMove = null,
                        hint = null,
                        checkSide = null,
                        userSide = Side.CHO,
                        boardStyle = BoardStyle.WOOD_3D,
                        pieceStyle = PieceStyle.PIECE_3D,
                        onTap = { },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.9f)
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            WeatherKind.SNOW,
                            WeatherKind.RAIN,
                            WeatherKind.CHERRY,
                            WeatherKind.LEAF
                        ).forEach { kind ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(96.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xFFE2B95F), Color(0xFFCF9F44))
                                        )
                                    )
                            ) {
                                WeatherOverlay(
                                    kind = kind,
                                    phase = 0.42f,
                                    alpha = 1f,
                                    seed = 20261214,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Text(
                                    when (kind) {
                                        WeatherKind.SNOW -> "눈"
                                        WeatherKind.RAIN -> "비"
                                        WeatherKind.CHERRY -> "벚꽃"
                                        WeatherKind.LEAF -> "나뭇잎"
                                        WeatherKind.NONE -> "없음"
                                    },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 3.dp),
                                    color = Color(0xFF3A2409),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "선택한 알은 공중으로 살짝 떠오르고(그림자 멀어짐) · 판은 아래·오른쪽 옆면과 음각 격자로 두껍게",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        fontSize = 10.sp,
                        color = Color(0xFFBFC7C0)
                    )
                }
            }
        }
        rule.waitForIdle()

        val view: View = (rule.onRoot().fetchSemanticsNode().root as ViewRootForTest).view
        if (view.width <= 0 || view.height <= 0) {
            val metrics = view.resources.displayMetrics
            view.measure(
                View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
            rule.waitForIdle()
        }

        val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(image))
        val out = File("build/preview")
        out.mkdirs()
        val file = File(out, "jini-janggi-v1.0.14-3d-effects-preview.png")
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("PREVIEW " + file.absolutePath + " " + image.width + "x" + image.height)
        assertTrue("미리보기 파일이 만들어져야 합니다", file.isFile && file.length() > 10_000)
    }
}
