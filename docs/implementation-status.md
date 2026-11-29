# Chessman Implementation Status

This document tracks **verified, implemented** progress only. Features are marked `Completed` only after implementation, build verification, and automated test execution.

---

## Summary

| Milestone | Status | Notes |
| :--- | :--- | :--- |
| **Milestone 1:** Project Foundation, Build Verification & Docs | **Completed** | 3-module Gradle setup (`:app`, `:chess-domain`, `:chess-engine`), SDK/NDK installed, build & 5 smoke unit tests verified |
| **Milestone 2:** Chess Domain & FIDE Rules Engine | **Completed** | Pure Kotlin FIDE rules engine, FEN/SAN codecs, Perft, `ChessGame` + undo/redo, `ChessEngineGateway`, use cases, and 35 JVM unit tests verified |
| **Milestone 3:** Design System, Localization & Entry Flow | **Completed** | Design system, 12 piece vectors, `ChessBoardPreview`, `en`/`uz`/`ru` localization, DataStore entry prefs, type-safe Navigation, Splash, Onboarding, Login, Register, Guest Mode, unit + Compose UI tests compiled |
| **Milestone 4:** Local Persistence & Preferences | **Completed** | Room database (`ChessmanDatabase` v1 + schema export + migration registry), 4 entities/4 DAOs, lossless `ChessGame` mapper, derived statistics calculator, typed DataStore `AppSettingsRepository`, Hilt bindings, 16 new JVM unit tests + 4 compiled instrumented Room/migration tests verified |
| **Milestone 5:** Chess Game Screen & Local Multiplayer | **Completed** | Interactive 8×8 board, Local Two-Player & Local Practice, promotion modal, SAN move history, monotonic chess clock, FIDE draw claims/resign/agreement, result dialog, save/resume & history persistence, `en`/`uz`/`ru` translations, 13 new JVM unit tests + 4 compiled Compose UI tests verified |
| **Milestone 6:** Play vs AI (Stockfish JNI) | **In Progress (Engine & Domain Verified; App Blocked)** | Stockfish `sf_19` + NNUE (`nn-1a298aa575a0.nnue`) JNI/CMake + 16 KB alignment + UCI gateway + `FindBestAiMoveUseCase` + 50 JVM tests across `:chess-domain` & `:chess-engine` verified; `:app` compilation blocked by external incomplete M07/M08 string resources |
| **Milestone 7:** Home Dashboard, Puzzles & Lessons | Not Started | — |
| **Milestone 8:** Profile, Match History, Settings & Final Polish | Not Started | — |

---

## Implemented Modules & Verification Log

### Milestone 1 (Completed)
- **Project Structure:**
  - `:chess-domain` — Pure Kotlin/JVM module (`JVM_17` bytecode target), `DomainResult` & `DomainError` foundation, JUnit + MockK + `kotlinx-coroutines-test`.
  - `:chess-engine` — Android library module (`compileSdk = 36`, `minSdk = 26`, ABI filters `arm64-v8a`, `armeabi-v7a`, `x86_64`) wired to `:chess-domain`. Stockfish JNI + CMake intentionally deferred to Milestone 6.
  - `:app` — Android application (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`) configured with Compose BOM `2026.06.01`, Material 3, Hilt `2.60.1` (KSP), Room `2.8.5` (KSP), DataStore `1.3.0`, Navigation Compose `2.9.8`, Retrofit `3.0.0`, OkHttp `5.4.0`, Kotlin Serialization `1.13.0`, Coil `3.5.0`, and `en`/`uz`/`ru` string resources.
- **Android SDK / NDK Environment (`~/Android/Sdk`):**
  - `cmdline-tools;latest`, `platform-tools` (`37.0.3`), `platforms;android-36`, `build-tools;36.0.0`, `ndk;28.2.13676358`, `cmake;3.31.6`.

### Milestone 2 (Completed)
- **`:chess-domain` Implementation:**
  - Retained & verified all 16 pre-existing model files (`Square`, `PieceColor`, `PieceType`, `ChessPiece`, `ChessBoard`, `CastlingRights`, `ChessPosition`, `ChessMove`, `MoveNotation`, `ChessClock`, `ChessPlayer`, `ChessDifficulty`, `GameStatus`, `ChessGameResult`, `ChessPuzzle`, `PlayerStatistics`) and added `GameMode` & `ChessGame` (with `GameRedoEntry`).
  - Implemented `InternalBoard`, `ChessRulesEngine`, `FenCodec`, `SanCodec`, and `Perft` covering full FIDE legal move generation, castling, en passant (including horizontal discovered-check pins), promotion/underpromotion, check/checkmate/stalemate, insufficient material, threefold/fivefold repetition (with legal en passant key semantics), and 50/75-move rules.
  - Added `ChessEngineGateway` (`EngineSearchResult`) port interface and pure domain use cases (`CreateGameUseCase`, `GetLegalMovesUseCase`, `MakeMoveUseCase`, `UndoMoveUseCase`, `RedoMoveUseCase`, `ResignGameUseCase`, `ClaimDrawUseCase`, `AgreeDrawUseCase`, `TimeoutGameUseCase`, `EvaluatePositionUseCase`).
- **Verification Results (after Milestone 2 completion):**
  - `./gradlew :chess-domain:test` → `BUILD SUCCESSFUL` (35 tests passed, 0 failed, 0 skipped across `DomainResultTest`, `ChessModelsTest`, `PerftTest`, `ChessRulesEngineTest`, `FenAndSanCodecTest`, `ChessGameAndUseCasesTest`)
  - `./gradlew :chess-domain:build` → `BUILD SUCCESSFUL`
  - `./gradlew build` → `BUILD SUCCESSFUL` (37 total unit tests passed: 35 `:chess-domain`, 1 `:chess-engine`, 1 `:app`)

### Milestone 3 (Completed)
- **Design System & Visual Assets (`com.chessman.core.designsystem`):**
  - Dark palette (`DarkChessmanColors`) and distinct Light palette (`LightChessmanColors`), complete Material 3 typography scale (`ChessmanTypography`), named shapes (`ChessmanShapeTokens`), spacing (`ChessmanSpacingTokens`), 10 reusable components (`ChessmanButton`, `ChessmanOutlinedButton`, `ChessmanTextField`, `ChessmanPasswordField`, `ChessmanCard`, `ChessmanTopBar`, `ChessmanLoadingIndicator`, `ChessmanEmptyState`, `ChessmanErrorState`, `ChessmanDialog`), 12 vector chess pieces (`ChessPieceVectors`), non-interactive `ChessBoardPreview`, and `ChessmanIcons.BrandCrown`.
- **Localization (`values`, `values-uz`, `values-ru`):**
  - Full `strings.xml` and `plurals.xml` parity across English, Uzbek, and Russian (Cyrillic script, plural rules `one`/`few`/`many`/`other`, content descriptions, and wrapping support for longer strings).
- **Entry Flow, Navigation & Honest Auth Contracts:**
  - `DataStoreEntryPreferencesRepository` (with `IOException` fallback) + `ResolveStartupDestinationUseCase` independent of `MainActivity` (which updates edge-to-edge `SystemBarStyle` dynamically with theme overrides).
  - Type-safe `@Serializable` `ChessmanRoute` and `ChessmanNavHost` with resumed-state duplicate-navigation and back-stack guards (`Splash` → `Onboarding` / `Login` / `Home`).
  - `SplashScreen`, 3-page responsive `OnboardingScreen`, `LoginScreen`, `RegisterScreen`, `HomePlaceholderScreen`, and honest `PendingBackendAuthGateway` + `AuthValidator` (no fake JWTs or hardcoded credentials).
- **Verification Results (after Milestone 3 completion):**
  - `./gradlew :chess-domain:test` → `BUILD SUCCESSFUL` (35 tests passed, 0 failed, 0 skipped)
  - `./gradlew :app:testDebugUnitTest` → `BUILD SUCCESSFUL` (17 tests passed, 0 failed, 0 skipped across `ThemeConfigurationTest`, `StartupDestinationAndSplashTest`, `LocalizationResourcesTest`, `MilestoneOneSmokeTest`, `EntryViewModelsTest`)
  - `./gradlew :app:compileDebugAndroidTestKotlin` → `BUILD SUCCESSFUL` (8 Compose UI tests across `EntryFlowComposeUiTest` and `NavigationComposeUiTest`; instrumented execution blocked by missing Android emulator/device in environment)
  - `./gradlew build` → `BUILD SUCCESSFUL` (53 total JVM unit tests passed across `:chess-domain`, `:chess-engine`, and `:app`, including Release R8 minification and lint)

### Milestone 4 (Completed)
- **Domain Contracts & Derived Stats (`:chess-domain`):**
  - Added `LocalPlayerProfile`, `GameHistoryRecord`, `GameResultFilter`, `SavedGameSummary`, `AppSettings` (`AppThemeMode`, `AppLanguage`, `BoardTheme`, `PieceTheme`), optional `updatedAtEpochMillis` on `PlayerStatistics`, 5 pure domain repository interfaces (`LocalPlayerRepository`, `GameHistoryRepository`, `SavedGameRepository`, `PlayerStatisticsRepository`, `AppSettingsRepository`), and `CalculatePlayerStatisticsUseCase`.
- **Room Database & Local Data Layer (`com.chessman.data.local`):**
  - `ChessmanDatabase` (version `1`, `exportSchema = true` to `app/schemas/.../1.json`), `ChessmanTypeConverters` (string-backed enum conversion), `ChessmanDatabaseMigrations` (explicit migration registry without `fallbackToDestructiveMigration()`).
  - Entities: `LocalPlayerEntity` (`players`), `GameEntity` (`games`, FK `SET_NULL` to `players`), `SavedGameEntity` (`saved_games`, FK `CASCADE` to `games`), `PlayerStatisticsEntity` (`player_statistics`, FK `CASCADE` to `players`), plus `@Relation` POJOs `SavedGameWithGameEntity` and `LocalPlayerWithStatsEntity`.
  - DAOs: `PlayerDao`, `GameDao`, `SavedGameDao` (with `@Transaction` `saveUnfinishedGame` and `finalizeCompletedGame`), `PlayerStatisticsDao`.
  - Mappers & Repositories: `LocalPlayerMapper`, `GameHistoryMapper`, `SavedGameMapper` (lossless replay via `FenCodec` + `ChessRulesEngine` preserving SAN, clocks, undo/redo stacks, and FIDE draw availability), `RoomLocalPlayerRepository`, `RoomGameHistoryRepository`, `RoomSavedGameRepository`, `RoomPlayerStatisticsRepository`, and `DataStoreAppSettingsRepository` (reusing the single `chessman_entry_preferences` DataStore and synchronizing `entry_theme_override`).
- **Hilt DI (`com.chessman.core.di.PersistenceModule`):**
  - Added `DatabaseModule` and `RepositoryBindingsModule` providing the singleton `ChessmanDatabase`, DAOs, `CalculatePlayerStatisticsUseCase`, and `@Binds` repository implementations.
- **Verification Results (after Milestone 4 completion):**
  - `./gradlew :chess-domain:test` → `BUILD SUCCESSFUL` (37 tests passed, 0 failed, 0 skipped)
  - `./gradlew :chess-engine:testDebugUnitTest` → `BUILD SUCCESSFUL` (1 test passed, 0 failed, 0 skipped)
  - `./gradlew :app:testDebugUnitTest` → `BUILD SUCCESSFUL` (31 tests passed, 0 failed, 0 skipped: 17 existing M01/M03 tests + 14 new M04 tests across `DatabaseSchemaAndTypeConvertersTest`, `MappersAndSavedGameRoundtripTest`, `RoomRepositoriesTest`, and `DataStoreAppSettingsRepositoryTest`)
  - `./gradlew :app:compileDebugAndroidTestKotlin` → `BUILD SUCCESSFUL` (8 existing Compose UI tests + 4 new instrumented tests in `ChessmanDatabaseDaoTest` covering in-memory Room DAOs, FKs, `@Transaction` atomicity/rollback, and `MigrationTestHelper` v1; execution blocked by missing Android emulator/device in environment)
  - `./gradlew build` → `BUILD SUCCESSFUL` (69 total JVM unit tests passed across `:chess-domain`, `:chess-engine`, and `:app`, including Release R8 minification and lint)

### Milestone 5 (Completed)
- **Domain Extensions (`:chess-domain`):**
  - Added `GameMode.LOCAL_PRACTICE`, `MaterialSummary`, `PgnFormatter`, `ChessGame.pauseClock`/`resumeClock`, and optional `elapsedMillis` deduction on `MakeMoveUseCase`.
- **Interactive Gameplay & Navigation (`:app`):**
  - **Interactive Board (`com.chessman.presentation.game.board`):** `InteractiveChessBoard` + `BoardThemeResolver` supporting 8×8 layout, all 12 `ChessPieceVectors`, White/Black orientation flipping, coordinate labels, selection/last-move/check/legal/capture (including en passant) highlights, localized accessibility descriptions, and DataStore `BoardTheme` / `PieceTheme` / `coordinatesEnabled` / `legalMoveHintsEnabled` settings.
  - **Game Screen & Components (`com.chessman.presentation.game`):** `GameContract`, `GameViewModel` (mutex-guarded actions, single-shot terminal persistence, monotonic `TimeProvider` + `GameClockTicker`), `GameScreen`, `PlayerInfoBar`, `PromotionDialog`, `MoveHistoryStrip` / `MoveHistoryPanel` / `MoveHistorySheet`, `GameResultDialog`, and Resign/Agree-Draw/Restart/Save-Exit confirmation dialogs.
  - **Home & Navigation (`com.chessman.presentation.home`, `core/navigation`):** Added type-safe `ChessmanRoute.Game` (primitive/string args + `savedGameId` restoration) and `HomeScreen`/`HomeViewModel` supporting Local Two-Player (with Unlimited / 5 min / 10 min / 15 min time controls), Local Practice, and Resume Saved Game cards when saved games exist, while preserving existing M03 entry flow and `HomePlaceholderScreen` test compatibility.
  - **Localization (`values`, `values-uz`, `values-ru`):** Added full English, Uzbek, and Russian gameplay, clock, promotion, draw, result, and error translations verified by `LocalizationResourcesTest`.
- **Verification Results (after Milestone 5 completion):**
  - `./gradlew :chess-domain:test` → `BUILD SUCCESSFUL` (40 tests passed, 0 failed, 0 skipped: 37 existing + 3 new in `GameplayDomainExtensionsTest`)
  - `./gradlew :chess-engine:testDebugUnitTest` → `BUILD SUCCESSFUL` (1 test passed, 0 failed, 0 skipped)
  - `./gradlew :app:testDebugUnitTest` → `BUILD SUCCESSFUL` (41 tests passed, 0 failed, 0 skipped: 31 existing + 9 new in `GameViewModelTest` + 1 new in `HomeViewModelTest`)
  - `./gradlew :app:compileDebugAndroidTestKotlin` → `BUILD SUCCESSFUL` (12 existing instrumented tests + 4 new Compose UI tests in `GameFlowComposeUiTest`; instrumentation execution not run because no Android emulator or device is attached)
  - `./gradlew build` → `BUILD SUCCESSFUL` (82 total JVM unit tests passed across `:chess-domain`, `:chess-engine`, and `:app`, including Release R8 minification and Android lint)

### Milestone 6 (In Progress — Native/Engine/Domain Verified; App Blocked by External M07/M08 Work)
- **Native Stockfish Engine (`:chess-engine`):**
  - Vendored official Stockfish **`sf_19`** (`edb0d9db6731067ec50ce619ff372b463bc4dd5d`, GPL-3.0 `Copying.txt`) in `chess-engine/src/main/cpp/stockfish/` and verified NNUE network `nn-1a298aa575a0.nnue` (SHA-256 `1a298aa575a085434d29027978dc36867fe9c5bcea9376654b7a8eba1e52dfc2`) in `chess-engine/src/main/assets/nnue/`.
  - Implemented thread-safe C++ UCI stream bridge (`uci_bridge.h`/`uci_bridge.cpp`), JNI bindings (`stockfish_jni.cpp`), `CMakeLists.txt` (`-DNNUE_EMBEDDING_OFF`, `-Wl,-z,max-page-size=16384`), and consumer ProGuard keep rule.
  - Built `libchessman_stockfish.so` across `arm64-v8a`, `armeabi-v7a`, and `x86_64` in both Debug and Release, verified `0x4000` (16 KB) ELF `LOAD` alignment via `llvm-readelf`.
- **UCI Controller & Domain/DataStore Contracts:**
  - Implemented `UciProtocolCodec`, `UciEngineTransport` / `StockfishJniTransport`, `StockfishNativeBridge`, and coroutine-safe `StockfishChessEngineGateway`.
  - Added `FindBestAiMoveUseCase` (`:chess-domain`) and persisted AI setup defaults (`MEDIUM`, `WHITE`, `10 min`) in `AppSettings` / `DataStoreAppSettingsRepository`.
- **Presentation & DI (`:app` — Pending M07/M08 Resolution for Compilation):**
  - Implemented `EngineModule`, `AiSetupViewModel`/`AiSetupScreen`, `HomeScreen`/`HomeViewModel` AI entry, `GameContract`/`GameViewModel`/`GameScreen` AI orchestration (`VS_AI` undo/redo, cancellation, stale-result guard, human-as-Black auto-flip, retry banner), `en`/`uz`/`ru` M06 strings, and AI unit/UI tests.
- **Verification Results:**
  - `./gradlew :chess-domain:test --rerun-tasks` → `BUILD SUCCESSFUL` (43 tests passed, 0 failed, 0 skipped)
  - `./gradlew :chess-engine:testDebugUnitTest --rerun-tasks` → `BUILD SUCCESSFUL` (7 tests passed, 0 failed, 0 skipped)
  - `./gradlew :chess-engine:compileDebugAndroidTestKotlin :chess-engine:assembleRelease` → `BUILD SUCCESSFUL`
  - `./gradlew :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin` → blocked in `:app:compileDebugKotlin` by unresolved `R.string.*` references in external incomplete M07/M08 files (`MatchHistoryScreen.kt`, `ProfileScreen.kt`, `ProfileViewModel.kt`, `SettingsScreen.kt`); zero errors in M06 files.
