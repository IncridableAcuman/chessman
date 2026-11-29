# Chessman Design System (`com.chessman.core.designsystem`)

> **Status:** **Implemented and verified in Milestone 3.**

## 1. Visual Identity & Color Tokens (`color/ChessmanColors.kt`)

Chessman adopts a **dark-first, refined tournament-chess aesthetic** with high contrast, warm gold accents, and a thoughtfully calibrated Light theme (not a naive inversion).

### Dark Theme (`DarkChessmanColors`)
| Token | Hex | Role |
| :--- | :--- | :--- |
| `Background` | `#101418` | Primary screen canvas |
| `Surface` | `#1B2229` | Cards, dialogs, elevated containers |
| `SurfaceVariant` | `#252E37` | Secondary interactive containers, inputs |
| `Primary` | `#D6A85F` | Primary CTAs, active highlights, accents |
| `OnPrimary` | `#101418` | Text/icons on primary accent |
| `Secondary` | `#8FA3B8` | Supporting badges, secondary actions |
| `TextPrimary` | `#F5F5F5` | Primary headings and body copy |
| `TextSecondary` | `#A0AAB4` | Captions, metadata, labels |
| `Success` | `#4CAF85` | Confirmations, valid states, wins |
| `Error` | `#E05C5C` | Check alerts, errors, validation messages |

### Light Theme (`LightChessmanColors`)
- Warm alabaster canvas (`#F6F4EF`), crisp white elevated surfaces (`#FFFFFF`), warm stone containers (`#EAE5DC`), deep antique gold primary (`#9E6F23` with `#FFFFFF` foreground), slate secondary (`#4C6278`), deep charcoal text (`#161B21` / `#54606D`), emerald success (`#2F855A`), and crimson error (`#C53030`).

---

## 2. Typography, Shapes & Spacing

- **Typography (`typography/ChessmanTypography.kt`):** Full Material 3 scale (`displayLarge`/`displayMedium`/`displaySmall`, `headlineLarge`/`Medium`/`Small`, `titleLarge`/`Medium`/`Small`, `bodyLarge`/`Medium`/`Small`, `labelLarge`/`Medium`/`Small`) with tabular numerals (`tnum`) on display and label metrics.
- **Shapes (`shape/ChessmanShapes.kt`):** `button` (`12.dp`), `input` (`12.dp`), `card` (`16.dp`), `dialog` (`24.dp`), `bottomSheet` (`24.dp` top corners).
- **Spacing (`theme/ChessmanTheme.kt`):** `xs = 4.dp`, `sm = 8.dp`, `md = 12.dp`, `lg = 16.dp`, `xl = 24.dp`, `xxl = 32.dp`.

---

## 3. Reusable Components (`component/`)

- `ChessmanButton`, `ChessmanOutlinedButton` (`minHeight = 48.dp`/`50.dp`, loading state support)
- `ChessmanTextField`, `ChessmanPasswordField` (masked password input with accessible show/hide toggle)
- `ChessmanCard`, `ChessmanTopBar`, `ChessmanDialog`
- `ChessmanLoadingIndicator`, `ChessmanEmptyState`, `ChessmanErrorState`

---

## 4. Vector Chess Assets & Board Preview (`chess/`, `icon/`)

- `ChessPieceVectors` — 12 resolution-independent Staunton `ImageVector` assets (`WhiteKing`..`BlackPawn`) mapped via `forPiece(ChessPiece)`.
- `ChessBoardPreview` — Non-interactive 8x8 visual chessboard component consuming `:chess-domain`'s `ChessBoard` for onboarding illustrations and theme previews.
- `ChessmanIcons.BrandCrown` — Custom vector brand emblem.

---

## 5. Accessibility & Localization

- Full localization in **English (`values`)**, **Uzbek (`values-uz`)**, and **Russian (`values-ru`)**, including Cyrillic plural forms (`plurals.xml`).
- Resource-backed `UiText` ensures zero hardcoded user-facing strings in ViewModels or Composables.
- `48.dp+` touch targets, system inset handling (`statusBarsPadding`, `navigationBarsPadding`, `imePadding`), and localized content descriptions.
