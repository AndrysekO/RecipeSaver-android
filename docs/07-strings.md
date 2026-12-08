# 07 — Strings & Localization

## Ready-to-use resource files

Drop-in files are already generated in this folder:

| File | Locale | Strings |
|---|---|---|
| [`res/values/strings.xml`](res/values/strings.xml) | English (default) | 83 |
| [`res/values-cs/strings.xml`](res/values-cs/strings.xml) | Czech | 83 |

Both are valid XML, grouped by feature with comments, and already **exclude** the dead keys and
the iCloud/in-app-purchase keys (see [`10-out-of-scope.md`](10-out-of-scope.md)). Copy them
straight into `app/src/main/res/`.

The iOS source of truth is `RecipeSaver/Localization/Localizable.xcstrings` (104 keys, of which
83 are live and in scope).

## Locale setup

```kotlin
// build.gradle.kts
android {
    defaultConfig {
        resourceConfigurations += listOf("en", "cs")
    }
}
```

Also add `res/xml/locales_config.xml` and reference it from the manifest with
`android:localeConfig` so users get per-app language selection on Android 13+:

```xml
<locale-config xmlns:android="http://schemas.android.com/apk/res/android">
    <locale android:name="en"/>
    <locale android:name="cs"/>
</locale-config>
```

## Naming convention

iOS uses dotted camelCase keys (`addNewRecipe.coverPhoto`). These are mechanically converted:
**dots → underscores, camelCase → snake_case.**

```
addNewRecipe.coverPhoto   →  add_new_recipe_cover_photo
shoppingList.clearAll     →  shopping_list_clear_all
mealType.mainDish         →  meal_type_main_dish
```

## Format strings

iOS builds three counters via Swift string interpolation, so the `.xcstrings` entries are
auto-extracted with `%lld` placeholders. On Android they become explicit positional
format strings with **`%1$d`** (not `%lld`):

| Android name | English | Czech | Used in |
|---|---|---|---|
| `photo_viewer_counter` | `%1$d / %2$d` | `%1$d / %2$d` | Full-screen photo viewer bottom bar |
| `ocr_photo_counter` | `%1$d of %2$d` | `%1$d z %2$d` | OCR photo paging pill |
| `ocr_selected_counter` | `%1$d/%2$d selected` | `%1$d/%2$d vybráno` | OCR results header |

Note the Czech `of` → `z`. Always pass arguments positionally:
`stringResource(R.string.ocr_photo_counter, index + 1, total)`.

> **Consider plurals.** None of these are pluralized on iOS. Czech has complex plural rules
> (1 / 2–4 / 5+), so if you ever surface a phrase like "3 recipes", use `<plurals>` with
> `one`/`few`/`many`/`other` rather than a bare `%1$d`. The three counters above are
> numeric-only and safe as-is.

---

## Full key mapping

### Tabs
| iOS key | Android name | English | Czech |
|---|---|---|---|
| `tab.title.recipes` | `tab_title_recipes` | Recipes | Recepty |
| `tab.title.shoppingList` | `tab_title_shopping_list` | Shopping List | Nákupní seznam |
| `tab.title.settings` | `tab_title_settings` | Settings | Nastavení |

### Common
| iOS key | Android name | English | Czech |
|---|---|---|---|
| `common.about` | `common_about` | About | O aplikaci |
| `common.accept` | `common_accept` | Accept | Přijmout |
| `common.camera` | `common_camera` | Camera | Fotoaparát |
| `common.cancel` | `common_cancel` | Cancel | Zrušit |
| `common.delete` | `common_delete` | Delete | Smazat |
| `common.done` | `common_done` | Done | Hotovo |
| `common.error` | `common_error` | Error | Chyba |
| `common.ingredients` | `common_ingredients` | Ingredients | Ingredience |
| `common.no` | `common_no` | No | Ne |
| `common.notes` | `common_notes` | Notes | Poznámky |
| `common.ok` | `common_ok` | OK | OK |
| `common.photoGallery` | `common_photo_gallery` | Photo Gallery | Fotogalerie |
| `common.save` | `common_save` | Save | Uložit |
| `common.search` | `common_search` | Search | Hledat |
| `common.text` | `common_text` | Text | Text |
| `common.title` | `common_title` | Title | Název |
| `common.tryAgain` | `common_try_again` | Try Again | Zkusit znovu |
| `common.version` | `common_version` | Version | Verze |
| `common.yes` | `common_yes` | Yes | Ano |

### Meal types
Display names for the `MealType` enum. `meal_type_in_cart` is the **filter-only** pseudo-type.

| iOS key | Android name | English | Czech |
|---|---|---|---|
| `mealType.breakfast` | `meal_type_breakfast` | Breakfast | Snídaně |
| `mealType.mainDish` | `meal_type_main_dish` | Main Dish | Hlavní jídlo |
| `mealType.salad` | `meal_type_salad` | Salad | Salát |
| `mealType.soup` | `meal_type_soup` | Soup | Polévka |
| `mealType.dessert` | `meal_type_dessert` | Dessert | Dezert |
| `mealType.snack` | `meal_type_snack` | Snack | Svačina |
| `mealType.other` | `meal_type_other` | Other | Ostatní |
| `mealType.inCart` | `meal_type_in_cart` | In Cart | V košíku |

### Recipe list
| iOS key | Android name | English | Czech |
|---|---|---|---|
| `recipeList.title.recipes` | `recipe_list_title_recipes` | Recipes | Recepty |
| `recipeList.noRecipesYet` | `recipe_list_no_recipes_yet` | No Recipes Yet | Zatím žádné recepty |
| `recipeList.tapPlusButton` | `recipe_list_tap_plus_button` | Tap the + button to add your first recipe | Klepnutím na tlačítko + přidáte svůj první recept |

### Recipe form
| iOS key | Android name | English | Czech |
|---|---|---|---|
| `addNewRecipe.addRecipe` | `add_new_recipe_add_recipe` | Add Recipe | Přidat recept |
| `addNewRecipe.updateRecipe` | `add_new_recipe_update_recipe` | Update Recipe | Upravit recept |
| `addNewRecipe.mealType` | `add_new_recipe_meal_type` | Meal Type | Typ jídla |
| `addNewRecipe.coverPhoto` | `add_new_recipe_cover_photo` | Cover Photo | Titulní fotka |
| `addNewRecipe.addCoverPhoto` | `add_new_recipe_add_cover_photo` | Add cover photo | Přidat titulní fotku |
| `addNewRecipe.photos` | `add_new_recipe_photos` | Photos | Fotky |
| `addNewRecipe.addPhotos` | `add_new_recipe_add_photos` | Add photos | Přidat fotky |
| `addNewRecipe.textfield.placeholder` | `add_new_recipe_textfield_placeholder` | e.g. Spaghetti Carbonara | např. Špagety carbonara |
| `addNewRecipe.notes.placeholder` | `add_new_recipe_notes_placeholder` | Add your notes here | Sem přidejte poznámky |
| `addNewRecipe.extractIngredients` | `add_new_recipe_extract_ingredients` | Extract ingredients from a photo to easily add them to your shopping cart later. | Rozpoznejte ingredience z fotky a snadno si je později přidejte do nákupního košíku. |
| `addNewRecipe.rescanPhotos` | `add_new_recipe_rescan_photos` | Re-scan Photos | Znovu naskenovat fotky |
| `recipeForm.howItWorks` | `recipe_form_how_it_works` | How It Works? | Jak to funguje? |

### Recipe detail
| iOS key | Android name | English | Czech |
|---|---|---|---|
| `recipeDetail.deleteRecipe` | `recipe_detail_delete_recipe` | Delete Recipe | Smazat recept |
| `recipeDetail.deleteRecipeConfirmation` | `recipe_detail_delete_recipe_confirmation` | Are you sure you want to delete this recipe? This action cannot be undone. | Opravdu chcete tento recept smazat? Tuto akci nelze vrátit zpět. |
| `recipeDetail.missingIngredients` | `recipe_detail_missing_ingredients` | Missing Ingredients | Chybějící ingredience |
| `recipeDetail.needScanIngredients` | `recipe_detail_need_scan_ingredients` | You need to scan ingredients from a recipe first, do you want to do that now? | Nejprve musíte naskenovat ingredience z receptu. Chcete to udělat nyní? |

### Photo source sheet
| iOS key | Android name | English | Czech |
|---|---|---|---|
| `sheet.selectPhotoSource` | `sheet_select_photo_source` | Select a photo source | Vyberte zdroj fotky |

### OCR / text recognition
| iOS key | Android name | English | Czech |
|---|---|---|---|
| `shoppingText.scanIngreadients` | `shopping_text_scan_ingreadients` | Scan Ingredients | Naskenovat ingredience |
| `shoppingText.adjustArea` | `shopping_text_adjust_area` | Adjust the selection area and tap recognize to extract items | Upravte oblast výběru a klepnutím na Rozpoznat extrahujte položky |
| `shoppingText.recognizeText` | `shopping_text_recognize_text` | Recognize Text | Rozpoznat text |
| `shoppingText.recognizing` | `shopping_text_recognizing` | Recognizing... | Rozpoznávání... |
| `shoppingText.recognizedItems` | `shopping_text_recognized_items` | Recognized Items | Rozpoznané položky |
| `shoppingText.noTextFound` | `shopping_text_no_text_found` | No text found | Nebyl nalezen žádný text |
| `shoppingText.adjustingArea` | `shopping_text_adjusting_area` | Try adjusting the selection area | Zkuste upravit oblast výběru |
| `alert.editItem` | `alert_edit_item` | Edit Item | Upravit položku |
| `alert.editMessage` | `alert_edit_message` | Edit the recognized text | Upravte rozpoznaný text |

> ⚠️ **`shoppingText.scanIngreadients` contains a typo** ("Ingreadients") in the *key* only —
> the English and Czech values are correct. The generated Android name preserves it
> (`shopping_text_scan_ingreadients`). Feel free to rename it to
> `shopping_text_scan_ingredients` on Android; just do it in both `strings.xml` files.

### Onboarding
| iOS key | Android name | English | Czech |
|---|---|---|---|
| `onboarding.howItWorks` | `onboarding_how_it_works` | How It Works | Jak to funguje |
| `onboarding.scanIngredients` | `onboarding_scan_ingredients` | Scan ingredients | Naskenovat ingredience |
| `onboarding.adjustArea` | `onboarding_adjust_area` | Adjust the area to fit the ingredients. | Upravte oblast tak, aby obsahovala ingredience. |
| `onboarding.recognizedIngredients` | `onboarding_recognized_ingredients` | Recognized ingredients | Rozpoznané ingredience |
| `onboarding.chooseIngredients` | `onboarding_choose_ingredients` | Choose which ingredients you'll need to buy when making the recipe. | Vyberte, které ingredience budete potřebovat koupit pro přípravu receptu. |
| `onboarding.cartButton` | `onboarding_cart_button` | Cart button | Tlačítko košíku |
| `onboarding.tapCartButton` | `onboarding_tap_cart_button` | After adding your recipe, tap the cart button on details page to add the ingredients to your shopping list. | Po přidání receptu klepněte na tlačítko košíku na stránce detailu a přidejte ingredience do nákupního seznamu. |
| `onboarding.shoppingList` | `onboarding_shopping_list` | Shopping list | Nákupní seznam |
| `onboarding.shoppingListReady` | `onboarding_shopping_list_ready` | Your shopping list is ready! | Váš nákupní seznam je připraven! |

`onboarding.chooseIngredients` is reused as the OCR results subtitle — don't assume it's
onboarding-only.

### Shopping list
| iOS key | Android name | English | Czech |
|---|---|---|---|
| `shoppingList.title` | `shopping_list_title` | Shopping List | Nákupní seznam |
| `shoppingList.clearAll` | `shopping_list_clear_all` | Clear All | Vymazat vše |
| `shoppingList.clearAllConfirmTitle` | `shopping_list_clear_all_confirm_title` | Do you want to clear the shopping list? | Chcete vymazat nákupní seznam? |
| `shoppingList.emptyCart` | `shopping_list_empty_cart` | Your Shopping List is Empty | Váš nákupní seznam je prázdný |
| `shoppingList.addItemsToShoppingList` | `shopping_list_add_items_to_shopping_list` | Open any recipe and tap the cart icon to add its ingredients here. | Otevřete libovolný recept a klepnutím na ikonu košíku sem přidáte jeho ingredience. |

### Settings
| iOS key | Android name | English | Czech |
|---|---|---|---|
| `settings.title` | `settings_title` | Settings | Nastavení |
| `settings.support` | `settings_support` | Support | Podpora |
| `settings.rateApp` | `settings_rate_app` | Rate the App! | Ohodnoťte aplikaci! |
| `settings.imageQuality` | `settings_image_quality` | Image Quality | Kvalita obrázků |
| `settings.imageQuality.regular` | `settings_image_quality_regular` | Regular | Běžná |
| `settings.imageQuality.high` | `settings_image_quality_high` | High | Vysoká |
| `settings.imageQualityDescription` | `settings_image_quality_description` | Choose the resolution used when saving recipe photos. Higher quality uses slightly more storage. | Vyberte rozlišení používané při ukládání fotek receptů. Vyšší kvalita zabírá o něco více místa. |

---

## Excluded keys (do not port)

### iCloud sync
`settings.cloudStorage`, `settings.manageiCloud`

### In-app purchases
`recipeList.unlockFullAccess`, `recipeList.limitReached`, `settings.unlockFullAccess`,
`settings.premiumDescription`, `settings.restorePurchases`, `settings.purchasesUnavailable`,
`common.error.notPurchased`

### Dead in iOS (unreferenced)
`desert` (typo duplicate of `mealType.dessert`), `randomRecipe.title`, `randomRecipe.random`,
`tab.title.random`, `recipeList.add`, `recipeList.clearFilter`, `recipeList.filterByMealType`,
`recipeList.popup.message`, `recipeDetail.addToCart`, `recipeDetail.added`,
`addNewRecipe.generateIngredients`, `%lld`

---

## New strings the Android port will need

Not in the iOS catalogue — Android-specific. Add these yourself:

| Suggested name | Purpose |
|---|---|
| `permission_camera_rationale` | Explaining why the camera is needed. iOS covers this with `NSCameraUsageDescription`: *"Allows you to take photos of your recipes and add them to your collection."* — reuse that copy. |
| `permission_camera_denied` | Guidance when the permission was permanently denied |
| `error_generic` | Fallback error message (iOS relies on `localizedDescription`) |
| `cd_*` (several) | `contentDescription` strings for icon-only buttons — see [`06-design-system.md`](06-design-system.md) §Accessibility |

## Translation notes

- The Czech translations are **complete and human-reviewed** — carry them over verbatim rather
  than re-translating.
- Czech strings run noticeably longer than English (e.g. `settings_image_quality_description`
  is ~15% longer). Test layouts in Czech, especially the meal-type chip row, the segmented
  control in Settings, and dialog buttons.
- `mealType` labels appear in capsule chips with limited width — "Hlavní jídlo" is the longest
  and drives the wrap behaviour. `FlowRow` handles it, but verify at large font scales.
- Czech uses `z` for "of" in the OCR counter. Never concatenate counter strings manually.
