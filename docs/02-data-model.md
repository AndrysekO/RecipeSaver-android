# 02 — Data Model & Persistence

## Overview

Three persistence stores:

| Store | Holds | iOS | Android |
|---|---|---|---|
| Relational DB | Recipes, ingredients, photo metadata | SwiftData (`ModelContainer`) | **Room** |
| Blob storage | Photo bytes | SwiftData `@Attribute(.externalStorage)` | **Files on internal storage**, path in DB |
| Key–value | Shopping-list state, image-quality setting | `UserDefaults` | **DataStore (Preferences)** |

---

## iOS model (reference)

```swift
@Model final class Recipe {
    var id: UUID
    var title: String
    var mealType: MealType
    var notes: String?
    var createdAt: Date
    @Relationship(deleteRule: .cascade, inverse: \Ingredient.recipe)   var ingredients: [Ingredient]?
    @Relationship(deleteRule: .cascade, inverse: \RecipePhoto.coverRecipe) var coverPhoto: RecipePhoto?
    @Relationship(deleteRule: .cascade, inverse: \RecipePhoto.recipe)  var photos: [RecipePhoto]?
}

@Model final class Ingredient {
    var text: String
    var appearsInShoppingList: Bool
    var recipe: Recipe?
}

@Model final class RecipePhoto {
    var id: UUID
    @Attribute(.externalStorage) var imageData: Data?
    var position: Int
    var recipe: Recipe?        // set when this is one of the 6 recipe photos
    var coverRecipe: Recipe?   // set when this is the cover photo
}
```

> **Note on the nullable/optional soup.** Almost everything above is optional or defaulted
> *only* because CloudKit sync requires it. Since sync is out of scope
> ([`10-out-of-scope.md`](10-out-of-scope.md)), **Android should use non-null columns.** The
> schema below does that.

> **`RecipePhoto` has two parent FKs** (`recipe` and `coverRecipe`) — one photo row serves both
> roles depending on which is set. Android simplifies this to a single `ownerRecipeId` plus an
> `isCover` flag.

---

## Room schema

### `recipes`

| Column | Type | Notes |
|---|---|---|
| `id` | `String` (UUID) | **PK.** Generate with `UUID.randomUUID().toString()` |
| `title` | `String` | Non-null; validated non-blank before insert |
| `mealType` | `String` | Enum name, see below |
| `notes` | `String?` | **Nullable.** Empty input is stored as `NULL`, never `""` |
| `createdAt` | `Long` | Epoch millis |

### `ingredients`

| Column | Type | Notes |
|---|---|---|
| `id` | `Long` | **PK, autoGenerate** |
| `recipeId` | `String` | FK → `recipes.id`, `onDelete = CASCADE`, **indexed** |
| `text` | `String` | Non-null |
| `appearsInShoppingList` | `Boolean` | Whether it shows on the shopping list |
| `position` | `Int` | **Add this.** iOS relies on relationship order, which is fragile; store order explicitly |

### `recipe_photos`

| Column | Type | Notes |
|---|---|---|
| `id` | `String` (UUID) | **PK** |
| `recipeId` | `String` | FK → `recipes.id`, `onDelete = CASCADE`, **indexed** |
| `filePath` | `String` | Relative path under the app's photos dir, e.g. `photos/<uuid>.heic` |
| `position` | `Int` | 0-based display order. Cover photo is always `0` |
| `isCover` | `Boolean` | `true` for the single cover photo, `false` for the up-to-6 recipe photos |

**Invariants**
- At most **one** row per recipe with `isCover = true`.
- At most **6** rows per recipe with `isCover = false`.
- Deleting a recipe cascades to ingredients and photo rows — **and you must delete the
  backing files.** Room cascade does not touch the filesystem. Do the file deletion in the
  repository, inside the same transaction boundary, before/after the DB delete.

### Enum: `MealType`

Stored as the enum **name** string. Order matters — it's the chip display order.

| Ordinal | Name | Purpose |
|---|---|---|
| 0 | `BREAKFAST` | assignable |
| 1 | `MAIN_DISH` | assignable |
| 2 | `SALAD` | assignable |
| 3 | `SOUP` | assignable |
| 4 | `DESSERT` | assignable |
| 5 | `SNACK` | assignable |
| 6 | `OTHER` | assignable — **the default** when the user picks nothing |
| 7 | `IN_CART` | ⚠️ **filter-only pseudo-type.** Never assigned to a recipe |

`IN_CART` handling:
- **Recipe form** meal-type chips: exclude `IN_CART`.
- **Recipe list** filter chips: include `IN_CART`; selecting it filters by shopping-list
  membership, not by `recipe.mealType`.

Use a Room `TypeConverter` on the enum name (not the ordinal — ordinals break if the enum is
ever reordered).

---

## Photo storage

iOS stores bytes in the DB row and lets SwiftData spill large blobs to external files.
Android should store files directly and keep only the path in Room.

**Directory:** `context.filesDir/photos/`

**Write path (on recipe save):**
1. Decode the picked/captured image, applying EXIF orientation so the bitmap is upright.
2. Downsample so `max(width, height) <= maxPixelSize`:
   - **cover photo → `512`** (hard-coded constant, independent of the user setting)
   - **recipe photos → the user's Image Quality setting:** `Regular` = `1280`, `High` = `2400`
   - If the image is already smaller, **do not upscale.**
3. Encode at **quality `0.4`** — HEIC where supported (API 28+ `Bitmap.CompressFormat.HEIC`),
   otherwise JPEG. iOS tries HEIC then falls back to JPEG; mirror that.
4. Write to `photos/<uuid>.<ext>`, insert the row with that relative path.

Do steps 1–3 **off the main thread** (`Dispatchers.Default` for decode/scale,
`Dispatchers.IO` for the write). iOS parallelises the up-to-6 recipe photos with a task group
and reassembles them in index order — do the same with `async`/`awaitAll`, then sort by index
so `position` is stable.

**Read path:** hand the `File` to Coil. Coil's memory + disk cache replaces the hand-rolled
`NSCache<NSString, UIImage>` in iOS's `ImageLoader`. Do not build your own cache.

**Orphan cleanup:** on recipe **edit**, iOS replaces the whole photo set (it rebuilds
`coverPhoto` and `photos` from scratch). Files for rows that no longer exist must be deleted,
or storage leaks. Either (a) diff old vs. new paths on save, or (b) run a sweep on app start
that deletes files in `photos/` with no matching DB row. **(a) is preferred**; do (b) as a
belt-and-braces migration for anything already leaked.

---

## Key–value state (DataStore)

iOS keeps shopping-list membership in `UserDefaults` rather than the DB. **Keep that split** —
it means the DB stays a pure recipe store and cart state is trivially clearable.

| Key | iOS type | Android type | Meaning |
|---|---|---|---|
| `shoppingList.recipes` | `[String]` of UUIDs | `Set<String>` | Which recipes are "in the cart" |
| `shoppingList.selectedIngredients` | `[String: [String]]` — recipe UUID → ingredient texts | `String` (JSON) or a `Set<String>` of `"<recipeId>|<text>"` | Which ingredient rows are **ticked** |
| `imageQuality` | `String` — `"regular"` \| `"high"` | `String` | Image Quality setting; default `regular` |

⚠️ **Ticked ingredients are keyed by ingredient *text*, not by ID.** That's how iOS does it
(`toggleIngredient(_ ingredientName: String, for recipeID: UUID)`), and it has a known
consequence: renaming an ingredient loses its tick, and two identical ingredient texts in one
recipe share a tick. Ingredient rows also have no stable iOS identity to key on. Since Android
*does* have stable `ingredients.id` values, **prefer keying ticks by ingredient id**, which
fixes both quirks. This is an intentional, safe improvement — just be consistent.

**Cart mutations must keep the two keys in sync:**
- Remove a recipe from the cart → also drop its ticked-ingredient entry.
- Clear all → wipe both keys.

---

## Repository interfaces

Mirror the iOS protocol seam so the ViewModels stay testable with fakes.

```kotlin
interface RecipeRepository {
    fun observeAll(): Flow<List<Recipe>>              // sorted by createdAt DESC
    suspend fun getById(id: String): Recipe?
    suspend fun getByIds(ids: Set<String>): List<Recipe>
    suspend fun insert(recipe: NewRecipe): String     // returns new id
    suspend fun update(recipe: Recipe)
    suspend fun delete(id: String)                    // cascades rows AND deletes files
    suspend fun replaceIngredients(recipeId: String, ingredients: List<NewIngredient>)
}

interface ShoppingRepository {
    fun observeCartRecipeIds(): Flow<Set<String>>
    suspend fun addRecipe(recipeId: String)
    suspend fun removeRecipe(recipeId: String)
    suspend fun isInCart(recipeId: String): Boolean
    suspend fun clearAll()
    suspend fun toggleIngredient(recipeId: String, ingredientId: Long)
    suspend fun isIngredientTicked(recipeId: String, ingredientId: Long): Boolean
}
```

> **Reactive, not imperative.** iOS calls `loadRecipes()` in `onAppear` and reloads on a
> notification. On Android, expose `Flow` from Room and collect in the ViewModel — the list
> then updates automatically after add/edit/delete and you can delete all the manual reload
> calls. This is the one architectural place where the Android version should *not* copy iOS.

---

## Domain models (UI-facing)

Keep Room entities internal to the data layer; expose plain immutable models.

```kotlin
data class Recipe(
    val id: String,
    val title: String,
    val mealType: MealType,
    val notes: String?,          // null, never blank
    val createdAt: Long,
    val coverPhoto: RecipePhoto?,
    val photos: List<RecipePhoto>,   // ordered by position
    val ingredients: List<Ingredient> // ordered by position
)

data class RecipePhoto(val id: String, val file: File, val position: Int)
data class Ingredient(val id: Long, val text: String, val appearsInShoppingList: Boolean, val position: Int)

enum class MealType { BREAKFAST, MAIN_DISH, SALAD, SOUP, DESSERT, SNACK, OTHER, IN_CART }
```

## Write operations in detail

### Create a recipe
```
1. validate: title.isNotBlank() && recipePhotos.isNotEmpty()     (see 09-behavior-contracts.md)
2. process cover image  → file (maxPixelSize 512)
3. process recipe images → files (maxPixelSize from ImageQuality setting), in parallel, order preserved
4. notes = notes.ifBlank { null }
5. mealType = selected ?: OTHER
6. createdAt = System.currentTimeMillis()
7. insert recipe + photo rows + ingredient rows in ONE Room @Transaction
8. ingredients come from the OCR result: text = item.text, appearsInShoppingList = item.isSelected
```

### Update a recipe
Identical, except: keep `id` and `createdAt`, **replace** the photo and ingredient sets
wholesale, and delete the now-orphaned photo files.

### Delete a recipe
```
1. read photo file paths
2. DELETE FROM recipes WHERE id = ?   (cascades ingredients + recipe_photos)
3. delete the files
```

### Commit OCR results (from recipe detail)
```
replaceIngredients(recipeId, items.map { Ingredient(text = it.text, appearsInShoppingList = it.isSelected) })
then: shoppingRepository.addRecipe(recipeId)     // ⚠ auto-adds to cart — see 09-behavior-contracts.md
```
