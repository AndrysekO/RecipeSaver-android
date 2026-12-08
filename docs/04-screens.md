# 04 — Screen Specifications

Per-screen spec: layout, state, interactions, and edge cases. Design tokens (`.medium`,
`Colors.primary`, etc.) are defined in [`06-design-system.md`](06-design-system.md). String
keys map to `strings.xml` names in [`07-strings.md`](07-strings.md).

The OCR screen has its own document: [`05-ocr-ingredient-scanning.md`](05-ocr-ingredient-scanning.md).

---

## S1 — Recipe List

**Tab 1 root.** Title `recipeList.title.recipes` ("Recipes"), large title style.
Toolbar: single `+` icon button, top-right.

### Layout

```
┌──────────────────────────────────┐
│ Recipes                     [+]  │  large title + toolbar
├──────────────────────────────────┤
│ 🔍 Search                    (✕) │  search field (systemGray6, r=8)
│ [Breakfast][Main Dish][Salad]… │  wrapping chip row (FlowLayout)
│ ┌────────┐  ┌────────┐           │
│ │ cover  │  │ cover  │           │  2-col grid, 16dp gaps
│ │ 1:1    │  │ 1:1    │           │
│ └────────┘  └────────┘           │
│  Title       Title               │  headline, max 2 lines
└──────────────────────────────────┘
```

- Whole content is one vertically scrolling container; **the search bar and chips scroll with
  the grid** (they are not pinned).
- Outer padding `16dp` on all sides. Grid: 2 flexible columns, `16dp` horizontal and vertical
  spacing.
- Grid item = square (1:1) cover image with `8dp` corners, then the title below
  (`headline`, `Colors.black`, max 2 lines, `4dp` top padding).

### State

```kotlin
data class RecipeListUiState(
    val recipes: List<RecipeListItem> = emptyList(),   // already filtered
    val searchText: String = "",
    val selectedMealTypeFilter: MealType? = null,
    val isEmpty: Boolean = false                        // true when the user has NO recipes at all
)
```

### Filtering

Applied in this order (see [`09-behavior-contracts.md`](09-behavior-contracts.md) §B2 for exact rules):

1. If `searchText` is non-blank → keep recipes whose **title** matches, case- and
   diacritic-insensitively. iOS uses `localizedStandardContains`. On Android, normalise both
   sides (lowercase + strip diacritics via `java.text.Normalizer` NFD, drop combining marks)
   and use `contains`. **A plain `contains` is not sufficient** — Czech users must be able to
   type "polevka" and match "Polévka".
2. If `selectedMealTypeFilter != null`:
   - filter `== IN_CART` → keep recipes whose id is in the shopping cart set
   - otherwise → keep recipes where `recipe.mealType == filter`

Sort is always `createdAt DESC` (newest first) and is done by the query, not the filter.

### Meal-type chips
- Rendered by the shared wrapping chip row; **includes `IN_CART`**.
- `allowDeselection = true`: tapping the currently-selected chip clears the filter (sets it to
  `null`). Tapping a different chip switches to it.

### Empty states — two distinct ones
| Condition | Shows |
|---|---|
| User has **no recipes at all** (`isEmpty`) | Full-screen empty state: `book.closed` icon, `recipeList.noRecipesYet` bold title, `recipeList.tapPlusButton` caption. **Search bar and chips are hidden.** |
| User has recipes but the **filter/search matches none** | The grid area is simply empty; search bar and chips stay visible. iOS shows nothing extra here. *(Optional Android improvement: a "no matches" message. Flag it if you add one.)* |

### `+` button
Opens a **bottom sheet** asking for photo source (S1a). Always enabled — there is no recipe
limit on Android (see [`10-out-of-scope.md`](10-out-of-scope.md)).

### Cover image loading
Each grid item loads its cover asynchronously. Three visual states:
1. **Loading** → grey `8dp`-rounded square with a **shimmer** sweep.
2. **Loaded** → the image, `fill`-cropped to square.
3. **No cover photo / decode failed** → `PlaceholderImage`: grey (`gray @ 20%`) rounded square
   with a white `frying.pan.fill` glyph, 60dp.

On Android, Coil handles this with `placeholder`/`error`; keep the shimmer for the loading
state.

---

## S1a — Photo Source Bottom Sheet

Shared by three call sites: the list's `+`, the form's cover-photo card, and the form's
recipe-photos card.

```
┌──────────────────────────────────┐
│           ▔▔▔ (drag handle)      │
│     Select a photo source        │  subheadline, secondary, centered
│  ┌────────────────────────────┐  │
│  │ 📷  Camera                 │  │  systemGray6 row, r=12
│  └────────────────────────────┘  │
│  ┌────────────────────────────┐  │
│  │ 🖼  Photo Gallery          │  │
│  └────────────────────────────┘  │
└──────────────────────────────────┘
```

- iOS: fixed height `240`, drag indicator visible, `regularMaterial` background.
  Android: `ModalBottomSheet`, drag handle shown.
- Padding: `20dp` horizontal, `20dp` top, `30dp` bottom. `16dp` between rows.
- Rows: icon (`title3`) + label (`headline`), left-aligned with a trailing spacer.
- Keys: `sheet.selectPhotoSource`, `common.camera`, `common.photoGallery`.

**Behaviour:** dismiss the sheet *first*, then act on the choice. Camera → request the
`CAMERA` permission, then launch capture. Gallery → launch the photo picker.

---

## S2 — Recipe Form (Add / Edit)

One screen, two modes. `FormMode.ADD` vs `FormMode.EDIT` changes only the title/button label
and the submit action.

### Layout — a vertical stack of cards

```
Add Recipe                          ← TitleLabel (mode-dependent)
┌─ Title ─────────────────────────┐  ← id "titleCard", red border on error
│ [e.g. Spaghetti Carbonara      ]│
└─────────────────────────────────┘
┌─ Meal Type ─────────────────────┐
│ [Breakfast][Main Dish][Salad]…  │  ← chips, IN_CART excluded
└─────────────────────────────────┘
┌─ Cover Photo ───────────────────┐
│ ┌───────┐                       │  ← 120×120 image, or dashed placeholder
│ │ 120²  │                       │
│ └───────┘                       │
└─────────────────────────────────┘
┌─ Photos ─────────────────  [↻]──┐  ← id "photosCard"; ↻ = swap, only if >1 photo
│ ┌───┐┌───┐┌───┐                 │  ← 100×120 tiles, adaptive grid
│ │1 ✕││2 ✕││ + │                 │  ← index badge + remove button; [+] hidden at 6
│ └───┘└───┘└───┘                 │
└─────────────────────────────────┘
┌─ Notes ─────────────────────────┐
│ ┌─────────────────────────────┐ │  ← multiline, min height 100
│ │ Add your notes here         │ │
│ └─────────────────────────────┘ │
└─────────────────────────────────┘
(ingredients section — see below, only when ≥1 recipe photo)
┌─────────────────────────────────┐
│        [ Add Recipe ]           │  ← PrimaryButton, shows spinner when processing
└─────────────────────────────────┘
```

Screen padding: `20dp` top, `16dp` horizontal, `40dp` bottom inside the scroll content.
`16dp` between cards. Scroll dismisses the keyboard immediately.

### State

```kotlin
data class RecipeFormUiState(
    val mode: FormMode,
    val title: String = "",
    val notes: String = "",
    val selectedMealType: MealType? = null,
    val cover: PhotoSlot? = null,
    val recipePhotos: List<PhotoSlot> = emptyList(),    // max 6
    val ingredients: List<RecognizedTextItem> = emptyList(),
    val photoSource: PhotoSource? = null,               // null until chosen
    val isProcessing: Boolean = false,
    val titleError: Boolean = false,
    val photosError: Boolean = false
)
```

### Cards in detail

**Title card** — key `common.title`, placeholder `addNewRecipe.textfield.placeholder`.
Input style: `secondarySystemBackground` fill, `12dp`/`10dp` padding, `8dp` corners.

**Meal Type card** — key `addNewRecipe.mealType`. Chips **exclude `IN_CART`**. Single
selection, **no deselection** here (unlike the list filter). If the user picks nothing,
`OTHER` is persisted.

**Cover Photo card** — key `addNewRecipe.coverPhoto`.
- Has an image → 120×120, `fill` crop, `8dp` corners.
- No image → dashed-border placeholder, 120×120, `camera` glyph @34dp + `addNewRecipe.addCoverPhoto`.
- Tap behaviour depends on `photoSource`: `CAMERA` → capture; `GALLERY` → picker (max 1);
  `null` → open the photo-source sheet first.
- Selecting a cover **replaces** any existing one.

**Photos card** — key `addNewRecipe.photos`. **This is the required one.**
- Adaptive grid, tiles `100×120`, `8dp` corners, `8dp` spacing.
- Each tile: `fill`-cropped photo, a **black circular index badge** (`1`-based, bottom-right,
  28dp, black @70%) and a **white `xmark.circle.fill` remove button** (top-right).
- The `[+]` placeholder tile (`plus` glyph @24dp + `addNewRecipe.addPhotos`) appears **only
  while there are fewer than 6 photos**.
- Header **swap button** (`repeat` icon, brand orange) appears only when there is **more than
  one** photo. It **reverses the whole list** — it is not a two-item swap despite the name.
  Index badges must update to match.
- Picker max-selection is `6 - (photos already present)`.
- Red `1dp` border (`8dp` radius) while `photosError`.

**Notes card** — key `common.notes`. Multiline field, min height `100dp`, `systemGray6` fill,
`8dp` corners, placeholder `addNewRecipe.notes.placeholder` shown when empty. Blank input is
saved as `null`.

### Ingredients section — conditional, three states

Rendered **only when at least one recipe photo exists**.

| Condition | Card |
|---|---|
| No ingredients yet | **"Generate Ingredients"** card. Title `common.ingredients`, header action `recipeForm.howItWorks` (orange text button → opens Onboarding S6). Body: a tappable `systemGray6` row — `text.viewfinder` icon + `addNewRecipe.extractIngredients` + trailing chevron → launches OCR. |
| Has ingredients | **"Recognized Ingredients"** card. Title `common.ingredients`. Body: bulleted ingredient list, then a full-width orange **"Re-scan Photos"** button (`arrow.clockwise` + `addNewRecipe.rescanPhotos`) → relaunches OCR. |
| Guard | Launching OCR is a **no-op when there are no recipe photos** — the section isn't shown then, but keep the guard in the ViewModel. |

Note the bulleted list here shows **all** recognized items regardless of their checked state;
the checked flag only decides shopping-list membership.

### Validation

Runs **on submit**, and re-runs on every keystroke/photo change **only while that field is
already in error** (so errors clear as you fix them but don't appear while first typing).

```
titleError  = title.trim().isEmpty()
photosError = recipePhotos.isEmpty()
```

On failure: mark the cards with a red border **and scroll to the first error** —
title card first, else photos card, animated, anchored to top.

### Submit

```
1. if (isProcessing) return          // re-entrancy guard
2. isProcessing = true               // button disabled + spinner; reset in a finally block
3. validate(); if invalid -> return
4. process cover photo   (512px)
5. process recipe photos (1280 or 2400px per setting), in parallel, order preserved
6. notes.ifBlank { null }; mealType ?: OTHER
7. ADD  -> insert; then navigate popToRoot()   (back to the recipe list)
   EDIT -> update; then navigate popBackStack() (back to recipe detail)
```

### Edit-mode pre-fill
Title, meal type, notes, cover image, recipe photos, and ingredients all pre-populate from the
recipe. Existing photos are `PhotoSlot.Existing(file)`; newly picked ones are
`PhotoSlot.New(uri)`. Remaining picker capacity is `6 - existingCount`.

> **iOS quirk worth knowing:** iOS re-encodes *every* photo on edit, including untouched ones,
> because it round-trips them through `UIImage`. On Android you can keep `Existing` slots
> byte-identical and only process `New` ones. That's a straight win — do it.

---

## S3 — Recipe Detail

No navigation title; the recipe title lives in the header. Screen padding `16dp`.

### Layout

```
┌──────────────────────────────────┐
│ ┌──────┐  Spaghetti Carbonara    │  cover 120², r=8   title: headline, 2 lines
│ │ 120² │  (Main Dish)            │                    meal type chip, unselected
│ │      │  (🛒) (📝) (✏️) (🗑)    │  circular action buttons, 50dp, 16dp apart
│ └──────┘                         │
├──────────────────────────────────┤  Divider
│                                  │
│      [ paging photo carousel ]   │  full-width, aspect-fit, 8dp corners
│              ● ○ ○               │  page indicator, only when >1 photo
└──────────────────────────────────┘
```

### Action buttons
Circular, 50dp, white, brand-orange glyph, soft shadow. Rendered left→right:

| Button | Icon | Visible when | Action |
|---|---|---|---|
| Cart | `cart.badge.plus` / `cart.badge.minus` | always | toggle cart membership |
| Notes | `note.text` | **only if** notes is non-blank **or** ingredients is non-empty | open notes sheet |
| Edit | `pencil` | always | navigate to form in EDIT mode |
| Delete | `trash` | always | confirmation dialog |

**Cart button details**
- Icon is `cart.badge.plus` when not in cart, `cart.badge.minus` when in cart.
- When in cart, a small **green `checkmark.circle.fill` badge** overlays the top-right of the
  button (on a white circular backing, offset `+10, -4`).
- Tapping when the recipe has **no ingredients** does *not* toggle. It shows the
  "Missing Ingredients" dialog instead (see below).

### Photo carousel
- Horizontal, **paging** snap, one photo per page, full container width.
- `aspectRatio fit` (not fill — pages of text must not be cropped), `8dp` corners,
  `4dp` horizontal padding per page.
- Page indicator (8dp dots, current = solid, others 30% opacity) shown **only when > 1 photo**.
- Tapping a photo opens the full-screen viewer (S4) at that index.

### Dialogs & sheets

**Delete confirmation** — title `recipeDetail.deleteRecipe`, message
`recipeDetail.deleteRecipeConfirmation`, buttons `common.cancel` (cancel) and `common.delete`
(destructive). Confirm → delete recipe (+ files) → navigate back.

**Missing ingredients** — title `recipeDetail.missingIngredients`, message
`recipeDetail.needScanIngredients`, buttons `common.yes` and `common.cancel`.
Yes → navigate straight to the OCR screen.

**Notes sheet** — scrollable bottom sheet, detents medium/large, drag indicator, `regularMaterial`.
Padding `24dp` horizontal, `40dp` vertical, `40dp` between the two blocks.
- **Notes block** (if notes non-blank): centered bold `title2` heading `common.notes`, then the
  notes text with **auto-detected URLs rendered as blue tappable links**, text selection enabled.
  iOS uses `NSDataDetector`; on Android use `LinkAnnotation`/`AnnotatedString` with a URL
  regex, or `Linkify`.
- **Ingredients block** (if ingredients non-empty): centered bold `title2` heading
  `common.ingredients`, then the bulleted list (8dp black dot + 16sp text, selectable).
  Shows **all** ingredients, not just shopping-list ones.

### Loading
Cover and photos load asynchronously on first composition. Photos are ordered by `position`.

---

## S4 — Full-Screen Photo Viewer

Opaque black, edge-to-edge, presented as a full-screen dialog.

```
┌──────────────────────────────────┐
│                             ✕    │  44dp top bar, black, white xmark right
├──────────────────────────────────┤
│                                  │
│        [ zoomable photo ]        │  horizontal pager, aspect-fit, black bg
│                                  │
├──────────────────────────────────┤
│              2 / 5               │  44dp bottom bar, white subheadline, centered
└──────────────────────────────────┘
```

- Opens at the tapped photo's index.
- Horizontal pager across all recipe photos; **no page dots** (the `n / total` counter
  replaces them). Counter is shown **only when > 1 photo**.
- Each page is **pinch-zoomable, min 1.0× / max 5.0×**, with pan while zoomed.
  On Android: `graphicsLayer` + `transformable`, clamping scale to `1f..5f` and constraining
  the pan offset to the scaled bounds.
- Top/bottom bars respect system insets; the image area ignores them.
- `✕` dismisses.

---

## S6 — Onboarding ("How It Works")

A 4-page explainer sheet, opened on demand from the form's Generate-Ingredients card. **Not**
shown automatically on first launch.

```
┌──────────────────────────────────┐
│ How It Works                  ✕  │  inline title + close
│                                  │
│      ┌──────────────────┐        │
│      │   screenshot     │        │  aspect-fit, max height 300, r=16, shadow
│      └──────────────────┘        │
│        Scan ingredients          │  title2, bold, centered
│   Adjust the area to fit the     │  body, secondary, centered
│         ingredients.             │
│              ● ○ ○ ○             │  page indicator
│        [ Done ]                  │  ← ONLY on the last page
└──────────────────────────────────┘
```

Pages, in order (image assets are in the iOS `Assets.xcassets/Onboarding` group —
reuse them):

| # | Asset | Title key | Body key |
|---|---|---|---|
| 1 | `onboarding1` | `onboarding.scanIngredients` | `onboarding.adjustArea` |
| 2 | `onboarding2` | `onboarding.recognizedIngredients` | `onboarding.chooseIngredients` |
| 3 | `onboarding3` | `onboarding.cartButton` | `onboarding.tapCartButton` |
| 4 | `onboarding4` | `onboarding.shoppingList` | `onboarding.shoppingListReady` |

Nav title `onboarding.howItWorks`, inline. Close `✕` top-right dismisses from any page.
The `Done` button (`common.done`) **appears only on the final page**, animating in from the
bottom. Content is vertically centered with flexible spacers.

---

## S7 — Shopping List

**Tab 2 root.** Title `shoppingList.title` ("Shopping List"), large. No navigation into
sub-screens.

### Layout

```
┌──────────────────────────────────┐
│ Shopping List        [🗑 Clear All]│ toolbar button, red, only when non-empty
├──────────────────────────────────┤
│ Spaghetti Carbonara              │  recipe title — headline
│ ┌──────────────────────────────┐ │
│ │ ☑  400g spaghetti         ✎? │ │  checkable row, r=12, white, shadow
│ └──────────────────────────────┘ │
│ ┌──────────────────────────────┐ │
│ │ ☐  200g pancetta             │ │
│ └──────────────────────────────┘ │
│ Tomato Soup                      │  next recipe group
│ …                                │
└──────────────────────────────────┘
```

Padding `16dp` horizontal and vertical, `12dp` between elements.

### Content rules
- One group per recipe currently **in the cart**, with the recipe title as a headline.
- Within a group, show **only ingredients where `appearsInShoppingList == true`**.
  Ingredients the user unchecked during OCR are excluded entirely.
- Row tick state comes from persisted prefs and survives relaunch.
- Tapping a row toggles its tick (spring animation on the checkbox).
- **No edit affordance here** — the pencil button exists only in the OCR results list.

> **Edge case:** a cart recipe whose shopping-list ingredients are all excluded renders as a
> bare title with no rows. iOS does not filter these out. Consider skipping empty groups on
> Android — a small, safe improvement.

### Row appearance
`secondarySystemGroupedBackground` fill, `12dp` corners, subtle shadow, `16dp` padding.
Checkbox: 24dp rounded square (`8dp` radius), `2dp` border — brand orange and filled with a
white checkmark when ticked, grey @30% and empty when not. Label: 16sp medium; `primary`
colour when ticked, `secondary` when not.

### Clear All
Toolbar button `shoppingList.clearAll` with `trash` icon, red tint, **shown only when the list
is non-empty**. Opens a confirmation dialog titled `shoppingList.clearAllConfirmTitle` with
`common.no` (cancel) / `common.yes`. Confirm → wipe **both** cart keys (recipes and ticked
ingredients) and animate the list out.

### Empty state
Centered: `cart` glyph @80dp (secondary @50%), `shoppingList.emptyCart` (`title2` bold),
`shoppingList.addItemsToShoppingList` (body, secondary, centered, `20dp` horizontal padding).
`24dp` spacing.

---

## S8 — Settings

**Tab 3 root.** Title `settings.title`, large. A grouped list. Sections, in order:

### 1. Support
Header `settings.support`. One row: `star.fill` glyph (orange, 24dp column) +
`settings.rateApp`. Tapping triggers the in-app review flow
(Play In-App Review on Android).

### 2. Image Quality
Header `settings.imageQuality`. A **segmented control** bound to the setting, then an
explanatory caption `settings.imageQualityDescription` (subheadline, secondary).

| Option | Key | Max pixel size |
|---|---|---|
| Regular (**default**) | `settings.imageQuality.regular` | 1280 |
| High | `settings.imageQuality.high` | 2400 |

Persisted immediately on change to `imageQuality` in prefs. **Applies only to newly saved
recipe photos** — existing photos are never re-encoded, and the cover photo is always 512px
regardless of this setting.

### 3. About
Header `common.about`. One row: `info.circle` glyph (24dp column) + `common.version` +
trailing version string, monospaced digits, secondary colour.
Format: `"<versionName> (<versionCode>)"` — e.g. `1.0 (13)`.

> iOS also has a premium purchase section above Support. **Excluded** — see
> [`10-out-of-scope.md`](10-out-of-scope.md). With it gone, Support becomes the first section.

---

## Navigation summary

```
Tab 1: RecipeList
        ├── (sheet) PhotoSourcePicker ──→ RecipeForm(ADD, source)
        │                                   ├── (sheet) PhotoSourcePicker
        │                                   ├── (sheet) Onboarding
        │                                   └──→ TextRecognition ──(accept)──┐
        │                                   ←───────── in-memory result ─────┘
        └──→ RecipeDetail
               ├── (dialog) delete / missing-ingredients
               ├── (sheet) Notes
               ├── (full screen) PhotoViewer
               ├──→ RecipeForm(EDIT)
               └──→ TextRecognition ──(accept)──→ writes DB + adds to cart

Tab 2: ShoppingList   (no sub-destinations)
Tab 3: Settings       (no sub-destinations)
```

Back-navigation results:
- Form ADD success → **pop to the list root**.
- Form EDIT success → **pop once** (lands on detail).
- Detail delete → **pop once** (lands on the list).
- OCR accept → **pop once**, result delivered to the caller.
