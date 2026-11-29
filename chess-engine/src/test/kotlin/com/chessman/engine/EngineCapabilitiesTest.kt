package com.chessman.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineCapabilitiesTest {

    @Test
    fun `engine targets 16KB page alignment and required Android ABIs`() {
        assertEquals(16_384, EngineCapabilities.REQUIRED_PAGE_SIZE_ALIGNMENT_BYTES)
        assertTrue(EngineCapabilities.supportedAbis.contains("arm64-v8a"))
        assertEquals("GPL-3.0", EngineCapabilities.ENGINE_LICENSE)
    }
}
