package com.chessman

import com.chessman.domain.common.DomainResult
import com.chessman.domain.common.map
import com.chessman.engine.EngineCapabilities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MilestoneOneSmokeTest {

    @Test
    fun `app integrates chess-domain and chess-engine modules`() {
        val result: DomainResult<Int> = DomainResult.Success(EngineCapabilities.REQUIRED_PAGE_SIZE_ALIGNMENT_BYTES)
        val kilobytes = result.map { it / 1024 }

        assertEquals(DomainResult.Success(16), kilobytes)
        assertTrue(EngineCapabilities.supportedAbis.isNotEmpty())
    }
}
