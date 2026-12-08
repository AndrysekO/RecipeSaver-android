package com.oa.recipesaver.feature.shoppingtextrecognition

import android.net.Uri
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.oa.recipesaver.data.ocr.OcrTextRecognizer
import com.oa.recipesaver.domain.model.RecognizedTextItem
import com.oa.recipesaver.navigation.Route
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private val INITIAL_SELECTION_RECT = Rect(40f, 40f, 260f, 160f)

data class ShoppingTextRecognitionUiState(
    val photos: List<Uri> = emptyList(),
    val index: Int = 0,
    val imageSize: Size? = null,
    val selectionRect: Rect = INITIAL_SELECTION_RECT,
    val imageFrame: Rect = Rect.Zero,
    val recognizedItems: List<RecognizedTextItem> = emptyList(),
    val isRecognizing: Boolean = false,
    val hasRecognized: Boolean = false,
    val editingItem: RecognizedTextItem? = null,
    val editedText: String = "",
) {
    val currentPhoto: Uri? get() = photos.getOrNull(index)
}

sealed interface ShoppingTextRecognitionNavigationEvent {
    data class Accepted(val items: List<RecognizedTextItem>) : ShoppingTextRecognitionNavigationEvent
}

@HiltViewModel
class ShoppingTextRecognitionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val ocrTextRecognizer: OcrTextRecognizer,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ShoppingTextRecognitionUiState(
            photos = savedStateHandle.toRoute<Route.ShoppingTextRecognition>().photoUris.map(Uri::parse),
        ),
    )
    val uiState: StateFlow<ShoppingTextRecognitionUiState> = _uiState.asStateFlow()

    private val _navigationEvents = Channel<ShoppingTextRecognitionNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

    /** Guards the one-time selection-rect init so later re-measures don't move the user's box. */
    private var hasInitializedSelectionRect = false

    init {
        viewModelScope.launch {
            _uiState.map { it.currentPhoto }.distinctUntilChanged().collectLatest { photo ->
                _uiState.update { it.copy(imageSize = null) }
                val size = photo?.let { ocrTextRecognizer.decodeImageSize(it) }
                _uiState.update { it.copy(imageSize = size) }
            }
        }
    }

    fun onSelectionRectChange(rect: Rect) {
        _uiState.update { it.copy(selectionRect = rect) }
    }

    fun onImageFrameMeasured(frame: Rect) {
        _uiState.update { state ->
            if (hasInitializedSelectionRect) {
                state.copy(imageFrame = frame)
            } else {
                hasInitializedSelectionRect = true
                state.copy(
                    imageFrame = frame,
                    selectionRect = Rect(40f, 40f, 40f + frame.width * 0.5f, 40f + 100f),
                )
            }
        }
    }

    fun onPreviousPhoto() {
        _uiState.update { it.copy(index = (it.index - 1).coerceAtLeast(0)) }
    }

    fun onNextPhoto() {
        _uiState.update { it.copy(index = (it.index + 1).coerceAtMost(it.photos.lastIndex.coerceAtLeast(0))) }
    }

    fun onRecognizeClick() {
        val state = _uiState.value
        val photo = state.currentPhoto
        if (photo == null || state.isRecognizing || state.imageFrame == Rect.Zero) return

        _uiState.update { it.copy(isRecognizing = true) }
        viewModelScope.launch {
            val items = try {
                ocrTextRecognizer.recognizeIngredients(
                    uri = photo,
                    selectionRect = state.selectionRect,
                    imageFrame = state.imageFrame,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
            // isRecognizing is always cleared here, on both success and failure — a stuck
            // spinner from a thrown recognition error would otherwise be a real (if rare)
            // iOS bug this port shouldn't reproduce.
            _uiState.update { it.copy(isRecognizing = false, hasRecognized = true, recognizedItems = items) }
        }
    }

    fun onToggleSelection(item: RecognizedTextItem) {
        _uiState.update { state ->
            state.copy(
                recognizedItems = state.recognizedItems.map {
                    if (it.id == item.id) it.copy(isSelected = !it.isSelected) else it
                },
            )
        }
    }

    fun onEditRequest(item: RecognizedTextItem) {
        _uiState.update { it.copy(editingItem = item, editedText = item.text) }
    }

    fun onEditedTextChange(text: String) {
        _uiState.update { it.copy(editedText = text) }
    }

    fun onEditDismiss() {
        _uiState.update { it.copy(editingItem = null) }
    }

    fun onEditSave() {
        val state = _uiState.value
        val item = state.editingItem ?: return
        val trimmed = state.editedText.trim()
        _uiState.update { current ->
            current.copy(
                editingItem = null,
                recognizedItems = if (trimmed.isEmpty()) {
                    current.recognizedItems
                } else {
                    current.recognizedItems.map { if (it.id == item.id) it.copy(text = trimmed) else it }
                },
            )
        }
    }

    fun onTryAgainClick() {
        _uiState.update { it.copy(hasRecognized = false, recognizedItems = emptyList()) }
    }

    fun onAcceptClick() {
        viewModelScope.launch {
            _navigationEvents.send(ShoppingTextRecognitionNavigationEvent.Accepted(_uiState.value.recognizedItems))
        }
    }
}
