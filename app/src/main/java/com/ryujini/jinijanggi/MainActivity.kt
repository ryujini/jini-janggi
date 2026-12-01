package com.ryujini.jinijanggi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.google.android.gms.ads.MobileAds
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.GameRecord
import com.ryujini.jinijanggi.game.Puzzle
import com.ryujini.jinijanggi.game.PuzzleController
import com.ryujini.jinijanggi.update.AppVisibility
import com.ryujini.jinijanggi.update.UpdateAutoCheck
import com.ryujini.jinijanggi.ui.AutoUpdatePrompt
import com.ryujini.jinijanggi.ui.GameScreen
import com.ryujini.jinijanggi.ui.Haptics
import com.ryujini.jinijanggi.ui.HistoryScreen
import com.ryujini.jinijanggi.ui.InterstitialHelper
import com.ryujini.jinijanggi.ui.JiniJanggiTheme
import com.ryujini.jinijanggi.ui.MusicPlayer
import com.ryujini.jinijanggi.ui.PuzzleListScreen
import com.ryujini.jinijanggi.ui.PuzzlePlayScreen
import com.ryujini.jinijanggi.ui.ReplayScreen
import com.ryujini.jinijanggi.ui.SoundFx
import com.ryujini.jinijanggi.ui.StartScreen

class MainActivity : ComponentActivity() {

    private lateinit var game: GameController
    private lateinit var puzzles: PuzzleController
    private lateinit var ads: InterstitialHelper

    private sealed interface Screen {
        data object Home : Screen
        data object Game : Screen
        data object History : Screen
        data class Replay(val record: GameRecord) : Screen
        data object Puzzles : Screen
        data class PuzzlePlay(val puzzle: Puzzle) : Screen
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        game = GameController(this)
        puzzles = PuzzleController(this)
        ads = InterstitialHelper(this)
        SoundFx.init(this)
        // 진동 — 대국 중 손맛(알 선택·착수·잡기·판 쪼개짐·장군·종료)
        Haptics.init(this)
        // 배경음악 — 크리스마스 이브·크리스마스에는 설정이 켜져 있으면 캐럴이 흐릅니다.
        MusicPlayer.init(this, game.bgm, game.christmasCarol)
        // 광고 SDK 초기화. 실패해도 게임은 그대로 돌아갑니다.
        runCatching { MobileAds.initialize(this) { } }
        // v1.0.13: 앱을 켤 때 조용히 새 버전을 확인하고, Wi-Fi 라면 미리 받아 둡니다.
        // (다 받으면 아래 AutoUpdatePrompt 가 "지금 바로 업데이트할까요?" 를 묻습니다.)
        UpdateAutoCheck.checkAndPrefetch(applicationContext)
        // 저장된 대국이 있으면 곧바로 대국창으로 이어 둡니다.
        val resumed = game.resumeGame()
        setContent {
            JiniJanggiTheme(game.theme) {
                var screen by remember { mutableStateOf<Screen>(if (resumed) Screen.Game else Screen.Home) }

                BackHandler(enabled = screen != Screen.Home) {
                    screen = when (val s = screen) {
                        Screen.Game -> {
                            game.leaveGame()
                            Screen.Home
                        }
                        Screen.History -> Screen.Home
                        is Screen.Replay -> Screen.History
                        Screen.Puzzles -> Screen.Home
                        is Screen.PuzzlePlay -> Screen.Puzzles
                        Screen.Home -> Screen.Home
                    }
                }

                // 새 버전을 미리 받아 두었으면 앱 위에 "업데이트할까요?" 창을 띄웁니다.
                AutoUpdatePrompt()

                when (val s = screen) {
                    Screen.Game -> GameScreen(
                        game = game,
                        ads = ads,
                        onLeave = {
                            game.leaveGame()
                            screen = Screen.Home
                        }
                    )

                    Screen.History -> HistoryScreen(
                        game = game,
                        onBack = { screen = Screen.Home },
                        onReplay = { screen = Screen.Replay(it) }
                    )

                    is Screen.Replay -> ReplayScreen(
                        record = s.record,
                        onBack = { screen = Screen.History },
                        soundOn = game.soundOn,
                        pieceSound = game.pieceSound
                    )

                    Screen.Puzzles -> PuzzleListScreen(
                        controller = puzzles,
                        onOpen = { p ->
                            puzzles.start(p)
                            screen = Screen.PuzzlePlay(p)
                        },
                        onBack = { screen = Screen.Home }
                    )

                    is Screen.PuzzlePlay -> PuzzlePlayScreen(
                        controller = puzzles,
                        boardStyle = game.boardStyle,
                        pieceStyle = game.pieceStyle,
                        soundOn = game.soundOn,
                        pieceSound = game.pieceSound,
                        onOpen = { p ->
                            puzzles.start(p)
                            screen = Screen.PuzzlePlay(p)
                        },
                        onBack = { screen = Screen.Puzzles }
                    )

                    Screen.Home -> StartScreen(
                        game = game,
                        ads = ads,
                        onStart = {
                            game.startGame()
                            screen = Screen.Game
                        },
                        onResume = {
                            if (game.resumeGame()) screen = Screen.Game
                        },
                        onHistory = { screen = Screen.History },
                        onPuzzles = { screen = Screen.Puzzles }
                    )
                }
            }
        }
    }

    override fun onPause() {
        MusicPlayer.onPause()
        game.pauseClock()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        // v1.0.13: 업데이트 내려받기가 끝났을 때 화면이 떠 있는지 판단하는 데 씁니다.
        AppVisibility.isForeground = true
        MusicPlayer.onResume()
        game.resumeClock()
    }

    override fun onStop() {
        AppVisibility.isForeground = false
        super.onStop()
    }

    override fun onDestroy() {
        game.close()
        puzzles.close()
        SoundFx.release()
        Haptics.release()
        MusicPlayer.release()
        super.onDestroy()
    }
}
