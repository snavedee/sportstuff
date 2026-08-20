package com.matchpredict.pro

import androidx.compose.runtime.Immutable

@Immutable
data class PredictionUiState(
    val predictions: Map<String, List<MatchPrediction>> = emptyMap(),
    val isLoading: Boolean = false,
    val error: String? = null
)