# Chessman Local Persistence & Data Layer (`com.chessman.data.local`)

> **Status:** **Implemented and verified in Milestone 4.**

---

## 1. Overview & Architecture

Milestone 4 introduces structured offline persistence using **Room** (`2.8.5`, KSP) and extends the existing **Preferences DataStore** (`1.3.0`) setup from Milestone 3.

- **Pure Domain Contracts (`:chess-domain`):** All persistence interfaces (`LocalPlayerRepository`, `GameHistoryRepository`, `SavedGameRepository`, `PlayerStatisticsRepository`, `AppSettingsRepository`) and models (`LocalPlayerProfile`, `GameHistoryRecord`, `SavedGameSummary`, `AppSettings`, `PlayerStatistics`) live in `:chess-domain` with zero Android or Room dependencies.
- **Data Implementation (`:app`):** `com.chessman.data.local` organizes concrete Room entities, DAOs, database/migrations, mappers, and repository implementations, bound to domain interfaces via Hilt in `com.chessman.core.di`.

---

## 2. Room Database Schema (`ChessmanDatabase`, Version `1`)

Database name: `chessman_local.db`  
Schema export location: `app/schemas/com.chessman.data.local.database.ChessmanDatabase/1.json`

### Tables & Relationships

1. **`players` (`LocalPlayerEntity`)**
   - Primary Key: `id` (`TEXT`)
   - Columns: `display_name` (`TEXT`), `avatar_id` (`TEXT?`), `created_at_epoch_millis` (`INTEGER`), `updated_at_epoch_millis` (`INTEGER`)
   - Does not store passwords or fake authentication tokens.

2. **`games` (`GameEntity`)**
   - Primary Key: `id` (`TEXT`)
   - Foreign Key: `local_player_id` → `players.id` (`ON DELETE SET NULL`)
   - Indices: `local_player_id`, `started_at_epoch_millis`, `status`, `mode`, `result_type`
   - Columns: `mode`, `status`, `result_type` (`ONGOING` / `WIN` / `DRAW`), `winner_color`, `win_reason`, `draw_reason`, `is_automatic_draw`, embedded `white_*` and `black_*` (`PlayerSnapshotEmbedded`), `initial_fen`, `final_fen`, `move_count` (ply count), `pgn`, `duration_millis`, `started_at_epoch_millis`, `ended_at_epoch_millis`.

3. **`saved_games` (`SavedGameEntity`)**
   - Primary Key & Foreign Key: `game_id` → `games.id` (`ON DELETE CASCADE`)
   - Columns: `current_fen`, `active_color`, `halfmove_clock`, `fullmove_number`, `move_uci_history_json`, `clock_history_json`, `redo_entries_json`, `current_clock_json`, `saved_at_epoch_millis`.
   - Paired with `GameEntity` via `SavedGameWithGameEntity` (`@Relation`).
   - Reconstruction replays `initial_fen` + ordered UCI move history and redo stack through `FenCodec` and `ChessRulesEngine` so SAN notation, FIDE repetition counts, `DrawAvailability`, and clock snapshots are restored losslessly.

4. **`player_statistics` (`PlayerStatisticsEntity`)**
   - Primary Key & Foreign Key: `player_id` → `players.id` (`ON DELETE CASCADE`)
   - Columns: `current_rating`, `best_rating`, `puzzles_solved`, `current_puzzle_streak`, `best_puzzle_streak`, `updated_at_epoch_millis`.
   - Total games, wins, losses, and draws are **not** duplicated as mutable columns; instead they are derived reliably from completed `games` via `CalculatePlayerStatisticsUseCase`.

---

## 3. DAO Responsibilities (`com.chessman.data.local.dao`)

- **`PlayerDao`:** `@Upsert` player profile, `findById`, `observeById`, `observePrimaryPlayer`, `@Transaction observePlayerWithStats`, `deleteById`. Uses `@Upsert` instead of `OnConflictStrategy.REPLACE` so profile updates never trigger `ON DELETE CASCADE` / `SET NULL` on child rows.
- **`GameDao`:** `@Upsert` / `@Update` game, `findById`, `observeAllOrderedByDate`, `observeRecentGames(limit)`, `observeByResultType`, `observeByMode`, `observeCompletedGamesForPlayer`, `getCompletedGamesForPlayer`, `deleteById`, `deleteAll`.
- **`SavedGameDao`:** `@Upsert` / `findById` / `@Transaction findWithGameById`, `observeAll` / `@Transaction observeAllWithGame`, `deleteById`, plus atomic `@Transaction` operations `saveUnfinishedGame` and `finalizeCompletedGame`.
- **`PlayerStatisticsDao`:** `@Upsert`, `findByPlayerId`, `observeByPlayerId`, `deleteByPlayerId`.

---

## 4. Repository Layer & Error Handling (`com.chessman.data.local.repository`)

- `RoomLocalPlayerRepository` → `LocalPlayerRepository`
- `RoomGameHistoryRepository` → `GameHistoryRepository`
- `RoomSavedGameRepository` → `SavedGameRepository`
- `RoomPlayerStatisticsRepository` → `PlayerStatisticsRepository`
- `DataStoreAppSettingsRepository` → `AppSettingsRepository`

All Room repositories map entities explicitly via `LocalPlayerMapper`, `GameHistoryMapper`, and `SavedGameMapper` without exposing Room entities outside `data/local`. Validation failures map to `DomainError.Validation`, missing entities map to `DomainError.NotFound`, unexpected exceptions map to `DomainError.Unexpected` (never swallowed silently), and `CancellationException` is always rethrown.

---

## 5. DataStore Preferences (`DataStoreAppSettingsRepository`)

- Uses the **single** existing `chessman_entry_preferences` `DataStore<Preferences>` instance defined in Milestone 3 (no duplicate DataStore files).
- Synchronizes `AppSettings.themeMode` (`SYSTEM`, `LIGHT`, `DARK`) with M03's `entry_theme_override` preference key so theme overrides remain unified across `EntryPreferencesRepository` and `AppSettingsRepository`.
- Persists `language` (`EN`, `UZ`, `RU`), `soundEnabled`, `boardTheme`, `pieceTheme`, `coordinatesEnabled`, `legalMoveHintsEnabled`, and `lastSelectedGameMode` with sensible defaults and safe enum fallback for invalid/missing stored values.
- `resetSettings()` removes only settings keys and preserves onboarding completion and guest session state.

---

## 6. Migration Strategy

- `ChessmanDatabase` exports schema JSON files to `app/schemas/` via KSP (`room.schemaLocation`).
- `DatabaseModule` configures Room with `.addMigrations(*ChessmanDatabaseMigrations.ALL_MIGRATIONS)` and explicitly avoids `fallbackToDestructiveMigration()`.
- Future schema updates must increment `ChessmanDatabase.VERSION`, export the new schema JSON, add an explicit `Migration(old, new)` to `ChessmanDatabaseMigrations.ALL_MIGRATIONS`, and add a `MigrationTestHelper` verification case.

---

## 7. Testing Approach & Known Limitations

- **Pure Domain JVM Tests (`:chess-domain`):** Verify `CalculatePlayerStatisticsUseCase` and safe enum parsing defaults.
- **App JVM Unit Tests (`:app:testDebugUnitTest`):** Verify Room `TypeConverter`s, exported v1 schema JSON, lossless `ChessGame` mapper roundtrips (including undo/redo stacks and clocks), repository error/validation handling, and real `PreferenceDataStoreFactory` persistence & fallback tests.
- **Instrumented DAO & Migration Tests (`:app:androidTest`):** `ChessmanDatabaseDaoTest` tests in-memory Room DAOs, ordering, filtering, foreign-key cascade/set-null behavior, `@Transaction` atomicity/rollback, and `MigrationTestHelper` schema v1 validation. Note: when no Android emulator/device is attached, `:app:compileDebugAndroidTestKotlin` verifies compilation while execution requires an emulator or device.
- **Known Limitations:**
  - Interactive game saving/resuming UI, match history UI, and full settings UI remain deferred to Milestones 5, 7, and 8.
  - PGN export string generation is optional metadata (`pgn: String?`) until match/replay features are wired in later milestones.
