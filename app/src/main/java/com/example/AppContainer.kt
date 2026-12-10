package com.example

import android.content.Context
import com.example.core.datastore.SettingsDataStore
import com.example.core.printing.AndroidPrintManagerAdapter
import com.example.core.printing.BluetoothEscPosAdapter
import com.example.core.printing.InvoicePrintAdapter
import com.example.core.sync.LocalOnlySyncAdapter
import com.example.core.sync.SyncAdapter
import com.example.data.local.SouqiDatabase
import com.example.data.repository.BackupRepositoryImpl
import com.example.data.repository.CashAndReportRepositoryImpl
import com.example.data.repository.CurrencyRepositoryImpl
import com.example.data.repository.InventoryRepositoryImpl
import com.example.data.repository.PartnerRepositoryImpl
import com.example.data.repository.PosRepositoryImpl
import com.example.domain.repository.BackupRepository
import com.example.domain.repository.CashAndReportRepository
import com.example.domain.repository.CurrencyRepository
import com.example.domain.repository.InventoryRepository
import com.example.domain.repository.PartnerRepository
import com.example.domain.repository.PosRepository

class AppContainer(context: Context) {
    val database: SouqiDatabase = SouqiDatabase.create(context)
    val settingsDataStore: SettingsDataStore = SettingsDataStore(context)

    val posRepository: PosRepository = PosRepositoryImpl(database, settingsDataStore)
    val inventoryRepository: InventoryRepository = InventoryRepositoryImpl(database, settingsDataStore)
    val partnerRepository: PartnerRepository = PartnerRepositoryImpl(database, settingsDataStore)
    val cashAndReportRepository: CashAndReportRepository = CashAndReportRepositoryImpl(database, settingsDataStore)
    val currencyRepository: CurrencyRepository = CurrencyRepositoryImpl(database, settingsDataStore)
    val backupRepository: BackupRepository = BackupRepositoryImpl(context, database, settingsDataStore)

    val syncAdapter: SyncAdapter = LocalOnlySyncAdapter()
    val systemPrintAdapter: InvoicePrintAdapter = AndroidPrintManagerAdapter()
    val bluetoothPrintAdapter: InvoicePrintAdapter = BluetoothEscPosAdapter()
}
