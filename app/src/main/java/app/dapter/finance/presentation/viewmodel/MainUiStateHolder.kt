package app.dapter.finance.presentation.viewmodel

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Thread-safe singleton holder for the active [MainUiState] produced by [MainViewModel].
 * Bridges live financial context (balances, budgets, spending, subscriptions, debts)
 * to [app.dapter.finance.presentation.chat.ChatViewModel] and [app.dapter.finance.core.ai.context.AiContextRepository].
 */
class MainUiStateHolder {
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    fun update(state: MainUiState) {
        _uiState.value = state
    }

    fun current(): MainUiState = _uiState.value
}
