# 03 — Architecture

## iOS architecture, summarised

The iOS app is **MVVM-C** (Model–View–ViewModel–Coordinator):

- **Views** are thin SwiftUI structs holding a `@State` ViewModel. They contain layout only.
- **ViewModels** are `@MainActor @Observable` classes holding all state and logic. They never
  know about navigation — they call a `weak var delegate` protocol instead.
- **Coordinators** own a `NavigationPath`, implement every ViewModel's delegate protocol, and
  decide what to push. One coordinator per tab, plus a root `AppCoordinator`.
- **ViewFactory** builds `(ViewModel, View)` pairs and wires the delegate, so coordinators
  never construct ViewModels by hand.
- **DependencyContainer** is a plain container holding the singletons (model container, image
  loader, shopping manager, repository) and is passed into each coordinator.
- **Repositories/Managers** sit behind protocols (`RecipeRepository`, `ShoppingManaging`,
  `ModelContainerManaging`, `ImageLoaderProtocol`) with `Mock*` implementations used by both
  tests and SwiftUI previews.

```
AppCoordinator
 ├── DependencyContainer  (ModelContainerManager, ImageLoader, ShoppingManager, RecipeRepository)
 └── AppCoordinatorView  (TabView)
      ├── RecipeListTab      → RecipeListCoordinator  (NavigationStack + path)
      ├── ShoppingListTab    → ShoppingListCoordinator
      └── SettingsTab        → SettingsCoordinator
```

The recipe tab's coordinator implements **four** delegate protocols, which is a good map of
the app's navigation edges:

| Protocol | Callback | Coordinator action |
|---|---|---|
| `RecipeListViewModelNavigatable` | `didSelectRecipe` | push Detail |
| `RecipeFormViewModelNavigatable` | `didSelectAdd` | `popToRoot()` |
| | `didSelectUpdate` | `pop()` |
| | `didSelectGenerateShoppingList` | push OCR, **with a completion closure** |
| `RecipeDetailViewModelNavigatable` | `didSelectEditButton` | push Form (edit mode) |
| | `didSelectDeleteButton` | `pop()` |
| | `didSelectTextRecognitionButton` | push OCR, **with a completion closure** |
| `ShoppingTextRecognitionViewModelNavigatable` | `didFinishRecognition` | invoke stored closure, `pop()` |

## Recommended Android architecture

Keep the same **layer separation** but use idiomatic Android navigation instead of
coordinators. Do **not** port the Coordinator pattern literally — Navigation Compose plus
a result-passing mechanism covers it with far less code.

```
app/
├── MainActivity.kt                    — single activity, Compose host
├── navigation/
│   ├── AppNavHost.kt                  — NavHost, routes, tab scaffold
│   └── Routes.kt                      — type-safe route definitions
├── di/
│   └── AppModule.kt                   — Hilt bindings
├── data/
│   ├── db/                            — Room: AppDatabase, entities, DAOs, converters
│   ├── photo/                         — PhotoFileStore, ImageProcessor
│   ├── prefs/                         — DataStore wrappers
│   └── repository/                    — RecipeRepositoryImpl, ShoppingRepositoryImpl
├── domain/
│   ├── model/                         — Recipe, Ingredient, RecipePhoto, MealType, ImageQuality
│   └── repository/                    — RecipeRepository, ShoppingRepository (interfaces)
└── feature/
    ├── recipelist/                    — RecipeListScreen, RecipeListViewModel
    ├── recipeform/                    — RecipeFormScreen, RecipeFormViewModel, validator, photo state
    ├── recipedetail/                  — RecipeDetailScreen, RecipeDetailViewModel, photo viewer
    ├── ocr/                           — TextRecognitionScreen, TextRecognitionViewModel, SelectionBox
    ├── onboarding/                    — OnboardingScreen
    ├── shoppinglist/                  — ShoppingListScreen, ShoppingListViewModel
    ├── settings/                      — SettingsScreen, SettingsViewModel
    └── common/                        — design system, shared composables
```

## Navigation

### Structure
- Single `MainActivity`, single `NavHost`.
- Bottom navigation bar with 3 destinations. **Each tab keeps its own back stack** — use
  nested navigation graphs (one per tab) so state survives tab switches, matching iOS's
  per-tab `NavigationStack`.
- **The bottom bar hides on any non-root destination** within the recipes tab. iOS does this
  via `.toolbar(path.isEmpty ? .visible : .hidden, for: .tabBar)`. In Compose, derive
  visibility from the current back-stack entry's route.

### Routes

```kotlin
sealed interface Route {
    @Serializable data object RecipeList : Route
    @Serializable data class RecipeForm(val recipeId: String? = null,
                                       val photoSource: PhotoSource? = null) : Route
    @Serializable data class RecipeDetail(val recipeId: String) : Route
    @Serializable data class TextRecognition(val recipeId: String) : Route
    @Serializable data object Onboarding : Route
    @Serializable data object ShoppingList : Route
    @Serializable data object Settings : Route
}
```

> **Pass IDs, not objects.** iOS pushes whole `Recipe` model objects and even a
> `RecipeToEdit` struct carrying decoded `UIImage`s through the navigation path. Do not do
> this on Android — pass `recipeId` and let the destination's ViewModel load what it needs from
> the repository. Passing bitmaps through nav arguments will crash on
> `TransactionTooLargeException`.

### Returning OCR results — the one tricky edge

iOS stores a completion closure on the coordinator
(`recognitionCompletionHandler: (([RecognizedTextItem]) -> Void)?`), pushes the OCR screen, and
calls the closure on accept. The callers differ in what they do with the result:

| Caller | On accept |
|---|---|
| **Recipe form** | Result is held in ViewModel memory only — `setRecognizedText(items)`. It is persisted later, when the user taps Add/Update Recipe. |
| **Recipe detail** | Result is written to the DB **immediately** (`replaceIngredients`) **and the recipe is auto-added to the cart**. |

Two clean Android options:

1. **Preferred — `SavedStateHandle` result passing.** OCR screen sets the accepted items on
   the *previous* back-stack entry's `SavedStateHandle` before popping; the caller observes it.
   Serialize the items as JSON.
2. **Shared graph-scoped ViewModel.** Scope an `OcrResultHolder` to the recipes nav graph; the
   OCR screen writes, the caller reads and clears.

Either way, **the "write to DB + add to cart" behaviour must live in the recipe-detail
ViewModel, not in the OCR screen.** The OCR screen's only job is producing a
`List<RecognizedTextItem>`.

## ViewModels

Port each iOS ViewModel roughly 1:1, minus the delegate protocols.

| iOS | Android | State exposure |
|---|---|---|
| `RecipeListViewModel` | `RecipeListViewModel` | `StateFlow<RecipeListUiState>` |
| `RecipeFormViewModel` (base) + `AddNewRecipeViewModel` / `EditRecipeViewModel` | **One** `RecipeFormViewModel` with a `mode: FormMode` | `StateFlow<RecipeFormUiState>` |
| `RecipeDetailViewModel` | `RecipeDetailViewModel` | `StateFlow<RecipeDetailUiState>` |
| `ShoppingTextRecognitionViewModel` | `TextRecognitionViewModel` | `StateFlow<OcrUiState>` |
| `ShoppingListViewModel` | `ShoppingListViewModel` | `StateFlow<ShoppingListUiState>` |
| `SettingsViewModel` | `SettingsViewModel` | `StateFlow<SettingsUiState>` |

### Collapse the form ViewModel inheritance

iOS uses a base class `RecipeFormViewModel` with two subclasses that differ only in
`didSelectPrimaryButton()` and (for edit) an init that pre-fills state. Subclassing an
`@Observable` class is awkward and the split buys little. On Android use **one ViewModel** with:

```kotlin
enum class FormMode { ADD, EDIT }
// primary button label: ADD -> R.string.add_new_recipe_add_recipe
//                       EDIT -> R.string.add_new_recipe_update_recipe
// on submit: when (mode) { ADD -> insert(...); EDIT -> update(...) }
```

### Do not port the photo-source Strategy pattern

iOS has `CoverPhotoStrategy` / `RecipePhotosStrategy` with `Camera*` and `Gallery*`
implementations, plus a `PhotoManager` that swaps strategies at runtime (and a
`preExistingImages` concept so gallery re-picking doesn't clobber photos already on the
recipe). This exists because `PhotosPicker` binds to `[PhotosPickerItem]` rather than plain
images, forcing two different state shapes.

Android has no such constraint: both CameraX capture and the Photo Picker hand you
`Uri`s/bitmaps. **Model the form's photo state as one plain list** and drop the whole
hierarchy:

```kotlin
data class FormPhotos(
    val cover: PhotoSlot?,             // PhotoSlot = Existing(file) | New(uri)
    val recipePhotos: List<PhotoSlot>  // max 6
)
```
This removes `PhotoManager`, both strategy protocols, all four strategy classes,
`PhotoManagerBindings`, and the `isSwapping` re-entrancy guards. Keep the *behaviours* they
implemented — see [`04-screens.md`](04-screens.md) §S2.

## Dependency injection (Hilt)

```kotlin
@Module @InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton fun database(@ApplicationContext c: Context): AppDatabase = ...
    @Provides fun recipeDao(db: AppDatabase) = db.recipeDao()
    @Provides @Singleton fun photoFileStore(@ApplicationContext c: Context) = PhotoFileStore(c)
    @Provides @Singleton fun prefs(@ApplicationContext c: Context) = AppPreferences(c)
    @Provides @Singleton fun recognizer(): TextRecognizer =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
}

@Module @InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun recipeRepository(impl: RecipeRepositoryImpl): RecipeRepository
    @Binds abstract fun shoppingRepository(impl: ShoppingRepositoryImpl): ShoppingRepository
}
```

Keep the repository **interfaces** in `domain/` so fakes can be injected in tests — that's the
whole point of the iOS `Mock*` classes, and it's worth preserving.

## Concurrency

iOS pins every ViewModel to `@MainActor` and hops to background only for image work
(`Task.detached`, `withTaskGroup`) and OCR.

| Work | Dispatcher |
|---|---|
| UI state updates | Main (default for `viewModelScope`) |
| Room reads/writes | `Dispatchers.IO` (Room does this for `suspend` DAO fns automatically) |
| Bitmap decode / downsample / encode | `Dispatchers.Default` |
| File I/O | `Dispatchers.IO` |
| ML Kit recognition | ML Kit's own executor; bridge with `await()` on its `Task` |

**Re-entrancy guard.** iOS guards the submit button with
`guard !isProcessing else { return }` plus `defer { isProcessing = false }`. Port this — the
photo-processing step takes long enough to double-tap. In Compose, also disable the button
while `isProcessing`.

## Testability

iOS unit-tests the ViewModels with Swift Testing and fake repositories; there are no UI tests.
Match that: **unit-test ViewModels and the pure logic**, use Compose UI tests only where
unit tests can't reach (e.g. the drag/resize selection box).

Keep these pure and separately testable — they're the highest-value test targets:

| Logic | iOS home | Test |
|---|---|---|
| Form validation | `RecipeFormValidator` | blank title, no photos, both |
| Search + meal-type filtering | `RecipeListViewModel.filterRecipes()` | incl. `IN_CART` |
| OCR line cleanup | `ShoppingTextRecognitionViewModel.recognizeText()` | leading-junk stripping |
| Selection-box → crop math | `VisionRecognition.visionROI` + `Corner.resize` | clamping, min size |
| Aspect-fit rect | `fittedImageRect(imageSize:containerSize:)` | wide + tall images |

See [`09-behavior-contracts.md`](09-behavior-contracts.md) for the exact expected behaviours.
