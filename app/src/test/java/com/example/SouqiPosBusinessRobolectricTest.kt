package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.SettingsDataStore
import com.example.core.sync.newUuid
import com.example.data.local.SouqiDatabase
import com.example.data.local.entities.CashMovementType
import com.example.data.local.entities.CustomerEntity
import com.example.data.local.entities.PaymentMethod
import com.example.data.local.entities.ProductBatchEntity
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.ProductUnitConversionEntity
import com.example.data.local.entities.SupplierEntity
import com.example.data.repository.BackupRepositoryImpl
import com.example.data.repository.CashAndReportRepositoryImpl
import com.example.data.repository.CurrencyRepositoryImpl
import com.example.data.repository.InventoryRepositoryImpl
import com.example.data.repository.PartnerRepositoryImpl
import com.example.data.repository.PosRepositoryImpl
import com.example.domain.model.CartItemDraft
import com.example.domain.model.PurchaseCheckoutRequest
import com.example.domain.model.PurchaseItemDraft
import com.example.domain.model.SaleCheckoutRequest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SouqiPosBusinessRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: SouqiDatabase
    private lateinit var settings: SettingsDataStore
    private lateinit var inventoryRepo: InventoryRepositoryImpl
    private lateinit var posRepo: PosRepositoryImpl
    private lateinit var partnerRepo: PartnerRepositoryImpl
    private lateinit var cashReportRepo: CashAndReportRepositoryImpl
    private lateinit var currencyRepo: CurrencyRepositoryImpl
    private lateinit var backupRepo: BackupRepositoryImpl

    @Before
    fun setup() {
        runBlocking {
            context = ApplicationProvider.getApplicationContext()
            db = Room.inMemoryDatabaseBuilder(context, SouqiDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            settings = SettingsDataStore(context)
            inventoryRepo = InventoryRepositoryImpl(db, settings)
            posRepo = PosRepositoryImpl(db, settings)
            partnerRepo = PartnerRepositoryImpl(db, settings)
            cashReportRepo = CashAndReportRepositoryImpl(db, settings)
            currencyRepo = CurrencyRepositoryImpl(db, settings)
            backupRepo = BackupRepositoryImpl(context, db, settings)

            inventoryRepo.ensureMasterDefaults()
            cashReportRepo.openShift(1000.0, "وردية الاختبار")
        }
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `unit conversion sale deducts correct base stock and calculates change`() = runBlocking {
        val product = ProductEntity(
            id = "p-milk",
            name = "حليب",
            barcode = "111222",
            baseUnitId = "unit-piece",
            purchasePrice = 100.0,
            salePrice = 150.0,
            currentStock = 30.0
        )
        val cartonConv = ProductUnitConversionEntity(
            id = "conv-milk",
            productId = "p-milk",
            unitId = "unit-carton",
            unitName = "كرتونة",
            barcode = "11122299",
            factorToBase = 12.0,
            salePrice = 1600.0,
            purchasePrice = 1200.0
        )
        inventoryRepo.saveProduct(product, listOf(cartonConv)).getOrThrow()

        val result = posRepo.completeSale(
            SaleCheckoutRequest(
                invoiceId = "inv-unit-1",
                items = listOf(
                    CartItemDraft(
                        lineId = newUuid(),
                        product = product,
                        unitId = "unit-carton",
                        unitName = "كرتونة",
                        conversionFactor = 12.0,
                        quantity = 2.0,
                        unitPrice = 1600.0
                    )
                ),
                customerId = null,
                currencyCode = "SYP",
                exchangeRateToBase = 1.0,
                invoiceDiscount = 200.0,
                cashTendered = 3500.0,
                paymentMethod = PaymentMethod.CASH
            )
        ).getOrThrow()

        // 30 base pieces - (2 * 12) = 6 remaining base pieces
        val updatedProduct = db.inventoryDao().getProductById("p-milk")!!
        assertEquals(6.0, updatedProduct.currentStock, 0.001)
        // Subtotal 3200 - 200 discount = 3000; tendered 3500 -> change 500
        assertEquals(3000.0, result.invoice.totalAmount, 0.001)
        assertEquals(500.0, result.invoice.changeReturned, 0.001)
        assertEquals(0.0, result.invoice.remainingDebt, 0.001)
    }

    @Test
    fun `reprocessing same invoice id prevents duplicate stock deduction`() = runBlocking {
        val product = ProductEntity(
            id = "p-oil",
            name = "زيت",
            baseUnitId = "unit-piece",
            purchasePrice = 50.0,
            salePrice = 80.0,
            currentStock = 20.0
        )
        inventoryRepo.saveProduct(product, emptyList()).getOrThrow()

        val req = SaleCheckoutRequest(
            invoiceId = "inv-idempotent-1",
            items = listOf(
                CartItemDraft(newUuid(), product, "unit-piece", "قطعة", 1.0, 5.0, 80.0)
            ),
            customerId = null,
            currencyCode = "SYP",
            exchangeRateToBase = 1.0,
            invoiceDiscount = 0.0,
            cashTendered = 400.0,
            paymentMethod = PaymentMethod.CASH
        )
        posRepo.completeSale(req).getOrThrow()
        // Re-submit same invoiceId
        posRepo.completeSale(req).getOrThrow()

        val updated = db.inventoryDao().getProductById("p-oil")!!
        assertEquals(15.0, updated.currentStock, 0.001)
    }

    @Test
    fun `fefo deducts earliest expiry batch first and records actual cogs at sale time`() = runBlocking {
        val now = System.currentTimeMillis()
        val product = ProductEntity(
            id = "p-yogurt",
            name = "لبن",
            baseUnitId = "unit-piece",
            purchasePrice = 999.0, // Current price shouldn't override batch cost
            salePrice = 100.0,
            currentStock = 0.0,
            trackExpiry = true
        )
        inventoryRepo.saveProduct(product, emptyList()).getOrThrow()

        // Batch 1 expires sooner (5 days) with cost 40
        inventoryRepo.addBatch(
            ProductBatchEntity("b-soon", "p-yogurt", "B1", null, now + 5 * 86_400_000L, 5.0, 5.0, 40.0)
        ).getOrThrow()
        // Batch 2 expires later (30 days) with cost 60
        inventoryRepo.addBatch(
            ProductBatchEntity("b-later", "p-yogurt", "B2", null, now + 30 * 86_400_000L, 10.0, 10.0, 60.0)
        ).getOrThrow()

        // Sell 7 pieces -> 5 from B1 (cost 200) + 2 from B2 (cost 120) = COGS 320
        val res = posRepo.completeSale(
            SaleCheckoutRequest(
                invoiceId = "inv-fefo",
                items = listOf(CartItemDraft(newUuid(), product, "unit-piece", "قطعة", 1.0, 7.0, 100.0)),
                customerId = null,
                currencyCode = "SYP",
                exchangeRateToBase = 1.0,
                invoiceDiscount = 0.0,
                cashTendered = 700.0,
                paymentMethod = PaymentMethod.CASH
            )
        ).getOrThrow()

        assertEquals(320.0, res.invoice.totalCostOfGoodsSold, 0.001)
        assertEquals(0.0, db.inventoryDao().getBatchById("b-soon")!!.remainingQuantity, 0.001)
        assertEquals(8.0, db.inventoryDao().getBatchById("b-later")!!.remainingQuantity, 0.001)
    }

    @Test
    fun `partial payment and credit sale separate drawer cash from customer debt`() = runBlocking {
        val cust = CustomerEntity(id = "c-1", name = "خالد")
        partnerRepo.saveCustomer(cust).getOrThrow()

        val product = ProductEntity(
            id = "p-rice",
            name = "أرز",
            baseUnitId = "unit-kg",
            purchasePrice = 100.0,
            salePrice = 200.0,
            currentStock = 50.0
        )
        inventoryRepo.saveProduct(product, emptyList()).getOrThrow()

        // Partial sale: total 1000, paid 400 -> debt 600, drawer cash +400 (from opening 1000 -> 1400)
        posRepo.completeSale(
            SaleCheckoutRequest(
                invoiceId = "inv-partial",
                items = listOf(CartItemDraft(newUuid(), product, "unit-kg", "كغ", 1.0, 5.0, 200.0)),
                customerId = "c-1",
                currencyCode = "SYP",
                exchangeRateToBase = 1.0,
                invoiceDiscount = 0.0,
                cashTendered = 400.0,
                paymentMethod = PaymentMethod.PARTIAL
            )
        ).getOrThrow()

        // Pure credit sale: total 600, paid 0 -> debt +600 (total debt 1200), drawer unchanged at 1400
        posRepo.completeSale(
            SaleCheckoutRequest(
                invoiceId = "inv-credit",
                items = listOf(CartItemDraft(newUuid(), product, "unit-kg", "كغ", 1.0, 3.0, 200.0)),
                customerId = "c-1",
                currencyCode = "SYP",
                exchangeRateToBase = 1.0,
                invoiceDiscount = 0.0,
                cashTendered = 0.0,
                paymentMethod = PaymentMethod.CREDIT
            )
        ).getOrThrow()

        val updatedCust = db.partnerDao().getCustomerById("c-1")!!
        assertEquals(1200.0, updatedCust.currentDebt, 0.001)
        assertEquals(1400.0, db.transactionDao().getOpenShift()!!.expectedCashBalance, 0.001)

        // Customer pays 500 debt -> debt 700, drawer 1900
        partnerRepo.recordCustomerPayment("c-1", 500.0, "دفعة جزئية").getOrThrow()
        assertEquals(700.0, db.partnerDao().getCustomerById("c-1")!!.currentDebt, 0.001)
        assertEquals(1900.0, db.transactionDao().getOpenShift()!!.expectedCashBalance, 0.001)
    }

    @Test
    fun `sales return and expenses adjust profit and stock accurately`() = runBlocking {
        val product = ProductEntity(
            id = "p-tea",
            name = "شاي",
            baseUnitId = "unit-piece",
            purchasePrice = 60.0,
            salePrice = 100.0,
            currentStock = 20.0
        )
        inventoryRepo.saveProduct(product, emptyList()).getOrThrow()

        val sale = posRepo.completeSale(
            SaleCheckoutRequest(
                invoiceId = "inv-ret",
                items = listOf(CartItemDraft(newUuid(), product, "unit-piece", "قطعة", 1.0, 4.0, 100.0)),
                customerId = null,
                currencyCode = "SYP",
                exchangeRateToBase = 1.0,
                invoiceDiscount = 0.0,
                cashTendered = 400.0,
                paymentMethod = PaymentMethod.CASH
            )
        ).getOrThrow()

        // Return 1 item -> net sales = 300, net cogs = 180 -> gross profit = 120
        val itemId = sale.items.first().id
        posRepo.processSaleReturn("inv-ret", mapOf(itemId to 1.0), refundCashFromDrawer = true, reason = "تلف").getOrThrow()
        assertEquals(17.0, db.inventoryDao().getProductById("p-tea")!!.currentStock, 0.001)

        // Record expense 20 -> net profit = 120 - 20 = 100
        cashReportRepo.recordCashMovement(CashMovementType.EXPENSE, 20.0, "كهرباء", "فاتورة").getOrThrow()
        val report = cashReportRepo.observeBusinessReport(0L, System.currentTimeMillis() + 10000L).first()
        assertEquals(120.0, report.grossProfit, 0.001)
        assertEquals(20.0, report.totalExpenses, 0.001)
        assertEquals(100.0, report.netProfit, 0.001)
    }

    @Test
    fun `purchase updates stock supplier balance and purchase return reverses it`() = runBlocking {
        val supplier = SupplierEntity(id = "sup-1", name = "مورد الخير")
        partnerRepo.saveSupplier(supplier).getOrThrow()

        val product = ProductEntity(
            id = "p-sugar",
            name = "سكر",
            baseUnitId = "unit-kg",
            purchasePrice = 50.0,
            salePrice = 75.0,
            currentStock = 10.0
        )
        inventoryRepo.saveProduct(product, emptyList()).getOrThrow()

        val purchase = partnerRepo.completePurchase(
            PurchaseCheckoutRequest(
                purchaseId = "pur-1",
                supplierId = "sup-1",
                items = listOf(
                    PurchaseItemDraft("p-sugar", "سكر", "unit-kg", "كغ", 1.0, 20.0, 55.0)
                ),
                currencyCode = "SYP",
                exchangeRateToBase = 1.0,
                discountAmount = 100.0,
                paidAmount = 300.0,
                payFromDrawer = true
            )
        ).getOrThrow()

        // 20 * 55 = 1100 - 100 discount = 1000; paid 300 -> supplier balance 700, stock 30
        assertEquals(30.0, db.inventoryDao().getProductById("p-sugar")!!.currentStock, 0.001)
        assertEquals(700.0, db.partnerDao().getSupplierById("sup-1")!!.currentBalance, 0.001)
        assertEquals(700.0, db.transactionDao().getOpenShift()!!.expectedCashBalance, 0.001)

        // Return 4 kg from purchase (4 * 55 = 220) -> stock 26, supplier balance 480
        val pItems = db.transactionDao().getPurchaseItemsForInvoice(purchase.id)
        partnerRepo.processPurchaseReturn(purchase.id, mapOf(pItems.first().id to 4.0), "زيادة").getOrThrow()
        assertEquals(26.0, db.inventoryDao().getProductById("p-sugar")!!.currentStock, 0.001)
        assertEquals(480.0, db.partnerDao().getSupplierById("sup-1")!!.currentBalance, 0.001)
    }

    @Test
    fun `backup export validates integrity rejects corrupted zip and restores safely`() = runBlocking {
        val product = ProductEntity(
            id = "p-bak",
            name = "منتج النسخ",
            baseUnitId = "unit-piece",
            purchasePrice = 10.0,
            salePrice = 20.0,
            currentStock = 15.0
        )
        inventoryRepo.saveProduct(product, emptyList()).getOrThrow()

        val backupDir = File(context.cacheDir, "test_backups").apply { mkdirs() }
        val exportedFile = backupRepo.exportBackupToFile(backupDir).getOrThrow()
        val validation = backupRepo.validateBackupFile(exportedFile)
        assertTrue(validation.isValid)
        assertEquals(1, validation.productCount)

        // Corrupt zip must fail validation and NOT touch current DB
        val corruptedZip = File(backupDir, "corrupt.zip")
        ZipOutputStream(corruptedZip.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("manifest.json"))
            z.write("""{"sha256":"badhash","createdAt":123,"app":"SouqiPOS"}""".toByteArray())
            z.closeEntry()
            z.putNextEntry(ZipEntry("data.json"))
            z.write("{}".toByteArray())
            z.closeEntry()
        }
        val badValidation = backupRepo.validateBackupFile(corruptedZip)
        assertFalse(badValidation.isValid)
        val restoreBad = backupRepo.restoreFromBackupFile(corruptedZip)
        assertTrue(restoreBad.isFailure)
        // Current product is still intact!
        assertEquals("منتج النسخ", db.inventoryDao().getProductById("p-bak")?.name)

        // Delete product, then restore from valid backup -> product returns!
        inventoryRepo.deleteProduct("p-bak")
        assertTrue(db.inventoryDao().getAllProducts().isEmpty())

        val restored = backupRepo.restoreFromBackupFile(exportedFile).getOrThrow()
        assertTrue(restored.isValid)
        assertEquals("منتج النسخ", db.inventoryDao().getProductById("p-bak")?.name)
    }
}
