# Chessman Development Roadmap

## MVP Milestones (Completed / Delivered)

| Milestone | Scope | Key Deliverables | Status |
| :--- | :--- | :--- | :--- |
| **Milestone 1** | Project Foundation, Build Verification & Docs | 3-module Gradle setup (`:app`, `:chess-domain`, `:chess-engine`), `libs.versions.toml`, Compose/M3, Hilt, Room, DataStore, Nav, `README.md`, `docs/*`, Android SDK/NDK setup | Completed |
| **Milestone 2** | Chess Domain & FIDE Rules Engine | Domain models, legal move engine, castling, en passant, promotion, check/mate/stalemate/draws, FEN/SAN/PGN codecs, Perft, domain use cases | Completed |
| **Milestone 3** | Design System, Localization & Entry Flow | Dark/Light Material 3 theme, typography, reusable components, `en`/`uz`/`ru` strings, Navigation Compose, Splash, Onboarding, Login, Register, Guest Mode | Completed |
| **Milestone 4** | Local Persistence & Preferences | Room database/DAOs/mappers/migrations, domain repository contracts, derived stats calculator, typed DataStore settings, Hilt persistence bindings | Completed |
| **Milestone 5** | Chess Game Screen & Local Multiplayer | 8x8 interactive board, tap-to-move, legal/capture/last-move/check highlights, promotion modal, SAN move history, undo/redo, resign, draw claims/agreement, restart, monotonic chess clocks, result dialog, save/resume & history persistence, audio cues | Completed |
| **Milestone 6** | Play vs AI (Stockfish JNI) | Stockfish `sf_19` C++ via CMake + NDK (16 KB aligned, GPL-3.0 compliant) + NNUE, async UCI gateway, `Beginner`–`Expert` levels, AI setup screen, cancellation & safe undo/redo | Completed |
| **Milestone 7 (MVP Scope)** | Home Dashboard & Tactical Puzzles | Home dashboard with mode cards & resume flow, offline `PuzzleCatalog` with hints, opponent reply support, and session/stat tracking | Completed (Lessons deferred) |
| **Milestone 8 (MVP Scope)** | Profile, Match History, Settings & Release Polish | Local profile & statistics, Match History with filters & board thumbnails, Settings (theme, `en`/`uz`/`ru` language, board/piece themes, hints, sound, reset), R8 release APK build | Completed (PGN replay viewer deferred) |

---

## Future Development Roadmap (Post-MVP)

1. **Interactive Chess Lessons:** Guided opening principles, tactical motifs, and endgame lessons (`Lesson` entity + lesson progress persistence).
2. **Expanded Persistent Puzzle Pack:** Room-backed puzzle progress persistence, promotion-capable puzzle solver, and larger multi-move tactical database.
3. **Match History Replay Viewer & PGN Export:** Step-by-step move scrubbing in Match History and system share/export for PGN files.
4. **Online Accounts & Multiplayer:** Backend API integration (`AuthGateway` + Retrofit/OkHttp), cloud profile/match sync, and online matchmaking/real-time games.
5. **Production Release Signing & Play Distribution:** Keystore configuration via `keystore.properties` / CI secrets and Play App Bundle (`.aab`) publishing.
