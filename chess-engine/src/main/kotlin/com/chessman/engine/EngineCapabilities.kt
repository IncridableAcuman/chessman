package com.chessman.engine

/**
 * Runtime metadata for the native engine module.
 * Stockfish JNI + CMake integration is scheduled for Milestone 6.
 */
object EngineCapabilities {
    val supportedAbis: List<String> = listOf("arm64-v8a", "armeabi-v7a", "x86_64")
    const val REQUIRED_PAGE_SIZE_ALIGNMENT_BYTES: Int = 16_384
    const val ENGINE_LICENSE: String = "GPL-3.0"
}
