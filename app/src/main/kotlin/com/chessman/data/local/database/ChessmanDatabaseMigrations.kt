package com.chessman.data.local.database

import androidx.room.migration.Migration

/**
 * Registry for explicit Room schema migrations.
 *
 * Policy:
 * - Every schema version bump requires a deterministic [Migration] registered in [ALL_MIGRATIONS].
 * - `fallbackToDestructiveMigration()` must never be used in production configuration.
 * - Exported Room schemas under `app/schemas/` must be verified with `MigrationTestHelper`.
 */
object ChessmanDatabaseMigrations {
    val ALL_MIGRATIONS: Array<Migration> = emptyArray()
}
