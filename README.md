# Chessman

**Chessman** is an offline-capable Android chess application built with Kotlin, Jetpack Compose, Material 3, Clean Architecture, MVVM, Room, DataStore, and an in-process **Stockfish 19 (`sf_19`) + NNUE** native engine.

> **Status:** **MVP Completed & Release-Verified.** See [docs/implementation-status.md](docs/implementation-status.md) for module-by-module verification details and exact test/build results.

---

## MVP Capabilities

- **Play vs AI (Stockfish 19 + NNUE):** Offline native C++ UCI engine via JNI + CMake (`Beginner`, `Easy`, `Medium`, `Hard`, `Expert`), human White/Black/Random side selection, time controls, coroutine cancellation, safe undo/redo, and retry recovery.
- **Local Two-Player & Local Practice:** Pass-and-play and untimed practice board with full FIDE legal move generation, castling, en passant, promotion/underpromotion, threefold/fivefold repetition, 50/75-move rules, insufficient material, SAN move history, monotonic chess clocks, pause/resume, resign, draw claim/agreement, and audio cues.
- **Save, Restore & Match History:** Atomic Room persistence for unfinished games (lossless move/clock/redo restoration), completed match history with PGN and board thumbnails, result filtering, and history clearing.
- **Offline Tactical Puzzles:** Curated tactical positions (`PuzzleCatalog`) with legal-move enforcement, opponent replies, hints, session completion indicators, and persistent puzzle solve/streak statistics.
- **Profile & Statistics:** Editable local player profile (`local_player`), rating/peak rating display, and derived W/L/D/win-rate metrics.
- **Design System & Localization:** Dark & Light Material 3 themes, 5 board themes, 3 piece visual styles, coordinate/hint/sound toggles, and full **English (`en`)**, **Uzbek (`uz`)**, and **Russian (`ru`)** localization.

### Future Scope (Post-MVP)
- Interactive Chess Lessons module (`Lesson` entity and curriculum).
- Backend authentication & online multiplayer (currently `PendingBackendAuthGateway` surfaces an honest offline notice and Guest Mode; no fake tokens or credentials exist).
- Full Match History move-by-move PGN replay viewer & PGN file export.

---

## Architecture Overview

Chessman uses a **three-module Clean Architecture** layout:

| Module | Type | Responsibility |
| :--- | :--- | :--- |
| `:chess-domain` | Pure Kotlin / JVM | Domain models, FIDE rules engine (`InternalBoard`, `ChessRulesEngine`), FEN/SAN/PGN codecs, Perft, `ChessEngineGateway`, repository interfaces, and use cases. Zero Android dependencies. |
| `:chess-engine` | Android Library (JNI / CMake) | Vendored Stockfish `sf_19` C++ bridge (`stockfish_jni.cpp`, `uci_bridge.cpp`), 16 KB aligned `.so` libs (`arm64-v8a`, `armeabi-v7a`, `x86_64`), SHA-256 verified NNUE extraction (`nn-1a298aa575a0.nnue`), and `StockfishChessEngineGateway`. |
| `:app` | Android Application | Presentation (Compose + Material 3 + MVVM + Navigation Compose), Data (Room, DataStore, `PuzzleCatalog`), Core (Design System, Hilt DI, `AppLocaleController`, `AndroidGameSoundPlayer`, Auth contracts). |

See [docs/architecture.md](docs/architecture.md) for full architectural details.

---

## Technology Stack

- **Language:** Kotlin `2.4.21` (Java 17 bytecode target)
- **Android SDK:** `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`
- **Build System:** Gradle `9.9.1` Kotlin DSL, AGP `9.5.3`, KSP `2.3.14`
- **UI:** Jetpack Compose (BOM `2026.06.01`) + Material 3 + Navigation Compose `2.9.8`
- **DI:** Hilt `2.60.1`
- **Persistence:** Room `2.8.5` (explicit migrations, schema export) & DataStore Preferences `1.3.0`
- **Native Engine:** Stockfish `19 (sf_19)` via Android NDK `28.2.13676358` & CMake `3.31.6`
- **Testing:** JUnit 4, `kotlinx-coroutines-test`, MockK, Room Testing, Compose UI Test

Exact pinned versions are maintained in [gradle/libs.versions.toml](gradle/libs.versions.toml).

---

## Development Environment & Setup

1. **JDK:** Java 17 (`JAVA_HOME` pointing to JDK 17).
2. **Android SDK (`~/Android/Sdk` or `sdk.dir` in `local.properties`):**
   - `platforms;android-36`
   - `build-tools;36.0.0`
   - `platform-tools`
   - `ndk;28.2.13676358`
   - `cmake;3.31.6`
3. Clone the repository and open in Android Studio or build from CLI with `./gradlew`.

---

## Build, Test & Emulator Instructions

> **Low-RAM tip:** Pass `--no-daemon --no-parallel --max-workers=1` on constrained machines.

### Run JVM Unit Tests
```bash
./gradlew :chess-domain:test --no-daemon --no-parallel --max-workers=1
./gradlew :chess-engine:testDebugUnitTest --no-daemon --no-parallel --max-workers=1
./gradlew :app:testDebugUnitTest --no-daemon --no-parallel --max-workers=1
```

### Build Debug & Release APKs + Run Checks
```bash
./gradlew build --no-daemon --no-parallel --max-workers=1
```
- **Debug APK:** `app/build/outputs/apk/debug/app-debug.apk`
- **Release APK (R8 minified + resource shrunk, unsigned):** `app/build/outputs/apk/release/app-release-unsigned.apk`

### Run on an Emulator (API 36)
1. Check connected devices or launch your existing AVD (e.g. `Chessman_API_36`):
   ```bash
   adb devices -l
   # If offline: emulator -avd Chessman_API_36 &
   ```
2. Install and launch the debug build:
   ```bash
   ./gradlew :app:installDebug --no-daemon --no-parallel --max-workers=1
   adb shell am start -n com.chessman/.MainActivity
   ```
3. Run Android instrumentation tests:
   ```bash
   ./gradlew :chess-engine:connectedDebugAndroidTest --no-daemon --no-parallel --max-workers=1
   ./gradlew :app:connectedDebugAndroidTest --no-daemon --no-parallel --max-workers=1
   ```

### Configuring Production Release Signing
The repository intentionally contains **no signing keystore or credentials**. To produce a signed release APK/AAB:
1. Generate or locate your upload keystore outside the Git working tree.
2. Provide signing parameters via `keystore.properties` (gitignored) or environment variables (`CHESSMAN_STORE_FILE`, `CHESSMAN_STORE_PASSWORD`, `CHESSMAN_KEY_ALIAS`, `CHESSMAN_KEY_PASSWORD`) and wire `signingConfigs.create("release")` in `app/build.gradle.kts`.
3. Never commit keystores or passwords to version control.

---

## Known Limitations

- **Online Auth & Multiplayer:** Login and Registration UI validate inputs locally and delegate to `PendingBackendAuthGateway`, which honestly reports that online authentication is pending backend integration; Guest Mode is the primary MVP session path.
- **Interactive Lessons:** Deferred to a post-MVP milestone.
- **Match History Replay / PGN Export:** Match History displays outcomes, players, timestamps, and final board thumbnails; step-by-step PGN scrubbing/sharing is planned post-MVP.
- **Puzzle Scope:** Offline `PuzzleCatalog` ships 6 verified tactical puzzles; puzzle completion badges (`PuzzleSessionProgress`) are session-scoped while aggregate solved count and streaks persist in Room (`PlayerStatisticsEntity`).
- **Release Signing:** `app-release-unsigned.apk` is R8-minified and resource-shrunk, ready to sign with the owner's production keystore.

---

## Licensing & Third-Party Notices

- **Stockfish Engine:** Uses official **Stockfish 19 (`sf_19`, commit `edb0d9db6731067ec50ce619ff372b463bc4dd5d`)** under the **GNU General Public License v3.0 (GPL-3.0)**. Full source and license text are preserved in `chess-engine/src/main/cpp/stockfish/` and [Copying.txt](chess-engine/src/main/cpp/stockfish/Copying.txt).
- **NNUE Network:** Bundles `nn-1a298aa575a0.nnue` (98,511,183 bytes, SHA-256 `1a298aa575a085434d29027978dc36867fe9c5bcea9376654b7a8eba1e52dfc2`) in `chess-engine/src/main/assets/nnue/` alongside Stockfish `sf_19` (Stockfish NNUE evaluation weights are distributed under the Stockfish GPL-3.0 / CC0 ecosystem terms accompanying the `sf_19` release).

---

## Documentation

- [Architecture Guide](docs/architecture.md)
- [Design System](docs/design-system.md)
- [Chess Domain Specification](docs/chess-domain.md)
- [Gameplay Specification](docs/gameplay.md)
- [Local Persistence](docs/local-persistence.md)
- [Development Roadmap](docs/development-roadmap.md)
- [Implementation Status](docs/implementation-status.md)
