# 01 — Product Spec

## Identity

| Field | Value |
|---|---|
| Display name | **Photo Recipes** |
| iOS bundle id | `com.oa.photorecipemanager` |
| iOS version at time of writing | `1.0` (build 13) |
| iOS deployment target | 18.6 |
| Locales | English (source), Czech |
| Appearance | Light mode only |
| Connectivity | Fully offline — no backend, no accounts, no network |

## The problem it solves

People own physical cookbooks and handwritten family recipes. Typing those into a recipe app
is tedious enough that it doesn't happen. Photo Recipes lets you **photograph the page** and be
done — the photo *is* the recipe. The only structured data the app asks for is a title and a
meal type, so saving a recipe takes seconds.

The payoff comes at the shop: instead of re-reading a photo of a cookbook page in the
supermarket aisle, the user OCRs the ingredient block once, ticks what they need to buy, and
gets a clean checklist.

## Core concepts

| Concept | Definition |
|---|---|
| **Recipe** | Title + meal type + one cover photo + up to 6 recipe photos + optional notes + list of ingredients |
| **Cover photo** | A single small image (downsampled to 512px) used as the grid thumbnail |
| **Recipe photos** | Up to 6 full-size page photos — the actual recipe content. Ordered; order is user-controllable |
| **Ingredient** | A single line of text, plus a flag for whether it belongs on the shopping list |
| **Meal type** | One of 7 categories assigned to a recipe, plus a pseudo-type `In Cart` used only as a list filter |
| **Shopping list** | A cross-recipe checklist. A recipe is either "in the cart" or not; within a cart recipe, each ingredient is ticked or not |

## Feature list

### F1 — Recipe library
- Grid of recipes (2 columns), newest first, showing cover photo + title.
- Free-text search over recipe titles (case- and diacritic-insensitive).
- Filter chips by meal type; tapping the active chip clears the filter.
- The `In Cart` filter chip shows only recipes currently on the shopping list.
- Empty state when the user has no recipes.
- `+` in the toolbar starts recipe creation.

### F2 — Create a recipe
- Tapping `+` first asks **Camera or Gallery** in a bottom sheet.
- The form collects: title (required), meal type, cover photo, recipe photos (≥1 required),
  notes, and ingredients.
- Validation on submit: blank title and/or zero recipe photos block saving and scroll the form
  to the first offending card.
- Photos are downsampled and re-encoded before saving (HEIC, JPEG fallback).
- On success: pop back to the recipe list.

### F3 — Edit a recipe
- Same form as creation, pre-filled, with the primary button reading "Update Recipe".
- Existing photos are shown and removable; new photos can be added up to the 6 total.
- On success: pop back one screen (to the detail view).

### F4 — Recipe detail
- Header: cover thumbnail, title, meal type chip, and a row of circular action buttons.
- Actions: **add/remove from cart**, **notes** (only if notes or ingredients exist), **edit**, **delete**.
- Body: full-width horizontally paging carousel of recipe photos with a page indicator.
- Tapping a photo opens a full-screen, pinch-zoomable viewer.
- Notes open in a bottom sheet showing notes (with tappable auto-detected URLs) and the
  ingredient list.
- Delete asks for confirmation and is irreversible.
- Adding to cart with **no ingredients yet** prompts "you need to scan ingredients first —
  do that now?" and, on confirm, jumps straight into the OCR flow.

### F5 — Ingredient scanning (OCR) — the signature feature
See [`05-ocr-ingredient-scanning.md`](05-ocr-ingredient-scanning.md) for the full spec.
- Entered from the recipe form ("Generate ingredients") or from recipe detail (scan button /
  the no-ingredients prompt).
- User pages through the recipe's photos, drags/resizes a yellow selection box over the
  ingredient block, and taps "Recognize Text".
- Recognized lines are listed as checkable rows; each is editable inline via a dialog.
- All rows start **checked**. "Accept" writes them back as the recipe's ingredients; checked
  rows are the ones that appear on the shopping list.
- "Try Again" clears results and returns to the selection step.
- A 4-page "How It Works" onboarding carousel explains the flow, launched on demand from the
  ingredients card.

### F6 — Shopping list
- Second tab. Groups by recipe: recipe title as a headline, then its shopping-list
  ingredients as checkable rows.
- Only ingredients flagged `appearsInShoppingList` appear.
- Tick state persists across launches.
- Toolbar "Clear All" (destructive, confirmed) empties the entire list.
- Empty state when nothing is in the cart.

### F7 — Settings
- Third tab.
- **Rate the App** row (Play In-App Review on Android).
- **Image Quality** segmented control: `Regular` (1280px) or `High` (2400px), with an
  explanatory caption. Affects the max pixel size of newly saved recipe photos.
- **Version** row showing version + build.
- (iOS additionally has a premium purchase section — excluded, see [`10-out-of-scope.md`](10-out-of-scope.md).)

## Primary user flows

### Flow A — Save a recipe from a cookbook
```
Recipes tab → [+] → sheet: "Camera" or "Photo Gallery"
  → Recipe form
      → title: "Spaghetti Carbonara"
      → meal type chip: "Main Dish"
      → cover photo: 1 image
      → recipe photos: 1–6 images of the page
      → (optional) notes
      → (optional) "Generate Ingredients" → OCR flow → Accept
  → [Add Recipe] → validation → save → back to Recipes
```

### Flow B — Build a shopping list
```
Recipes tab → tap recipe → Recipe detail
  → tap cart button
      ├─ recipe has ingredients → added to cart, button becomes "remove", green check badge
      └─ recipe has NO ingredients → alert "Missing Ingredients / scan now?"
             → Yes → OCR flow → Accept → ingredients saved AND recipe auto-added to cart
  → Shopping tab → recipe appears grouped with its checked ingredients
  → tick items while shopping
  → [Clear All] when done
```

### Flow C — OCR an ingredient list
```
Recipe form or detail → OCR screen
  → header hint: "Adjust the selection area and tap recognize to extract items"
  → drag / corner-resize the yellow box over the ingredient block
  → (multi-photo) ‹ / › to page between photos — "2 of 5"
  → [Recognize Text] → full-screen "Recognizing..." → results
      ├─ text found → checkable rows, "4/7 selected", pencil to edit a row
      │     → [Try Again] back to selection, or [Accept] → commit
      └─ no text found → "No text found / Try adjusting the selection area" → [Try Again]
```

## Screen inventory

Three tabs; 8 distinct destinations total.

| # | Screen | Reached from | Spec |
|---|---|---|---|
| 1 | Recipe List | Tab 1 root | [`04-screens.md#s1`](04-screens.md#s1--recipe-list) |
| 2 | Recipe Form (add / edit) | `+` from list; Edit from detail | [`04-screens.md#s2`](04-screens.md#s2--recipe-form-add--edit) |
| 3 | Recipe Detail | Tap a grid item | [`04-screens.md#s3`](04-screens.md#s3--recipe-detail) |
| 4 | Full-Screen Photo Viewer | Tap a photo in detail | [`04-screens.md#s4`](04-screens.md#s4--full-screen-photo-viewer) |
| 5 | Text Recognition (OCR) | Form or detail | [`05-ocr-ingredient-scanning.md`](05-ocr-ingredient-scanning.md) |
| 6 | Onboarding ("How It Works") | Ingredients card | [`04-screens.md#s6`](04-screens.md#s6--onboarding-how-it-works) |
| 7 | Shopping List | Tab 2 root | [`04-screens.md#s7`](04-screens.md#s7--shopping-list) |
| 8 | Settings | Tab 3 root | [`04-screens.md#s8`](04-screens.md#s8--settings) |

## Tab bar

| Position | Label key | iOS icon | Android icon suggestion |
|---|---|---|---|
| 1 | `tab.title.recipes` | custom asset `logoPotWhite` | Reuse the app's pot logo asset |
| 2 | `tab.title.shoppingList` | `cart` | `Icons.Outlined.ShoppingCart` |
| 3 | `tab.title.settings` | `list.bullet` | `Icons.Outlined.Settings` |

Tab tint is the brand orange (`#FE883A`). The tab bar **hides** when the recipe tab's
navigation stack is non-empty (i.e. on any pushed screen).
