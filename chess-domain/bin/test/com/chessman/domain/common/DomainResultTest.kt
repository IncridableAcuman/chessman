package com.chessman.domain.common

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainResultTest {

    @Test
    fun `map transforms success value`() {
        val result: DomainResult<Int> = DomainResult.Success(21)

        val mapped = result.map { it * 2 }

        assertEquals(DomainResult.Success(42), mapped)
    }

    @Test
    fun `map preserves failure error`() {
        val error = DomainError.Validation("Illegal chess move")
        val result: DomainResult<Int> = DomainResult.Failure(error)

        val mapped = result.map { it * 2 }

        assertTrue(mapped is DomainResult.Failure)
        assertEquals(error, (mapped as DomainResult.Failure).error)
    }

    @Test
    fun `getOrElse returns value on success and fallback on failure`() = runTest {
        val success: DomainResult<String> = DomainResult.Success("e2e4")
        val failure: DomainResult<String> = DomainResult.Failure(DomainError.NotFound("Game missing"))

        assertEquals("e2e4", success.getOrElse { "fallback" })
        assertEquals("Error: Game missing", failure.getOrElse { "Error: ${it.message}" })
    }
}
