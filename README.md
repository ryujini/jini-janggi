# 지니장기 (jini-janggi)

안드로이드 네이티브(Kotlin + Jetpack Compose)로 만든 한국 장기 앱입니다.
AI 는 앱 안에서 직접 도는 [Fairy-Stockfish](https://github.com/fairy-stockfish/Fairy-Stockfish) (GPL v3, `janggi` 변형)입니다.

- APK 내려받기: [Releases](https://github.com/ryujini/jini-janggi/releases)

## 대국 설정

| 항목 | 내용 |
| --- | --- |
| 진영 | 초(楚, 선공) · 한(漢, 후공) |
| 차림 | 마상마상(왼마상) · 상마상마(왼상마) · 마상상마(안상) · 상마마상(바깥상) — 내 차림 / AI 차림 각각 |
| 급수 | 18급(입문) · 15급 · 12급 · 10급 · 8급 · 6급 · 5급 · 4급 · 3급 · 2급 · 1급 · 초단 · 2단 · 3단(고단) |

급수는 Fairy-Stockfish 의 `Skill Level`(0~20) · `UCI_LimitStrength` · `UCI_Elo` 와 생각 시간을 함께 조절해 만듭니다.

## 장기판과 장기알

- 원목(비자나무/은행나무 느낌) 그라데이션 위에 나뭇결을 그려 넣고, 9×10 교차점 · 굵은 외곽 테두리 · 위아래 궁성 사선 · 화점(포 자리)을 그립니다.
- 장기알은 전통 팔각형. 기물 크기를 세 단계(궁 > 차·포·마·상 > 사·졸·병)로 다르게 하고, 입체 테두리와 그림자, 안쪽 홈을 넣었습니다.
- 한자는 초(楚) 진영이 청록, 한(漢) 진영이 적색 음각입니다. (楚/漢 · 車 · 包 · 馬 · 象 · 士 · 卒/兵)
- 선택한 기물, 갈 수 있는 자리, 직전 수의 출발·도착, 장군, 힌트를 판 위에 표시합니다.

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

- `.github/workflows/build.yml` — NDK 로 엔진을 크로스 컴파일하고 APK 를 만들어 `v1.0.0` 릴리스에 올립니다.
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
