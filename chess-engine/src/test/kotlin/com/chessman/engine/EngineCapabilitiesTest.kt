package com.chessman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineCapabilitiesTest {

    @Test
    fun `engine targets 16KB page alignment, required ABIs, and official Stockfish sf_19 NNUE`() {
        assertEquals(16_384, EngineCapabilities.REQUIRED_PAGE_SIZE_ALIGNMENT_BYTES)
        assertTrue(EngineCapabilities.supportedAbis.containsAll(listOf("arm64-v8a", "armeabi-v7a", "x86_64")))
        assertEquals("GPL-3.0", EngineCapabilities.ENGINE_LICENSE)
        assertEquals("chessman_stockfish", EngineCapabilities.NATIVE_LIBRARY_NAME)
        assertEquals("19 (sf_19)", EngineCapabilities.STOCKFISH_VERSION)
        assertEquals("nn-1a298aa575a0.nnue", EngineCapabilities.DEFAULT_NNUE_FILE)
    }
}
