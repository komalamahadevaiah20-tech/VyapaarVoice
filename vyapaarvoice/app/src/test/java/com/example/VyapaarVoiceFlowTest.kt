package com.example

import com.example.data.model.CustomerCredit
import com.example.data.model.InventoryProduct
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.data.model.UserSettings
import com.example.data.model.VoiceLanguage
import com.example.data.repository.BusinessRepository
import com.example.domain.ParsedTransactionDraft
import com.example.domain.VoiceCommandParser
import com.example.domain.VoiceParseResult
import com.example.domain.VoiceQueryIntent
import com.example.ui.viewmodel.VyapaarViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.UUID

private class FakeBusinessRepository : BusinessRepository {
    val settingsFlow = MutableStateFlow<UserSettings?>(UserSettings(userId = "test_uid"))
    val transactionsFlow = MutableStateFlow<List<TransactionRecord>>(emptyList())
    val productsFlow = MutableStateFlow<List<InventoryProduct>>(emptyList())
    val customersFlow = MutableStateFlow<List<CustomerCredit>>(emptyList())

    override fun observeSettings(userId: String): Flow<UserSettings?> = settingsFlow
    override fun observeTransactions(userId: String): Flow<List<TransactionRecord>> = transactionsFlow
    override fun observeProducts(userId: String): Flow<List<InventoryProduct>> = productsFlow
    override fun observeCustomers(userId: String): Flow<List<CustomerCredit>> = customersFlow

    override suspend fun saveSettings(userId: String, settings: UserSettings): Result<Unit> {
        settingsFlow.value = settings.copy(userId = userId)
        return Result.success(Unit)
    }

    override suspend fun confirmAndSaveTransaction(
        userId: String,
        draft: ParsedTransactionDraft
    ): Result<TransactionRecord> {
        val record = TransactionRecord(
            id = "tx_${UUID.randomUUID().toString().take(8)}",
            userId = userId,
            type = draft.type.name,
            partyOrProduct = draft.partyOrProduct,
            customerName = draft.customerName,
            quantity = draft.quantity,
            unit = draft.unit,
            amount = draft.amount,
            description = draft.description,
            languageCode = draft.language.localeTag,
            sampleData = false,
            timestampMillis = System.currentTimeMillis()
        )
        transactionsFlow.value = listOf(record) + transactionsFlow.value

        if (draft.type == TransactionType.SALE && draft.quantity > 0) {
            val normalizedSold = draft.partyOrProduct.trim().lowercase()
            val match = productsFlow.value.firstOrNull { it.name.trim().lowercase() == normalizedSold }
                ?: productsFlow.value.firstOrNull {
                    val pName = it.name.trim().lowercase()
                    pName.contains(normalizedSold) || normalizedSold.contains(pName)
                }
            if (match != null) {
                productsFlow.value = productsFlow.value.map { p ->
                    if (p.id == match.id) p.copy(quantity = (p.quantity - draft.quantity).coerceAtLeast(0L))
                    else p
                }
            }
        }

        if (draft.type == TransactionType.CREDIT_ADDED || draft.type == TransactionType.CREDIT_PAYMENT) {
            val target = draft.customerName.ifBlank { draft.partyOrProduct }
            val delta = if (draft.type == TransactionType.CREDIT_ADDED) draft.amount else -draft.amount
            val existing = customersFlow.value.firstOrNull { it.name.equals(target, ignoreCase = true) }
            if (existing != null) {
                customersFlow.value = customersFlow.value.map {
                    if (it.id == existing.id) it.copy(pendingBalance = (it.pendingBalance + delta).coerceAtLeast(0.0))
                    else it
                }
            } else if (delta > 0) {
                customersFlow.value = customersFlow.value + CustomerCredit(
                    id = "cust_${UUID.randomUUID().toString().take(6)}",
                    userId = userId,
                    name = target,
                    pendingBalance = delta
                )
            }
        }
        return Result.success(record)
    }

    override suspend fun updateTransaction(userId: String, tx: TransactionRecord): Result<Unit> {
        transactionsFlow.value = transactionsFlow.value.map { if (it.id == tx.id) tx else it }
        return Result.success(Unit)
    }

    override suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        transactionsFlow.value = transactionsFlow.value.filterNot { it.id == transactionId }
        return Result.success(Unit)
    }

    override suspend fun upsertProduct(userId: String, product: InventoryProduct): Result<Unit> {
        val id = product.id.ifBlank { "prod_${UUID.randomUUID().toString().take(6)}" }
        val updated = product.copy(id = id, userId = userId)
        val exists = productsFlow.value.any { it.id == id }
        productsFlow.value = if (exists) {
            productsFlow.value.map { if (it.id == id) updated else it }
        } else {
            productsFlow.value + updated
        }
        return Result.success(Unit)
    }

    override suspend fun deleteProduct(userId: String, productId: String): Result<Unit> {
        productsFlow.value = productsFlow.value.filterNot { it.id == productId }
        return Result.success(Unit)
    }

    override suspend fun upsertCustomer(userId: String, customer: CustomerCredit): Result<Unit> {
        val id = customer.id.ifBlank { "cust_${UUID.randomUUID().toString().take(6)}" }
        val updated = customer.copy(id = id, userId = userId)
        customersFlow.value = customersFlow.value + updated
        return Result.success(Unit)
    }

    override suspend fun recordCustomerCreditAction(
        userId: String,
        customerName: String,
        amount: Double,
        isPayment: Boolean,
        description: String
    ): Result<Unit> {
        return confirmAndSaveTransaction(
            userId,
            ParsedTransactionDraft(
                type = if (isPayment) TransactionType.CREDIT_PAYMENT else TransactionType.CREDIT_ADDED,
                partyOrProduct = customerName,
                customerName = customerName,
                amount = amount,
                description = description,
                language = VoiceLanguage.ENGLISH
            )
        ).map { }
    }

    override suspend fun deleteCustomer(userId: String, customerId: String): Result<Unit> {
        customersFlow.value = customersFlow.value.filterNot { it.id == customerId }
        return Result.success(Unit)
    }

    override suspend fun loadSampleData(userId: String): Result<Unit> {
        productsFlow.value = productsFlow.value + InventoryProduct(
            id = "demo_p1",
            userId = userId,
            name = "Nandini Milk Packets",
            quantity = 4,
            minStockLevel = 10,
            sellingPrice = 30.0,
            unit = "packets",
            sampleData = true
        )
        transactionsFlow.value = transactionsFlow.value + TransactionRecord(
            id = "demo_t1",
            userId = userId,
            type = TransactionType.SALE.name,
            partyOrProduct = "Demo Sale",
            amount = 500.0,
            sampleData = true,
            timestampMillis = System.currentTimeMillis()
        )
        return Result.success(Unit)
    }

    override suspend fun clearSampleData(userId: String): Result<Unit> {
        productsFlow.value = productsFlow.value.filterNot { it.sampleData }
        transactionsFlow.value = transactionsFlow.value.filterNot { it.sampleData }
        customersFlow.value = customersFlow.value.filterNot { it.sampleData }
        return Result.success(Unit)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class VyapaarVoiceFlowTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun parser_extracts_english_hindi_kannada_quantities_amounts_and_rejects_missing_values() {
        // English sale
        val saleEn = VoiceCommandParser.parse(
            "Today I sold 10 milk packets for 300 rupees.",
            VoiceLanguage.ENGLISH
        )
        assertTrue(saleEn is VoiceParseResult.TransactionConfirmation)
        val draftEn = (saleEn as VoiceParseResult.TransactionConfirmation).draft
        assertEquals(TransactionType.SALE, draftEn.type)
        assertEquals(10L, draftEn.quantity)
        assertEquals("packets", draftEn.unit)
        assertEquals(300.0, draftEn.amount, 0.01)

        // Real Google SpeechRecognizer output with attached currency & comma formatting
        val saleCommaRs = VoiceCommandParser.parse(
            "Today I sold 5 bags rice for Rs.1,500",
            VoiceLanguage.ENGLISH
        )
        assertTrue(saleCommaRs is VoiceParseResult.TransactionConfirmation)
        val draftComma = (saleCommaRs as VoiceParseResult.TransactionConfirmation).draft
        assertEquals(TransactionType.SALE, draftComma.type)
        assertEquals(5L, draftComma.quantity)
        assertEquals("bags", draftComma.unit)
        assertEquals("Rice", draftComma.partyOrProduct)
        assertEquals(1500.0, draftComma.amount, 0.01)

        // English credit added (including preposition edge case)
        val creditEn = VoiceCommandParser.parse(
            "Add pending payment for Ramesh of 500 rupees.",
            VoiceLanguage.ENGLISH
        )
        assertTrue(creditEn is VoiceParseResult.TransactionConfirmation)
        val draftCredit = (creditEn as VoiceParseResult.TransactionConfirmation).draft
        assertEquals(TransactionType.CREDIT_ADDED, draftCredit.type)
        assertEquals("Ramesh", draftCredit.partyOrProduct)
        assertEquals(500.0, draftCredit.amount, 0.01)

        // English "I paid 200 rupees for transport" -> EXPENSE (not customer payment)
        val paidExpense = VoiceCommandParser.parse(
            "I paid 200 rupees for transport",
            VoiceLanguage.ENGLISH
        )
        assertTrue(paidExpense is VoiceParseResult.TransactionConfirmation)
        val draftPaidExp = (paidExpense as VoiceParseResult.TransactionConfirmation).draft
        assertEquals(TransactionType.EXPENSE, draftPaidExp.type)
        assertEquals("Transport", draftPaidExp.partyOrProduct)
        assertEquals(200.0, draftPaidExp.amount, 0.01)

        // English customer payment
        val custPay = VoiceCommandParser.parse(
            "Ramesh paid 200 rupees",
            VoiceLanguage.ENGLISH
        )
        assertTrue(custPay is VoiceParseResult.TransactionConfirmation)
        assertEquals(TransactionType.CREDIT_PAYMENT, (custPay as VoiceParseResult.TransactionConfirmation).draft.type)
        assertEquals("Ramesh", custPay.draft.partyOrProduct)

        val receivedFromPay = VoiceCommandParser.parse(
            "Received 500 rupees from Ramesh",
            VoiceLanguage.ENGLISH
        )
        assertTrue(receivedFromPay is VoiceParseResult.TransactionConfirmation)
        assertEquals(TransactionType.CREDIT_PAYMENT, (receivedFromPay as VoiceParseResult.TransactionConfirmation).draft.type)
        assertEquals("Ramesh", receivedFromPay.draft.partyOrProduct)
        assertEquals(500.0, receivedFromPay.draft.amount, 0.01)

        // Hindi sale & expense
        val saleHi = VoiceCommandParser.parse(
            "मैंने आज 10 दूध के पैकेट 300 रुपये में बेचे",
            VoiceLanguage.HINDI
        )
        assertTrue(saleHi is VoiceParseResult.TransactionConfirmation)
        val draftSaleHi = (saleHi as VoiceParseResult.TransactionConfirmation).draft
        assertEquals(TransactionType.SALE, draftSaleHi.type)
        assertEquals(10L, draftSaleHi.quantity)
        assertEquals("पैकेट", draftSaleHi.unit)
        assertEquals(300.0, draftSaleHi.amount, 0.01)

        val expHi = VoiceCommandParser.parse(
            "परिवहन पर 200 रुपये खर्च किए",
            VoiceLanguage.HINDI
        )
        assertTrue(expHi is VoiceParseResult.TransactionConfirmation)
        assertEquals(TransactionType.EXPENSE, (expHi as VoiceParseResult.TransactionConfirmation).draft.type)
        assertEquals(200.0, expHi.draft.amount, 0.01)

        // Kannada sale & credit
        val saleKn = VoiceCommandParser.parse(
            "ಇಂದು 10 ಹಾಲಿನ ಪ್ಯಾಕೆಟ್ 300 ರೂಪಾಯಿಗೆ ಮಾರಾಟ ಮಾಡಿದೆ",
            VoiceLanguage.KANNADA
        )
        assertTrue(saleKn is VoiceParseResult.TransactionConfirmation)
        val draftSaleKn = (saleKn as VoiceParseResult.TransactionConfirmation).draft
        assertEquals(TransactionType.SALE, draftSaleKn.type)
        assertEquals(10L, draftSaleKn.quantity)
        assertEquals("ಪ್ಯಾಕೆಟ್", draftSaleKn.unit)
        assertEquals(300.0, draftSaleKn.amount, 0.01)

        val creditKn = VoiceCommandParser.parse(
            "ರಮೇಶ್ ಹೆಸರಲ್ಲಿ 500 ರೂಪಾಯಿ ಬಾಕಿ ಸೇರಿಸು",
            VoiceLanguage.KANNADA
        )
        assertTrue(creditKn is VoiceParseResult.TransactionConfirmation)
        assertEquals(TransactionType.CREDIT_ADDED, (creditKn as VoiceParseResult.TransactionConfirmation).draft.type)
        assertEquals(500.0, creditKn.draft.amount, 0.01)

        // Missing amount must NEVER be guessed
        val missingAmt = VoiceCommandParser.parse(
            "Today I sold 10 milk packets.",
            VoiceLanguage.ENGLISH
        )
        assertTrue(missingAmt is VoiceParseResult.NeedsClarification)

        // Analytical queries
        assertEquals(
            VoiceParseResult.AnalyticsQuery(VoiceQueryIntent.TODAY_SALES),
            VoiceCommandParser.parse("Show today's sales.", VoiceLanguage.ENGLISH)
        )
        assertEquals(
            VoiceParseResult.AnalyticsQuery(VoiceQueryIntent.LOW_STOCK),
            VoiceCommandParser.parse("Which products are running low?", VoiceLanguage.ENGLISH)
        )
        assertEquals(
            VoiceParseResult.AnalyticsQuery(VoiceQueryIntent.TODAY_PROFIT),
            VoiceCommandParser.parse("How much profit did I make today?", VoiceLanguage.ENGLISH)
        )
        assertEquals(
            VoiceParseResult.AnalyticsQuery(VoiceQueryIntent.PENDING_PAYMENTS),
            VoiceCommandParser.parse("Pending payments", VoiceLanguage.ENGLISH)
        )
    }

    @Test
    fun full_voice_edit_confirm_save_dashboard_and_analytics_flow() = runTest {
        val repo = FakeBusinessRepository()
        repo.productsFlow.value = listOf(
            InventoryProduct(
                id = "milk_1",
                userId = "test_uid",
                name = "Milk Packets",
                quantity = 15,
                minStockLevel = 8,
                sellingPrice = 30.0,
                unit = "packets"
            )
        )
        val spokenMessages = mutableListOf<String>()
        val vm = VyapaarViewModel(
            repository = repo,
            currentUserId = "test_uid",
            onSpeak = { msg, _, _ -> spokenMessages.add(msg) }
        )

        val metricsCollector = backgroundScope.launch(testDispatcher) {
            vm.dashboardMetrics.collect()
        }

        // 1. Parse command -> confirmation card appears, nothing saved yet
        vm.processVoiceOrTextInput("Today I sold 10 milk packets for 300 rupees.")
        assertEquals(0, repo.transactionsFlow.value.size)
        val initialDraft = vm.voiceState.value.pendingDraft
        assertNotNull(initialDraft)

        // 2. Edit draft amount from 300 to 320 before saving
        vm.openDraftEditor()
        assertTrue(vm.voiceState.value.isEditingDraft)
        vm.updatePendingDraft(initialDraft!!.copy(amount = 320.0))
        assertEquals(320.0, vm.voiceState.value.pendingDraft!!.amount, 0.01)

        // 3. Confirm and save -> persists transaction, deducts inventory (15 - 10 = 5 <= 8 low stock!), updates dashboard
        vm.confirmAndSavePendingDraft()
        assertNull(vm.voiceState.value.pendingDraft)
        assertEquals(1, repo.transactionsFlow.value.size)
        assertEquals(5L, repo.productsFlow.value.first().quantity)
        assertEquals(320.0, vm.dashboardMetrics.value.todaySales, 0.01)
        assertEquals(1, vm.dashboardMetrics.value.lowStockProducts.size)

        // 4. Expense & customer credit + partial payment
        vm.processVoiceOrTextInput("I spent 200 rupees on transport.")
        vm.confirmAndSavePendingDraft()
        vm.processVoiceOrTextInput("Add 500 rupees pending payment for Ramesh.")
        vm.confirmAndSavePendingDraft()
        vm.processVoiceOrTextInput("Ramesh paid 150 rupees.")
        vm.confirmAndSavePendingDraft()

        assertEquals(4, repo.transactionsFlow.value.size)
        assertEquals(320.0, vm.dashboardMetrics.value.todaySales, 0.01)
        assertEquals(200.0, vm.dashboardMetrics.value.todayExpenses, 0.01)
        assertEquals(120.0, vm.dashboardMetrics.value.estimatedProfit, 0.01)
        assertEquals(350.0, vm.dashboardMetrics.value.totalPendingCredit, 0.01)
        assertEquals(1, vm.dashboardMetrics.value.activeCreditCustomersCount)
        assertEquals(7, vm.dashboardMetrics.value.sevenDayChart.size)
        assertEquals(320.0, vm.dashboardMetrics.value.sevenDayChart.last().sales, 0.01)
        assertEquals(200.0, vm.dashboardMetrics.value.sevenDayChart.last().expenses, 0.01)

        // 5. Analytical voice query replies with live calculated figures
        vm.processVoiceOrTextInput("How much profit did I make today?")
        assertTrue(vm.voiceState.value.assistantResponse!!.contains("120"))
        vm.processVoiceOrTextInput("Which products are running low?")
        assertTrue(vm.voiceState.value.assistantResponse!!.contains("Milk Packets"))

        // 6. Cancel draft never writes
        vm.processVoiceOrTextInput("I spent 999 rupees on rent.")
        assertNotNull(vm.voiceState.value.pendingDraft)
        vm.cancelPendingDraft()
        assertNull(vm.voiceState.value.pendingDraft)
        assertEquals(200.0, vm.dashboardMetrics.value.todayExpenses, 0.01)

        // 7. Load & clear demo data preserves real transactions
        vm.loadSampleData()
        assertTrue(repo.transactionsFlow.value.any { it.sampleData })
        vm.clearSampleData()
        assertTrue(repo.transactionsFlow.value.none { it.sampleData })
        assertEquals(4, repo.transactionsFlow.value.size)
        assertTrue(spokenMessages.isNotEmpty())

        metricsCollector.cancel()
    }
}
