package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.datastore.SettingsDataStore
import com.example.core.datastore.StoreSettings
import com.example.domain.model.DashboardSummary
import com.example.domain.repository.CashAndReportRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

enum class ChartPeriod(val labelAr: String) {
    DAILY("يومي"),
    WEEKLY("أسبوعي"),
    MONTHLY("شهري")
}

class DashboardViewModel(
    private val cashAndReportRepository: CashAndReportRepository,
    settingsDataStore: SettingsDataStore
) : ViewModel() {

    val settings: StateFlow<StoreSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StoreSettings())

    @OptIn(ExperimentalCoroutinesApi::class)
    val summary: StateFlow<DashboardSummary> = settings
        .flatMapLatest { s ->
            cashAndReportRepository.observeDashboardSummary(s.expiryAlertDays)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSummary())

    private val _selectedChartPeriod = MutableStateFlow(ChartPeriod.DAILY)
    val selectedChartPeriod: StateFlow<ChartPeriod> = _selectedChartPeriod.asStateFlow()

    fun selectChartPeriod(period: ChartPeriod) {
        _selectedChartPeriod.value = period
    }
}
