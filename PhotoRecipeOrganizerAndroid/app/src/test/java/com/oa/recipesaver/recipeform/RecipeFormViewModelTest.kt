package com.oa.recipesaver.recipeform

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import com.oa.recipesaver.data.photo.ImageProcessor
import com.oa.recipesaver.domain.model.ImageQuality
import com.oa.recipesaver.domain.model.MealType
import com.oa.recipesaver.domain.model.PhotoSlot
import com.oa.recipesaver.domain.model.RecognizedTextItem
import com.oa.recipesaver.fakes.FakePhotoStore
import com.oa.recipesaver.fakes.FakeRecipeRepository
import com.oa.recipesaver.fakes.FakeSettingsRepository
import com.oa.recipesaver.fakes.MainDispatcherRule
import com.oa.recipesaver.feature.recipeform.AddNewRecipeViewModel
import com.oa.recipesaver.feature.recipeform.MAX_RECIPE_PHOTOS
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Recipe form behaviour: `09-behavior-contracts.md` §B3 (meal types), §B4 (photo rules),
 * §B10 (submit re-entrancy) and §B13 (quality read at save time).
 *
 * Robolectric supplies the real `Uri` and `Bundle` that type-safe route parsing needs; SDK is
 * pinned because Robolectric does not yet ship a sandbox for this project's targetSdk.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RecipeFormViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val recipes = FakeRecipeRepository()
    private val photos = FakePhotoStore()
    private val settings = FakeSettingsRepository()

    private fun viewModel() = AddNewRecipeViewModel(
        savedStateHandle = SavedStateHandle(),
        recipeRepository = recipes,
        photoStore = photos,
        settingsRepository = settings,
    )

    private fun uri(name: String): Uri = Uri.parse("content://media/$name")

    private fun readyToSubmit(vm: AddNewRecipeViewModel, title: String = "Carbonara") {
        vm.onTitleChange(title)
        vm.onRecipePhotosSelected(listOf(uri("page1")))
    }

    // --- B3: meal types ---

    @Test
    fun `no meal type selected persists OTHER`() = runTest {
        val vm = viewModel()
        readyToSubmit(vm)
        assertNull("nothing selected up front", vm.uiState.value.selectedMealType)

        vm.onSubmitClick()
        advanceUntilIdle()

        assertEquals(MealType.OTHER, recipes.recipes.single().mealType)
    }

    @Test
    fun `the selected meal type is persisted`() = runTest {
        val vm = viewModel()
        readyToSubmit(vm)
        vm.onMealTypeSelect(MealType.SOUP)

        vm.onSubmitClick()
        advanceUntilIdle()

        assertEquals(MealType.SOUP, recipes.recipes.single().mealType)
    }

    @Test
    fun `selecting another meal type replaces the previous one`() {
        val vm = viewModel()
        vm.onMealTypeSelect(MealType.SALAD)
        vm.onMealTypeSelect(MealType.DESSERT)
        assertEquals(MealType.DESSERT, vm.uiState.value.selectedMealType)
    }

    // --- B4: photo rules ---

    @Test
    fun `swap reverses the whole list, it is not a two-item swap`() {
        val vm = viewModel()
        vm.onRecipePhotosSelected(listOf(uri("a"), uri("b"), uri("c")))

        vm.onRecipePhotosSwapClick()

        val order = vm.uiState.value.recipePhotos.map { (it as PhotoSlot.New).uri.lastPathSegment }
        assertEquals(listOf("c", "b", "a"), order)
    }

    @Test
    fun `removing a photo takes out exactly that entry and keeps the rest in order`() {
        val vm = viewModel()
        vm.onRecipePhotosSelected(listOf(uri("a"), uri("b"), uri("c")))
        val middle = vm.uiState.value.recipePhotos[1]

        vm.onRecipePhotoRemoved(middle)

        val order = vm.uiState.value.recipePhotos.map { (it as PhotoSlot.New).uri.lastPathSegment }
        assertEquals(listOf("a", "c"), order)
    }

    @Test
    fun `no more than six recipe photos are accepted`() {
        val vm = viewModel()
        vm.onRecipePhotosSelected((1..10).map { uri("p$it") })

        assertEquals(MAX_RECIPE_PHOTOS, vm.uiState.value.recipePhotos.size)
    }

    @Test
    fun `remaining capacity shrinks as photos are added and recovers on removal`() {
        val vm = viewModel()
        assertEquals(MAX_RECIPE_PHOTOS, vm.uiState.value.remainingPhotoCapacity)

        vm.onRecipePhotosSelected(listOf(uri("a"), uri("b")))
        assertEquals(MAX_RECIPE_PHOTOS - 2, vm.uiState.value.remainingPhotoCapacity)

        vm.onRecipePhotoRemoved(vm.uiState.value.recipePhotos.first())
        assertEquals(MAX_RECIPE_PHOTOS - 1, vm.uiState.value.remainingPhotoCapacity)
    }

    @Test
    fun `a later selection tops up to the cap rather than overflowing it`() {
        val vm = viewModel()
        vm.onRecipePhotosSelected(listOf(uri("a"), uri("b"), uri("c"), uri("d")))
        vm.onRecipePhotosSelected(listOf(uri("e"), uri("f"), uri("g")))

        assertEquals(MAX_RECIPE_PHOTOS, vm.uiState.value.recipePhotos.size)
    }

    @Test
    fun `selecting a cover replaces any existing one`() {
        val vm = viewModel()
        vm.onCoverPhotoSelected(uri("first"))
        vm.onCoverPhotoSelected(uri("second"))

        val cover = vm.uiState.value.coverPhoto as PhotoSlot.New
        assertEquals("second", cover.uri.lastPathSegment)
    }

    // --- B13: caps read at save time ---

    @Test
    fun `the cover is capped at 512 while recipe photos follow the quality setting`() = runTest {
        settings.setImageQuality(ImageQuality.HIGH)
        val vm = viewModel()
        readyToSubmit(vm)
        vm.onCoverPhotoSelected(uri("cover"))

        vm.onSubmitClick()
        advanceUntilIdle()

        val coverRequest = photos.requests.single { it.uri.lastPathSegment == "cover" }
        val pageRequest = photos.requests.single { it.uri.lastPathSegment == "page1" }
        assertEquals(ImageProcessor.COVER_PHOTO_MAX_PIXEL_SIZE, coverRequest.maxPixelSize)
        assertEquals(ImageQuality.HIGH.maxPixelSize, pageRequest.maxPixelSize)
    }

    @Test
    fun `a quality change made before submitting is the one that applies`() = runTest {
        val vm = viewModel()
        readyToSubmit(vm)
        // Changed after the form was opened — §B13 says read it at save time.
        settings.setImageQuality(ImageQuality.HIGH)

        vm.onSubmitClick()
        advanceUntilIdle()

        assertEquals(
            ImageQuality.HIGH.maxPixelSize,
            photos.requests.single { it.uri.lastPathSegment == "page1" }.maxPixelSize,
        )
    }

    // --- B10: submit re-entrancy ---

    @Test
    fun `a second submit while the first is still processing is ignored`() = runTest {
        val gate = CompletableDeferred<Unit>()
        photos.gate = gate
        val vm = viewModel()
        readyToSubmit(vm)

        vm.onSubmitClick()
        advanceUntilIdle()
        assertTrue("first submit should be in flight", vm.uiState.value.isProcessing)

        vm.onSubmitClick() // double-tap
        advanceUntilIdle()

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals("only one recipe may be created", 1, recipes.recipes.size)
        assertFalse(vm.uiState.value.isProcessing)
    }

    @Test
    fun `isProcessing is cleared once the save finishes`() = runTest {
        val vm = viewModel()
        readyToSubmit(vm)

        vm.onSubmitClick()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isProcessing)
        assertEquals(1, recipes.recipes.size)
    }

    @Test
    fun `an invalid form never reaches the photo store`() = runTest {
        val vm = viewModel()
        vm.onTitleChange("   ") // whitespace-only, and no photos

        vm.onSubmitClick()
        advanceUntilIdle()

        assertTrue(recipes.recipes.isEmpty())
        assertTrue("no photo work for an invalid form", photos.requests.isEmpty())
        assertFalse(vm.uiState.value.isProcessing)
    }

    // --- B9: notes ---

    @Test
    fun `blank notes are persisted as null, never an empty string`() = runTest {
        val vm = viewModel()
        readyToSubmit(vm)
        vm.onNotesChange("   ")

        vm.onSubmitClick()
        advanceUntilIdle()

        assertNull(recipes.recipes.single().notes)
    }

    @Test
    fun `notes and title are trimmed on save`() = runTest {
        val vm = viewModel()
        vm.onTitleChange("  Carbonara  ")
        vm.onRecipePhotosSelected(listOf(uri("page1")))
        vm.onNotesChange("  Serve hot  ")

        vm.onSubmitClick()
        advanceUntilIdle()

        val saved = recipes.recipes.single()
        assertEquals("Carbonara", saved.title)
        assertEquals("Serve hot", saved.notes)
    }

    // --- B7: every recognized item is saved, checked or not ---

    @Test
    fun `unchecked ingredients are still saved, just excluded from the shopping list`() = runTest {
        val vm = viewModel()
        readyToSubmit(vm)
        vm.onIngredientsRecognized(
            listOf(
                RecognizedTextItem(text = "flour", isSelected = true),
                RecognizedTextItem(text = "salt", isSelected = false),
            ),
        )

        vm.onSubmitClick()
        advanceUntilIdle()

        val saved = recipes.recipes.single().ingredients
        assertEquals(listOf("flour", "salt"), saved.map { it.text })
        assertEquals(listOf(true, false), saved.map { it.appearsInShoppingList })
    }
}
