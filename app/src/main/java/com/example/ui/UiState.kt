package com.example.ui

import com.example.data.api.ApiMatchOdds

data class SportCategory(
    val key: String,
    val title: String,
    val iconRes: String // Custom icon description
)

sealed interface OddsUiState {
    object Loading : OddsUiState
    data class Success(val matches: List<ApiMatchOdds>) : OddsUiState
    data class Error(val message: String) : OddsUiState
}

sealed interface AiAnalysisUiState {
    object Idle : AiAnalysisUiState
    object Loading : AiAnalysisUiState
    data class Success(val report: String) : AiAnalysisUiState
    data class Error(val message: String) : AiAnalysisUiState
}
