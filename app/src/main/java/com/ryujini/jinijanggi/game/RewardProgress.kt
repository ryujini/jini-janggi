package com.ryujini.jinijanggi.game

import kotlin.random.Random

/**
 * 5승 사진 보상 진행도.
 *
 * 사진은 모두 3장이고, 한 장은 **5개 구역**으로 나뉘어 있습니다.
 * 처음에는 사진 전체가 밝은 구름·안개로 덮여 있고, 한 판 이길 때마다
 * 아직 안 열린 구역 중 **하나가 무작위로** 걷힙니다(구역마다 순서가 제각각).
 * 한 장이 다 열리면(5승) 다음 사진으로 넘어갑니다.
 *
 * [mask] 는 지금 사진에서 열린 구역을 나타내는 5비트 표식입니다(0b00000 ~ 0b11111).
 * 앱을 껐다 켜도 어느 구역이 열렸는지 그대로 남도록 글자로 인코딩합니다.
 *
 * 이 파일은 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */
data class RewardProgress(
    /** 지금 열고 있는 사진 번호(0부터). 3이면 세 장 모두 완성입니다. */
    val photoIndex: Int = 0,
    /** 지금 사진에서 열린 구역 비트(0~31). 비트 i 가 1이면 i번 구역이 걷힌 것입니다. */
    val mask: Int = 0
) {
    /** 지금 사진에서 걷힌 구역 수(0~5). */
    val revealed: Int get() = (mask and RewardRules.FULL_MASK).countOneBits()
}

/**
 * 사진 한 장을 나눈 한 구역(가로·세로 비율 0~1).
 * 구역 i 가 열리면 그 자리의 구름이 걷힙니다.
 */
data class PhotoRegion(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

/** 다섯 구역은 사진을 빈틈·겹침 없이 나눕니다(위 2 · 가운데 2 · 아래 1). */
object RewardRegions {
    val ALL: List<PhotoRegion> = listOf(
        PhotoRegion(0.00f, 0.00f, 0.50f, 0.34f),
        PhotoRegion(0.50f, 0.00f, 1.00f, 0.34f),
        PhotoRegion(0.00f, 0.34f, 0.50f, 0.67f),
        PhotoRegion(0.50f, 0.34f, 1.00f, 0.67f),
        PhotoRegion(0.00f, 0.67f, 1.00f, 1.00f)
    )
}

object RewardRules {

    /** 보상 사진 장수. */
    const val PHOTO_COUNT = 3

    /** 한 장을 다 여는 데 필요한 승리 수(구역 수). */
    const val STEPS = 5

    /** 다섯 구역이 모두 열린 표식. */
    const val FULL_MASK = (1 shl STEPS) - 1

    val INITIAL = RewardProgress()

    /**
     * 한 판 이겼을 때의 진행도.
     * 아직 안 열린 구역 중 **무작위로 하나**를 걷습니다. 다섯 구역이 모두 열리면 다음 사진으로 넘어갑니다.
     */
    fun onWin(p: RewardProgress, random: Random = Random.Default): RewardProgress {
        if (allDone(p)) return p
        val opened = p.mask and FULL_MASK
        val closedBits = (0 until STEPS).filter { opened and (1 shl it) == 0 }
        if (closedBits.isEmpty()) return p
        val nextMask = opened or (1 shl closedBits[random.nextInt(closedBits.size)])
        if (nextMask != FULL_MASK) return RewardProgress(p.photoIndex, nextMask)
        val photo = p.photoIndex + 1
        return if (photo >= PHOTO_COUNT) RewardProgress(PHOTO_COUNT, 0) else RewardProgress(photo, 0)
    }

    /**
     * 이긴 직후 화면에 **단독으로 크게** 보여 줄 진행도.
     *
     * 5승째로 사진 한 장이 완성되면, 다음 사진의 `0/5` 가 아니라
     * 방금 완성된 사진이 **다 열린 모습**으로 보여야 합니다.
     */
    fun showcase(before: RewardProgress, after: RewardProgress): RewardProgress =
        if (after.photoIndex != before.photoIndex && !allDone(before)) {
            RewardProgress(currentPhoto(before), FULL_MASK)
        } else {
            after
        }

    /** 세 장 모두 다 열었는가. */
    fun allDone(p: RewardProgress): Boolean = p.photoIndex >= PHOTO_COUNT

    /** 지금 화면에 보여 줄 사진 번호(0부터, 완성 뒤에는 마지막 장). */
    fun currentPhoto(p: RewardProgress): Int =
        p.photoIndex.coerceIn(0, PHOTO_COUNT - 1)

    /** 지금 사진에서 걷힌 구역 수(완성 뒤에는 5). */
    fun currentRevealed(p: RewardProgress): Int =
        if (allDone(p)) STEPS else p.revealed.coerceIn(0, STEPS)

    /** 지금 사진의 구역 표식(완성 뒤에는 전부 열린 상태). */
    fun currentMask(p: RewardProgress): Int =
        if (allDone(p)) FULL_MASK else p.mask and FULL_MASK

    /** 구역 [index] 가 걷혔는가. */
    fun isRegionRevealed(p: RewardProgress, index: Int): Boolean =
        index in 0 until STEPS && currentMask(p) and (1 shl index) != 0

    /** 완성한 사진 수 — 화면 아래 점 표시에 씁니다. */
    fun completedPhotos(p: RewardProgress): Int =
        if (allDone(p)) PHOTO_COUNT else p.photoIndex

    fun decode(text: String?): RewardProgress {
        if (text.isNullOrBlank()) return INITIAL
        val f = text.split(',')
        // v1.0.9 부터: "v2,사진,구역표식"
        if (f.size >= 3 && f[0].trim() == VERSION) {
            val photo = f[1].toIntOrNull()?.coerceIn(0, PHOTO_COUNT) ?: return INITIAL
            val mask = f[2].toIntOrNull()?.and(FULL_MASK) ?: 0
            return RewardProgress(photo, mask)
        }
        // v1.0.8 까지: "사진,칸수" — 앞에서부터 차례로 열린 것으로 되살립니다.
        if (f.size < 2) return INITIAL
        val photo = f[0].toIntOrNull()?.coerceIn(0, PHOTO_COUNT) ?: return INITIAL
        val revealed = f[1].toIntOrNull()?.coerceIn(0, STEPS) ?: return INITIAL
        return RewardProgress(photo, if (revealed >= STEPS) FULL_MASK else (1 shl revealed) - 1)
    }

    fun encode(p: RewardProgress): String = "$VERSION,${p.photoIndex},${p.mask and FULL_MASK}"

    private const val VERSION = "v2"
}
