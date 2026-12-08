# 06 — Design System

The app ships **light mode only** (`UIUserInterfaceStyle = Light` in `Info.plist`). Do not
author a dark palette — all tokens below are light-only. The look is warm, rounded, and
card-based, with a single orange brand accent and soft drop shadows.

---

## Colors

From `Theme/Colors.swift`, converted to hex:

| Token | Hex | Where used |
|---|---|---|
| `background` | `#FFFFFF` | Card fills, chip fills, screen background |
| **`primary`** | `#FE883A` | **Brand orange.** Tab tint, buttons, selected chips, links, icons |
| `primaryDarker` | `#FE6325` | Gradient end for buttons and selected chips |
| `black` | `#1C1C1F` | Primary text |
| `darkGray` | `#737378` | Unselected chip text, placeholder icons/text |
| `gray` | `#F2F2F7` | Input fills, secondary button fill (iOS `systemGray6`) |
| `border` | `#D9D6D6` | Chip outlines (used at **30% opacity**) |

### iOS system colors used, and their light-mode values

| iOS semantic | Hex | Used for |
|---|---|---|
| `systemBackground` | `#FFFFFF` | Screen/overlay backgrounds |
| `secondarySystemBackground` | `#F2F2F7` | Title text-field fill |
| `secondarySystemGroupedBackground` | `#FFFFFF` | Checkable row fill |
| `tertiarySystemGroupedBackground` | `#F2F2F7` | Pencil button circle |
| `systemGray6` | `#F2F2F7` | Search bar, notes editor, sheet rows |

`.primary` / `.secondary` label colors → Material 3 `onSurface` / `onSurfaceVariant`.

### Suggested Compose mapping

```kotlin
object AppColors {
    val Background    = Color(0xFFFFFFFF)
    val Primary       = Color(0xFFFE883A)
    val PrimaryDarker = Color(0xFFFE6325)
    val Black         = Color(0xFF1C1C1F)
    val DarkGray      = Color(0xFF737378)
    val Gray          = Color(0xFFF2F2F7)
    val Border        = Color(0xFFD9D6D6)
    val Yellow        = Color(0xFFFFFF00)   // OCR selection box
}

private val AppLightColorScheme = lightColorScheme(
    primary          = AppColors.Primary,
    onPrimary        = Color.White,
    background       = AppColors.Background,
    onBackground     = AppColors.Black,
    surface          = AppColors.Background,
    onSurface        = AppColors.Black,
    surfaceVariant   = AppColors.Gray,
    onSurfaceVariant = AppColors.DarkGray,
    outline          = AppColors.Border,
    error            = Color.Red
)
```

Force light: don't supply a dark scheme, and set
`android:theme` with `android:forceDarkAllowed="false"`.

### The brand gradient

Used on every primary button and every selected chip. **Always the same direction:**

```kotlin
Brush.linearGradient(
    colors = listOf(AppColors.Primary, AppColors.PrimaryDarker),
    start = Offset.Zero,                      // topLeading
    end = Offset(size.width, size.height)     // bottomTrailing
)
```

---

## Spacing scale

From `CommonUI/Utilities/Spacing.swift`. Note the **non-obvious naming** — `xMedium` (12) is
*smaller* than `medium` (16), and `xLarge` (20) is *smaller* than `large` (24). Keep the
numbers, and consider renaming on Android to avoid the trap.

| iOS token | Value | Suggested Android name |
|---|---|---|
| `.xSmall` | `4` | `Spacing.xs` |
| `.small` | `8` | `Spacing.sm` |
| `.xMedium` | `12` | `Spacing.md` |
| `.medium` | `16` | `Spacing.lg` ← **the default gap** |
| `.xLarge` | `20` | `Spacing.xl` |
| `.large` | `24` | `Spacing.xxl` |
| `.extraLarge` | `40` | `Spacing.xxxl` |

```kotlin
object Spacing {
    val xs = 4.dp;  val sm = 8.dp;   val md = 12.dp; val lg = 16.dp
    val xl = 20.dp; val xxl = 24.dp; val xxxl = 40.dp
}
```

`16dp` is the workhorse: screen padding, card gaps, grid gutters.

## Corner radii

| iOS token | Value | Applied to |
|---|---|---|
| `CornerRadius.small` | `8` | Images, input fields, photo tiles, search bar |
| `CornerRadius.medium` | `12` | Checkable rows, sheet rows, gray action rows |
| `CornerRadius.large` | `16` | **Cards**, primary/secondary buttons, OCR image |

Fully rounded (`Capsule` / `CircleShape`): meal-type chips, circular buttons, page pills.

## Elevation / shadows

Two shadows only.

| Name | iOS | Compose approximation |
|---|---|---|
| **Card shadow** | `black @10%`, radius 10, y-offset 5 | `shadow(6.dp, RoundedCornerShape(16.dp))` |
| **Brand shadow** | `primary @60%`, radius 10, y-offset 5 | Orange-tinted; use `spotColor = AppColors.Primary` |

The brand shadow is what gives primary buttons their glow. Rows in the shopping list use a
much subtler `black @5%`, radius 4, y 2.

---

## Typography

The app uses **Dynamic Type throughout** — no hard-coded font sizes for body copy. Port to
Material 3 type styles and **do not** disable font scaling.

| iOS style | Usage | Material 3 |
|---|---|---|
| `.largeTitle` | Empty-state glyphs | `displaySmall` |
| `.title2` | Sheet headings, empty-state titles, onboarding titles | `headlineSmall` |
| `.title3` | OCR section headers | `titleLarge` |
| `.headline` | Card titles, recipe titles, button labels | `titleMedium` |
| `.subheadline` | Captions, hints, counters | `bodyMedium` |
| `.body` | Body copy | `bodyLarge` |
| `.callout` | OCR subtitle | `bodyMedium` |
| `.caption` | Fine print | `bodySmall` |

### Exceptions — the few fixed sizes in the codebase
These are intentional and may be ported as-is:

| Where | Size |
|---|---|
| Meal-type chip label | `15sp` medium |
| Ingredient row text, checkable row label | `16sp` medium |
| Ingredient bullet dot | `8sp` |
| Photo tile index badge | `14sp` semibold |
| Checkbox checkmark | `12sp` bold |
| Circular action button glyph | `20sp` |
| Shopping-list empty glyph | `80sp` |

### Other type details
- `.fontDesign(.rounded)` on OCR headers → use a rounded font family if available, otherwise
  ignore.
- **Bold via `bold()`, not weight overrides.** iOS deliberately avoids `fontWeight(.bold)`.
- **Monospaced digits** on the version row and OCR photo counter →
  `fontFeatureSettings = "tnum"`.

---

## Components

### `PrimaryButton`
Full-width, brand gradient, white `titleMedium` label, `16dp` internal padding, `16dp` corners,
brand shadow. Optional leading icon, optional trailing right-aligned label (used for price on
iOS — unused on Android). When `isProcessing`: swap the icon for a white spinner, drop opacity
to `0.7`, and disable.

### `SecondaryButton`
Full-width, `Gray` (`#F2F2F7`) fill, `Black` label, same metrics, **no shadow, no gradient**.

### `CircularButton`
50dp white circle, brand-orange glyph @20sp, card shadow. Optional **green
`checkmark.circle.fill` badge** on a white circular backing, offset `+10, -4` from top-right.
Used for the four recipe-detail actions.

### `Card`
The core container.
```
VStack(alignment: .leading, spacing: 12) {
    Row { title (titleMedium) ; Spacer ; optional action }
    content
}
.padding(16).background(White).clip(RoundedCornerShape(16)).cardShadow()
```
Two variants: `Card` (optional icon action button — the `repeat` swap icon, orange, 40dp) and
`CardWithCustomAction` (arbitrary trailing composable — used for the orange "How It Works"
text button).

### `MealTypeChip`
Capsule. **Selected:** brand gradient fill, white `15sp` medium label, no border.
**Unselected:** white fill, `DarkGray` label, `1dp` `Border @30%` outline.
Padding `12dp` horizontal, `8dp` vertical.

### Wrapping chip row (`FlowLayout`)
iOS implements a custom `Layout` that lays chips left-to-right and wraps to a new line when the
next chip would overflow, with `8dp` spacing both axes. **Android: use `FlowRow` from
`androidx.compose.foundation.layout`** (`horizontalArrangement`/`verticalArrangement` =
`spacedBy(8.dp)`). Don't port the manual layout.

### Checkable row
Used in the shopping list and OCR results. `White` fill, `12dp` corners, subtle shadow,
`16dp` padding, `12dp` internal spacing.
Checkbox: 24dp rounded square (`8dp` radius), `2dp` border.
- Ticked → brand-orange border **and** fill, white `12sp` bold checkmark.
- Unticked → `gray @30%` border, transparent fill.
Label `16sp` medium, `onSurface` when ticked / `onSurfaceVariant` when not.
Animate the checkbox with a spring (`dampingRatio ≈ 0.7`, `stiffness` ≈ spring(0.3s)).
Optional trailing pencil button: `14sp` glyph, `8dp` padding, on a `#F2F2F7` circle.

### `PageIndicator`
Row of 8dp dots, `8dp` apart. Current dot solid `onSurface`; others `onSurface @30%`.
Padding `12dp` vertical / `16dp` horizontal. Shown only when `pageCount > 1`.

### `PlaceholderImage`
1:1 rounded (`8dp`) square, `gray @20%` fill, centered white `frying.pan.fill` glyph at 60dp.
Shown when a recipe has no cover photo or decoding fails.

### Dashed photo placeholder
`1dp` dashed `DarkGray` border (dash `6`), `8dp` corners, white fill, centered glyph + label in
`DarkGray`. Two sizes:

| Shape | Size | Icon size | Used for |
|---|---|---|---|
| `square` | `120 × 120` | `34` | Cover photo slot |
| `vertical` | `100 × 120` | `24` | Add-recipe-photos tile |

### Input field style
`12dp` horizontal / `10dp` vertical padding, `#F2F2F7` fill, `8dp` corners.

### Validating border
Error state overlay: `1dp` red stroke. Note iOS also **tightens the radius from 16 to 8** when
in error, which subtly draws the eye. Keep or drop — cosmetic.

### Shimmer
A diagonal light sweep over grey placeholders while cover images load. Implement with an
animated `Brush.linearGradient` offset, or a library.

---

## Iconography

iOS uses SF Symbols. Map to Material Symbols / `Icons.*`:

| SF Symbol | Purpose | Material suggestion |
|---|---|---|
| `plus` | Add recipe, add photos | `Add` |
| `magnifyingglass` | Search | `Search` |
| `xmark` | Close | `Close` |
| `xmark.circle.fill` | Clear field, remove photo | `Cancel` |
| `checkmark` | Checkbox tick | `Check` |
| `checkmark.circle.fill` | Cart badge | `CheckCircle` |
| `chevron.left` / `.right` | OCR paging, row affordance | `ChevronLeft` / `ChevronRight` |
| `circle.fill` | Ingredient bullet | `Circle` (8dp) |
| `trash` | Delete, clear all | `Delete` |
| `pencil` | Edit | `Edit` |
| `note.text` | Notes | `Notes` / `Description` |
| `cart` | Shopping tab, empty state | `ShoppingCart` |
| `cart.badge.plus` / `.minus` | Add/remove from cart | `AddShoppingCart` / `RemoveShoppingCart` |
| `book.closed` | Recipes empty state | `MenuBook` |
| `frying.pan.fill` | Image placeholder | Custom asset — **no Material equivalent; export from iOS or use `Restaurant`** |
| `star.fill` | Rate the app | `Star` |
| `info.circle` | Version row | `Info` |
| `repeat` | Swap/reverse photos | `SwapHoriz` / `Repeat` |
| `arrow.clockwise` | Re-scan photos | `Refresh` |
| `text.viewfinder` | Extract ingredients | `DocumentScanner` |
| `text.magnifyingglass` | No text found | `ImageSearch` |
| `photo` | OCR photo counter | `Image` |
| `camera` / `camera.fill` | Camera source | `PhotoCamera` |
| `photo.fill` | Gallery source | `PhotoLibrary` |
| `list.bullet` | Settings tab | `Settings` |
| `lock.fill` | *(premium — not ported)* | — |

### Custom raster assets to carry over
From the iOS `Assets.xcassets`:
- `logoPotWhite` — the recipes tab icon (a pot). **Export and reuse.**
- `AppIcon` — adapt to an adaptive icon.
- `Onboarding/onboarding1…4` — the four explainer screenshots. **Retake on Android** once the
  UI exists, since they show iOS UI.

---

## Layout & responsiveness

### Content width cap (tablets / large screens)
iOS `adaptiveContentWidth()` applies, **only in the regular horizontal size class**:
`maxWidth = 560`, `horizontalPadding = 32`, centered. In compact it's a pass-through.

Android equivalent:

```kotlin
val widthClass = currentWindowAdaptiveInfo().windowSizeClass.windowWidthSizeClass
val mod = if (widthClass == WindowWidthSizeClass.COMPACT) Modifier
          else Modifier.widthIn(max = 560.dp).padding(horizontal = 32.dp)
```

Applied to the **recipe list, recipe detail/pushed destinations, and shopping list** roots.

### Grids
- Recipe list: fixed **2 columns**, `16dp` gaps, square cells.
- Photo tiles: **adaptive**, min `100dp` / max `120dp`, `8dp` vertical spacing, left-aligned.

### Bottom sheets
Photo source: fixed height `240dp`, drag handle. Notes: medium/large detents, drag handle,
translucent material background.

---

## Motion

Keep it restrained; the app uses only a handful of animations.

| Where | iOS | Android |
|---|---|---|
| Checkbox tick | `spring(response: 0.3, dampingFraction: 0.7)` | `spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium)` |
| OCR phase 1 ↔ 2 | move from bottom edge + fade | `AnimatedContent` with slide + fade |
| Onboarding Done button | move from bottom + fade | same |
| Shopping list clear | default animated removal | `animateItem()` |
| Recognizing overlay | `easeInOut(0.2)` | `tween(200)` |

Respect the system "remove animations" accessibility setting.

---

## Accessibility

The iOS app relies on Dynamic Type and standard controls; it has no explicit accessibility
labels. **Do better on Android** — these are cheap and the icon-only controls need them:

- `contentDescription` on every icon-only button: the four recipe-detail actions, photo remove
  buttons, the swap button, OCR paging arrows, the pencil edit button, and `✕` close buttons.
- Checkable rows: use `Modifier.toggleable` with `Role.Checkbox` so state is announced.
- The OCR selection box needs a text alternative — at minimum announce the hint
  (`shoppingText.adjustArea`); ideally expose nudge actions, since drag gestures are
  inaccessible to switch/keyboard users. **Flag this as a known gap if not addressed.**
- Minimum touch target **48dp**. Audit the photo-tile remove button (currently ~28dp visual)
  and the OCR pencil button — pad them out.
- Don't cap text scaling; the card layouts are vertical stacks and reflow fine.
