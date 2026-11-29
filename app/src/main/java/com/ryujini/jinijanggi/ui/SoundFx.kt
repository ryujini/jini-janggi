package com.ryujini.jinijanggi.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.ryujini.jinijanggi.R

/**
 * 장기알 소리.
 *
 * 미리 만들어 둔 나무 타격음(res/raw)을 SoundPool 로 짧게 재생합니다.
 * 전자음(ToneGenerator) 대신 실제 나무 장기알을 판에 놓는 소리를 씁니다.
 */
object SoundFx {

    private var pool: SoundPool? = null
    private var pickId = 0
    private var placeId = 0
    private var captureId = 0
    private var checkId = 0
    private var loaded = false

    fun init(context: Context) {
        if (pool != null) return
        val app = context.applicationContext
        pool = try {
            SoundPool.Builder()
                .setMaxStreams(6)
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
        pickId = runCatching { p.load(app, R.raw.piece_pick, 1) }.getOrDefault(0)
        placeId = runCatching { p.load(app, R.raw.piece_place, 1) }.getOrDefault(0)
        captureId = runCatching { p.load(app, R.raw.piece_capture, 1) }.getOrDefault(0)
        checkId = runCatching { p.load(app, R.raw.piece_check, 1) }.getOrDefault(0)
    }

    private fun play(id: Int, volume: Float = 1f, rate: Float = 1f) {
        if (id == 0) return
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

    /** 알을 판에 놓을 때의 '딱' 소리. 잡는 수는 조금 더 단단하게. */
    fun move(enabled: Boolean, capture: Boolean) {
        if (!enabled) return
        if (capture) {
            play(captureId, 0.95f)
        } else {
            // 매번 같은 소리가 되지 않게 아주 살짝 높낮이를 흔든다.
            val rate = 0.97f + (0..6).random() * 0.012f
            play(placeId, 0.9f, rate)
        }
    }

    fun check(enabled: Boolean) {
        if (!enabled) return
        play(checkId, 0.9f)
    }

    fun win(enabled: Boolean) {
        if (!enabled) return
        play(checkId, 0.8f)
    }

    fun release() {
        try {
            pool?.release()
        } catch (e: Exception) {
            // 무시
        }
        pool = null
        loaded = false
    }
}
