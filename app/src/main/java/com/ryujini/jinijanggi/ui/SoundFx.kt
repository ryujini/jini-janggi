package com.ryujini.jinijanggi.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.ryujini.jinijanggi.R

/**
 * 장기 소리.
 *
 * 미리 만들어 둔 나무 타격음(res/raw)을 SoundPool 로 짧게 재생합니다.
 * 착수음은 piece_1~4 네 가지를 번갈아 써서 같은 소리가 반복되지 않습니다.
 *
 * 폰이 **진동/무음 모드**이면 착수음·효과음 모두 울리지 않습니다.
 * (재생할 때마다 매번 확인하므로, 대국 도중 무음으로 바꿔도 바로 따라갑니다.)
 */
object SoundFx {

    private var pool: SoundPool? = null
    private var audioManager: AudioManager? = null
    private var pickId = 0
    private var captureId = 0
    private var checkId = 0
    private var winId = 0
    private var loseId = 0
    private var tickId = 0
    private var moveIds: IntArray = IntArray(0)
    private var loaded = false

    fun init(context: Context) {
        if (pool != null) return
        val app = context.applicationContext
        audioManager = runCatching {
            app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }.getOrNull()
        pool = try {
            SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .build()
        } catch (e: Exception) {
            null
        }
        val p = pool ?: return
        p.setOnLoadCompleteListener { _, _, status -> if (status == 0) loaded = true }
        moveIds = intArrayOf(
            runCatching { p.load(app, R.raw.piece_1, 1) }.getOrDefault(0),
            runCatching { p.load(app, R.raw.piece_2, 1) }.getOrDefault(0),
            runCatching { p.load(app, R.raw.piece_3, 1) }.getOrDefault(0),
            runCatching { p.load(app, R.raw.piece_4, 1) }.getOrDefault(0)
        )
        pickId = runCatching { p.load(app, R.raw.piece_pick, 1) }.getOrDefault(0)
        captureId = runCatching { p.load(app, R.raw.piece_capture, 1) }.getOrDefault(0)
        checkId = runCatching { p.load(app, R.raw.check, 1) }.getOrDefault(0)
        winId = runCatching { p.load(app, R.raw.win, 1) }.getOrDefault(0)
        loseId = runCatching { p.load(app, R.raw.lose, 1) }.getOrDefault(0)
        tickId = runCatching { p.load(app, R.raw.tick, 1) }.getOrDefault(0)
    }

    /** 폰이 무음(RINGER_MODE_SILENT) 또는 진동(RINGER_MODE_VIBRATE)인가. */
    fun muted(ctx: Context? = null): Boolean {
        val am = audioManager ?: runCatching {
            (ctx?.applicationContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
        }.getOrNull()?.also { audioManager = it }
        val mode = runCatching { am?.ringerMode }.getOrNull() ?: return false
        return mode == AudioManager.RINGER_MODE_SILENT || mode == AudioManager.RINGER_MODE_VIBRATE
    }

    private fun play(id: Int, volume: Float = 1f, rate: Float = 1f) {
        if (id == 0) return
        if (muted()) return
        try {
            pool?.play(id, volume, volume, 1, 0, rate.coerceIn(0.5f, 2f))
        } catch (e: Exception) {
            // 소리는 실패해도 대국에 지장이 없습니다.
        }
    }

    /** 알을 집어 들 때의 가벼운 소리. */
    fun pick(enabled: Boolean) {
        if (!enabled) return
        play(pickId, 0.55f)
    }

    /** 알을 판에 놓을 때의 묵직한 '탁!'. 잡는 수는 조금 더 단단하게. */
    fun move(enabled: Boolean, capture: Boolean) {
        if (!enabled) return
        if (capture) {
            play(captureId, 0.95f)
        } else {
            val pool = moveIds.filter { it != 0 }
            if (pool.isEmpty()) return
            play(pool.random(), 0.95f)
        }
    }

    /** 장군! — 징과 북이 함께 울리는 소리. */
    fun check(enabled: Boolean) {
        if (!enabled) return
        play(checkId, 0.95f)
    }

    /** 승리 팡파르. */
    fun win(enabled: Boolean) {
        if (!enabled) return
        play(winId, 0.95f)
    }

    /** 패배 — 낮게 가라앉는 선율. */
    fun lose(enabled: Boolean) {
        if (!enabled) return
        play(loseId, 0.9f)
    }

    /** 초읽기 초침. */
    fun tick(enabled: Boolean) {
        if (!enabled) return
        play(tickId, 0.75f)
    }

    fun release() {
        try {
            pool?.release()
        } catch (e: Exception) {
            // 무시
        }
        pool = null
        audioManager = null
        loaded = false
    }
}
