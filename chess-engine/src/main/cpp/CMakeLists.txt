cmake_minimum_required(VERSION 3.22.1)
project(chessman_stockfish LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

set(STOCKFISH_SRC_DIR ${CMAKE_CURRENT_SOURCE_DIR}/stockfish/src)

set(STOCKFISH_SOURCES
    ${STOCKFISH_SRC_DIR}/attacks.cpp
    ${STOCKFISH_SRC_DIR}/benchmark.cpp
    ${STOCKFISH_SRC_DIR}/bitboard.cpp
    ${STOCKFISH_SRC_DIR}/engine.cpp
    ${STOCKFISH_SRC_DIR}/evaluate.cpp
    ${STOCKFISH_SRC_DIR}/memory.cpp
    ${STOCKFISH_SRC_DIR}/misc.cpp
    ${STOCKFISH_SRC_DIR}/movegen.cpp
    ${STOCKFISH_SRC_DIR}/movepick.cpp
    ${STOCKFISH_SRC_DIR}/position.cpp
    ${STOCKFISH_SRC_DIR}/score.cpp
    ${STOCKFISH_SRC_DIR}/search.cpp
    ${STOCKFISH_SRC_DIR}/thread.cpp
    ${STOCKFISH_SRC_DIR}/timeman.cpp
    ${STOCKFISH_SRC_DIR}/tt.cpp
    ${STOCKFISH_SRC_DIR}/tune.cpp
    ${STOCKFISH_SRC_DIR}/uci.cpp
    ${STOCKFISH_SRC_DIR}/ucioption.cpp
    ${STOCKFISH_SRC_DIR}/syzygy/tbprobe.cpp
    ${STOCKFISH_SRC_DIR}/nnue/network.cpp
    ${STOCKFISH_SRC_DIR}/nnue/nnue_accumulator.cpp
    ${STOCKFISH_SRC_DIR}/nnue/nnue_misc.cpp
    ${STOCKFISH_SRC_DIR}/nnue/features/full_threats.cpp
    ${STOCKFISH_SRC_DIR}/nnue/features/half_ka_v2_hm.cpp
    ${STOCKFISH_SRC_DIR}/nnue/features/pp_3wide.cpp
)

add_library(
    chessman_stockfish
    SHARED
    uci_bridge.cpp
    stockfish_jni.cpp
    ${STOCKFISH_SOURCES}
)

target_include_directories(
    chessman_stockfish
    PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
    ${STOCKFISH_SRC_DIR}
)

target_compile_definitions(
    chessman_stockfish
    PRIVATE
    NDEBUG
    NNUE_EMBEDDING_OFF
)

target_compile_options(
    chessman_stockfish
    PRIVATE
    -O3
    -funroll-loops
    -fconstexpr-steps=500000000
    -flax-vector-conversions=none
    -Wno-unused-parameter
)

if(ANDROID_ABI STREQUAL "arm64-v8a")
    target_compile_definitions(chessman_stockfish PRIVATE IS_64BIT USE_POPCNT USE_NEON=8)
elseif(ANDROID_ABI STREQUAL "armeabi-v7a")
    target_compile_definitions(chessman_stockfish PRIVATE USE_POPCNT USE_NEON=7)
    target_compile_options(chessman_stockfish PRIVATE -mfpu=neon)
elseif(ANDROID_ABI STREQUAL "x86_64")
    target_compile_definitions(
        chessman_stockfish
        PRIVATE
        IS_64BIT
        USE_POPCNT
        USE_SSE41
        USE_SSSE3
        USE_SSE2
    )
    target_compile_options(chessman_stockfish PRIVATE -msse4.1 -mpopcnt)
endif()

# Enforce 16 KB ELF LOAD segment alignment for Android 15+ devices
target_link_options(
    chessman_stockfish
    PRIVATE
    -Wl,-z,max-page-size=16384
)

find_library(log-lib log)
target_link_libraries(
    chessman_stockfish
    PRIVATE
    ${log-lib}
    atomic
)
