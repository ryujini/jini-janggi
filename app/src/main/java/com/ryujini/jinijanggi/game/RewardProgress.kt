package com.ryujini.jinijanggi.game

/**
 * 5승 사진 보상 진행도.
 *
 * 사진은 모두 3장이고, 한 장은 **5칸**으로 나뉘어 있습니다.
 * 처음에는 사진 전체가 흐린 가림막으로 덮여 있고, 한 판 이길 때마다 한 칸(1/5)씩 지워집니다.
 * 한 장이 다 열리면(5승) 다음 사진으로 넘어갑니다.
 *
 * 이 파일은 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */
data class RewardProgress(
    /** 지금 열고 있는 사진 번호(0부터). 3이면 세 장 모두 완성입니다. */
    val photoIndex: Int = 0,
    /** 지금 사진에서 지워진 칸 수(0~5). */
    val revealed: Int = 0
)

object RewardRules {

    /** 보상 사진 장수. */
    const val PHOTO_COUNT = 3

    /** 한 장을 다 여는 데 필요한 승리 수(칸 수). */
    const val STEPS = 5

    val INITIAL = RewardProgress()

    /** 한 판 이겼을 때의 진행도. 마지막 칸이면 다음 사진으로 넘어갑니다. */
    fun onWin(p: RewardProgress): RewardProgress {
        if (allDone(p)) return p
        val next = p.revealed + 1
        return if (next >= STEPS) {
            val photo = p.photoIndex + 1
            if (photo >= PHOTO_COUNT) RewardProgress(PHOTO_COUNT, STEPS) else RewardProgress(photo, 0)
        } else {
            RewardProgress(p.photoIndex, next)
        }
    }

    /** 세 장 모두 다 열었는가. */
    fun allDone(p: RewardProgress): Boolean = p.photoIndex >= PHOTO_COUNT

    /** 지금 화면에 보여 줄 사진 번호(0부터, 완성 뒤에는 마지막 장). */
    fun currentPhoto(p: RewardProgress): Int =
        p.photoIndex.coerceIn(0, PHOTO_COUNT - 1)

    /** 지금 사진에서 지워진 칸 수(완성 뒤에는 5). */
    fun currentRevealed(p: RewardProgress): Int =
        if (allDone(p)) STEPS else p.revealed.coerceIn(0, STEPS)

    /** 칸 i 가 지워졌는가 — 앞에서부터 차례로 열립니다. */
    fun isBandRevealed(p: RewardProgress, index: Int): Boolean =
        index < currentRevealed(p)

    /** "3/5" 처럼 보여 줄 글자. */
    fun stepLabel(p: RewardProgress): String = "${currentRevealed(p)}/$STEPS"

    /** 완성한 사진 수 — 화면 아래 점 표시에 씁니다. */
    fun completedPhotos(p: RewardProgress): Int =
        if (allDone(p)) PHOTO_COUNT else p.photoIndex

    /** 결과 화면에 띄울 한 줄. */
    fun resultLabel(p: RewardProgress, previous: RewardProgress): String =
        when {
            allDone(previous) && allDone(p) -> "보상 사진을 모두 열었습니다"
            currentPhoto(p) != currentPhoto(previous) ->
                "사진 ${currentPhoto(previous) + 1} 완성! 다음 사진 ${stepLabel(p)}"
            else -> "사진 ${currentPhoto(p) + 1} · ${stepLabel(p)} (한 판 더 이기면 한 칸 더 공개)"
        }

    fun decode(text: String?): RewardProgress {
        if (text.isNullOrBlank()) return INITIAL
        val f = text.split(',')
        if (f.size < 2) return INITIAL
        val photo = f[0].toIntOrNull()?.coerceIn(0, PHOTO_COUNT) ?: return INITIAL
        val revealed = f[1].toIntOrNull()?.coerceIn(0, STEPS) ?: return INITIAL
        return RewardProgress(photo, revealed)
    }

    fun encode(p: RewardProgress): String = "${p.photoIndex},${p.revealed}"
}
