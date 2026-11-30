package com.ryujini.jinijanggi.ui

import android.content.Context
import android.media.MediaPlayer
import com.ryujini.jinijanggi.R

/**
 * 배경음악.
 *
 * 저작권이 없는(퍼블릭 도메인·CC0) 실제 클래식 연주 녹음 세 곡을 앱에 넣었습니다.
 *  - 에릭 사티 — 짐노페디 1번
 *  - 클로드 드뷔시 — 달빛
 *  - 요한 제바스티안 바흐 — G선상의 아리아
 *
 * 기본값은 '없음'이고, 설정에서 고르면 그때부터 조용히 반복 재생합니다.
 * 앱이 뒤로 가면(onPause/onStop) 멈추고, 돌아오면(onResume) 이어서 재생합니다.
 * 폰이 진동/무음 모드이면 아예 재생하지 않습니다(설정이 바뀌면 돌아올 때 바로 반영).
 */
object MusicPlayer {

    enum class Track(val label: String, val note: String, val rawId: Int) {
        NONE("없음", "조용히 두기", 0),
        GYMNOPEDIE("사티 · 짐노페디 1번", "잔잔한 피아노", R.raw.bgm_gymnopedie),
        CLAIR_DE_LUNE("드뷔시 · 달빛", "몽환적인 피아노", R.raw.bgm_clair_de_lune),
        BACH("바흐 · G선상의 아리아", "현악과 피아노", R.raw.bgm_bach_air);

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

    /** 폰이 무음·진동 모드라 소리를 내면 안 되는가. */
    fun muted(): Boolean = SoundFx.muted(context)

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
                if (resumed && !muted()) start()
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

    /** 앱으로 돌아왔을 때. 무음·진동 모드면 조용히 멈춰 있습니다. */
    fun onResume() {
        resumed = true
        try {
            val p = player ?: return
            if (muted()) {
                if (p.isPlaying) p.pause()
                return
            }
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
