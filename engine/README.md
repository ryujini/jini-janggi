# 엔진 (Fairy-Stockfish, GPL v3)

`Fairy-Stockfish/` 는 <https://github.com/fairy-stockfish/Fairy-Stockfish> 의 `src/` 를
커밋 `52838835f7234e29fb48fd88eb39fb3c7e46fcfa` (2026-11-19) 그대로 복사한 것입니다.
(`COMMIT.txt` 에 해시가 있습니다. GPL v3 전문은 `Fairy-Stockfish/Copying.txt`.)

수정한 것은 없고, 이 디렉터리의 `CMakeLists.txt` 만 추가했습니다.

- `LARGEBOARDS` : 9×10 장기판까지 지원
- `PRECOMPUTED_MAGICS` : 큰 판용 미리 계산된 매직
- `NNUE_EMBEDDING_OFF` : 신경망 없이 클래식 평가 함수만 사용 (가볍고 빌드가 단순)
- 결과물 `janggi` 는 UCI 를 말하는 실행 파일이고, 앱에서는 `libjanggi.so` 라는 이름으로 넣습니다.

앱은 `setoption name UCI_Variant value janggi` 로 장기 모드를 켜고,
`position fen ...` / `go movetime ...` 로 수를 물어봅니다. 한수쉼은 같은 칸으로 가는 수(예: `e2e2`)로 옵니다.
