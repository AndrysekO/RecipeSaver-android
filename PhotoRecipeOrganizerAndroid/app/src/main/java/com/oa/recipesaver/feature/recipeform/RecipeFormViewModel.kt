package com.oa.recipesaver.feature.recipeform

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oa.recipesaver.data.photo.ImageProcessor
import com.oa.recipesaver.domain.photo.PhotoStore
import com.oa.recipesaver.domain.model.MealType
import com.oa.recipesaver.domain.model.NewIngredient
import com.oa.recipesaver.domain.model.PhotoSlot
import com.oa.recipesaver.domain.model.PhotoSource
import com.oa.recipesaver.domain.model.RecognizedTextItem
import com.oa.recipesaver.domain.repository.RecipeRepository
import com.oa.recipesaver.domain.repository.SettingsRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.awaitAll
import java.io.File

const val MAX_RECIPE_PHOTOS = 6

enum class RecipeFormMode { ADD, EDIT }

data class RecipeFormUiState(
    val mode: RecipeFormMode,
    val title: String = "",
    val selectedMealType: MealType? = null,
    val notes: String = "",
    val coverPhoto: PhotoSlot? = null,
    val recipePhotos: List<PhotoSlot> = emptyList(),
    val ingredients: List<RecognizedTextItem> = emptyList(),
    /**
     * Where photos come from for this form. Null until the user picks, which is what makes the
     * photo cards open the source sheet first (§S2); once set, taps go straight to that source.
     */
    val photoSource: PhotoSource? = null,
    val isProcessing: Boolean = false,
    val titleError: Boolean = false,
    val photosError: Boolean = false,
) {
    /** Picker capacity, so the user can never exceed [MAX_RECIPE_PHOTOS]. */
    val remainingPhotoCapacity: Int get() = MAX_RECIPE_PHOTOS - recipePhotos.size
}

sealed interface RecipeFormNavigationEvent {
    /** ADD pops to the list root; EDIT pops once, back to the detail screen (§B11). */
    data object SubmitSuccess : RecipeFormNavigationEvent
}

/**
 * Shared state and behaviour for the add and edit forms.
 *
 * Mirrors the iOS `RecipeFormViewModel` base class: everything except the primary-button action
 * lives here, and [AddNewRecipeViewModel] / [EditRecipeViewModel] supply only [persist].
 *
 * (Note this is a deliberate departure from `03-architecture.md`, which suggests collapsing the
 * hierarchy into one ViewModel with a mode flag.)
 */
abstract class RecipeFormViewModel(
    protected val recipeRepository: RecipeRepository,
    private val photoStore: PhotoStore,
    private val settingsRepository: SettingsRepository,
    mode: RecipeFormMode,
    photoSource: PhotoSource? = null,
) : ViewModel() {

    protected val _uiState = MutableStateFlow(RecipeFormUiState(mode = mode, photoSource = photoSource))
    val uiState: StateFlow<RecipeFormUiState> = _uiState.asStateFlow()

    private val _navigationEvents = Channel<RecipeFormNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

    private val validator = RecipeFormValidator()

    /** Writes the form to storage. The only thing the two modes actually differ in. */
    protected abstract suspend fun persist(
        state: RecipeFormUiState,
        coverPhotoFile: File?,
        recipePhotoFiles: List<File>,
        ingredients: List<NewIngredient>,
    )

    fun onTitleChange(value: String) {
        _uiState.update { it.copy(title = value).revalidatingIfAlreadyInError() }
    }

    /** Remembers the chosen source so later photo-card taps skip the sheet (§S2). */
    fun onPhotoSourceSelected(source: PhotoSource) {
        _uiState.update { it.copy(photoSource = source) }
    }

    fun onMealTypeSelect(mealType: MealType) {
        _uiState.update { it.copy(selectedMealType = mealType) }
    }

    fun onNotesChange(value: String) {
        _uiState.update { it.copy(notes = value) }
    }

    fun onCoverPhotoSelected(uri: Uri) {
        // Selecting a cover always replaces any existing one.
        _uiState.update { it.copy(coverPhoto = PhotoSlot.New(uri)) }
    }

    /**
     * Clears the cover photo.
     *
     * Android-only: iOS's cover card can only be *replaced*, never emptied. The cover is
     * optional and never validated (§B1), so an empty one is a legitimate state — the recipe
     * list and detail already fall back to the placeholder image.
     */
    fun onCoverPhotoRemoved() {
        _uiState.update { it.copy(coverPhoto = null) }
    }

    fun onRecipePhotosSelected(uris: List<Uri>) {
        _uiState.update { state ->
            val added = uris.take(state.remainingPhotoCapacity).map(PhotoSlot::New)
            state.copy(recipePhotos = state.recipePhotos + added).revalidatingIfAlreadyInError()
        }
    }

    fun onRecipePhotoRemoved(slot: PhotoSlot) {
        _uiState.update { it.copy(recipePhotos = it.recipePhotos - slot).revalidatingIfAlreadyInError() }
    }

    /**
     * Reverses the whole list — despite the name and the `repeat` icon, this is not a two-item
     * swap. With `[A, B, C]` the result is `[C, B, A]` (§B4).
     */
    fun onRecipePhotosSwapClick() {
        _uiState.update { it.copy(recipePhotos = it.recipePhotos.reversed()) }
    }

    /** Result of the OCR screen. Held in memory only; persisted when the form is submitted. */
    fun onIngredientsRecognized(items: List<RecognizedTextItem>) {
        _uiState.update { it.copy(ingredients = items) }
    }

    fun onSubmitClick() {
        // Re-entrancy guard: photo processing takes long enough to double-tap into two recipes.
        if (_uiState.value.isProcessing) return

        val validated = validator.validate(
            title = _uiState.value.title,
            recipePhotos = _uiState.value.recipePhotos,
        )
        _uiState.update {
            it.copy(titleError = validated.titleError, photosError = validated.photosError)
        }
        if (!validated.isValid) return

        _uiState.update { it.copy(isProcessing = true) }
        viewModelScope.launch {
            try {
                val state = _uiState.value
                // Read at save time, not when the form opened, so a change made in Settings
                // mid-edit still applies (§B13).
                val recipePhotoMaxPixelSize = settingsRepository.getImageQuality().maxPixelSize

                val coverFile = state.coverPhoto?.resolveFile(ImageProcessor.COVER_PHOTO_MAX_PIXEL_SIZE)
                val photoFiles = coroutineScope {
                    state.recipePhotos
                        .map { slot -> async { slot.resolveFile(recipePhotoMaxPixelSize) } }
                        // awaitAll preserves list order, so `position` stays the picked order
                        // rather than whichever encode finished first (§B4).
                        .awaitAll()
                        .filterNotNull()
                }
                persist(
                    state = state,
                    coverPhotoFile = coverFile,
                    recipePhotoFiles = photoFiles,
                    ingredients = state.ingredients.map {
                        NewIngredient(text = it.text, appearsInShoppingList = it.isSelected)
                    },
                )
                _navigationEvents.send(RecipeFormNavigationEvent.SubmitSuccess)
            } finally {
                // Cleared on failure too, so a thrown error can't leave the button stuck.
                _uiState.update { it.copy(isProcessing = false) }
            }
        }
    }

    /**
     * [PhotoSlot.Existing] photos are already in internal storage and are reused byte-identical;
     * only [PhotoSlot.New] ones are copied in.
     */
    private suspend fun PhotoSlot.resolveFile(maxPixelSize: Int): File? = when (this) {
        is PhotoSlot.Existing -> file
        is PhotoSlot.New -> photoStore.savePhoto(uri, maxPixelSize)
    }

    /**
     * Errors clear as the user fixes them, but never appear while they are still filling the form
     * in — a flag is only recomputed once it is already `true` (§B1).
     */
    private fun RecipeFormUiState.revalidatingIfAlreadyInError(): RecipeFormUiState {
        if (!titleError && !photosError) return this
        val validated = validator.validate(title = title, recipePhotos = recipePhotos)
        return copy(
            titleError = titleError && validated.titleError,
            photosError = photosError && validated.photosError,
        )
    }
}
