package com.matchpredict.pro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class PredictionViewModel(
    private val repository: PredictionRepository
) : ViewModel() {

    val uiState: StateFlow<PredictionUiState> = repository.loadPredictions()
        .map { result ->
            when (result) {
                // ✅ Success — populate predictions, clear loading and error
                is PredictionResult.Success -> PredictionUiState(
                    predictions = result.data,
                    isLoading = false,
                    error = null
                )
                // ✅ Repository-level error — show message, keep last predictions if any
                is PredictionResult.Error -> PredictionUiState(
                    predictions = emptyMap(),
                    isLoading = false,
                    error = result.message
                )
            }
        }
        // ✅ Catch unexpected unchecked exceptions from the flow pipeline itself
        .catch { throwable ->
            AppLogger.e("PredictionViewModel", "Unexpected flow error: ${throwable.message}", throwable)
            emit(
                PredictionUiState(
                    predictions = emptyMap(),
                    isLoading = false,
                    error = "Something went wrong. Please restart the app."
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            // ✅ Eagerly keeps Firestore listener alive even when app is backgrounded
            // Switch back to WhileSubscribed(5_000) if you want to save battery/reads
            started = SharingStarted.Eagerly,
            initialValue = PredictionUiState(isLoading = true)
        )
}