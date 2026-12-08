# 09 — Behavior Contracts & Tests

Exact expected behaviours, written so they can be turned into tests directly. These are drawn
from the iOS logic and its existing Swift Testing suite (`RecipeSaverTests/`), which covers
`RecipeListViewModel`, `RecipeFormViewModel`, `RecipeDetailViewModel`, and
`ShoppingListViewModel`.

**Anything marked ⚠️ is a deliberate iOS behaviour that is easy to get wrong.** Anything marked
🔧 is a known iOS defect that the Android port should *not* reproduce.

---

## B1 — Form validation

`validate(title, photos)` sets two independent error flags.

| Title | Recipe photos | `titleError` | `photosError` | Valid? |
|---|---|---|---|---|
| `"Carbonara"` | 1+ | false | false | ✅ |
| `""` | 1+ | true | false | ❌ |
| `"   "` (whitespace) | 1+ | **true** | false | ❌ |
| `"Carbonara"` | 0 | false | true | ❌ |
| `""` | 0 | true | true | ❌ |

Rules:
- Title is invalid when `title.trim().isEmpty()`. ⚠️ **Whitespace-only titles are invalid** —
  trim before checking.
- Photos are invalid when the recipe-photo list is empty. **The cover photo is not required**
  and is never validated.
- Notes, meal type, and ingredients are **never** validated.
- Validation runs on submit. It re-runs on input change **only while that specific flag is
  already `true`**, so errors clear as the user fixes them but never appear pre-emptively.
- On failure, scroll to the title card if `titleError`, else the photos card.

```kotlin
@Test fun `whitespace-only title is invalid`() {
    val r = validate(title = "   ", photos = listOf(photo))
    assertTrue(r.titleError); assertFalse(r.photosError)
}
```

---

## B2 — Recipe list search & filtering

Applied in order: **search, then meal-type filter**. Source list is always sorted
`createdAt DESC`.

### Search
- Blank search text → no filtering.
- Matches against **`title` only** — never notes or ingredients.
- ⚠️ **Case- AND diacritic-insensitive.** iOS `localizedStandardContains` gives this for free;
  Kotlin's `contains` does not.

| Search text | Title | Match? |
|---|---|---|
| `"carb"` | `"Carbonara"` | ✅ (case) |
| `"CARB"` | `"Carbonara"` | ✅ (case) |
| `"polevka"` | `"Polévka"` | ✅ **(diacritics)** |
| `"Polévka"` | `"polevka"` | ✅ (both ways) |
| `"bonara"` | `"Carbonara"` | ✅ (substring, not prefix) |
| `"soup"` | `"Carbonara"` | ❌ |

```kotlin
private fun String.foldForSearch(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()

fun matches(title: String, query: String) =
    title.foldForSearch().contains(query.foldForSearch())
```

### Meal-type filter

| Filter | Keeps |
|---|---|
| `null` | everything |
| `SALAD` (or any real type) | recipes where `mealType == SALAD` |
| ⚠️ `IN_CART` | recipes whose **id is in the shopping cart**, regardless of `mealType` |

### Contract tests (ported from iOS)
```
B2.1  2 recipes, no filter          -> 2 shown
B2.2  filter = SALAD                -> only salads shown
B2.3  filter = SALAD then null      -> back to 2 shown       (filter is reversible)
B2.4  recipe2 in cart, filter=IN_CART -> exactly recipe2 shown
B2.5  search "polevka" vs "Polévka" -> matches
B2.6  search + filter together      -> both applied (AND)
```

---

## B3 — Meal type defaults & exclusions

- ⚠️ Saving with **no meal type selected persists `OTHER`**, not null.
- The form's chip list **excludes `IN_CART`**; the list's filter chips **include it**.
- Form chips are single-select with **no deselection**. Filter chips **allow deselection**:
  tapping the active chip sets the filter to `null`.
- `MealType` is persisted **by enum name**, not ordinal.

---

## B4 — Photo rules

| Rule | Value |
|---|---|
| Max recipe photos | **6** |
| Cover photos | exactly 0 or 1; selecting a new one **replaces** the old |
| Picker max selection | `6 - (photos already present)` |
| `[+]` tile visible | only while `photos.size < 6` |
| Swap button visible | only while `photos.size > 1` |
| Cover photo max pixel size | **512**, always — independent of the Image Quality setting |
| Recipe photo max pixel size | `1280` (Regular) or `2400` (High), per setting |
| Compression quality | `0.4` (→ Android `40`) |
| Encoding | HEIC, falling back to JPEG |

Additional behaviours:
- ⚠️ **"Swap" reverses the entire list** — it is not a two-element swap, despite the name and
  the `repeat` icon. With photos `[A,B,C]` the result is `[C,B,A]`. Index badges must update.
- Removing photo at index `i` removes exactly that entry and **renumbers the badges**.
- ⚠️ **Never upscale.** If `max(w,h) <= maxPixelSize`, leave the image untouched.
- EXIF orientation must be applied before scaling and encoding, so stored images are upright.
- Photos are ordered by `position`, assigned `0..n` in picked order. Parallel processing must
  reassemble in the original index order, not completion order.

```kotlin
@Test fun `swap reverses all photos`() {
    val vm = formViewModel(photos = listOf(a, b, c))
    vm.swapPhotos()
    assertEquals(listOf(c, b, a), vm.state.value.recipePhotos)
}
```

---

## B5 — OCR text cleanup

Given raw recognized text, produce `List<RecognizedTextItem>`:

1. split on newlines
2. `trim()` each line
3. drop empty lines
4. **strip everything before the first letter-or-digit**; drop the line if it has none
5. `isSelected = true` for every item

| Raw line | Result |
|---|---|
| `"400g spaghetti"` | `"400g spaghetti"` |
| `"  400g spaghetti  "` | `"400g spaghetti"` (trimmed) |
| `"• 400g spaghetti"` | `"400g spaghetti"` (bullet stripped) |
| `"- salt"` | `"salt"` |
| `"·  2 eggs"` | `"2 eggs"` |
| `"—"` | **dropped** (no letter/digit) |
| `""` | dropped |
| `"   "` | dropped |
| `"200g pancetta — diced"` | `"200g pancetta — diced"` (only *leading* junk is stripped) |
| `"1.5 l vody"` | `"1.5 l vody"` (starts with a digit) |
| `"čerstvá bazalka"` | `"čerstvá bazalka"` ⚠️ (Unicode letters must be recognised) |

⚠️ Step 4 strips only from the **start** of the line. Interior punctuation is preserved.
⚠️ Use a Unicode-aware letter test (`Char.isLetterOrDigit()`), so Czech diacritics survive.
⚠️ **Order is preserved** — never sort.

```kotlin
@Test fun `strips leading bullets and keeps diacritics`() {
    val out = cleanRecognizedText("• 400g špagety\n—\n\n- sůl")
    assertEquals(listOf("400g špagety", "sůl"), out.map { it.text })
    assertTrue(out.all { it.isSelected })
}
```

---

## B6 — Cart / shopping-list behaviour

### Toggling from recipe detail

| Recipe state | Tap cart → |
|---|---|
| Has ingredients, not in cart | added to cart; icon → `cart.badge.minus`; green check badge appears |
| Has ingredients, in cart | removed from cart; icon → `cart.badge.plus`; badge disappears |
| ⚠️ **No ingredients** | **nothing is toggled.** The "Missing Ingredients" dialog is shown instead |

### ⚠️ B6.1 — Accepting OCR from recipe detail auto-adds to the cart
This is intentional, not a bug: the user got here from the cart button, so the intent was to
add the recipe. On accept:
```
1. replaceIngredients(recipeId, items)
2. shoppingRepository.addRecipe(recipeId)     // ← the side effect
3. refresh the cart icon
```
Accepting OCR from the **recipe form** does **not** touch the cart — it only stores items in
memory for the eventual save.

### Cart state consistency
- Removing a recipe from the cart **also clears its ticked-ingredient entries.**
- "Clear All" wipes **both** the cart set and all ticked ingredients.
- ⚠️ Deleting a recipe removes its DB rows — make sure it also drops the recipe from the cart
  and its ticked entries, or orphaned prefs accumulate. (iOS leaks these; fix it on Android.) 🔧

### Shopping-list content
- Groups only recipes currently in the cart.
- Within a group, shows **only** ingredients where `appearsInShoppingList == true`.
- Tick state persists across process death.
- Toggling a row flips only that row.

```kotlin
@Test fun `unselected ingredients never reach the shopping list`() {
    val r = recipe(ingredients = listOf(
        ingredient("flour", appearsInShoppingList = true),
        ingredient("salt",  appearsInShoppingList = false)))
    shoppingRepo.addRecipe(r.id)
    assertEquals(listOf("flour"), vm.state.value.groups.single().items.map { it.text })
}
```

---

## B7 — Ingredient persistence semantics

- ⚠️ **Every recognized item is saved**, checked or not. `isSelected` becomes
  `appearsInShoppingList`; it does **not** filter items out at save time.
- Unchecked ingredients still appear in the recipe's notes sheet and the form's ingredient
  list — they're just absent from the shopping list.
- `replaceIngredients` is a **full replace**, not a merge. Editing a recipe's ingredients
  discards the previous set.
- Re-running OCR replaces the ingredient list wholesale.

---

## B8 — Recipe detail derived state

```
hasNotes = (notes != null && notes.isNotEmpty()) || ingredients.isNotEmpty()
```

⚠️ The name is misleading: the **notes button is visible when the recipe has notes *or*
ingredients**, because the sheet shows both. A recipe with ingredients but no notes still gets
the button.

| notes | ingredients | Notes button |
|---|---|---|
| `null` | empty | hidden |
| `null` | 2 items | **visible** |
| `"Bake 20m"` | empty | visible |
| `""` | empty | hidden (empty string counts as no notes) |

Inside the sheet, each block renders only if its own content is non-empty.

---

## B9 — Notes handling

- Blank notes are persisted as **`null`**, never `""` — `notes.ifBlank { null }`.
- On load into the edit form, `null` becomes `""` for the text field.
- URLs in notes are **auto-detected at render time** and shown as blue tappable links. The
  stored text is plain; no markup is saved.
- Notes text is user-selectable in the detail sheet.

---

## B10 — Submit re-entrancy

```
if (isProcessing) return
isProcessing = true
try { ...validate, process photos, save... } finally { isProcessing = false }
```

⚠️ The guard matters: photo processing takes long enough for a double-tap to create two
recipes. The primary button must also be **disabled** while `isProcessing`, and show a spinner.

---

## B11 — Navigation outcomes

| Action | Result |
|---|---|
| Form ADD succeeds | **pop to list root** |
| Form EDIT succeeds | **pop once** (lands on detail) |
| Detail delete confirmed | **pop once** (lands on list) |
| OCR accept | **pop once**, result delivered to caller |
| OCR "Try Again" | stays on screen, returns to phase 1 |
| Recipe tab has a pushed screen | **bottom bar hidden** |

---

## B12 — Empty & edge states

| Condition | Expected |
|---|---|
| No recipes at all | full-screen empty state; search bar and chips **hidden** |
| Recipes exist, filter matches none | empty grid; search bar and chips **visible** |
| Cart empty | shopping-list empty state |
| Recipe with no cover photo | `PlaceholderImage` (frying-pan glyph) |
| Cover photo fails to decode | `PlaceholderImage` |
| Recipe with exactly 1 photo | carousel shown, **page indicator hidden**, OCR paging controls hidden |
| Recipe with 0 recipe photos | impossible via the form (validation blocks it) |
| OCR finds no text | "No text found" state; Try Again + Accept still available |
| OCR accept with 0 items | allowed — clears the recipe's ingredients |
| Cart recipe with all ingredients unchecked | iOS renders a bare title with no rows 🔧 — skip empty groups on Android |

---

## B13 — Image quality setting

- Key `imageQuality`, values `"regular"` / `"high"`, **default `regular`**.
- Unknown/corrupt stored value → fall back to `regular`.
- ⚠️ Applies **only to newly saved recipe photos**. Existing photos are never re-encoded, and
  the **cover photo is always 512px** regardless.
- Read the setting at save time, not at form-open time.

---

## Known iOS defects — do NOT reproduce 🔧

| # | Defect | Android fix |
|---|---|---|
| 1 | OCR errors are swallowed with `print`, and `isRecognizing` is cleared *before* the catch, so a failure leaves the UI showing phase 1 with no feedback. | `try/finally`; on failure show the no-text state or an error. |
| 2 | Deleting a recipe leaves its cart membership and ticked-ingredient entries in `UserDefaults`. | Clean up prefs on delete. |
| 3 | Ticked ingredients are keyed by **text**, so renaming loses the tick and duplicate texts share one. | Key by `ingredients.id`. |
| 4 | Editing a recipe re-encodes every photo, including untouched ones — slow and lossy. | Only process newly added photos. |
| 5 | Orphaned photo files are never cleaned up after edits. | Diff paths on save; add a startup sweep. |
| 6 | A cart recipe with no shopping-list ingredients renders as an empty titled group. | Skip empty groups. |

---

## Suggested test layout

```
app/src/test/java/…/
├── recipeform/
│   ├── RecipeFormValidatorTest.kt      B1
│   ├── RecipeFormViewModelTest.kt      B3, B4, B10
│   └── ImageProcessorTest.kt           B4 (sizes, no-upscale)
├── recipelist/
│   └── RecipeListViewModelTest.kt      B2
├── recipedetail/
│   └── RecipeDetailViewModelTest.kt    B6, B8, B9
├── ocr/
│   ├── TextCleanupTest.kt              B5
│   └── SelectionGeometryTest.kt        crop math, clamping, aspect-fit
├── shoppinglist/
│   └── ShoppingListViewModelTest.kt    B6, B7
└── fakes/
    ├── FakeRecipeRepository.kt
    └── FakeShoppingRepository.kt
```

Mirror the iOS fakes: `FakeRecipeRepository` should support an "empty" mode and expose the
recipes it holds so tests can assert on what was saved (the iOS `MockRecipeRepository` works
exactly this way).

### Geometry tests worth writing
The OCR selection math is pure and the easiest place to introduce a silent bug:

```
G1  fittedImageRect: wide image in square container  -> letterboxed top/bottom, centered
G2  fittedImageRect: tall image in square container  -> letterboxed left/right, centered
G3  move clamp: dragging past the left edge          -> x == 0, size unchanged
G4  move clamp: dragging past the right edge         -> x == bounds.width - rect.width
G5  resize: top-left dragged past bottom-right       -> size never < 40dp, never inverts
G6  resize: any corner dragged outside bounds        -> clamped to bounds
G7  crop mapping: rect at image origin               -> crop starts at pixel (0,0)
G8  crop mapping: NO Y-axis flip                     -> a box on the TOP half of the displayed
                                                        image crops the TOP half of the bitmap
```

⚠️ **G8 is the one to write first.** It's the single most likely porting mistake, because the
iOS source contains an explicit `1 - (maxY / height)` flip that must *not* be carried over.
See [`05-ocr-ingredient-scanning.md`](05-ocr-ingredient-scanning.md).
