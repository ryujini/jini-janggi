package com.ryujini.jinijanggi.ui

import android.media.AudioManager
import android.media.ToneGenerator

/** 착수 효과음. 안드로이드 기본 알림음(ToneGenerator)만 씁니다. */
object SoundFx {

    private var tone: ToneGenerator? = null

    private fun generator(): ToneGenerator? {
        if (tone == null) {
            tone = try {
                ToneGenerator(AudioManager.STREAM_MUSIC, 65)
            } catch (e: Exception) {
                null
            }
        }
        return tone
    }

    private fun play(type: Int, durationMs: Int) {
        try {
            generator()?.startTone(type, durationMs)
        } catch (e: Exception) {
            // 소리는 실패해도 대국에 지장이 없습니다.
        }
    }

    fun pick(enabled: Boolean) {
        if (!enabled) return
        play(ToneGenerator.TONE_PROP_ACK, 40)
    }

    fun move(enabled: Boolean, capture: Boolean) {
        if (!enabled) return
        play(if (capture) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP, 60)
    }

    fun check(enabled: Boolean) {
        if (!enabled) return
        play(ToneGenerator.TONE_PROP_NACK, 120)
    }

    fun win(enabled: Boolean) {
        if (!enabled) return
        play(ToneGenerator.TONE_PROP_ACK, 200)
    }

    fun release() {
        try {
            tone?.release()
        } catch (e: Exception) {
            // 무시
        }
        tone = null
    }
}
