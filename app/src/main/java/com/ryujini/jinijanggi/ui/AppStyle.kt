package com.ryujini.jinijanggi.ui

import androidx.compose.ui.graphics.Color

/**
 * 장기판 테마. 대국 중 설정에서 즉시 바꿀 수 있고, 고른 값은 저장됩니다.
 *
 * 첫 번째(PRESSED_WOOD)가 기본값입니다 — 사용자가 보내 준 참고 사진처럼
 * 밝고 선명한 원목 장기판이라 장기알과 격자가 또렷하게 보입니다.
 */
enum class BoardStyle(
    val label: String,
    val note: String,
    val frame: List<Color>,
    val face: List<Color>,
    val grainLight: Color,
    val grainDark: Color,
    val line: Color,
    val heavyLine: Color,
    val border: Color,
    val dot: Color,
    val frameEdge: Color
) {
    PRESSED_WOOD(
        label = "밝은 원목",
        note = "고대비 기본",
        frame = listOf(Color(0xFFD3AC72), Color(0xFFB98C4E), Color(0xFF8A6132)),
        face = listOf(Color(0xFFFBF0D2), Color(0xFFF6E4B8), Color(0xFFF1DCA9), Color(0xFFE9CE96)),
        grainLight = Color(0xFFFFFFFF),
        grainDark = Color(0xFFC79A5C),
        line = Color(0xFF7A5327),
        heavyLine = Color(0xFF553417),
        border = Color(0xFF8A6132),
        dot = Color(0xFF6B4720),
        frameEdge = Color(0xFF4A2F14)
    ),
    PINE(
        label = "비자나무",
        note = "전통 원목",
        frame = listOf(Color(0xFF7A5231), Color(0xFF5B3A20), Color(0xFF3F2714)),
        face = listOf(Color(0xFFF4E0B8), Color(0xFFE9C996), Color(0xFFE5C28C), Color(0xFFD2A76B)),
        grainLight = Color(0xFFFFFFFF),
        grainDark = Color(0xFF8A5A28),
        line = Color(0xFF6B4A26),
        heavyLine = Color(0xFF4E331A),
        border = Color(0xFF6B451F),
        dot = Color(0xFF5C3E1D),
        frameEdge = Color(0xFF2A1A0D)
    ),
    DARK_WALNUT(
        label = "호두나무",
        note = "짙고 묵직한",
        frame = listOf(Color(0xFF4A3524), Color(0xFF33241A), Color(0xFF1E140D)),
        face = listOf(Color(0xFF9A6E48), Color(0xFF7C5433), Color(0xFF6E492B), Color(0xFF573820)),
        grainLight = Color(0xFFE3C39A),
        grainDark = Color(0xFF2B1B10),
        line = Color(0xFFE0C49B),
        heavyLine = Color(0xFFF0DCBB),
        border = Color(0xFF2C1D12),
        dot = Color(0xFFD8BC93),
        frameEdge = Color(0xFF120B06)
    ),
    BAMBOO_JADE(
        label = "대나무·청자",
        note = "은은한 초록빛",
        frame = listOf(Color(0xFF5F6E5E), Color(0xFF4A574B), Color(0xFF333F36)),
        face = listOf(Color(0xFFEDF2E6), Color(0xFFDEE8D8), Color(0xFFD8E3D2), Color(0xFFC6D6C2)),
        grainLight = Color(0xFFFFFFFF),
        grainDark = Color(0xFF7C8C74),
        line = Color(0xFF5D6F5C),
        heavyLine = Color(0xFF46564A),
        border = Color(0xFF6E7F6C),
        dot = Color(0xFF5B6D5A),
        frameEdge = Color(0xFF28322B)
    )
}

/**
 * 장기알 테마.
 *
 * 첫 번째(IVORY_3D)가 기본값 — 선명한 흰·상아색 팔각 알에 두꺼운 회색 입체 테두리,
 * 초(楚)는 진파랑, 한(漢)은 진빨강 글자로 고대비입니다.
 */
enum class PieceStyle(
    val label: String,
    val note: String,
    val face: List<Color>,
    val wall: List<Color>,
    val edge: Color,
    val innerRing: Color,
    val choText: Color,
    val hanText: Color
) {
    IVORY_3D(
        label = "선명 상아",
        note = "고대비 기본",
        face = listOf(Color(0xFFFFFFFA), Color(0xFFFBF4E4), Color(0xFFF0E4CB)),
        wall = listOf(Color(0xFFD7D2C6), Color(0xFF9C9689)),
        edge = Color(0xFF7E786D),
        innerRing = Color(0xFFB9B2A3),
        choText = Color(0xFF10307F),
        hanText = Color(0xFFB01818)
    ),
    CLASSIC(
        label = "전통 나무알",
        note = "밝은 원목",
        face = listOf(Color(0xFFFBF0D8), Color(0xFFF0DCB8), Color(0xFFDFC193)),
        wall = listOf(Color(0xFFB08A55), Color(0xFF7C5A32)),
        edge = Color(0xFF7B5531),
        innerRing = Color(0xFFB08A55),
        choText = Color(0xFF17594A),
        hanText = Color(0xFF9B2626)
    ),
    JADE_IVORY(
        label = "상아·옥색",
        note = "옅은 옥빛",
        face = listOf(Color(0xFFFDFBF2), Color(0xFFF2F2E2), Color(0xFFDCE6CF)),
        wall = listOf(Color(0xFFC3CBB2), Color(0xFF8C9779)),
        edge = Color(0xFF8E9880),
        innerRing = Color(0xFFBCC7A9),
        choText = Color(0xFF1A6A58),
        hanText = Color(0xFF9A3A2C)
    ),
    EBONY(
        label = "흑단·옻칠",
        note = "검고 윤나는",
        face = listOf(Color(0xFF554439), Color(0xFF362A22), Color(0xFF1D1613)),
        wall = listOf(Color(0xFF120C09), Color(0xFF050303)),
        edge = Color(0xFFB99A64),
        innerRing = Color(0xFF8A6A3F),
        choText = Color(0xFFD6ECDC),
        hanText = Color(0xFFF4CE93)
    )
}
