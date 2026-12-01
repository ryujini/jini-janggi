package com.ryujini.jinijanggi.game

/** 사활 문제의 한 기물. */
data class PuzzlePiece(val x: Int, val y: Int, val side: Side, val kind: Kind)

/** 사활(외통수) 문제 단계. [plies] 는 공격 측이 외통수까지 쓸 수 있는 반수입니다. */
enum class PuzzleStage(val label: String, val plies: Int, val note: String) {
    BEGINNER("입문", 1, "한 수로 외통수"),
    NOVICE("초급", 3, "석 수 안에 외통수"),
    INTERMEDIATE("중급", 5, "다섯 수 안에 외통수")
}

/**
 * 사활 문제 한 문제.
 *
 * 사용자는 늘 **초(楚) 진영 = 공격 측**으로 아래쪽에서 두고, 한(漢)이 최선의 방어를 합니다.
 * 수록된 모든 문제는 단위 테스트(`PuzzleTest`)에서
 *   ① 한국 장기 규칙에 맞는 배치인지(궁성·빅장·중복 없음·수비가 이미 장군이 아님)
 *   ② 정해진 반수 안에 실제로 강제 외통수가 성립하는지(MateSearch)
 * 를 검사합니다.
 */
data class Puzzle(
    val id: String,
    val stage: PuzzleStage,
    val title: String,
    val pieces: List<PuzzlePiece>,
    val hint: String
) {
    /** 공격 측 — 사용자. */
    val attacker: Side get() = Side.CHO

    val defender: Side get() = Side.HAN

    val plies: Int get() = stage.plies

    fun board(): Board = Board.build { x, y ->
        pieces.firstOrNull { it.x == x && it.y == y }?.let { Piece(it.side, it.kind) }
    }
}

object Puzzles {

    private fun p(x: Int, y: Int, side: Side, kind: Kind) = PuzzlePiece(x, y, side, kind)

    val ALL: List<Puzzle> = listOf(
        /* ---------------- 입문 : 한 수 외통수 ---------------- */
        Puzzle(
            id = "b1",
            stage = PuzzleStage.BEGINNER,
            title = "차와 포의 첫 수",
            pieces = listOf(
                p(5, 0, Side.CHO, Kind.GENERAL),
                p(1, 6, Side.CHO, Kind.CHARIOT),
                p(7, 8, Side.CHO, Kind.CANNON),
                p(5, 8, Side.HAN, Kind.ADVISOR),
                p(5, 9, Side.HAN, Kind.GENERAL)
            ),
            hint = "차를 곧장 궁이 있는 줄로 올려 장군을 겁니다. 사가 길을 막고 있어 궁이 도망갈 곳이 없습니다."
        ),
        Puzzle(
            id = "b2",
            stage = PuzzleStage.BEGINNER,
            title = "포 뒤의 차",
            pieces = listOf(
                p(4, 0, Side.CHO, Kind.GENERAL),
                p(1, 5, Side.CHO, Kind.CHARIOT),
                p(4, 8, Side.CHO, Kind.CANNON),
                p(6, 8, Side.CHO, Kind.CHARIOT),
                p(5, 7, Side.HAN, Kind.GENERAL)
            ),
            hint = "포가 궁 옆을 지키고 있습니다. 다른 차로 옆줄에서 장군을 걸어 보세요."
        ),
        Puzzle(
            id = "b3",
            stage = PuzzleStage.BEGINNER,
            title = "아래에서 올라오는 차",
            pieces = listOf(
                p(5, 2, Side.CHO, Kind.GENERAL),
                p(2, 6, Side.CHO, Kind.CHARIOT),
                p(1, 8, Side.CHO, Kind.CHARIOT),
                p(8, 5, Side.CHO, Kind.CANNON),
                p(3, 9, Side.HAN, Kind.GENERAL)
            ),
            hint = "궁은 궁성 구석에 몰려 있습니다. 차를 궁 앞줄까지 올려 보세요."
        ),
        Puzzle(
            id = "b4",
            stage = PuzzleStage.BEGINNER,
            title = "두 차의 협공",
            pieces = listOf(
                p(3, 1, Side.CHO, Kind.GENERAL),
                p(5, 6, Side.CHO, Kind.CHARIOT),
                p(3, 7, Side.CHO, Kind.CHARIOT),
                p(4, 9, Side.HAN, Kind.GENERAL)
            ),
            hint = "이미 한 차가 궁 옆줄을 막고 있습니다. 나머지 차로 장군을 걸면 끝입니다."
        ),

        /* ---------------- 초급 : 석 수 안에 외통수 ---------------- */
        Puzzle(
            id = "n1",
            stage = PuzzleStage.NOVICE,
            title = "사 하나를 뚫고",
            pieces = listOf(
                p(5, 0, Side.CHO, Kind.GENERAL),
                p(4, 1, Side.CHO, Kind.CHARIOT),
                p(5, 1, Side.CHO, Kind.CHARIOT),
                p(5, 7, Side.HAN, Kind.ADVISOR),
                p(3, 9, Side.HAN, Kind.GENERAL)
            ),
            hint = "먼저 차를 궁 쪽으로 보내 장군을 걸고, 도망가는 자리를 다른 차로 막습니다."
        ),
        Puzzle(
            id = "n2",
            stage = PuzzleStage.NOVICE,
            title = "옆줄로 몰아넣기",
            pieces = listOf(
                p(3, 0, Side.CHO, Kind.GENERAL),
                p(3, 3, Side.CHO, Kind.CHARIOT),
                p(8, 8, Side.CHO, Kind.CHARIOT),
                p(4, 9, Side.HAN, Kind.GENERAL)
            ),
            hint = "한 차로 궁을 옆줄로 몰고, 다른 차로 마지막 줄을 막습니다."
        ),
        Puzzle(
            id = "n3",
            stage = PuzzleStage.NOVICE,
            title = "양쪽에서 조이기",
            pieces = listOf(
                p(5, 0, Side.CHO, Kind.GENERAL),
                p(5, 3, Side.CHO, Kind.CHARIOT),
                p(1, 5, Side.CHO, Kind.CHARIOT),
                p(4, 9, Side.HAN, Kind.GENERAL)
            ),
            hint = "멀리 있는 차를 궁의 옆줄로 보낸 뒤, 가까운 차로 마무리합니다."
        ),
        Puzzle(
            id = "n4",
            stage = PuzzleStage.NOVICE,
            title = "차 두 대의 사냥",
            pieces = listOf(
                p(5, 1, Side.CHO, Kind.GENERAL),
                p(2, 7, Side.CHO, Kind.CHARIOT),
                p(7, 7, Side.CHO, Kind.CHARIOT),
                p(3, 9, Side.HAN, Kind.GENERAL)
            ),
            hint = "한 차가 이미 궁 옆을 노립니다. 다른 차로 도망길을 끊으며 장군을 이어 가세요."
        ),

        /* ---------------- 중급 : 다섯 수 안에 외통수 ---------------- */
        Puzzle(
            id = "i1",
            stage = PuzzleStage.INTERMEDIATE,
            title = "사를 이끌어내고",
            pieces = listOf(
                p(3, 1, Side.CHO, Kind.GENERAL),
                p(8, 2, Side.CHO, Kind.CHARIOT),
                p(1, 6, Side.CHO, Kind.CHARIOT),
                p(5, 8, Side.HAN, Kind.ADVISOR),
                p(4, 7, Side.HAN, Kind.GENERAL)
            ),
            hint = "멀리 있는 차로 궁 옆줄을 먼저 점령합니다. 사를 움직이게 만든 뒤 다른 차로 마무리하세요."
        ),
        Puzzle(
            id = "i2",
            stage = PuzzleStage.INTERMEDIATE,
            title = "위아래로 흔들기",
            pieces = listOf(
                p(5, 0, Side.CHO, Kind.GENERAL),
                p(3, 5, Side.CHO, Kind.CHARIOT),
                p(7, 3, Side.CHO, Kind.CHARIOT),
                p(5, 8, Side.HAN, Kind.ADVISOR),
                p(4, 7, Side.HAN, Kind.GENERAL)
            ),
            hint = "차로 궁 앞을 막아 두고, 다른 차를 위아래로 움직여 사의 발을 묶습니다."
        ),
        Puzzle(
            id = "i3",
            stage = PuzzleStage.INTERMEDIATE,
            title = "궁성을 벗어나지 못하게",
            pieces = listOf(
                p(4, 2, Side.CHO, Kind.GENERAL),
                p(4, 5, Side.CHO, Kind.CHARIOT),
                p(1, 8, Side.CHO, Kind.CHARIOT),
                p(5, 7, Side.HAN, Kind.ADVISOR),
                p(3, 9, Side.HAN, Kind.GENERAL)
            ),
            hint = "궁을 궁성 안에 가둔 채 차를 옆줄로 돌려 장군을 이어 갑니다."
        ),
        Puzzle(
            id = "i4",
            stage = PuzzleStage.INTERMEDIATE,
            title = "포와 차의 합동 작전",
            pieces = listOf(
                p(5, 0, Side.CHO, Kind.GENERAL),
                p(6, 7, Side.CHO, Kind.CHARIOT),
                p(8, 7, Side.CHO, Kind.CANNON),
                p(8, 2, Side.CHO, Kind.CHARIOT),
                p(4, 9, Side.HAN, Kind.ADVISOR),
                p(3, 8, Side.HAN, Kind.GENERAL)
            ),
            hint = "차를 궁 옆줄로 보내고, 포로 사의 길을 막으면 궁이 갇힙니다."
        )
    )

    fun byStage(stage: PuzzleStage): List<Puzzle> = ALL.filter { it.stage == stage }

    fun byId(id: String): Puzzle? = ALL.firstOrNull { it.id == id }
}
