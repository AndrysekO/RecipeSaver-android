# 10 — Out of Scope for Android

Read this before anything else. Two shipped iOS features are **deliberately excluded** from
the Android app. Knowing what's cut also changes behaviour elsewhere, so the knock-on effects
are listed too.

---

## 1. iCloud / cross-device sync — EXCLUDED

### What iOS does
`ModelContainerManager` configures SwiftData with `cloudKitDatabase: .automatic`, so the whole
store (recipes, ingredients, photo blobs) syncs through the user's private CloudKit database.
It observes `NSPersistentStoreRemoteChange` and re-broadcasts it as a custom
`.cloudDataDidChange` notification; `RecipeListViewModel` listens and reloads the list so
remotely-imported recipes appear live. `getAllRecipes()` deliberately spins up a *fresh*
`ModelContext` on every fetch so newly-synced external image blobs aren't served stale from
the main context's object cache.

### What Android does
**Nothing.** Room, local-only, single device.

### Knock-on effects — things you can simplify
- **No change-notification plumbing.** Delete the whole notion of a `cloudDataDidChange`
  broadcast. Room's `Flow` queries already emit on local writes, which is all you need.
- **No fresh-context-per-fetch workaround.** That exists purely to defeat SwiftData's object
  cache after a CloudKit import. A normal Room DAO `Flow` is correct and sufficient.
- **CloudKit schema constraints no longer apply.** iOS+CloudKit forces every model property to
  be optional or defaulted, and forbids unique attributes. On Android you may use
  **non-null columns and a real primary key**. Prefer that — it's simpler and safer.
  See [`02-data-model.md`](02-data-model.md), which is already written for the Room-native shape.
- **Two string keys become dead:** `settings.cloudStorage`, `settings.manageiCloud`. Do not
  port them.
- **Settings has no storage/iCloud section.**

---

## 2. In-app purchases / premium tier — EXCLUDED

### What iOS does
A single non-consumable unlock ("Unlock Full Access") gates recipe count. `StoreConstants.numberOfFreeRecipes = 6`.
Once a non-premium user has ≥ 6 recipes:
- `RecipeListViewModel.shouldShowPremiumPrompt` becomes `true`,
- a `PremiumPromptOverlay` pins to the bottom of the recipe list,
- the coordinator sets `isAddButtonDisabled = true`, disabling the `+` toolbar button,
- Settings shows a purchase section with price, description, and "Restore Purchases".

### What Android does
**Nothing.** Recipes are unlimited for everyone.

### Knock-on effects — things you must NOT build
- ❌ `StoreKitManager` equivalent (no Google Play Billing dependency at all).
- ❌ `PremiumPromptView` / `PremiumPromptOverlay`.
- ❌ Settings premium section, price display, restore-purchases, purchase-error alert,
  product-load retry (`loading` / `loaded` / `unavailable` states).
- ❌ Any recipe-count check. **The `+` button in the recipe list is always enabled.**
- ❌ `ProductLoadState`, `PurchaseState`, `StoreError`.

### Dead string keys — do not port
`recipeList.unlockFullAccess`, `recipeList.limitReached`, `settings.unlockFullAccess`,
`settings.premiumDescription`, `settings.restorePurchases`, `settings.purchasesUnavailable`,
`common.error.notPurchased`.

### What this simplifies in ViewModels
`RecipeListViewModel` on iOS takes four dependencies; on Android it takes **two**
(recipe repository + shopping repository). No store manager, and the
`didLoadRecipes(shouldShowPremiumPrompt:)` delegate callback disappears entirely.

---

## 3. Also not present (dead code in iOS — don't port)

These exist as leftover strings or assets in the iOS project but are **not wired to any
feature**. Skip them.

| Item | Note |
|---|---|
| "Random recipe" tab | Keys `tab.title.random`, `randomRecipe.title`, `randomRecipe.random` exist; no such screen ships. iOS has exactly 3 tabs. |
| `desert` string key | Typo duplicate of `mealType.dessert`. Unused. |
| `recipeList.popup.message`, `recipeList.add`, `recipeList.clearFilter`, `recipeList.filterByMealType` | Unreferenced. |
| `recipeDetail.addToCart`, `recipeDetail.added` | Unreferenced — the cart button is icon-only. |
| `addNewRecipe.generateIngredients` | Unreferenced. |
| `%lld` (bare) | Unreferenced stub. |

---

## 4. Platform features that need an Android-native answer

Not "out of scope", but they have no 1:1 port. Decide deliberately.

| iOS behaviour | Android approach |
|---|---|
| `Info.plist` locks app to **Light mode** (`UIUserInterfaceStyle = Light`) and `UIRequiresFullScreen` | Ship a **light-only Material 3 theme**. Don't author a dark palette; the design tokens in [`06-design-system.md`](06-design-system.md) are light-only by design. |
| `@Environment(\.requestReview)` — StoreKit review prompt in Settings | Google Play In-App Review API (`ReviewManager`). Keep the `settings.rateApp` row. |
| `NSCameraUsageDescription` | `CAMERA` runtime permission + rationale. |
| iPad `adaptiveContentWidth()` — caps content at 560dp wide in regular size class | Use `WindowSizeClass`; cap content width on `Medium`/`Expanded`. See [`06-design-system.md`](06-design-system.md). |
