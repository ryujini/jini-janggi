package com.ryujini.jinijanggi.ui

import androidx.compose.ui.graphics.Color

/**
 * 장기판 테마 3종. 대국 중 설정에서 즉시 바꿀 수 있고, 고른 값은 저장됩니다.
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
    WALNUT(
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
    BAMBOO(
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
 * 장기알 테마 3종.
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
    IVORY(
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
