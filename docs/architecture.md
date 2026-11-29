# Chessman Architecture

## 1. Architectural Principles

Chessman follows **Clean Architecture** combined with **MVVM** and **Unidirectional Data Flow (UDF)**:

- **Dependency Inversion:** Outer layers depend on inner layers. `:chess-domain` has zero dependencies on Android, Room, Retrofit, or Jetpack Compose.
- **SOLID & DRY:** Single-responsibility use cases, shared reusable UI/domain helpers, no God classes, no duplicated rule logic.
- **Immutable State:** All UI screens consume `@Immutable` state classes exposed via `StateFlow`, emitting one-off effects via `SharedFlow`.
- **No Business Logic in Composables:** Composables render state and forward `UiEvent` intents to `ViewModel`s.
- **Pragmatic Modularization:** Strictly three modules (`:chess-domain`, `:chess-engine`, `:app`) to enforce hard compile-time boundaries without over-fragmentation.

---

## 2. Module Dependency Graph

```text
          ┌──────────────┐
          │     :app     │  (Presentation, Data, Core, DI)
          └──────┬───────┘
         ┌───────┴───────┐
         ▼               ▼
┌────────────────┐  ┌───────────────┐
│ :chess-engine  │  │ :chess-domain │  (Pure Kotlin/JVM)
└────────┬───────┘  └───────────────┘
         │                  ▲
         └──────────────────┘
```

- `:chess-domain` depends only on `kotlin-stdlib` and `kotlinx-coroutines-core`.
- `:chess-engine` depends on `:chess-domain` and provides the concrete Stockfish JNI implementation of `ChessEngineGateway`.
- `:app` depends on `:chess-domain` and `:chess-engine` (wired via Hilt in `core/di`).

---

## 3. Layer Breakdown

### `:chess-domain` (Pure Kotlin/JVM)
- `common/` — `DomainResult` and categorized `DomainError` types.
- `model/` — Immutable entities & value objects (`Square`, `PieceColor`, `PieceType`, `ChessPiece`, `ChessBoard`, `CastlingRights`, `ChessPosition`, `ChessMove`, `MoveNotation`, `ChessClock`, `ChessPlayer`, `ChessDifficulty`, `GameMode` (`LOCAL_MULTIPLAYER`, `LOCAL_PRACTICE`, `VS_AI`), `GameStatus`, `ChessGameResult`, `DrawAvailability`, `MaterialSummary`, `ChessGame`, `ChessPuzzle`, `PlayerStatistics`). *(Additional entities such as `Lesson` and `Achievement` will be introduced in later milestones.)*
- `rules/` — `InternalBoard` (shared compact move generator with `makePackedMove`/`unmakePackedMove`), `ChessRulesEngine` (FIDE legal moves, check/checkmate/stalemate/draw evaluation), `FenCodec`, `SanCodec`, `PgnFormatter`, and `Perft`.
- `gateway/` — Port interfaces (`ChessEngineGateway`, `EngineSearchResult`).
- `usecase/` — Cohesive domain operations (`CreateGameUseCase`, `GetLegalMovesUseCase`, `MakeMoveUseCase`, `UndoMoveUseCase`, `RedoMoveUseCase`, `ResignGameUseCase`, `ClaimDrawUseCase`, `AgreeDrawUseCase`, `TimeoutGameUseCase`, `EvaluatePositionUseCase`, `FindBestAiMoveUseCase`, `EnsureLocalPlayerUseCase`, `CalculatePlayerStatisticsUseCase`).
- `repository/` — Pure persistence repository contracts (`LocalPlayerRepository`, `GameHistoryRepository`, `SavedGameRepository`, `PlayerStatisticsRepository`, `AppSettingsRepository`) implemented in `:app`.

### `:chess-engine` (Android Native Library)
- `src/main/cpp/` — CMake + JNI C++ bridge (`stockfish_jni.cpp`, `uci_bridge.cpp`/`uci_bridge.h`) around vendored Stockfish `sf_19` (`-DNNUE_EMBEDDING_OFF`).
- `src/main/assets/nnue/` — Bundled NNUE network `nn-1a298aa575a0.nnue`, extracted on demand with SHA-256 verification by `StockfishJniTransport`.
- `src/main/kotlin/` — Coroutine-safe `StockfishChessEngineGateway`, `UciProtocolCodec`, `StockfishJniTransport`, `StockfishNativeBridge`, and `EngineCapabilities`.
- **Design Constraints:**
  - Uses JNI shared library loading (`System.loadLibrary`), avoiding `Runtime.exec()`.
  - Built with Android NDK r28 (`28.2.13676358`) targeting `arm64-v8a`, `armeabi-v7a`, `x86_64` with 16 KB ELF page alignment (`-Wl,-z,max-page-size=16384`) for Android 15+/16+ compatibility.
  - Preserves GPL-3.0 licensing notices and source attribution.

### `:app` (Android Application)
- `core/designsystem/` — Material 3 Dark/Light `ChessmanTheme`, color tokens (`DarkChessmanColors`, `LightChessmanColors`), typography, shapes, spacing, 10 reusable components, `ChessPieceVectors`, `ChessBoardPreview`, and `ChessmanIcons.BrandCrown`.
- `core/navigation/` — Type-safe `@Serializable` `ChessmanRoute` contracts (`Splash`, `Onboarding`, `Login`, `Register`, `Home`, `AiSetup`, `Game`, `Puzzles`, `PuzzleSolver`, `MatchHistory`, `Profile`, `Settings`) and `ChessmanNavHost` with resumed-state duplicate-navigation and back-stack guards.
- `core/entry/` — `EntryPreferencesRepository` (`DataStoreEntryPreferencesRepository`) and `ResolveStartupDestinationUseCase` keeping startup routing independent of `MainActivity`.
- `core/auth/` — Backend-ready `AuthGateway`, honest `PendingBackendAuthGateway` (no fake tokens or hardcoded credentials), and JVM-testable `AuthValidator`.
- `core/locale/` — `AppLocaleController` wrapping Activity base context for `en` / `uz` / `ru` runtime language switching.
- `core/audio/` — Asset-free `GameSoundPlayer` (`AndroidGameSoundPlayer`) synthesizing move, capture, check, and game-end cues off the main thread when enabled.
- `core/di/` — Hilt modules (`EntryModule`, `PersistenceModule`, `GameplayModule`, `GameTickerModule`, `EngineModule`).
- `core/common/` — `UiText` resource wrapper and `TimeProvider` (`SystemTimeProvider`) for monotonic clock & wall-clock timestamps.
- `data/local/` — Room database (`database/`), entities (`entity/`), DAOs (`dao/`), domain-entity mappers (`mapper/`), and Room/DataStore repositories (`repository/`) (see [local-persistence.md](local-persistence.md)).
- `data/puzzle/` — Offline `PuzzleCatalog` and session `PuzzleSessionProgress`.
- `data/remote/` — Backend service DTOs and network integration *(future scope — not yet implemented)*.
- `presentation/` — Feature packages (`splash`, `onboarding`, `auth/login`, `auth/register`, `home`, `ai`, `game` (`board/`, `components/`, `GameViewModel`, `GameScreen`), `puzzles`, `history`, `profile`, `settings`), structured with `Route`/`Screen`, `ViewModel`, `@Immutable` `UiState`, and `SharedFlow` effects. Interactive lessons remain future scope. See [gameplay.md](gameplay.md).

---

## 4. Build System Decisions (Milestone 1)

- **AGP 9.5.3 + Gradle 9.9.1:** Uses AGP 9's built-in Kotlin compilation for Android modules (`com.android.application`, `com.android.library`), so `org.jetbrains.kotlin.android` is omitted from Android modules while `org.jetbrains.kotlin.jvm` is used for `:chess-domain` (aligned on JVM 17 bytecode target). AGP 9.5.3 enforces Gradle >= 9.6.0, so Gradle Wrapper is pinned to `9.9.1`.
- **Android SDK Platform 36 Compatibility Matrix:** Libraries whose newest releases mandate `compileSdk 37+` (`compose-bom` > `2026.06.01`, `core-ktx` `1.19+`, `lifecycle` `2.11+`, `navigation-compose` `2.10+`, `hilt-navigation-compose` `1.4+`) are pinned to their latest stable releases verified compatible with `compileSdk = 36`. Unused networking/image dependencies were removed prior to MVP release.
- **KSP over KAPT:** Both Hilt and Room run on KSP (`com.google.devtools.ksp`), which is required for AGP 9.x compatibility and faster incremental builds.
- **Version Catalog:** All dependency coordinates and plugin versions live in `gradle/libs.versions.toml`.
