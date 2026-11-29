package com.ryujini.jinijanggi.ui

import android.content.Context
import android.media.MediaPlayer
import com.ryujini.jinijanggi.R

/**
 * 배경음악.
 *
 * 가야금·대금·장구로 연주하는 한국 전통 5음계 선율 세 곡을 앱 안에 직접
 * 합성해 넣었습니다(res/raw). 모두 전통 선율을 바탕으로 한 순수 합성입니다.
 * 기본값은 '없음'이고, 설정에서 고르면 그때부터 조용히 반복 재생합니다.
 * 앱이 뒤로 가면(onPause/onStop) 멈추고, 돌아오면(onResume) 이어서 재생합니다.
 */
object MusicPlayer {

    enum class Track(val label: String, val note: String, val rawId: Int) {
        NONE("없음", "조용히 두기", 0),
        ARIRANG("아리랑 변주", "가야금 · 대금 · 장구", R.raw.bgm_arirang),
        DORAJI("도라지타령", "흥겨운 민요 장단", R.raw.bgm_doraji),
        PYEONGJO("궁중 평조", "느리고 장엄한 정악", R.raw.bgm_pyeongjo);

        companion object {
            fun byName(name: String?): Track =
                values().firstOrNull { it.name == name } ?: NONE
        }
    }

    private var player: MediaPlayer? = null
    private var context: Context? = null
    private var resumed = true

    var current: Track = Track.NONE
        private set

    fun init(context: Context, track: Track) {
        this.context = context.applicationContext
        select(track)
    }

    fun select(track: Track) {
        current = track
        stop()
        if (track == Track.NONE) return
        val app = context ?: return
        try {
            player = MediaPlayer.create(app, track.rawId)?.apply {
                isLooping = true
                setVolume(0.55f, 0.55f)
                if (resumed) start()
            }
        } catch (e: Exception) {
            player = null
        }
    }

    /** 앱이 화면에서 벗어날 때. */
    fun onPause() {
        resumed = false
        try {
            player?.takeIf { it.isPlaying }?.pause()
        } catch (e: Exception) {
            // 무시
        }
    }

    /** 앱으로 돌아왔을 때. */
    fun onResume() {
        resumed = true
        try {
            val p = player ?: return
            if (!p.isPlaying) p.start()
        } catch (e: Exception) {
            // 무시
        }
    }

    private fun stop() {
        try {
            player?.stop()
        } catch (e: Exception) {
            // 무시
        }
        try {
            player?.release()
        } catch (e: Exception) {
            // 무시
        }
        player = null
    }

    fun release() {
        stop()
        context = null
        current = Track.NONE
    }
}
