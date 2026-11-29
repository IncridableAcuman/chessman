package com.chessman.domain.model

/**
 * Value object pairing UCI coordinate notation (e.g., "e2e4", "e7e8q")
 * with Standard Algebraic Notation (e.g., "e4", "Nf3", "e8=Q+").
 */
data class MoveNotation(
    val uci: String,
    val san: String,
) {
    init {
        require(uci.length in 4..5) { "Invalid UCI move notation: '$uci'" }
        require(san.isNotBlank()) { "SAN notation must not be blank" }
    }
}
