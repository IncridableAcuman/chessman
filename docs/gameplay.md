# Chessman Interactive Gameplay (`com.chessman.presentation.game`)

> **Status:** **Implemented and verified in Milestone 5.** Covers Local Two-Player and Local Practice modes, interactive chessboard, promotion modal, SAN move history, monotonic chess clock, and Room save/resume/history persistence.

---

## 1. Gameplay Architecture

Gameplay follows **Clean Architecture + MVVM + Unidirectional Data Flow (UDF)**:

- **Pure Domain Rules (`:chess-domain`):** All chess legality, check/checkmate/stalemate/draw evaluation, SAN/FEN/PGN formatting, material summary, and clock transitions live inside `:chess-domain`. Neither Composables nor `GameViewModel` reimplement chess rules.
- **ViewModel Coordination (`GameViewModel`):** Coordinates `:chess-domain` use cases (`CreateGameUseCase`, `GetLegalMovesUseCase`, `MakeMoveUseCase`, `UndoMoveUseCase`, `RedoMoveUseCase`, `ResignGameUseCase`, `ClaimDrawUseCase`, `AgreeDrawUseCase`, `TimeoutGameUseCase`) alongside `SavedGameRepository`, `AppSettingsRepository`, `TimeProvider`, and `GameClockTicker`.
- **UI State & Effects (`GameContract.kt`):**
  - `GameUiState` (`@Immutable`) exposed via `StateFlow<GameUiState>`.
  - `GameUiEvent` sealed intents sent from Compose UI to `GameViewModel`.
  - `GameUiEffect` one-off navigation events exposed via `SharedFlow<GameUiEffect>`.

---

## 2. Supported Local Modes

- **Local Two-Player (`GameMode.LOCAL_MULTIPLAYER`):**
  - Pass-and-play on a single device with alternating White/Black turns and configurable time control (`Unlimited`, `5 min`, `10 min`, `15 min`).
  - Supports board flipping, pause/resume, FIDE threefold/50-move draw claims, draw agreement, resignation, and automatic terminal game finalization.
- **Local Practice (`GameMode.LOCAL_PRACTICE`):**
  - Untimed by default (`clock = null`).
  - Supports undo, redo, restart, check/game-ending detection, and board flipping without any AI opponent.

*(Play vs AI via Stockfish JNI remains deferred to Milestone 6.)*

---

## 3. Chessboard Interaction Model (`com.chessman.presentation.game.board`)

- **`InteractiveChessBoard`:** Responsive, square (`aspectRatio(1f)`) 8×8 board rendering all 12 `ChessPieceVectors` from `core/designsystem`.
- **Settings Integration:** Observes `AppSettingsRepository.settings` from DataStore for `BoardTheme` (`CLASSIC`, `WALNUT`, `TOURNAMENT_GREEN`, `SLATE`, `OCEAN`), `PieceTheme` (`STAUNTON`, `NEO`, `MINIMAL`), `coordinatesEnabled`, and `legalMoveHintsEnabled`.
- **Visual Indicators:**
  - Selected square highlight.
  - Non-capture legal destination dots.
  - Capture indicator rings (including en passant captures).
  - Last-move origin and destination highlights.
  - Check radial highlight on the attacked king's square.
  - White-at-bottom and Black-at-bottom orientation with dynamically adjusted file (`a`–`h`) and rank (`1`–`8`) coordinate labels.
- **Tap-to-Move State Machine:**
  1. Tapping an active-color piece selects it and queries `GetLegalMovesUseCase(game, square)`.
  2. Tapping another own piece switches selection.
  3. Tapping the currently selected piece deselects it.
  4. Tapping an invalid square clears selection without modifying game state or switching the clock.
  5. Board input is disabled while `pendingPromotion != null`, while paused/modal-blocked, or after `status.isTerminal`.

---

## 4. Move Application & Promotion Handling

- All state-mutating intents in `GameViewModel` are serialized through a coroutine `Mutex` (`actionMutex`), preventing duplicate moves from rapid repeated taps.
- When a pawn reaches its final rank, `GetLegalMovesUseCase` returns 4 legal promotion moves (`QUEEN`, `ROOK`, `BISHOP`, `KNIGHT`).
- `GameViewModel` pauses the clock, enters `PendingPromotion` state, and displays `PromotionDialog` with localized piece names and color-matched `ChessPieceVectors`.
- No automatic Queen promotion occurs. Selecting a piece atomically consumes `pendingPromotion` and commits the move once via `MakeMoveUseCase`.

---

## 5. Chess Clock Behavior

- **Monotonic Timing (`TimeProvider` + `GameClockTicker`):**
  - Elapsed time is calculated monotonically via `elapsedRealtimeMillis()` against a turn anchor (`activeAnchorMonotonicMs`), rather than relying on Compose recomposition loops or fixed-step decrements.
  - `GameClockTicker` triggers periodic 100ms UI refreshes; remaining times are always clamped via `coerceAtLeast(0L)`.
- **State Transitions:**
  - Valid move: flushes elapsed monotonic time for the mover, verifies no prior flag, and calls `MakeMoveUseCase` which applies increment and switches `activeColor`.
  - Invalid move / deselection: clock does not switch.
  - Pause / Modal / Lifecycle Pause: flushes elapsed time via `ChessGame.pauseClock(...)` and halts the ticker until resumed.
  - Expiration: invokes `TimeoutGameUseCase` (handling FIDE Article 6.9 win vs bare-king insufficient material draw) and ends the game.

---

## 6. Persistence Lifecycle & Game Completion

- **Save Unfinished Game:** Selecting *Save & Exit* flushes and pauses the clock, then persists the `ChessGame` via `SavedGameRepository.saveGame(...)` (`Room` `games` + `saved_games` tables).
- **Restore Saved Game:** `HomeScreen` observes `SavedGameRepository.observeSavedGames()` and renders *Resume Saved Game* cards when unfinished games exist. Navigation passes only `savedGameId`, and `GameViewModel` reconstructs full history, SAN notation, redo stack, and clocks via `SavedGameRepository.loadGame(...)`.
- **Single-Shot Completion:** When `status.isTerminal` is reached (checkmate, stalemate, automatic/claimed draw, agreement, resignation, timeout), `persistedCompletedGameIds` ensures `SavedGameRepository.completeGame(...)` (with `PgnFormatter.format(game)` and `durationMillis`) is invoked **exactly once** per completed game, atomically updating `games` and removing any `saved_games` entry.

---

## 7. Testing Strategy & Known Limitations

- **Domain Unit Tests (`:chess-domain`):** Verify `GameMode.LOCAL_PRACTICE`, `MakeMoveUseCase` clock deduction, `ChessGame.pauseClock`/`resumeClock`, `PgnFormatter`, and `MaterialSummary`.
- **ViewModel Unit Tests (`:app:testDebugUnitTest`):** `GameViewModelTest` and `HomeViewModelTest` use fake `TimeProvider`, `GameClockTicker`, and repositories to deterministically test selection, moves, promotion, undo/redo, board flip, clock expiration, single-shot completion persistence, saved-game restoration, and rapid repeated input.
- **Compose UI Tests (`:app:androidTest`):** `GameFlowComposeUiTest` verifies chessboard rendering, selection, legal indicators, move execution, flipping, promotion dialog, undo/redo, result dialog, and Home → Game navigation. *(Execution requires an attached Android emulator or device.)*
- **Known Limitations:**
  - Play vs AI (Stockfish JNI) is deferred to Milestone 6.
  - Match History browser, PGN viewer/export screen, Puzzles, Lessons, and full Settings screen remain deferred to Milestones 7–8.
  - Drag-and-drop piece movement is intentionally omitted in favor of reliable tap-to-move accessibility.
