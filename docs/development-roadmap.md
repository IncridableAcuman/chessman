# Chessman Development Roadmap

| Milestone | Scope | Key Deliverables | Verification Gate |
| :--- | :--- | :--- | :--- |
| **Milestone 1** | Project Foundation, Build Verification & Docs | 3-module Gradle setup (`:app`, `:chess-domain`, `:chess-engine`), `libs.versions.toml`, Compose/M3, Hilt, Room, DataStore, Nav, Retrofit/OkHttp, Coil, test deps, `README.md`, `docs/*`, Android SDK/NDK setup | Gradle build + smoke unit tests pass |
| **Milestone 2** | Chess Domain & FIDE Rules Engine | Domain models, legal move engine, castling, en passant, promotion, check/mate/stalemate/draws, FEN/SAN codecs, domain use cases | Perft & comprehensive JUnit tests in `:chess-domain` |
| **Milestone 3** | Design System, Localization & Entry Flow | Dark/Light Material 3 theme, typography, reusable components, `en`/`uz`/`ru` strings, Navigation Compose, Splash, Onboarding, Auth (Login/Register/Guest) | Gradle build + validation & ViewModel unit tests + Compose UI tests |
| **Milestone 4** | Local Persistence & Preferences | Room database/DAOs/mappers/migrations, domain repository contracts, derived stats calculator, typed DataStore settings, Hilt persistence bindings | Room/DataStore/Repository unit & instrumentation-ready tests (Completed) |
| **Milestone 5** | Chess Game Screen & Local Multiplayer | 8x8 interactive board, tap-to-move, legal/capture/last-move/check highlights, promotion modal, SAN move history, undo/redo, resign, draw claims/agreement, restart, monotonic chess clocks, result dialog, save/resume & history persistence | ViewModel unit tests + Compose board UI tests (Completed) |
| **Milestone 6** | Play vs AI (Stockfish JNI) | Stockfish C++ via CMake + NDK (16 KB aligned, GPL-3.0 compliant), async UCI gateway, `Beginner`–`Expert` levels, AI setup screen | Engine integration tests + AI ViewModel tests |
| **Milestone 7** | Home Dashboard, Puzzles & Lessons | Home dashboard, daily/categorized puzzles with hints & progress, interactive chess lessons | Use case, ViewModel, and Compose UI tests |
| **Milestone 8** | Profile, Match History, Settings & Final Polish | Profile & achievements, Match History + game replay viewer, Settings with live previews, accessibility & recomposition audit | Full Gradle build, full test suite, final docs review |
