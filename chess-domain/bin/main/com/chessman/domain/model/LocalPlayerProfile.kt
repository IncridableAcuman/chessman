package com.chessman.domain.model

/**
 * Represents the local offline player profile stored on device.
 * Does not hold remote authentication credentials or backend tokens.
 */
data class LocalPlayerProfile(
    val id: String,
    val displayName: String,
    val avatarId: String? = null,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long = createdAtEpochMillis,
) {
    init {
        require(id.isNotBlank()) { "Player id must not be blank" }
        require(displayName.isNotBlank()) { "Display name must not be blank" }
        require(createdAtEpochMillis >= 0L) { "createdAtEpochMillis must be non-negative" }
        require(updatedAtEpochMillis >= createdAtEpochMillis) {
            "updatedAtEpochMillis ($updatedAtEpochMillis) must be >= createdAtEpochMillis ($createdAtEpochMillis)"
        }
    }

    companion object {
        const val DEFAULT_ID: String = "local_player"
    }
}
