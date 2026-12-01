package com.ryujini.jinijanggi.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import kotlinx.coroutines.delay

/**
 * 차(車)가 잡힐 때 판이 여러 조각으로 갈라졌다가 다시 붙는 연출.
 *
 * v1.0.8 까지는 애니메이션의 도착값이 1f 라서, 연출이 끝난 뒤 판이 **쪼개진 채로**
 * 멈춰 버렸습니다. 이제는 1f 까지 벌렸다가 반드시 0f 로 돌아오고,
 * 도중에 취소되거나 예외가 나도 `finally` 에서 0f 로 되돌립니다.
 */
object SplitAnimation {

    /** 0 → 1 로 벌어지는 시간(ms). */
    const val PEAK_MS = 200

    /** 가장 벌어진 모습을 잠깐 머금는 시간(ms). */
    const val HOLD_MS = 240

    /** 다시 맞춰지는 시간(ms). */
    const val RETURN_MS = 360

    /** 연출 전체 길이(ms). */
    const val TOTAL_MS = PEAK_MS + HOLD_MS + RETURN_MS

    /**
     * [split] 을 0f → 1f → 0f 로 움직입니다. 끝나면 반드시 0f 입니다.
     * [onPeak] 은 가장 크게 갈라진 순간에 한 번 불립니다(시험에서 확인용).
     */
    suspend fun run(split: Animatable<Float, AnimationVector1D>, onPeak: () -> Unit = {}) {
        try {
            split.snapTo(0f)
            split.animateTo(1f, tween(PEAK_MS, easing = FastOutSlowInEasing))
            onPeak()
            delay(HOLD_MS.toLong())
            split.animateTo(0f, tween(RETURN_MS, easing = FastOutSlowInEasing))
        } finally {
            // 취소·예외로 끝나도 판은 반드시 원래대로 돌아옵니다.
            split.snapTo(0f)
        }
    }
}
