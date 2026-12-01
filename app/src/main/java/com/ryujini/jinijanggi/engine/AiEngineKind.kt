package com.ryujini.jinijanggi.engine

/**
 * AI 엔진 선택지.
 *
 * - [ON_DEVICE_FREE]  : 앱에 들어 있는 Fairy-Stockfish(+간이 대체 AI). 기본값.
 * - [ON_DEVICE_GEMMA] : 폰에 받아 둔 Gemma 4 모델로 직접 둡니다. 모델은 처음 한 번만 내려받고,
 *                       같은 서명 키로 서명된 다른 지니 앱들과 content provider 로 나눠 씁니다.
 * - [GEMINI]          : Google Gemini 에 판면과 합법 수를 보내 수를 고릅니다(인터넷 필요).
 *
 * Gemma 4·Gemini 쪽이 응답하지 않으면 언제나 [ON_DEVICE_FREE] 로 안전하게 되돌아갑니다.
 */
enum class AiEngineKind(val label: String, val note: String, val detail: String) {

    ON_DEVICE_FREE(
        "무료 온디바이스",
        "Fairy-Stockfish",
        "폰 안에서 바로 둡니다. 인터넷 없이도 되고 가장 빠릅니다."
    ),

    ON_DEVICE_GEMMA(
        "온디바이스 Gemma 4",
        "폰에서 직접 추론",
        "처음 한 번만 모델을 받아 두고(약 555MB) 같은 서명 키의 지니 앱들과 함께 씁니다. 실패하면 무료 엔진으로 둡니다."
    ),

    GEMINI(
        "Google Gemini",
        "클라우드 AI",
        "인터넷으로 Gemini 에 물어 수를 고릅니다. 내장 키를 쓰고, 내 키를 넣으면 그 키를 씁니다."
    );

    companion object {
        val DEFAULT: AiEngineKind = ON_DEVICE_FREE

        fun byName(name: String?): AiEngineKind =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
