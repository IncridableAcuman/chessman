package com.chessman.engine

/**
 * Runtime metadata for the native engine module.
 * Built from official Stockfish sf_19 (GPL-3.0) via JNI + CMake with NNUE evaluation.
 */
object EngineCapabilities {
    val supportedAbis: List<String> = listOf("arm64-v8a", "armeabi-v7a", "x86_64")
    const val REQUIRED_PAGE_SIZE_ALIGNMENT_BYTES: Int = 16_384
    const val ENGINE_LICENSE: String = "GPL-3.0"
    const val NATIVE_LIBRARY_NAME: String = "chessman_stockfish"
    const val STOCKFISH_VERSION: String = "19 (sf_19)"
    const val STOCKFISH_COMMIT: String = "edb0d9db6731067ec50ce619ff372b463bc4dd5d"
    const val DEFAULT_NNUE_FILE: String = "nn-1a298aa575a0.nnue"
    const val DEFAULT_NNUE_ASSET_PATH: String = "nnue/nn-1a298aa575a0.nnue"
    const val DEFAULT_NNUE_SIZE_BYTES: Long = 98_511_183L
    const val DEFAULT_NNUE_SHA256: String =
        "1a298aa575a085434d29027978dc36867fe9c5bcea9376654b7a8eba1e52dfc2"
}
