# Chessman Implementation Status

This document tracks **verified, implemented** MVP progress only. Statuses reflect direct code inspection and executed verification results.

---

## Summary

| Milestone / Module | Status | Notes |
| :--- | :--- | :--- |
| **Milestone 1:** Project Foundation, Build Verification & Docs | **Completed** | 3-module Gradle setup (`:app`, `:chess-domain`, `:chess-engine`), `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`, Java 17 |
| **Milestone 2:** Chess Domain & FIDE Rules Engine (`:chess-domain`) | **Completed & Tested** | Pure Kotlin FIDE rules engine, FEN/SAN/PGN codecs, Perft, `ChessGame` + undo/redo, `ChessEngineGateway`, use cases; 45 JVM unit tests passed |
| **Milestone 3:** Design System, Localization & Entry Flow | **Completed & Tested** | Dark/Light Material 3 theme, 12 piece vectors, `en`/`uz`/`ru` localization, DataStore entry prefs, type-safe Navigation, Splash, Onboarding, Login, Register, Guest Mode |
| **Milestone 4:** Local Persistence & Preferences | **Completed & Tested** | Room database (`ChessmanDatabase` v1 + schema export + migration registry), 4 entities/4 DAOs, lossless `ChessGame` mapper, derived stats, typed DataStore `AppSettingsRepository` |
| **Milestone 5:** Chess Game Screen & Local Multiplayer | **Completed & Tested** | Interactive 8×8 board, Local Two-Player & Practice, promotion modal, SAN move history, monotonic chess clock, FIDE draw claims/resign/agreement, result dialog, save/resume, `AndroidGameSoundPlayer` |
| **Milestone 6:** Play vs AI (Stockfish JNI) (`:chess-engine` + `:app`) | **Completed & Tested** | Stockfish `sf_19` + NNUE (`nn-1a298aa575a0.nnue`) JNI/CMake + 16 KB alignment + UCI gateway + `AiSetupScreen` + `VS_AI` cancellation/undo/redo; 7 `:chess-engine` JVM unit tests passed |
| **Milestone 7 (MVP):** Home Dashboard & Tactical Puzzles | **Completed & Tested** | `HomeScreen` dashboard (Resume, Play vs AI, Local Two-Player, Local Practice, shortcut tiles), `PuzzleCatalog` (6 verified puzzles), `PuzzlesScreen`, `PuzzleSolverScreen`; Interactive Lessons deferred post-MVP |
| **Milestone 8 (MVP):** Profile, Match History, Settings & Final Polish | **Completed & Tested** | `ProfileScreen` (editable name, rating, W/L/D, puzzle stats), `MatchHistoryScreen` (filters, clear confirmation, board thumbnails), `SettingsScreen` (theme, `en`/`uz`/`ru` language, board/piece themes, hints, sound, reset), R8 release APK verified |

---

## Latest Verification Run (2026-11-29)

### JVM Unit Tests (Executed)
- `./gradlew :chess-domain:test :chess-engine:testDebugUnitTest :app:testDebugUnitTest --no-daemon --no-parallel --max-workers=1` → **`BUILD SUCCESSFUL`**
  - `:chess-domain:test`: **45 passed**, 0 failed, 0 skipped (10 suites)
  - `:chess-engine:testDebugUnitTest`: **7 passed**, 0 failed, 0 skipped (3 suites)
  - `:app:testDebugUnitTest`: **56 passed**, 0 failed, 0 skipped (15 suites)
  - **Total JVM unit tests passed:** **108**

### Full Build, R8 Release, Lint & Android Test Compilation (Executed)
- `./gradlew build :chess-engine:compileDebugAndroidTestKotlin :app:compileDebugAndroidTestKotlin --no-daemon --no-parallel --max-workers=1` → **`BUILD SUCCESSFUL`**
  - Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (`108,215,376` bytes)
  - Release APK (R8 minified + resource shrunk, unsigned): `app/build/outputs/apk/release/app-release-unsigned.apk` (`86,619,505` bytes)
  - Packaged native libs verified in release APK: `libchessman_stockfish.so` & `libc++_shared.so` for `arm64-v8a`, `armeabi-v7a`, `x86_64`
  - Packaged NNUE asset verified in release APK: `assets/nnue/nn-1a298aa575a0.nnue` (`98,511,183` bytes)
  - Android Lint: 0 errors (`:app`: 24 warnings, `:chess-engine`: 1 warning)
  - Instrumentation test compilation: 1 test in `:chess-engine` (`StockfishJniIntegrationTest`), 18 tests in `:app` (`NavigationComposeUiTest`, `ChessmanDatabaseDaoTest`, `AiFlowComposeUiTest`, `EntryFlowComposeUiTest`, `GameFlowComposeUiTest`)

### Android Instrumentation & Runtime Execution
- `adb devices -l` returned no attached device/emulator during this verification pass, so `connectedDebugAndroidTest` was **not re-executed** in this session (earlier pre-polish baseline on `Chessman_API_36` / `emulator-5554` reported 1 `:chess-engine` + 18 `:app` instrumentation tests passing).

---

## Scope Distinction: MVP vs. Future Features

### Delivered in MVP
- Pure Kotlin FIDE rules engine (`chess-domain`) with Perft, FEN, SAN, PGN formatting, and undo/redo.
- Native Stockfish `sf_19` + NNUE (`nn-1a298aa575a0.nnue`) via JNI/CMake (`chess-engine`), 5 difficulty tiers, White/Black/Random side choice, async cancellation, and retry handling.
- Entry flow (Splash, Onboarding, Login/Register UI with honest `PendingBackendAuthGateway`, Guest Mode).
- Full offline gameplay (Local Two-Player, Local Practice, Play vs AI), clocks, promotion dialog, draw claims/agreement, resign, save/restore, and asset-free sound effects.
- Offline Tactical Puzzles (`PuzzleCatalog`), Profile & derived statistics, Match History with filters, Settings (theme, `en`/`uz`/`ru` language, board/piece themes, coordinates, legal hints, sound, reset).

### Deferred Post-MVP (Future Scope)
- Backend authentication, cloud profile/game synchronization, and online multiplayer.
- Interactive Chess Lessons curriculum.
- Match History move-by-move PGN replay viewer & PGN share/export.
- Expanded Room-persisted puzzle library.
