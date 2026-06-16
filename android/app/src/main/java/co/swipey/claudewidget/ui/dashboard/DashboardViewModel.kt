package co.swipey.claudewidget.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.swipey.claudewidget.data.UsageRepository
import co.swipey.claudewidget.data.models.UsagePeriod
import co.swipey.claudewidget.data.models.UsageResult
import co.swipey.claudewidget.data.models.UsageSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class DashboardViewModel(private val usageRepository: UsageRepository) : ViewModel() {

    private val _state = MutableStateFlow<DashboardState>(DashboardState.Loading)
    val state: StateFlow<DashboardState> = _state

    private val _period = MutableStateFlow(UsagePeriod.TODAY)
    val period: StateFlow<UsagePeriod> = _period

    init { load() }

    fun selectPeriod(period: UsagePeriod) {
        _period.value = period
        load()
    }

    fun refresh() = load()

    private fun load() {
        viewModelScope.launch {
            _state.value = DashboardState.Loading
            _state.value = when (val result = usageRepository.getUsage(_period.value)) {
                is UsageResult.Success -> DashboardState.Success(result.summary)
                is UsageResult.Error -> DashboardState.Error(
                    result.message,
                    isScope = result.type == UsageResult.ErrorType.INSUFFICIENT_SCOPE
                )
                is UsageResult.Loading -> DashboardState.Loading
            }
        }
    }
}

sealed class DashboardState {
    object Loading : DashboardState()
    data class Success(val summary: UsageSummary) : DashboardState()
    data class Error(val message: String, val isScope: Boolean = false) : DashboardState()
}
