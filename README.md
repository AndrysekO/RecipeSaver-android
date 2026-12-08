# Photo Recipe Manager (IN PROGRESS)

<img src="PhotoRecipeOrganizerAndroid/app/src/main/res/mipmap-xxxhdpi/ic_launcher.webp" alt="App Logo" width="60" height="60">

A native Android app for saving and organising your photo recipes and creating a shopping list. Android port of the iOS app — fully offline, with all data stored privately on the device.

---

## App Overview

| | |
|---|---|
| **Platform** | Android 8.1+ (minSdk 27, targetSdk 37) |
| **Storage** | Room + photos on internal storage, DataStore for preferences |
| **Language** | Kotlin 2.2 with coroutines + Flow |
| **UI Framework** | Jetpack Compose (Material 3) |
| **DI** | Hilt |
| **Text Recognition** | ML Kit Text Recognition v2 (bundled, on-device) |

### Architecture

The app follows an **MVVM** pattern with a repository layer separating data access from the UI.

```
NavHost  →  Screen (Compose)  →  ViewModel  →  Repository  →  Room (RecipeDao)
                                                    ↕
                                     PhotoStore · DataStore · ML Kit OCR
```

- **Room** persists recipes, ingredients and photo references (`RecipeEntity`, `IngredientEntity`, `RecipePhotoEntity`)
- **PhotoFileStore** saves photos as files on internal storage; **ImageProcessor** fixes EXIF orientation and downsamples them
- **DataStore** keeps settings and the shopping list state (recipes in the cart, ticked ingredients)
- **OcrTextRecognizer** crops the selected area of a photo and runs on-device ML Kit text recognition on it
- **Repositories** (`RecipeRepository`, `ShoppingRepository`, `SettingsRepository`) are interfaces in the domain layer, with fakes for unit tests
- **Navigation Compose** with type-safe `@Serializable` routes

### Project Structure

```
PhotoRecipeOrganizerAndroid/app/src/main/java/com/oa/recipesaver/
├── data/          # Room database, DAOs, repositories, photo storage, OCR, preferences
├── domain/        # Models and repository interfaces
├── di/            # Hilt modules
├── feature/       # One package per screen (Screen + ViewModel)
│   ├── recipelist/
│   ├── recipedetail/
│   ├── recipeform/
│   ├── shoppingtextrecognition/
│   ├── shoppinglist/
│   ├── settings/
│   ├── onboarding/
│   └── common/    # Shared UI components
├── navigation/    # NavHost and routes
└── ui/theme/      # Colors, typography, spacing
```

The full porting specification lives in [`docs/`](docs/).

### Features

- Attach a cover photo and up to 6 recipe photos to each recipe, from the camera or the gallery
- Categorise recipes by meal type and search by title
- Add recipes to a shopping list
- Recognise ingredients from photos using on-device text recognition
- English and Czech localisation
- Fully offline — no accounts, no network
---

## Recipe List

Browse all your saved recipes in a two-column photo grid. Search by title and filter by meal type.

<img width="292.5" height="650" alt="Recipe list" src="docs/readme-screenshots/01-recipe-list.png" />


## Recipe Detail

View the full recipe

<img width="292.5" height="650" alt="Recipe detail" src="docs/readme-screenshots/02-recipe-detail.png" />

## Adding a Recipe

Create a recipe by providing a title, meal type, photos, ingredients, and optional notes.

<img width="292.5" height="650" alt="Recipe form" src="docs/readme-screenshots/03-recipe-form.png" />

## Text Recognition

Select an area to extract ingredients from a photo to easily add them later to the shopping list.

<img width="292.5" height="650" alt="Scan ingredients" src="docs/readme-screenshots/04-scan-ingredients.png" /> <img width="292.5" height="650" alt="Recognized ingredients" src="docs/readme-screenshots/05-recognized-ingredients.png" />

## Shopping List

Create shopping list and track ingredients which you already have.

<img width="292.5" height="650" alt="Shopping list" src="docs/readme-screenshots/06-shopping-list.png" />

## Settings

Choose the image quality used when saving recipe photos.

<img width="292.5" height="650" alt="Settings" src="docs/readme-screenshots/07-settings.png" />

---

## Building

Open `PhotoRecipeOrganizerAndroid/` in Android Studio, or from the command line:

```bash
cd PhotoRecipeOrganizerAndroid
./gradlew :app:installDebug   # build and install on a connected device/emulator
./gradlew :app:testDebugUnitTest   # run unit tests
```
