package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.AppContainer

class SouqiViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(DashboardViewModel::class.java) ->
                DashboardViewModel(container.cashAndReportRepository, container.settingsDataStore) as T
            modelClass.isAssignableFrom(PosViewModel::class.java) ->
                PosViewModel(
                    posRepository = container.posRepository,
                    inventoryRepository = container.inventoryRepository,
                    partnerRepository = container.partnerRepository,
                    currencyRepository = container.currencyRepository,
                    settingsDataStore = container.settingsDataStore
                ) as T
            modelClass.isAssignableFrom(InventoryViewModel::class.java) ->
                InventoryViewModel(container.inventoryRepository) as T
            modelClass.isAssignableFrom(PartnersViewModel::class.java) ->
                PartnersViewModel(container.partnerRepository, container.inventoryRepository, container.currencyRepository) as T
            modelClass.isAssignableFrom(CashReportViewModel::class.java) ->
                CashReportViewModel(container.cashAndReportRepository, container.posRepository, container.currencyRepository) as T
            modelClass.isAssignableFrom(SettingsBackupViewModel::class.java) ->
                SettingsBackupViewModel(
                    settingsDataStore = container.settingsDataStore,
                    currencyRepository = container.currencyRepository,
                    backupRepository = container.backupRepository,
                    syncAdapter = container.syncAdapter,
                    catalogDao = container.database.catalogDao()
                ) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
