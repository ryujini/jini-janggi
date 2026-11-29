# Fairy-Stockfish 장기 엔진 빌드
#
# 이 디렉터리는 Fairy-Stockfish (GPL v3) 원본 src 를 그대로 담고 있고,
# 그 위에 앱 안에서 돌릴 실행 파일을 만드는 CMake 설정만 얹었습니다.
#
#   cmake -S . -B build -DCMAKE_BUILD_TYPE=Release      (데스크톱/CI 테스트용)
#   cmake --build build -j
#
#   안드로이드용은 NDK 툴체인을 지정합니다:
#   cmake -S . -B build-arm64 \
#         -DCMAKE_TOOLCHAIN_FILE=$ANDROID_NDK/build/cmake/android.toolchain.cmake \
#         -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static \
#         -DCMAKE_BUILD_TYPE=Release
#
# 결과물 이름은 `janggi` 이고, 앱에서는 `app/src/main/jniLibs/<abi>/libjanggi.so` 로 넣습니다.
# (안드로이드는 lib*.so 라야 설치 때 실행 가능한 파일로 풀어 주기 때문입니다.)

cmake_minimum_required(VERSION 3.18)
project(jini_janggi_engine CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

if(NOT CMAKE_BUILD_TYPE)
    set(CMAKE_BUILD_TYPE Release)
endif()

set(ENGINE_SRC "${CMAKE_CURRENT_SOURCE_DIR}/Fairy-Stockfish/src")

set(SOURCES
    ${ENGINE_SRC}/benchmark.cpp
    ${ENGINE_SRC}/bitbase.cpp
    ${ENGINE_SRC}/bitboard.cpp
    ${ENGINE_SRC}/endgame.cpp
    ${ENGINE_SRC}/evaluate.cpp
    ${ENGINE_SRC}/main.cpp
    ${ENGINE_SRC}/material.cpp
    ${ENGINE_SRC}/misc.cpp
    ${ENGINE_SRC}/movegen.cpp
    ${ENGINE_SRC}/movepick.cpp
    ${ENGINE_SRC}/pawns.cpp
    ${ENGINE_SRC}/position.cpp
    ${ENGINE_SRC}/psqt.cpp
    ${ENGINE_SRC}/search.cpp
    ${ENGINE_SRC}/thread.cpp
    ${ENGINE_SRC}/timeman.cpp
    ${ENGINE_SRC}/tt.cpp
    ${ENGINE_SRC}/uci.cpp
    ${ENGINE_SRC}/ucioption.cpp
    ${ENGINE_SRC}/tune.cpp
    ${ENGINE_SRC}/syzygy/tbprobe.cpp
    ${ENGINE_SRC}/nnue/evaluate_nnue.cpp
    ${ENGINE_SRC}/nnue/features/half_ka_v2.cpp
    ${ENGINE_SRC}/nnue/features/half_ka_v2_variants.cpp
    ${ENGINE_SRC}/partner.cpp
    ${ENGINE_SRC}/parser.cpp
    ${ENGINE_SRC}/piece.cpp
    ${ENGINE_SRC}/variant.cpp
    ${ENGINE_SRC}/xboard.cpp
)

add_executable(janggi ${SOURCES})

# 데스크톱(리눅스) 빌드에서는 pthread 가 필요합니다. 안드로이드에서는 비어 있습니다.
set(THREADS_PREFER_PTHREAD_FLAG ON)
find_package(Threads REQUIRED)
target_link_libraries(janggi PRIVATE Threads::Threads)

target_compile_definitions(janggi PRIVATE
    LARGEBOARDS              # 9x10 장기판까지 지원하는 큰 판 빌드
    PRECOMPUTED_MAGICS       # 큰 판용 미리 계산된 매직 넘버 사용
    NNUE_EMBEDDING_OFF       # 신경망 없이 클래식 평가 함수만 사용
    NDEBUG
)

target_compile_options(janggi PRIVATE
    -O3
    -fno-exceptions
    -Wall
    -Wno-unused-variable
    -Wno-unused-but-set-variable
)

if(ANDROID)
    target_compile_options(janggi PRIVATE -fPIE)
    target_link_options(janggi PRIVATE -fPIE -pie)
endif()

install(TARGETS janggi RUNTIME DESTINATION bin)
