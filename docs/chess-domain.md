# Chessman Domain Specification (`:chess-domain`)

> **Status:** **Implemented and verified in Milestone 2.** Pure Kotlin/JVM module with zero Android dependencies.

---

## 1. Domain Boundary

`:chess-domain` is a pure Kotlin/JVM module (`JVM_17` bytecode target) depending solely on `kotlin-stdlib` and `kotlinx-coroutines-core` (plus JVM test libraries). All chess models, FIDE rules, move validation, FEN/SAN codecs, Perft verification, engine port interfaces, and game use cases live here.

---

## 2. Package Structure & Implemented Components

### `com.chessman.domain.common`
- `DomainResult` (`Success`, `Failure`) and categorized `DomainError` (`Validation`, `NotFound`, `EngineFailure`, `Unexpected`).

### `com.chessman.domain.model`
- `Square` — `@JvmInline value class` (`0..63`, `rank * 8 + file`) with coordinate, color (`isLightSquare`), offset, and algebraic helpers.
- `PieceColor`, `PieceType`, `ChessPiece` — Piece taxonomy, FEN characters, SAN letters, promotion targets, and material weights.
- `ChessBoard` — Immutable 64-square board backed by a packed `IntArray` (`+1..+6` White, `-1..-6` Black, `0` empty).
- `CastlingRights` — Immutable `KQkq` availability flags with color/rook revocation and FEN serialization.
- `ChessPosition` — Complete immutable FEN position (`board`, `activeColor`, `castlingRights`, `enPassantTarget`, `halfmoveClock`, `fullmoveNumber`).
- `ChessMove` & `MoveNotation` — Immutable move metadata (`from`, `to`, `piece`, `capturedPiece`, `promotion`, `isCastling`, `isEnPassant`, UCI & SAN notation).
- `ChessClock` — Dual-sided Fischer increment clock (`tick`, `completeMoveFor`, `isFlagged`).
- `ChessPlayer` & `ChessDifficulty` — Human/AI player metadata and Stockfish presets (`BEGINNER` through `EXPERT`).
- `GameMode`, `GameStatus`, `ChessGameResult`, `DrawClaimType`, `DrawAvailability` — Match lifecycle (`LOCAL_MULTIPLAYER`, `LOCAL_PRACTICE`, `VS_AI`) and FIDE outcome/draw models separating automatic draws from claimable draws.
- `ChessGame`, `GameRedoEntry`, & `MaterialSummary` — Immutable match aggregate holding initial/current positions, move/position/clock histories, undo/redo stacks, clock pause/resume helpers, captured-piece/material balance summary, and draw availability.
- `ChessPuzzle` & `PlayerStatistics` — Domain entities for tactical puzzles and player progression.

### `com.chessman.domain.rules`
- `InternalBoard` — Package-internal compact mutable board state using packed 32-bit move integers and `makePackedMove` / `unmakePackedMove` to share a single allocation-light move generator between `ChessRulesEngine` and `Perft`.
- `ChessRulesEngine` — Stateless FIDE rules engine providing:
  - Legal move generation (pins, double checks, king safety, castling path/check constraints, en passant including horizontal discovered-check pins, 4-way pawn promotion/underpromotion).
  - Attack detection (`isSquareAttacked`, `isInCheck`).
  - Move execution (`makeMove`, `applyLegalMove`), revoking castling rights on king/rook moves and corner rook captures, updating en passant, halfmove clock, and fullmove number.
  - FIDE `PositionKey` (accounting for *legal* en passant availability per FIDE Article 9.2).
  - Position evaluation (`evaluatePosition`): checkmate, stalemate, insufficient material (`K vs K`, `K+N vs K`, `K+B vs K`, same-color `K+B* vs K+B*`), threefold/fivefold repetition, and 50/75-move rules (with checkmate taking priority).
- `FenCodec` — Standard 6-field FEN parser and serializer with strict board/king/pawn/castling/en-passant/non-active-check validation.
- `SanCodec` — SAN generator and parser supporting castling (`O-O`, `O-O-O` and `0-0`/`0-0-0` parsing), captures, promotions (`=Q/R/B/N`), minimal file/rank/square disambiguation, and `+`/`#` suffixes.
- `PgnFormatter` — Formats `ChessGame` SAN move history and terminal result token (`1-0`, `0-1`, `1/2-1/2`, `*`) into standard PGN movetext.
- `Perft` — Recursive node counter (`countNodes`) and root move breakdown (`divide`).

### `com.chessman.domain.gateway`
- `ChessEngineGateway` & `EngineSearchResult` — Pure domain coroutine port for Stockfish integration in `:chess-engine` (Milestone 6).

### `com.chessman.domain.repository`
- `LocalPlayerRepository`, `GameHistoryRepository`, `SavedGameRepository`, `PlayerStatisticsRepository`, `AppSettingsRepository` — Pure repository contracts implemented by Room and DataStore repositories in `:app`.

### `com.chessman.domain.usecase`
- `CreateGameUseCase` — Initializes a `ChessGame` from standard setup or validated FEN.
- `GetLegalMovesUseCase` — Queries legal moves for a position, game, or origin square.
- `MakeMoveUseCase` — Executes moves by coordinates, UCI, or SAN; deducts optional `elapsedMillis`, updates clocks, repetition counts, and FIDE status; clears redo stack on branching.
- `UndoMoveUseCase` & `RedoMoveUseCase` — Deterministic multi-ply undo/redo restoring positions, SAN history, repetition state, and clock snapshots.
- `ResignGameUseCase`, `ClaimDrawUseCase`, `AgreeDrawUseCase`, `TimeoutGameUseCase` — FIDE outcome transitions (including FIDE Article 6.9 timeout vs bare king insufficient material).
- `EvaluatePositionUseCase` — Evaluates `ChessPosition` or FEN strings.
- `FindBestAiMoveUseCase` — Delegates non-terminal positions to `ChessEngineGateway` with cancellation propagation and difficulty configuration.
- `EnsureLocalPlayerUseCase` — Ensures a default local player profile exists in `LocalPlayerRepository`.
- `CalculatePlayerStatisticsUseCase` — Derives W/L/D totals deterministically from `GameHistoryRecord` items and combines them with stored rating/puzzle progression.

---

## 3. Known Scope & Limitations

- Standard orthodox FIDE chess only (Chess960 / Fischer Random castling is out of scope).
- Full PGN multi-game / annotation / variation-tree serialization is not included (SAN/UCI per move and standard movetext formatting via `PgnFormatter` are implemented).
