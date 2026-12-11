package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.SettingsDataStore
import com.example.core.datastore.StoreSettings
import com.example.core.licensing.ActivationResult
import com.example.core.licensing.LocalLicenseManager
import com.example.core.sync.newUuid
import com.example.core.util.ExcelWorkbookHelper
import com.example.core.util.FinancialMath
import com.example.core.util.ScaleBarcodeParser
import com.example.core.util.ScaleBarcodeRule
import com.example.core.util.ScaleValueType
import com.example.core.util.WhatsAppHelper
import com.example.data.local.SouqiDatabase
import com.example.data.local.entities.CashMovementType
import com.example.data.local.entities.CustomerEntity
import com.example.data.local.entities.CustomerTransactionType
import com.example.data.local.entities.DebtAuditAction
import com.example.data.local.entities.PaymentMethod
import com.example.data.local.entities.PriceMode
import com.example.data.local.entities.ProductBarcodeEntity
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.SaleInvoiceEntity
import com.example.data.local.entities.SaleInvoiceItemEntity
import com.example.data.repository.CashAndReportRepositoryImpl
import com.example.data.repository.InventoryRepositoryImpl
import com.example.data.repository.PartnerRepositoryImpl
import com.example.data.repository.PosRepositoryImpl
import com.example.domain.model.CartItemDraft
import com.example.domain.model.SaleCheckoutRequest
import com.example.domain.model.StockAuditLineInput
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SouqiProFeaturesRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: SouqiDatabase
    private lateinit var settings: SettingsDataStore
    private lateinit var inventoryRepo: InventoryRepositoryImpl
    private lateinit var posRepo: PosRepositoryImpl
    private lateinit var partnerRepo: PartnerRepositoryImpl
    private lateinit var cashReportRepo: CashAndReportRepositoryImpl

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

            inventoryRepo.ensureMasterDefaults()
            cashReportRepo.openShift(1000.0, "وردية التطوير الاحترافي")
        }
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `weighted product math computes exact 660g price and deducts exact grams from stock`() = runBlocking {
        assertEquals(330.0, FinancialMath.calculateWeightedTotalDouble(500.0, 660L), 0.001)

        val cheese = ProductEntity(
            id = "p-cheese",
            name = "جبنة عكاوي",
            barcode = "6210001",
            baseUnitId = "unit-kg",
            purchasePrice = 350.0,
            salePrice = 500.0,
            wholesalePrice = 450.0,
            currentStock = 10.0, // 10 kg = 10,000 grams
            isWeighted = true,
            scalePluCode = "00123"
        )
        inventoryRepo.saveProduct(cheese, emptyList()).getOrThrow()

        val draft = CartItemDraft(
            lineId = newUuid(),
            product = cheese,
            unitId = "unit-kg",
            unitName = "كيلوغرام",
            conversionFactor = 1.0,
            quantity = 0.66,
            unitPrice = 500.0,
            isWeighted = true,
            weightGrams = 660L
        )
        assertEquals(330.0, draft.lineTotal, 0.001)

        val sale = posRepo.completeSale(
            SaleCheckoutRequest(
                invoiceId = "inv-weight-660",
                items = listOf(draft),
                customerId = null,
                currencyCode = "SYP",
                exchangeRateToBase = 1.0,
                invoiceDiscount = 0.0,
                cashTendered = 330.0,
                paymentMethod = PaymentMethod.CASH,
                priceMode = PriceMode.RETAIL
            )
        ).getOrThrow()

        assertEquals(330.0, sale.invoice.totalAmount, 0.001)
        assertTrue(sale.items.first().isWeighted)
        assertEquals(660L, sale.items.first().weightGrams)

        val updated = db.inventoryDao().getProductById("p-cheese")!!
        assertEquals(9.34, updated.currentStock, 0.001)
        assertEquals(9340L, updated.stockBaseGramsOrUnits)
    }

    @Test
    fun `scale barcode parser and multi-barcode lookup resolve weighted and alternate barcodes`() = runBlocking {
        val nuts = ProductEntity(
            id = "p-nuts",
            name = "مكسرات مشكلة",
            barcode = "6299000111",
            baseUnitId = "unit-kg",
            purchasePrice = 400.0,
            salePrice = 500.0,
            currentStock = 20.0,
            isWeighted = true,
            scalePluCode = "00456"
        )
        val extraBarcodes = listOf(
            ProductBarcodeEntity(
                id = "bc-extra-1",
                productId = "p-nuts",
                barcode = "999888777666",
                label = "باركود بديل"
            )
        )
        inventoryRepo.saveProductWithBarcodes(nuts, emptyList(), extraBarcodes).getOrThrow()

        // Lookup by alternate barcode in product_barcodes
        val altOutcome = posRepo.resolveBarcodeOrScale("999888777666")
        assertNotNull(altOutcome)
        assertEquals("p-nuts", altOutcome!!.product.id)

        // Lookup by electronic scale barcode prefix 20 (660g -> 330.0)
        // Format: 20 (prefix) + 00456 (PLU) + 00660 (grams) + 9 (check digit) = 13 digits
        val weightScaleOutcome = posRepo.resolveBarcodeOrScale("2000456006609")
        assertNotNull(weightScaleOutcome)
        assertEquals("p-nuts", weightScaleOutcome!!.product.id)
        assertEquals(660L, weightScaleOutcome.weightGrams)

        // Lookup by electronic scale barcode prefix 22 (embedded total price 250 -> computed ~500g)
        val priceScaleOutcome = posRepo.resolveBarcodeOrScale("2200456002504")
        assertNotNull(priceScaleOutcome)
        assertEquals(250.0, priceScaleOutcome!!.embeddedTotalPrice ?: 0.0, 0.01)
        assertEquals(500L, priceScaleOutcome.weightGrams)

        // Pure unit test of custom ScaleBarcodeParser rule with divisor 100 (cents/qirsh)
        val parsedCents = ScaleBarcodeParser.parse(
            "2100456012500",
            listOf(
                ScaleBarcodeRule(
                    id = "custom",
                    name = "Custom Price",
                    prefix = "21",
                    valueType = ScaleValueType.TOTAL_PRICE,
                    valueDivisor = 100
                )
            )
        )
        assertNotNull(parsedCents)
        assertEquals("00456", parsedCents!!.itemPluCode)
        assertEquals(12.50, parsedCents.embeddedTotalPrice!!.toDouble(), 0.001)
    }

    @Test
    fun `whatsapp phone normalizer handles syrian arabic digits and formats arabic invoice`() {
        assertEquals("963933123456", WhatsAppHelper.normalizePhoneNumber("0933123456", "+963"))
        assertEquals("963933123456", WhatsAppHelper.normalizePhoneNumber("٠٩٣٣١٢٣٤٥٦", "+963"))
        assertEquals("963933123456", WhatsAppHelper.normalizePhoneNumber("00963 933 123 456", "+963"))
        assertEquals("971501234567", WhatsAppHelper.normalizePhoneNumber("+971-50-123-4567", "+963"))
        assertTrue(WhatsAppHelper.isValidWhatsAppNumber("963933123456"))

        val invoice = SaleInvoiceEntity(
            id = "inv-wa-1",
            invoiceNumber = 15L,
            customerId = "c-1",
            customerNameSnapshot = "أبو أحمد",
            currencyCode = "SYP",
            exchangeRateAtSale = 1.0,
            subtotal = 330.0,
            discountAmount = 0.0,
            totalAmount = 330.0,
            paidAmount = 330.0,
            remainingDebt = 0.0,
            totalCostOfGoodsSold = 200.0,
            paymentMethod = PaymentMethod.CASH,
            priceMode = PriceMode.RETAIL
        )
        val item = SaleInvoiceItemEntity(
            id = "item-1",
            invoiceId = "inv-wa-1",
            productId = "p-1",
            productNameSnapshot = "جبنة عكاوي",
            unitId = "unit-kg",
            unitNameSnapshot = "كيلوغرام",
            conversionFactor = 1.0,
            quantitySold = 0.66,
            baseQuantityDeducted = 0.66,
            unitSalePrice = 500.0,
            unitCostAtSale = 350.0,
            lineTotal = 330.0,
            isWeighted = true,
            weightGrams = 660L
        )
        val text = WhatsAppHelper.formatInvoiceWhatsAppMessage(
            invoice = invoice,
            items = listOf(item),
            settings = StoreSettings(storeName = "سوقي السوبر ماركت", invoiceFooterNote = "شكراً لزيارتكم"),
            currencySymbol = "ل.س"
        )
        assertTrue(text.contains("سوقي السوبر ماركت"))
        assertTrue(text.contains("جبنة عكاوي"))
        assertTrue(text.contains("660 غ"))
        assertTrue(text.contains("330"))
    }

    @Test
    fun `debt ledger manual itemized entry edit and void maintain audit trail without double counting`() = runBlocking {
        val customer = CustomerEntity(id = "c-debt-1", name = "سمير", phone = "0933000111")
        partnerRepo.saveCustomer(customer).getOrThrow()

        // 1. Add manual itemized debt: حليب 400 + شاي 600 + لبن 70 = 1070, paidNow = 70 -> remaining 1000
        val tx1 = partnerRepo.addManualCustomerDebt(
            customerId = "c-debt-1",
            totalAmount = 1070.0,
            paidNow = 70.0,
            itemsSummary = "حليب 400 • شاي 600 • لبن 70",
            notes = "دفتر الدين اليدوي",
            addPaidToDrawer = true
        ).getOrThrow()

        assertEquals(1000.0, db.partnerDao().getCustomerById("c-debt-1")!!.currentDebt, 0.001)
        // Must NOT inflate sale_invoices
        assertTrue(db.transactionDao().observeAllSaleInvoices().first().isEmpty())
        // Drawer should receive ONLY the upfront cash payment (70.0) -> opening 1000 + 70 = 1070
        assertEquals(1070.0, db.transactionDao().getOpenShift()!!.expectedCashBalance, 0.001)
        val cashMovs = db.transactionDao().observeAllCashMovements().first()
        assertEquals(1, cashMovs.count { it.type == CashMovementType.CUSTOMER_DEBT_PAYMENT })
        assertEquals(70.0, cashMovs.first { it.type == CashMovementType.CUSTOMER_DEBT_PAYMENT }.amount, 0.001)

        // 2. Add a second manual debt of 300 (paid 0) -> total debt 1300
        val tx2 = partnerRepo.addManualCustomerDebt(
            customerId = "c-debt-1",
            totalAmount = 300.0,
            paidNow = 0.0,
            itemsSummary = "خبز 300",
            notes = "",
            addPaidToDrawer = false
        ).getOrThrow()
        assertEquals(1300.0, db.partnerDao().getCustomerById("c-debt-1")!!.currentDebt, 0.001)

        // 3. Edit tx1 from 1070 (paid 70 -> rem 1000) to 970 (paid 70 -> rem 900)
        partnerRepo.editCustomerTransaction(
            transactionId = tx1.id,
            newAmount = 970.0,
            newPaidAmount = 70.0,
            newItemsSummary = "حليب 400 • شاي 500 • لبن 70",
            newNotes = "تم تعديل سعر الشاي",
            reason = "تصحيح تسعير"
        ).getOrThrow()

        // Debt should recalculate cleanly across tx1 (900) + tx2 (300) = 1200
        assertEquals(1200.0, db.partnerDao().getCustomerById("c-debt-1")!!.currentDebt, 0.001)
        val editedTx1 = db.partnerDao().getCustomerTransactionById(tx1.id)!!
        assertTrue(editedTx1.isEdited)
        assertEquals(900.0, editedTx1.balanceAfter, 0.001)

        // 4. Void tx2 -> total debt returns to 900
        partnerRepo.voidCustomerTransaction(tx2.id, "فاتورة مكررة").getOrThrow()
        assertEquals(900.0, db.partnerDao().getCustomerById("c-debt-1")!!.currentDebt, 0.001)
        assertTrue(db.partnerDao().getCustomerTransactionById(tx2.id)!!.isVoided)

        val logs = db.proFeaturesDao().observeDebtAuditLogsForCustomer("c-debt-1").first()
        assertTrue(logs.any { it.actionType == DebtAuditAction.CREATED && it.transactionId == tx1.id })
        assertTrue(logs.any { it.actionType == DebtAuditAction.EDITED && it.transactionId == tx1.id })
        assertTrue(logs.any { it.actionType == DebtAuditAction.VOIDED && it.transactionId == tx2.id })
    }

    @Test
    fun `historical profit remains immutable after product purchase price changes`() = runBlocking {
        val product = ProductEntity(
            id = "p-coffee",
            name = "قهوة برازيلية",
            barcode = "777111",
            baseUnitId = "unit-piece",
            purchasePrice = 100.0,
            salePrice = 150.0,
            currentStock = 10.0
        )
        inventoryRepo.saveProduct(product, emptyList()).getOrThrow()

        val sale = posRepo.completeSale(
            SaleCheckoutRequest(
                invoiceId = "inv-profit-snap",
                items = listOf(CartItemDraft(newUuid(), product, "unit-piece", "قطعة", 1.0, 2.0, 150.0)),
                customerId = null,
                currencyCode = "SYP",
                exchangeRateToBase = 1.0,
                invoiceDiscount = 0.0,
                cashTendered = 300.0,
                paymentMethod = PaymentMethod.CASH
            )
        ).getOrThrow()

        // Profit at sale time: 2 * (150 - 100) = 100
        assertEquals(200.0, sale.invoice.totalCostOfGoodsSold, 0.001)
        assertEquals(100.0, sale.items.first().unitCostAtSale, 0.001)

        // Later update purchasePrice to 250.0
        inventoryRepo.saveProduct(product.copy(purchasePrice = 250.0, currentStock = 8.0), emptyList()).getOrThrow()

        // Price history recorded
        val priceHistory = db.proFeaturesDao().observeAllPurchasePriceHistory().first()
        assertEquals(1, priceHistory.size)
        assertEquals(100.0, priceHistory.first().oldPurchasePrice, 0.001)
        assertEquals(250.0, priceHistory.first().newPurchasePrice, 0.001)

        // Business report profit must remain 100.0 (not distorted to negative!)
        val report = cashReportRepo.observeBusinessReport(0L, System.currentTimeMillis() + 60_000L).first()
        assertEquals(300.0, report.todaySales, 0.001)
        assertEquals(200.0, report.costOfGoodsSold, 0.001)
        assertEquals(100.0, report.grossProfit, 0.001)
        // Inventory valuation reflects current 8 units * new cost 250 = 2000
        assertEquals(2000.0, report.inventoryValuation.totalCostValue, 0.001)
    }

    @Test
    fun `offline xlsx and csv export roundtrip and stock audit adjustment work offline`() = runBlocking {
        val product = ProductEntity(
            id = "p-exp-1",
            name = "شاي سيلاني",
            barcode = "888555222",
            categoryId = "cat-drinks",
            baseUnitId = "unit-piece",
            purchasePrice = 80.0,
            salePrice = 110.0,
            wholesalePrice = 95.0,
            currentStock = 25.0,
            minStockAlert = 5.0
        )
        inventoryRepo.saveProduct(product, emptyList()).getOrThrow()

        val categories = db.catalogDao().getAllCategories()
        val units = db.catalogDao().getAllUnits()
        val allProds = db.inventoryDao().getAllProducts()

        // XLSX Export -> Parse -> Import
        val xlsxOut = ByteArrayOutputStream()
        ExcelWorkbookHelper.exportProductsToXlsx(xlsxOut, allProds, categories, units)
        val parsedXlsx = ExcelWorkbookHelper.parseProductsFromStream(
            ByteArrayInputStream(xlsxOut.toByteArray()),
            "products.xlsx"
        )
        assertEquals(1, parsedXlsx.size)
        assertEquals("شاي سيلاني", parsedXlsx.first().name)
        assertEquals(95.0, parsedXlsx.first().wholesalePrice, 0.001)

        // CSV Export -> Parse
        val csvOut = ByteArrayOutputStream()
        ExcelWorkbookHelper.exportProductsToCsv(csvOut, allProds, categories, units)
        val parsedCsv = ExcelWorkbookHelper.parseProductsFromStream(
            ByteArrayInputStream(csvOut.toByteArray()),
            "products.csv"
        )
        assertEquals(1, parsedCsv.size)
        assertEquals("888555222", parsedCsv.first().barcode)

        // Modify imported row & re-import with updateExisting = true
        val summary = inventoryRepo.importProductsFromSpreadsheet(
            listOf(parsedXlsx.first().copy(salePrice = 120.0, currentStock = 30.0)),
            updateExisting = true
        ).getOrThrow()
        assertEquals(1, summary.updatedCount)
        assertEquals(30.0, db.inventoryDao().getProductById("p-exp-1")!!.currentStock, 0.001)

        // Stock audit variance: expected 30 -> counted 27 -> delta -3
        val audit = inventoryRepo.applyStockAudit(
            title = "جرد شهري",
            lines = listOf(StockAuditLineInput("p-exp-1", "شاي سيلاني", 30.0, 27.0, 80.0)),
            notes = "نقص أثناء الجرد"
        ).getOrThrow()
        assertEquals(-240.0, audit.totalVarianceValue, 0.001)
        assertEquals(27.0, db.inventoryDao().getProductById("p-exp-1")!!.currentStock, 0.001)
    }

    @Test
    fun `room migration 1 to 2 preserves all user data and backfills v2 columns`() = runBlocking<Unit> {
        val dbName = "migration_test_souqi_${System.nanoTime()}.db"
        context.deleteDatabase(dbName)

        // Build actual SQLite v1 schema (matching Room v1 entities, FKs, and indices) and seed v1 data
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS currencies (id TEXT NOT NULL PRIMARY KEY, code TEXT NOT NULL, nameAr TEXT NOT NULL, symbol TEXT NOT NULL, exchangeRateToBase REAL NOT NULL, isBase INTEGER NOT NULL, isActive INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deviceId TEXT NOT NULL, isDeleted INTEGER NOT NULL)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_currencies_code ON currencies(code)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS categories (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, colorHex TEXT NOT NULL, iconName TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deviceId TEXT NOT NULL, isDeleted INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS units (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, symbol TEXT NOT NULL, isBaseUnit INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deviceId TEXT NOT NULL, isDeleted INTEGER NOT NULL)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS products (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, imageUri TEXT, barcode TEXT, categoryId TEXT, baseUnitId TEXT NOT NULL, purchasePrice REAL NOT NULL, salePrice REAL NOT NULL, currentStock REAL NOT NULL, minStockAlert REAL NOT NULL, trackExpiry INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deviceId TEXT NOT NULL, isDeleted INTEGER NOT NULL, FOREIGN KEY(categoryId) REFERENCES categories(id) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(baseUnitId) REFERENCES units(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_products_barcode ON products(barcode)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_products_categoryId ON products(categoryId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_products_baseUnitId ON products(baseUnitId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_products_name ON products(name)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS product_unit_conversions (id TEXT NOT NULL PRIMARY KEY, productId TEXT NOT NULL, unitId TEXT NOT NULL, unitName TEXT NOT NULL, barcode TEXT, factorToBase REAL NOT NULL, salePrice REAL NOT NULL, purchasePrice REAL NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deviceId TEXT NOT NULL, isDeleted INTEGER NOT NULL, FOREIGN KEY(productId) REFERENCES products(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(unitId) REFERENCES units(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_product_unit_conversions_productId ON product_unit_conversions(productId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_product_unit_conversions_unitId ON product_unit_conversions(unitId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_product_unit_conversions_barcode ON product_unit_conversions(barcode)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS product_batches (id TEXT NOT NULL PRIMARY KEY, productId TEXT NOT NULL, batchNumber TEXT NOT NULL, productionDate INTEGER, expiryDate INTEGER NOT NULL, initialQuantity REAL NOT NULL, remainingQuantity REAL NOT NULL, costPricePerBaseUnit REAL NOT NULL, purchaseInvoiceId TEXT, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deviceId TEXT NOT NULL, isDeleted INTEGER NOT NULL, FOREIGN KEY(productId) REFERENCES products(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_product_batches_productId ON product_batches(productId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_product_batches_expiryDate ON product_batches(expiryDate)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS stock_movements (id TEXT NOT NULL PRIMARY KEY, productId TEXT NOT NULL, batchId TEXT, movementType TEXT NOT NULL, quantityDelta REAL NOT NULL, unitCostAtTime REAL NOT NULL, referenceId TEXT, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deviceId TEXT NOT NULL, FOREIGN KEY(productId) REFERENCES products(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_movements_productId ON stock_movements(productId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_movements_createdAt ON stock_movements(createdAt)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_movements_referenceId ON stock_movements(referenceId)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS customers (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, phone TEXT NOT NULL, address TEXT NOT NULL, currentDebt REAL NOT NULL, totalPurchases REAL NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deviceId TEXT NOT NULL, isDeleted INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_customers_name ON customers(name)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_customers_phone ON customers(phone)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS customer_transactions (id TEXT NOT NULL PRIMARY KEY, customerId TEXT NOT NULL, type TEXT NOT NULL, amount REAL NOT NULL, balanceAfter REAL NOT NULL, referenceId TEXT, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, deviceId TEXT NOT NULL, FOREIGN KEY(customerId) REFERENCES customers(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_customer_transactions_customerId ON customer_transactions(customerId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_customer_transactions_createdAt ON customer_transactions(createdAt)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS suppliers (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, phone TEXT NOT NULL, address TEXT NOT NULL, currentBalance REAL NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deviceId TEXT NOT NULL, isDeleted INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_suppliers_name ON suppliers(name)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_suppliers_phone ON suppliers(phone)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS supplier_transactions (id TEXT NOT NULL PRIMARY KEY, supplierId TEXT NOT NULL, type TEXT NOT NULL, amount REAL NOT NULL, balanceAfter REAL NOT NULL, referenceId TEXT, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, deviceId TEXT NOT NULL, FOREIGN KEY(supplierId) REFERENCES suppliers(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_transactions_supplierId ON supplier_transactions(supplierId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_transactions_createdAt ON supplier_transactions(createdAt)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS sale_invoices (id TEXT NOT NULL PRIMARY KEY, invoiceNumber INTEGER NOT NULL, customerId TEXT, customerNameSnapshot TEXT, currencyCode TEXT NOT NULL, exchangeRateAtSale REAL NOT NULL, subtotal REAL NOT NULL, discountAmount REAL NOT NULL, totalAmount REAL NOT NULL, totalCostOfGoodsSold REAL NOT NULL, paidAmount REAL NOT NULL, remainingDebt REAL NOT NULL, changeReturned REAL NOT NULL, paymentMethod TEXT NOT NULL, status TEXT NOT NULL, isProcessed INTEGER NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deviceId TEXT NOT NULL, FOREIGN KEY(customerId) REFERENCES customers(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_sale_invoices_invoiceNumber ON sale_invoices(invoiceNumber)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_sale_invoices_customerId ON sale_invoices(customerId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_sale_invoices_createdAt ON sale_invoices(createdAt)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS sale_invoice_items (id TEXT NOT NULL PRIMARY KEY, invoiceId TEXT NOT NULL, productId TEXT NOT NULL, productNameSnapshot TEXT NOT NULL, unitId TEXT NOT NULL, unitNameSnapshot TEXT NOT NULL, conversionFactor REAL NOT NULL, quantitySold REAL NOT NULL, baseQuantityDeducted REAL NOT NULL, unitSalePrice REAL NOT NULL, unitCostAtSale REAL NOT NULL, itemDiscount REAL NOT NULL, lineTotal REAL NOT NULL, returnedQuantity REAL NOT NULL, batchDeductionsJson TEXT NOT NULL, FOREIGN KEY(invoiceId) REFERENCES sale_invoices(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(productId) REFERENCES products(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_sale_invoice_items_invoiceId ON sale_invoice_items(invoiceId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_sale_invoice_items_productId ON sale_invoice_items(productId)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS purchase_invoices (id TEXT NOT NULL PRIMARY KEY, invoiceNumber INTEGER NOT NULL, supplierId TEXT, supplierNameSnapshot TEXT, currencyCode TEXT NOT NULL, exchangeRateAtPurchase REAL NOT NULL, subtotal REAL NOT NULL, discountAmount REAL NOT NULL, totalAmount REAL NOT NULL, paidAmount REAL NOT NULL, remainingBalance REAL NOT NULL, status TEXT NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deviceId TEXT NOT NULL, FOREIGN KEY(supplierId) REFERENCES suppliers(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_purchase_invoices_invoiceNumber ON purchase_invoices(invoiceNumber)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_invoices_supplierId ON purchase_invoices(supplierId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_invoices_createdAt ON purchase_invoices(createdAt)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS purchase_invoice_items (id TEXT NOT NULL PRIMARY KEY, purchaseInvoiceId TEXT NOT NULL, productId TEXT NOT NULL, productNameSnapshot TEXT NOT NULL, unitId TEXT NOT NULL, unitNameSnapshot TEXT NOT NULL, conversionFactor REAL NOT NULL, quantityPurchased REAL NOT NULL, baseQuantityAdded REAL NOT NULL, unitCost REAL NOT NULL, lineTotal REAL NOT NULL, returnedQuantity REAL NOT NULL, batchId TEXT, productionDate INTEGER, expiryDate INTEGER, FOREIGN KEY(purchaseInvoiceId) REFERENCES purchase_invoices(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(productId) REFERENCES products(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_invoice_items_purchaseInvoiceId ON purchase_invoice_items(purchaseInvoiceId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_invoice_items_productId ON purchase_invoice_items(productId)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS cash_shifts (id TEXT NOT NULL PRIMARY KEY, openedAt INTEGER NOT NULL, closedAt INTEGER, openingBalance REAL NOT NULL, expectedCashBalance REAL NOT NULL, actualCashCounted REAL, discrepancy REAL, status TEXT NOT NULL, notes TEXT NOT NULL, deviceId TEXT NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_cash_shifts_status ON cash_shifts(status)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_cash_shifts_openedAt ON cash_shifts(openedAt)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS cash_movements (id TEXT NOT NULL PRIMARY KEY, shiftId TEXT, type TEXT NOT NULL, amount REAL NOT NULL, category TEXT NOT NULL, description TEXT NOT NULL, referenceId TEXT, createdAt INTEGER NOT NULL, deviceId TEXT NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_cash_movements_shiftId ON cash_movements(shiftId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_cash_movements_createdAt ON cash_movements(createdAt)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_cash_movements_type ON cash_movements(type)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS change_logs (id TEXT NOT NULL PRIMARY KEY, entityType TEXT NOT NULL, entityId TEXT NOT NULL, operation TEXT NOT NULL, payloadJson TEXT NOT NULL, syncState TEXT NOT NULL, createdAt INTEGER NOT NULL, deviceId TEXT NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_change_logs_syncState ON change_logs(syncState)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_change_logs_createdAt ON change_logs(createdAt)")

                        db.execSQL("INSERT INTO units VALUES ('unit-kg', 'كيلوغرام', 'كغ', 1, 1000, 1000, 'dev-1', 0)")
                        db.execSQL("INSERT INTO products VALUES ('p-v1-kg', 'بندورة', NULL, '123456', NULL, 'unit-kg', 120.0, 200.0, 12.5, 2.0, 0, 1000, 1000, 'dev-1', 0)")
                        db.execSQL("INSERT INTO customers VALUES ('c-v1', 'أحمد v1', '0911223344', '', 450.0, 900.0, '', 1000, 1000, 'dev-1', 0)")
                        db.execSQL("INSERT INTO customer_transactions VALUES ('tx-v1', 'c-v1', 'INVOICE_DEBT', 450.0, 450.0, NULL, 'دين قديم', 1000, 'dev-1')")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        val migratedDb = Room.databaseBuilder(context, SouqiDatabase::class.java, dbName)
            .addMigrations(SouqiDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        val p = migratedDb.inventoryDao().getProductById("p-v1-kg")!!
        assertEquals("بندورة", p.name)
        assertTrue(p.isWeighted)
        assertEquals(12500L, p.stockBaseGramsOrUnits)

        val c = migratedDb.partnerDao().getCustomerById("c-v1")!!
        assertEquals(450.0, c.currentDebt, 0.001)

        val tx = migratedDb.partnerDao().getCustomerTransactionById("tx-v1")!!
        assertEquals(450.0, tx.remainingAmount, 0.001)
        assertEquals(CustomerTransactionType.INVOICE_DEBT, tx.type)

        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `licensing architecture keeps v1 completely unrestricted and rejects blank activation`() = runBlocking {
        val manager = LocalLicenseManager(storeId = "store-1", deviceId = "dev-1")
        val snap = manager.observeLicense().first()
        assertTrue(snap.canSellOffline)
        assertEquals(false, snap.policy.enforceSalesLimit)

        val blankRes = manager.submitActivationCode("سوقي", "")
        assertTrue(blankRes is ActivationResult.Rejected)

        val codeRes = manager.submitActivationCode("سوقي", "SOUQI-TEST-1234")
        assertTrue(codeRes is ActivationResult.PendingRemoteBackend)
    }
}
