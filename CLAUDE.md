# Photo Recipes — Android Port Specification

The [`docs/`](docs/) folder is the **complete, self-contained specification** for porting the iOS app
**Photo Recipes** (Xcode project name `RecipeSaver`, bundle id `com.oa.photorecipemanager`)
to Android.

The iOS app is feature-complete and shipping. Nothing here needs to be re-derived from the
Swift source — these documents *are* the source of truth for the Android build.

---

## How to use the spec

This file is the index; the spec documents live in [`docs/`](docs/). When working on an
Android feature, read the relevant document below rather than guessing at behaviour.

| Document | Read it when |
|---|---|
| [`01-product-spec.md`](docs/01-product-spec.md) | You need the feature list, user flows, or app purpose |
| [`02-data-model.md`](docs/02-data-model.md) | Touching persistence, entities, Room, or DAOs |
| [`03-architecture.md`](docs/03-architecture.md) | Setting up layers, navigation, DI, or ViewModels |
| [`04-screens.md`](docs/04-screens.md) | Building or changing any screen — per-screen spec |
| [`05-ocr-ingredient-scanning.md`](docs/05-ocr-ingredient-scanning.md) | Working on the OCR / ingredient-scanning feature |
| [`06-design-system.md`](docs/06-design-system.md) | Writing any UI — colors, spacing, typography, components |
| [`07-strings.md`](docs/07-strings.md) | Adding user-facing text, or setting up `strings.xml` |
| [`08-ios-android-api-map.md`](docs/08-ios-android-api-map.md) | You hit an iOS API/concept and need the Android equivalent |
| [`09-behavior-contracts.md`](docs/09-behavior-contracts.md) | Writing tests, or verifying logic matches iOS |
| [`10-out-of-scope.md`](docs/10-out-of-scope.md) | **Read first.** What is deliberately excluded from Android |

---

## The app in one paragraph

Photo Recipes is an offline, photo-first recipe keeper. Users **photograph pages of physical
cookbooks** (or pick photos from the gallery) instead of typing recipes out. Each recipe has a
cover photo, up to 6 recipe photos, a title, a meal type, and free-text notes. The signature
feature: the user drags a resizable selection box over an ingredient list in one of their
photos, runs **on-device OCR**, reviews/edits/checks the recognized lines, and those become
the recipe's ingredients. Ingredients can then be pushed to a **shopping list** tab where
they're ticked off while shopping.

## Non-negotiable constraints for the Android port

1. **Fully offline.** No backend, no network calls, no accounts. All data is local.
2. **On-device OCR only** (ML Kit Text Recognition, bundled model).
3. **Feature parity for the ported scope**, excluding everything in
   [`10-out-of-scope.md`](docs/10-out-of-scope.md) (iCloud sync and in-app purchases).
4. **Two locales at launch:** English (default) and Czech. See [`07-strings.md`](docs/07-strings.md).
5. **No recipe limit.** Because in-app purchases are excluded, every user gets unlimited
   recipes on Android. The iOS 6-recipe free tier does not exist here.

## Recommended Android stack

This is the stack the spec assumes. Deviating is fine, but update this table if you do.

| Concern | Choice |
|---|---|
| Language | Kotlin, coroutines + `Flow` |
| UI | Jetpack Compose (Material 3) |
| Min / target SDK | `minSdk 27`, `targetSdk 37` (`compileSdk 37`) |
| Persistence | Room + large images on internal storage (see [`02-data-model.md`](docs/02-data-model.md)) |
| Key–value prefs | Jetpack DataStore (Preferences) |
| Navigation | Navigation Compose, type-safe routes |
| DI | Hilt |
| OCR | ML Kit Text Recognition v2 (`text-recognition` bundled) |
| Image loading | Coil |
| Camera | `ActivityResultContracts.TakePicture` (system camera app) |
| Photo picking | `PickVisualMedia` / `PickMultipleVisualMedia` (Photo Picker) |
| Tests | JUnit 4 + Turbine + Robolectric; Compose UI tests where logic can't be unit-tested |

## Source-of-truth mapping (iOS → this spec)

If you ever need to cross-check against the iOS repo, the Swift sources live at
`RecipeSaver/` in the iOS project. Key files:

- `Persistence/Recipe.swift` — SwiftData models → [`02-data-model.md`](docs/02-data-model.md)
- `Dependencies/` — repositories, managers, DI → [`03-architecture.md`](docs/03-architecture.md)
- `Screens/` — one folder per feature, each with a ViewModel → [`04-screens.md`](docs/04-screens.md)
- `Screens/Shopping/ShoppingListTextRecognition/` — the OCR feature → [`05-ocr-ingredient-scanning.md`](docs/05-ocr-ingredient-scanning.md)
- `Theme/`, `CommonUI/` — design tokens and shared components → [`06-design-system.md`](docs/06-design-system.md)
- `Localization/Localizable.xcstrings` — all copy → [`07-strings.md`](docs/07-strings.md)
