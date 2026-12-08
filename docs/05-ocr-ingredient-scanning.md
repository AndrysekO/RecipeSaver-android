# 05 — Ingredient Scanning (OCR)

This is the app's signature feature and the part of the port with the least 1:1 mapping.
Read this fully before implementing.

**Goal:** the user drags a box over the ingredient block in a photo of a cookbook page, runs
on-device OCR on *just that region*, then reviews, edits, and checks off the recognized lines.
Accepted lines become the recipe's ingredients.

---

## Entry points

| From | Trigger | What happens with the result |
|---|---|---|
| Recipe form | "Extract ingredients" row, or "Re-scan Photos" | Held **in ViewModel memory only.** Persisted later when the user taps Add/Update Recipe. |
| Recipe detail | Cart button when the recipe has **no** ingredients → "Yes" in the dialog | Written to the DB **immediately** via `replaceIngredients`, **and the recipe is auto-added to the cart.** |
| Recipe detail | A scan/text-recognition action | Same as above. |

The screen is handed **the recipe's photos** (the up-to-6 recipe photos, never the cover) and
returns `List<RecognizedTextItem>`. It does no persistence itself.

```kotlin
data class RecognizedTextItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isSelected: Boolean = true      // ⚠ defaults to TRUE
)
```

`isSelected` maps directly to `Ingredient.appearsInShoppingList`.

---

## Screen flow — two phases

The screen is a single destination with two mutually exclusive phases driven by
`hasRecognized`.

### Phase 1 — Selection

```
┌──────────────────────────────────┐
│ Scan Ingredients                 │  title3, rounded, bold
│ Adjust the selection area and    │  subheadline, secondary
│ tap recognize to extract items   │
│ ┌──────────────────────────────┐ │
│ │ ░░░░░░░░░░░░░░░░░░░░░░░░░░░░ │ │  photo, aspect-fit, r=16
│ │ ░░╔══════════╗░░░░░░░░░░░░░░ │ │  ← yellow selection box
│ │ ░░║ 15% fill ║░░░░░░░░░░░░░░ │ │     2dp yellow stroke, 15% yellow fill
│ │ ░░╚══════════╝░░░░░░░░░░░░░░ │ │     22dp yellow circular corner handles
│ │ ░░░░░░░░░░░░░░░░░░░░░░░░░░░░ │ │
│ └──────────────────────────────┘ │  container height 480dp
│      ‹    🖼 2 of 5    ›         │  paging controls
│      [ Recognize Text ]          │  PrimaryButton
└──────────────────────────────────┘
```

- Header keys: `shoppingText.scanIngreadients` *(note the typo in the key — keep it or rename
  consistently)*, `shoppingText.adjustArea`.
- Image container is a fixed **480dp** tall box, `20dp` horizontal padding. The photo is
  aspect-fit and **centered** inside it.
- Paging controls: 44dp circular `‹` / `›` buttons on a translucent material, disabled at the
  first/last photo, with a centered capsule pill showing `photo` glyph + `"<index+1> of <count>"`
  (monospaced digits). Hide the whole control row when there is only one photo.
- Changing photo **does not reset the selection box**.
- `Recognize Text` (`shoppingText.recognizeText`) is disabled while recognizing.

### Phase 2 — Results

```
┌──────────────────────────────────┐
│ Recognized Items   4/7 selected  │  title3 rounded bold  |  subheadline secondary
│ Choose which ingredients you'll  │  callout, rounded, secondary
│ need to buy when making…         │
│ ┌──────────────────────────────┐ │
│ │ ☑  400g spaghetti        (✎) │ │  checkable row + pencil edit button
│ └──────────────────────────────┘ │
│ ┌──────────────────────────────┐ │
│ │ ☐  salt                  (✎) │ │
│ └──────────────────────────────┘ │
│              …                   │  scrollable
│        [ Try Again ]             │  SecondaryButton
│        [ Accept ]                │  PrimaryButton
└──────────────────────────────────┘
```

- Keys: `shoppingText.recognizedItems`, the `"%1$d/%2$d selected"` counter, and
  `onboarding.chooseIngredients` reused as the subtitle.
- Counter is hidden when there are zero items.
- Rows are the same checkable row component as the shopping list, **plus** a trailing pencil
  button.
- Pencil → an **edit dialog**: title `alert.editItem`, message `alert.editMessage`, a text
  field pre-filled with the row's text, `common.cancel` / `common.save`.
  On save: trim whitespace; **if the trimmed result is empty, discard the edit** (keep the old
  text) rather than saving a blank ingredient.
- `Try Again` (`common.tryAgain`) → clears results, sets `hasRecognized = false`, returns to
  Phase 1. **The selection box keeps its position.**
- `Accept` (`common.accept`) → returns **all** items (checked and unchecked) to the caller and
  pops.

### Empty result state
If recognition returns no usable lines, Phase 2 still renders but the list area shows:
`text.magnifyingglass` glyph (largeTitle, secondary @50%), `shoppingText.noTextFound` (body,
medium), `shoppingText.adjustingArea` (subheadline, secondary @80%). `Try Again` and `Accept`
are both still present.

### Recognizing overlay
While OCR runs, a **full-screen blocking overlay**: dimmed (`black @30%` + blur) with a
centered large spinner and `shoppingText.recognizing` ("Recognizing…"), on a rounded
translucent card. On Android: a `Dialog` with a transparent scrim or a full-size `Box`
consuming touches.

---

## State

```kotlin
data class OcrUiState(
    val photos: List<File> = emptyList(),
    val index: Int = 0,
    val selectionRect: Rect = Rect.Zero,      // in *view* coordinates of the fitted image
    val imageFrame: Rect = Rect.Zero,         // the fitted image's rect inside the container
    val recognizedItems: List<RecognizedTextItem> = emptyList(),
    val isRecognizing: Boolean = false,
    val hasRecognized: Boolean = false,
    val editingItem: RecognizedTextItem? = null,
    val editedText: String = ""
)
```

### Selection box initialisation
iOS starts with a hard-coded `CGRect(x: 40, y: 40, width: 220, height: 120)` and then, the
**first time** the image frame is measured, replaces it with:

```
x = 40, y = 40, width = imageFrame.width * 0.5, height = 100
```

This runs **once** (guarded by a `hasInitializedSelectionRect` flag) so later layout changes —
including switching photos — don't move the user's box. Port the guard; without it the box
jumps every time the image is remeasured.

---

## ⚠️ The critical difference: ROI vs. cropping

**This is the single biggest porting gotcha in the app.**

### What iOS does
`VNRecognizeTextRequest` accepts a `regionOfInterest`: a rect in **normalized image
coordinates with a bottom-left origin**. iOS passes the whole image plus that rect, and Vision
only reads inside it:

```swift
func visionROI(selectionRect: CGRect, imageFrame: CGRect) -> CGRect {
    CGRect(
        x:      selectionRect.minX / imageFrame.width,
        y:      1 - (selectionRect.maxY / imageFrame.height),   // ← Y-axis flip
        width:  selectionRect.width  / imageFrame.width,
        height: selectionRect.height / imageFrame.height
    )
}
```

Note the `1 - (maxY / height)` — Vision's origin is bottom-left, SwiftUI's is top-left.

### What ML Kit does
**ML Kit has no region-of-interest parameter.** `InputImage` is all-or-nothing. So instead:

**Crop the bitmap to the selection rect and feed ML Kit the crop.**

```kotlin
/**
 * Maps the on-screen selection rect to source-bitmap pixels and returns that crop.
 *
 * selectionRect — in the fitted image's own coordinate space (origin at the image's
 *                 top-left, NOT the container's).
 * imageFrame    — the fitted image's rect; only its size is needed for the ratio.
 */
fun cropForRecognition(source: Bitmap, selectionRect: Rect, imageFrame: Size): Bitmap {
    // Normalised, top-left origin — no Y flip needed.
    val scaleX = source.width  / imageFrame.width
    val scaleY = source.height / imageFrame.height

    val left   = (selectionRect.left   * scaleX).roundToInt().coerceIn(0, source.width)
    val top    = (selectionRect.top    * scaleY).roundToInt().coerceIn(0, source.height)
    val right  = (selectionRect.right  * scaleX).roundToInt().coerceIn(0, source.width)
    val bottom = (selectionRect.bottom * scaleY).roundToInt().coerceIn(0, source.height)

    val w = (right - left).coerceAtLeast(1)
    val h = (bottom - top).coerceAtLeast(1)
    return Bitmap.createBitmap(source, left, top, w, h)
}
```

**Consequences of the crop approach — all in your favour:**
- **No Y-axis flip.** Android `Rect` and `Bitmap` both use a top-left origin. Do *not* port the
  `1 - maxY/height` line; copying it will read the wrong part of the image.
- Recognition is **faster**, since ML Kit processes fewer pixels.
- **Feed the full-resolution source bitmap**, not the downscaled display bitmap — OCR accuracy
  depends on it. Load the file at full size for the crop (off the main thread), and keep the
  displayed version downscaled for the UI.
- Recycle the crop when done.

### Orientation
Apply EXIF orientation **before** cropping, so the selection rect and the bitmap agree. If you
instead pass `rotationDegrees` to `InputImage.fromBitmap`, the crop coordinates will be wrong.
Normalise first, then crop, then `InputImage.fromBitmap(crop, 0)`.

---

## Recognizer configuration

| iOS (`VNRecognizeTextRequest`) | Android (ML Kit) |
|---|---|
| `recognitionLevel = .accurate` | Default (`TextRecognizerOptions.DEFAULT_OPTIONS`) is the accurate on-device model |
| `usesLanguageCorrection = true` | Not configurable; built in |
| `recognitionLanguages = <device preferred ∩ supported>` | Script-based, not language-based — see below |
| `regionOfInterest = roi` | **No equivalent — crop instead** |

### Language / script selection
iOS intersects the device's preferred languages with Vision's supported list, falling back to
`["en-US"]`. ML Kit instead picks a **script** model. For English + Czech, the **Latin** script
recognizer covers both:

```kotlin
TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)  // Latin
```

Use the **bundled** dependency (`com.google.mlkit:text-recognition`) rather than the
Play-Services-delivered one, so OCR works offline on first run — the app is otherwise fully
offline and a first-use model download would be a visible regression.

If the app later adds non-Latin locales, switch on script and add the matching artifacts
(Chinese/Devanagari/Japanese/Korean).

---

## Text post-processing

After recognition, iOS joins the observed lines with `\n` and then cleans them up. **Port this
exactly** — it is what makes the output usable:

```kotlin
fun cleanRecognizedText(raw: String): List<RecognizedTextItem> =
    raw.lineSequence()
        .map { it.trim() }                       // 1. trim whitespace
        .filter { it.isNotEmpty() }              // 2. drop blank lines
        .mapNotNull { line ->                    // 3. strip leading junk
            val i = line.indexOfFirst { it.isLetterOrDigit() }
            if (i < 0) null else line.substring(i)
        }
        .map { RecognizedTextItem(text = it) }   // 4. isSelected defaults to true
        .toList()
```

**Step 3 is the important one.** Cookbook ingredient lists are full of leading bullets,
dashes, and dots (`• 400g spaghetti`, `- salt`, `· 2 eggs`). The rule: **find the first letter
or digit and discard everything before it.** A line with no letter or digit at all (a stray
`•`, a rule, a smudge) is dropped entirely.

Match iOS's classification: it tests membership in `CharacterSet.letters` /
`CharacterSet.decimalDigits`, which are Unicode-aware. Kotlin's `Char.isLetterOrDigit()` is
also Unicode-aware, so `č`, `ř`, `é` are correctly kept.

Ordering: **preserve the recognizer's line order.** ML Kit's `Text.textBlocks` are roughly
top-to-bottom; iterate blocks → lines and concatenate. Do not sort alphabetically.

```kotlin
val raw = recognizer.process(InputImage.fromBitmap(crop, 0)).await()
    .textBlocks.flatMap { it.lines }.joinToString("\n") { it.text }
```

## Error handling
iOS catches recognition errors and merely `print`s them — `isRecognizing` is set to `false`
*before* the `catch`, so a thrown error leaves the UI in a stuck-looking state
(`hasRecognized` never flips). **Do better on Android:** wrap in `try/finally`, always clear
`isRecognizing`, and on failure show the "no text found" state or a brief error message. This
is a real (if rare) iOS bug; don't reproduce it.

---

## The selection box component

A custom draggable/resizable rect. No Android equivalent exists — build it.

### Appearance
- Body: `2dp` yellow stroke, `yellow @15%` fill.
- Four corner handles: `22dp` yellow filled circles, centered **on** each corner
  (offset by `-handleSize/2` in both axes).

### Gestures
| Gesture | Effect |
|---|---|
| Drag the body | Move the whole rect |
| Drag a corner handle | Resize from that corner; the opposite corner stays put |

### Drag-start capture
iOS captures the rect at gesture start (`dragStartRect` / `resizeStartRect`, reset to `.zero`
on end) and applies the **cumulative** translation to that snapshot, rather than accumulating
per-frame deltas. This avoids drift. In Compose, do the same: remember the start rect in
`onDragStart` and apply the total drag offset to it.

### Move clamping
Keep the rect fully inside the bounds, preserving its size:

```kotlin
x = x.coerceIn(0f, bounds.width  - rect.width)
y = y.coerceIn(0f, bounds.height - rect.height)
```

### Resize clamping
Per corner, with **`minSize = 40dp`**. Work in edges (`left/right/top/bottom`), not
origin+size. For the top-left handle:

```kotlin
var left = start.left + dx
var top  = start.top  + dy
left = min(left, right - minSize)      // never invert or go below min
top  = min(top,  bottom - minSize)
left = max(0f, left)                   // stay inside bounds
top  = max(0f, top)
```

The other three corners mirror this: the moving edges get `min`/`max` against the opposite
edge ± `minSize`, then are clamped to `0` or `bounds.width`/`bounds.height` as appropriate.
Full per-corner logic is in the iOS `Corner.resize(...)`; the four cases are symmetric.

**Coordinate space:** the rect lives in the **fitted image's** coordinate space (origin at the
image's top-left corner), and `bounds` is the fitted image's size — *not* the 480dp container's.
Getting this wrong offsets every crop by the letterbox margin.

### Aspect-fit math
The fitted-image rect inside the container:

```kotlin
fun fittedImageRect(imageSize: Size, containerSize: Size): Rect {
    val imageAspect = imageSize.width / imageSize.height
    val containerAspect = containerSize.width / containerSize.height
    return if (imageAspect > containerAspect) {
        // wider than container -> letterbox top/bottom
        val w = containerSize.width
        val h = w / imageAspect
        Rect(0f, (containerSize.height - h) / 2f, w, (containerSize.height + h) / 2f)
    } else {
        // taller than container -> letterbox left/right
        val h = containerSize.height
        val w = h * imageAspect
        Rect((containerSize.width - w) / 2f, 0f, (containerSize.width + w) / 2f, h)
    }
}
```

Recompute on container-size change (rotation, window resize) and re-measure `imageFrame` —
but **do not** re-initialise `selectionRect` (see the init guard above).

---

## Accept → persist

What the caller does with the returned list:

```kotlin
// Recipe form: memory only. Saved with the rest of the form.
uiState.update { it.copy(ingredients = items) }

// Recipe detail: immediate write + auto-add to cart.
recipeRepository.replaceIngredients(
    recipeId,
    items.map { NewIngredient(text = it.text, appearsInShoppingList = it.isSelected) }
)
shoppingRepository.addRecipe(recipeId)   // ⚠ intentional side effect
```

The auto-add-to-cart is deliberate: the user reached OCR from the cart button, so the intent
was to add the recipe to the shopping list. See
[`09-behavior-contracts.md`](09-behavior-contracts.md) §B6.

**Unchecked items are still saved** as ingredients — with `appearsInShoppingList = false`.
They appear in the recipe's notes/ingredient list but not on the shopping list.
