# Chessman

**Chessman** is a modern, offline-capable Android chess application built with Kotlin, Jetpack Compose, Material 3, Clean Architecture, and MVVM.

> **Status:** Milestones 1, 2, and 3 completed; Milestone 4 pending authorization. See [docs/implementation-status.md](docs/implementation-status.md) for verified module and feature status.

---

## Key Capabilities (Planned Roadmap)

- **Play vs AI:** Stockfish engine integration via JNI + CMake (`Beginner` through `Expert` difficulty levels).
- **Local Multiplayer:** Over-the-board pass-and-play with full FIDE rules, promotion, castling, en passant, and dual chess clocks.
- **Chess Puzzles:** Daily challenges, categorized tactics, difficulty tiers, hints, and progress tracking.
- **Interactive Lessons:** Rules, opening principles, tactical motifs, and checkmate patterns.
- **Profile, Match History & Settings:** Offline Room persistence, DataStore preferences, English / Uzbek / Russian localization, Dark & Light themes.
- **Future Milestone:** Online multiplayer via backend API integration.

---

## Architecture Overview

Chessman uses a **three-module Clean Architecture** layout:

| Module | Type | Responsibility |
| :--- | :--- | :--- |
| `:chess-domain` | Pure Kotlin / JVM | Domain entities, value objects, FIDE chess rules engine, FEN/SAN codecs, repository/engine interfaces, use cases. Zero Android dependencies. |
| `:chess-engine` | Android Library (JNI / CMake) | Stockfish native bridge (`ChessEngineGateway` implementation) running off the UI thread over UCI. *(Scheduled for Milestone 6)* |
| `:app` | Android Application | Presentation (Compose + Material 3 + MVVM), Data (Room, DataStore, Retrofit/OkHttp), Core (Design System, Navigation, Hilt DI, Localization). |

See [docs/architecture.md](docs/architecture.md) for full architectural details and dependency rules.

---

## Technology Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3 (Dark-first + Light theme)
- **Architecture:** Clean Architecture + MVVM + Unidirectional Data Flow (`StateFlow` / `SharedFlow`)
- **DI:** Hilt (KSP)
- **Navigation:** Navigation Compose
- **Persistence:** Room (KSP) & DataStore Preferences
- **Networking:** Retrofit + OkHttp + Kotlin Serialization
- **Images:** Coil 3
- **Testing:** JUnit, `kotlinx-coroutines-test`, MockK, Compose UI Test
- **Chess Engine (Milestone 6):** Stockfish via NDK / JNI + CMake (GPL-3.0 compliant, 16 KB page-size aligned)

Exact pinned versions are maintained in [gradle/libs.versions.toml](gradle/libs.versions.toml).

---

## Licensing & Third-Party Notices

- Stockfish integration (Milestone 6) is subject to the **GNU General Public License v3.0 (GPL-3.0)**. Source attribution, build scripts, and license notices will be preserved in accordance with GPL-3.0 requirements.

---

## Documentation

- [Architecture Guide](docs/architecture.md)
- [Design System](docs/design-system.md)
- [Chess Domain Specification](docs/chess-domain.md)
- [Development Roadmap](docs/development-roadmap.md)
- [Implementation Status](docs/implementation-status.md)
