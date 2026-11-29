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
import com.ryujini.jinijanggi.ui.GameScreen
import com.ryujini.jinijanggi.ui.InterstitialHelper
import com.ryujini.jinijanggi.ui.JiniJanggiTheme
import com.ryujini.jinijanggi.ui.MusicPlayer
import com.ryujini.jinijanggi.ui.SoundFx
import com.ryujini.jinijanggi.ui.StartScreen

class MainActivity : ComponentActivity() {

    private lateinit var game: GameController
    private lateinit var ads: InterstitialHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        game = GameController(this)
        ads = InterstitialHelper(this)
        SoundFx.init(this)
        MusicPlayer.init(this, game.bgm)
        // 광고 SDK 초기화. 실패해도 게임은 그대로 돌아갑니다.
        runCatching { MobileAds.initialize(this) { } }
        setContent {
            JiniJanggiTheme {
                var playing by remember { mutableStateOf(false) }

                BackHandler(enabled = playing) {
                    game.leaveGame()
                    playing = false
                }

                if (playing) {
                    GameScreen(
                        game = game,
                        ads = ads,
                        onLeave = {
                            game.leaveGame()
                            playing = false
                        }
                    )
                } else {
                    StartScreen(
                        game = game,
                        onStart = {
                            game.startGame()
                            playing = true
                        },
                        onResume = {
                            if (game.resumeGame()) playing = true
                        }
                    )
                }
            }
        }
    }

    override fun onPause() {
        MusicPlayer.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        MusicPlayer.onResume()
    }

    override fun onDestroy() {
        game.close()
        SoundFx.release()
        MusicPlayer.release()
        super.onDestroy()
    }
}
