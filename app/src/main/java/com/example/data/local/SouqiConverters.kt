package com.example.data.local

import androidx.room.TypeConverter
import com.example.core.sync.SyncState
import com.example.data.local.entities.CashMovementType
import com.example.data.local.entities.CashShiftStatus
import com.example.data.local.entities.CustomerTransactionType
import com.example.data.local.entities.InvoiceStatus
import com.example.data.local.entities.PaymentMethod
import com.example.data.local.entities.StockMovementType
import com.example.data.local.entities.SupplierTransactionType

class SouqiConverters {
    @TypeConverter fun fromStockMovementType(value: StockMovementType): String = value.name
    @TypeConverter fun toStockMovementType(value: String): StockMovementType = StockMovementType.valueOf(value)

    @TypeConverter fun fromCustomerTxType(value: CustomerTransactionType): String = value.name
    @TypeConverter fun toCustomerTxType(value: String): CustomerTransactionType = CustomerTransactionType.valueOf(value)

    @TypeConverter fun fromSupplierTxType(value: SupplierTransactionType): String = value.name
    @TypeConverter fun toSupplierTxType(value: String): SupplierTransactionType = SupplierTransactionType.valueOf(value)

    @TypeConverter fun fromPaymentMethod(value: PaymentMethod): String = value.name
    @TypeConverter fun toPaymentMethod(value: String): PaymentMethod = PaymentMethod.valueOf(value)

    @TypeConverter fun fromInvoiceStatus(value: InvoiceStatus): String = value.name
    @TypeConverter fun toInvoiceStatus(value: String): InvoiceStatus = InvoiceStatus.valueOf(value)

    @TypeConverter fun fromCashShiftStatus(value: CashShiftStatus): String = value.name
    @TypeConverter fun toCashShiftStatus(value: String): CashShiftStatus = CashShiftStatus.valueOf(value)

    @TypeConverter fun fromCashMovementType(value: CashMovementType): String = value.name
    @TypeConverter fun toCashMovementType(value: String): CashMovementType = CashMovementType.valueOf(value)

    @TypeConverter fun fromSyncState(value: SyncState): String = value.name
    @TypeConverter fun toSyncState(value: String): SyncState = SyncState.valueOf(value)
}
