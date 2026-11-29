# 지니장기 (jini-janggi)

안드로이드 네이티브(Kotlin + Jetpack Compose)로 만든 한국 장기 앱입니다.
AI 는 앱 안에서 직접 도는 [Fairy-Stockfish](https://github.com/fairy-stockfish/Fairy-Stockfish) (GPL v3, `janggi` 변형)입니다.

- APK 내려받기: [Releases](https://github.com/ryujini/jini-janggi/releases)

## v1.0.2 에서 바뀐 것 (13가지)

1. **고정 서명 키** — 이번 버전부터 저장소 secret(`SIGNING_KEYSTORE_B64` 등)의 release 키로 서명합니다. 다음 버전을 그대로 덮어 설치할 수 있습니다.
2. **승리·패배 연출** — 승리하면 꽃가루 + 승리 배너 + 팡파르(`win.wav`), 패배하면 어두운 비네팅과 낮게 가라앉는 선율(`lose.wav`).
3. **`대국 시작` 하단 고정** — 위쪽 설정만 스크롤되고 시작 버튼은 화면 맨 아래 고정 바에 있습니다(작은 화면·큰 글꼴에서도 잘리지 않음).
4. **묵직한 나무 착수음** — 140~280Hz 원목 공명과 단단한 타격을 살린 `piece_1~4.wav` 를 네 가지로 만들어 번갈아 재생합니다.
5. **한국 전통 배경음악** — 서양 클래식 대신 가야금·대금·장구로 연주하는 5음계 3곡(아리랑 변주 / 도라지타령 / 궁중 평조)을 순수 합성했습니다.
6. **장군! 연출** — 장기판 중앙에 「將軍! (장군!)」 배너, 보드 흔들림, 금빛·적빛 섬광, 징·북 소리(`check.wav`).
7. **AI 급수 21단계** — 18급부터 1급, 초단·2단·3단까지 콤보 드롭다운으로 빠짐없이 선택합니다.
8. **차림 카드에 실제 장기알** — 車·馬·象 팔각 알을 실제 배치(X 자리) 그대로 그려 한눈에 구분됩니다.
9. **장기판·장기알 가독성** — 밝은 원목 판, 흰 상아색 알 + 두꺼운 회색 입체 테두리, 초는 굵은 진파랑·한은 굵은 진빨강. 선택한 알은 파란 발광 + 금빛 테, 갈 수 있는 빈 칸은 붉은 `[ ]` 모서리 브래킷, 직전 수는 은은한 황금빛.
10. **대국 시간(초읽기)** — 기본 3분 + 초읽기 30초 3회(홈에서 5분·10분·무제한 선택). 양쪽 남은 시간과 초읽기 횟수를 표시하고, 초읽기 10초 이하에서 `tick.wav`, 3회를 다 쓰면 시간패.
11. **글래스모피즘 홈** — 다크 우드·에메랄드 번짐 배경 위에 반투명 유리 카드(얇은 하이라이트 테두리)로 개편.
12. **대국이력·복기** — 끝난 대국의 날짜·진영·상대 급수·결과·총 수순·전체 기보를 자동 저장하고, 홈의 `대국이력`에서 골라 `처음 / 이전 수 / 다음 수 / 끝`으로 한 수씩 복기합니다.
13. **앱 아이콘** — 초(楚) 진영 진한 청록 `車` 팔각 장기알(적응형 아이콘 + 512 스토어 아이콘).

## 대국 설정

| 항목 | 내용 |
| --- | --- |
| 진영 | 초(楚, 선공) · 한(漢, 후공) |
| 차림 | 마상마상(왼마상) · 상마상마(왼상마) · 마상상마(안상) · 상마마상(바깥상) — 내 차림 / AI 차림 각각 |
| 급수 | 18급(입문)부터 1급, 초단 · 2단 · 3단(고단)까지 21단계 |
| 대국 시간 | 3분 / 5분 / 10분 + 초읽기 30초 3회, 또는 무제한 (기본 3분) |

급수는 Fairy-Stockfish 의 `Skill Level`(0~20) · `UCI_LimitStrength` · `UCI_Elo` 와 생각 시간을 함께 조절해 만듭니다.

## 장기판과 장기알

- 원목(비자나무/은행나무 느낌) 그라데이션 위에 나뭇결을 그려 넣고, 9×10 교차점 · 굵은 외곽 테두리 · 위아래 궁성 사선 · 화점(포 자리)을 그립니다.
- 장기알은 전통 팔각형. 궁 > 차·포 > 마·상 > 사 > 졸·병 순으로 크기를 다르게 하고,
  옆면 두께 · 바닥 그림자 · 윗면 하이라이트 · 안쪽 홈을 넣어 도톰하게 그립니다.
- 한자는 초(楚) 진영이 청록, 한(漢) 진영이 적색 음각입니다. (楚/漢 · 車 · 包 · 馬 · 象 · 士 · 卒/兵)
- 선택한 기물, 갈 수 있는 자리, 직전 수의 출발·도착, 장군, 힌트를 판 위에 표시합니다.
- 설정에서 판 테마 3종과 알 테마 3종을 그 자리에서 바꿀 수 있습니다.

## 규칙

- 포는 기물 하나를 넘어야 움직이고 잡을 수 있으며, 포끼리는 넘지도 잡지도 못합니다.
- 마는 발목(직선 한 칸)이, 상은 길목 두 칸이 막히면 갈 수 없습니다.
- 사·궁은 궁성 안에서만 움직이고 궁성 사선을 이용합니다. 차·포도 궁성 사선을 따라갈 수 있습니다.
- 졸·병은 앞과 옆으로 가고, 상대 궁성 사선에서는 앞쪽 대각선으로 잡습니다.
- 한수쉼(패스)이 있습니다. 양쪽이 잇달아 쉬면 점수로 승부를 냅니다.
- 빅장(두 궁이 마주 봄)은 무승부, 외통수는 패배입니다.
- 점수: 차 13 · 포 7 · 마 5 · 상 3 · 사 3 · 졸/병 2, 그리고 후공인 한(漢)에게 덤 1.5점.

대국 중에는 무르기 · 한수쉼 · 힌트 · 기권을 쓸 수 있고, 착수할 때 효과음과 진동이 있습니다.

## 광고

한 판이 끝난 뒤 결과 창에서 **새 대국**을 누를 때 전면 광고(Google AdMob)가 한 번 나옵니다.
광고가 아직 안 실렸거나 오프라인이면 그냥 넘어가고 게임은 막히지 않습니다.

지금 들어 있는 ID 는 AdMob 콘솔에서 발급받은 실제 ID 입니다.
(`지니장기` 앱 / `지니장기_대국종료_전면` 전면 광고 단위)
바꾸려면 `app/src/main/res/values/strings.xml` 의 두 값만 고치면 됩니다.

```xml
<string name="admob_app_id" translatable="false">ca-app-pub-....~....</string>
<string name="admob_interstitial_id" translatable="false">ca-app-pub-..../....</string>
```

## 빌드

필요한 것: JDK 17, Android SDK 34, Android NDK 26.1.10909125, CMake 3.18+, Gradle 8.7.

```bash
# 1) 엔진 (ABI 별로 실행 파일을 만들어 jniLibs 에 넣습니다)
NDK=$ANDROID_HOME/ndk/26.1.10909125
for abi in arm64-v8a x86_64; do
  cmake -S engine -B build-engine-$abi \
    -DCMAKE_TOOLCHAIN_FILE=$NDK/build/cmake/android.toolchain.cmake \
    -DANDROID_ABI=$abi -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static \
    -DCMAKE_BUILD_TYPE=Release
  cmake --build build-engine-$abi --target janggi -j
  mkdir -p app/src/main/jniLibs/$abi
  cp build-engine-$abi/janggi app/src/main/jniLibs/$abi/libjanggi.so
done

# 2) 앱
gradle assembleRelease
```

`libjanggi.so` 는 라이브러리가 아니라 **실행 파일**입니다. 안드로이드가 `lib*.so` 만 설치할 때 실행 가능한 파일로 풀어 주기 때문에 이름만 이렇게 붙였고, 앱은 `nativeLibraryDir` 에서 바로 실행합니다.

### CI

- `.github/workflows/build.yml` — NDK 로 엔진을 크로스 컴파일하고, 저장소 secret 의 **고정 release 키**로 서명한 APK 를 만들어 서명·버전을 검증한 뒤 `v{APP_VERSION}` 릴리스에 올립니다.
- `.github/workflows/verify.yml` — 호스트용 엔진을 빌드해, 앱의 규칙(합법수·perft)이 Fairy-Stockfish 와 정확히 같은지 유닛 테스트로 대조합니다.

## 라이선스

이 앱은 GPL v3 입니다. 자세한 것은 [LICENSE](LICENSE) 를 보세요.

- Fairy-Stockfish — Copyright (C) 2018-2022 Fabian Fichter, GPL v3,
  <https://github.com/fairy-stockfish/Fairy-Stockfish>
- 원본 소스는 `engine/Fairy-Stockfish/` 에 커밋 `52838835f7234e29fb48fd88eb39fb3c7e46fcfa` 그대로 들어 있습니다.
  (앱이 엔진을 링크/실행하므로 앱 전체가 GPL v3 이고, 소스와 빌드 스크립트를 이 저장소에 함께 공개합니다.)
- 장기알 서체는 안드로이드 기본 한자 글꼴(Noto)을 사용합니다.

## 앱 정보 표기

앱 안 **정보** 창에 규칙 요약, 사용한 엔진(Fairy-Stockfish, GPL v3)과 소스 주소, 효과음 설정이 있습니다.

## 음원·아이콘 생성

외부 음원이나 이미지를 쓰지 않고 스크립트로 직접 만듭니다.

```bash
python3 tools/audio_gen.py out/audio     # res/raw/*.wav (나무 타격음·승패·초읽기 + 전통 5음계 3곡)
python3 tools/icon_gen.py res out/icon-512.png [미리보기.png]  # 적응형 아이콘 + 스토어 512 + 미리보기
```

배경음악 세 곡(바흐 G선상의 아리아 · 사티 짐노페디 1번 · 파헬벨 캐논)은 작곡자 사후 70년이 지난
퍼블릭 도메인 악곡을 코드로 옮겨 합성한 것이라 저작인접권 문제가 없습니다.
