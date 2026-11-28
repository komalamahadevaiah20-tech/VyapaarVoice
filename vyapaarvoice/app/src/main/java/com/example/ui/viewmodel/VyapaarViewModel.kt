package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CustomerCredit
import com.example.data.model.DailyChartPoint
import com.example.data.model.DashboardMetrics
import com.example.data.model.InventoryProduct
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserSettings
import com.example.data.model.VoiceLanguage
import com.example.data.repository.BusinessRepository
import com.example.domain.ParsedTransactionDraft
import com.example.domain.VoiceCommandParser
import com.example.domain.VoiceParseResult
import com.example.domain.VoiceQueryIntent
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class VoiceAssistantUiState(
    val selectedLanguage: VoiceLanguage = VoiceLanguage.ENGLISH,
    val recognizedText: String = "",
    val pendingDraft: ParsedTransactionDraft? = null,
    val isEditingDraft: Boolean = false,
    val clarificationMessage: String? = null,
    val assistantResponse: String? = null,
    val lastSavedBanner: String? = null,
    val isSaving: Boolean = false
)

class VyapaarViewModel(
    private val repository: BusinessRepository,
    private val currentUserId: String,
    private val onSpeak: (message: String, language: VoiceLanguage, enabled: Boolean) -> Unit = { _, _, _ -> }
) : ViewModel() {

    val settingsState: StateFlow<UiState<UserSettings>> = repository.observeSettings(currentUserId)
        .map<UserSettings?, UiState<UserSettings>> { UiState.Success(it ?: UserSettings(userId = currentUserId)) }
        .catch { error -> emit(unwrapFirestoreError(error, "Failed to load settings")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val transactionsState: StateFlow<UiState<List<TransactionRecord>>> = repository.observeTransactions(currentUserId)
        .map<List<TransactionRecord>, UiState<List<TransactionRecord>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError(error, "Failed to load transactions")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val productsState: StateFlow<UiState<List<InventoryProduct>>> = repository.observeProducts(currentUserId)
        .map<List<InventoryProduct>, UiState<List<InventoryProduct>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError(error, "Failed to load inventory")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val customersState: StateFlow<UiState<List<CustomerCredit>>> = repository.observeCustomers(currentUserId)
        .map<List<CustomerCredit>, UiState<List<CustomerCredit>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError(error, "Failed to load customer credit")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        transactionsState,
        productsState,
        customersState
    ) { txState, prodState, custState ->
        val txs = (txState as? UiState.Success)?.data ?: emptyList()
        val prods = (prodState as? UiState.Success)?.data ?: emptyList()
        val custs = (custState as? UiState.Success)?.data ?: emptyList()
        computeDashboardMetrics(txs, prods, custs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DashboardMetrics()
    )

    private val _voiceState = MutableStateFlow(VoiceAssistantUiState())
    val voiceState: StateFlow<VoiceAssistantUiState> = _voiceState.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var hasSyncedInitialLanguage = false
    private var userManuallySelectedLanguage = false

    init {
        viewModelScope.launch {
            settingsState.collect { state ->
                if (state is UiState.Success && !hasSyncedInitialLanguage && !userManuallySelectedLanguage) {
                    hasSyncedInitialLanguage = true
                    val prefLang = VoiceLanguage.fromTag(state.data.preferredLanguage)
                    _voiceState.value = _voiceState.value.copy(selectedLanguage = prefLang)
                }
            }
        }
    }

    fun selectLanguage(language: VoiceLanguage) {
        userManuallySelectedLanguage = true
        _voiceState.value = _voiceState.value.copy(selectedLanguage = language)
        val current = (settingsState.value as? UiState.Success)?.data ?: UserSettings(userId = currentUserId)
        viewModelScope.launch {
            repository.saveSettings(
                currentUserId,
                current.copy(preferredLanguage = language.localeTag)
            )
        }
    }

    fun updateSettings(shopName: String, language: VoiceLanguage, ttsEnabled: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveSettings(
                currentUserId,
                UserSettings(
                    userId = currentUserId,
                    shopName = shopName,
                    preferredLanguage = language.localeTag,
                    ttsEnabled = ttsEnabled
                )
            )
            _isBusy.value = false
            _actionMessage.value = if (result.isSuccess) {
                "Settings saved."
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "Failed to save settings."
            }
        }
    }

    fun processVoiceOrTextInput(input: String) {
        val lang = _voiceState.value.selectedLanguage
        val ttsEnabled = (settingsState.value as? UiState.Success)?.data?.ttsEnabled ?: true

        when (val result = VoiceCommandParser.parse(input, lang)) {
            is VoiceParseResult.TransactionConfirmation -> {
                val confirmation = result.draft.confirmationPrompt()
                _voiceState.value = _voiceState.value.copy(
                    recognizedText = input,
                    pendingDraft = result.draft,
                    isEditingDraft = false,
                    clarificationMessage = null,
                    assistantResponse = confirmation,
                    lastSavedBanner = null
                )
                onSpeak(confirmation, lang, ttsEnabled)
            }
            is VoiceParseResult.AnalyticsQuery -> {
                val reply = buildAnalyticsReply(result.intent)
                _voiceState.value = _voiceState.value.copy(
                    recognizedText = input,
                    pendingDraft = null,
                    isEditingDraft = false,
                    clarificationMessage = null,
                    assistantResponse = reply,
                    lastSavedBanner = null
                )
                onSpeak(reply, lang, ttsEnabled)
            }
            is VoiceParseResult.NeedsClarification -> {
                _voiceState.value = _voiceState.value.copy(
                    recognizedText = input,
                    pendingDraft = null,
                    isEditingDraft = false,
                    clarificationMessage = result.message,
                    assistantResponse = null,
                    lastSavedBanner = null
                )
                onSpeak(result.message, lang, ttsEnabled)
            }
        }
    }

    fun openDraftEditor() {
        if (_voiceState.value.pendingDraft != null) {
            _voiceState.value = _voiceState.value.copy(isEditingDraft = true)
        }
    }

    fun closeDraftEditor() {
        _voiceState.value = _voiceState.value.copy(isEditingDraft = false)
    }

    fun updatePendingDraft(updated: ParsedTransactionDraft) {
        _voiceState.value = _voiceState.value.copy(
            pendingDraft = updated,
            isEditingDraft = false,
            assistantResponse = updated.confirmationPrompt()
        )
    }

    fun cancelPendingDraft() {
        _voiceState.value = _voiceState.value.copy(
            pendingDraft = null,
            isEditingDraft = false,
            clarificationMessage = null,
            assistantResponse = "Transaction cancelled. Nothing was saved."
        )
    }

    fun confirmAndSavePendingDraft() {
        val draft = _voiceState.value.pendingDraft ?: return
        val lang = _voiceState.value.selectedLanguage
        val ttsEnabled = (settingsState.value as? UiState.Success)?.data?.ttsEnabled ?: true

        viewModelScope.launch {
            _voiceState.value = _voiceState.value.copy(isSaving = true)
            val result = repository.confirmAndSaveTransaction(currentUserId, draft)
            if (result.isSuccess) {
                val saved = result.getOrThrow()
                val msg = "Saved ${saved.transactionType().label}: ${saved.partyOrProduct} for ₹${formatWholeOrDecimal(saved.amount)}."
                _voiceState.value = _voiceState.value.copy(
                    pendingDraft = null,
                    isEditingDraft = false,
                    isSaving = false,
                    clarificationMessage = null,
                    lastSavedBanner = msg,
                    assistantResponse = msg
                )
                onSpeak(msg, lang, ttsEnabled)
            } else {
                val err = result.exceptionOrNull()?.localizedMessage ?: "Failed to save transaction."
                _voiceState.value = _voiceState.value.copy(
                    isSaving = false,
                    clarificationMessage = err
                )
            }
        }
    }

    fun saveManualTransaction(draft: ParsedTransactionDraft) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.confirmAndSaveTransaction(currentUserId, draft)
            _isBusy.value = false
            _actionMessage.value = if (result.isSuccess) {
                "Saved ${draft.type.label} for ₹${formatWholeOrDecimal(draft.amount)}."
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "Failed to save transaction."
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            val result = repository.deleteTransaction(currentUserId, transactionId)
            _actionMessage.value = if (result.isSuccess) "Transaction deleted." else result.exceptionOrNull()?.localizedMessage
        }
    }

    fun upsertProduct(product: InventoryProduct) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.upsertProduct(currentUserId, product)
            _isBusy.value = false
            _actionMessage.value = if (result.isSuccess) {
                "Saved product ${product.name}."
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "Failed to save product."
            }
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            val result = repository.deleteProduct(currentUserId, productId)
            _actionMessage.value = if (result.isSuccess) "Product removed." else result.exceptionOrNull()?.localizedMessage
        }
    }

    fun upsertCustomer(customer: CustomerCredit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.upsertCustomer(currentUserId, customer)
            _isBusy.value = false
            _actionMessage.value = if (result.isSuccess) {
                "Saved customer ${customer.name}."
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "Failed to save customer."
            }
        }
    }

    fun recordCustomerCreditAction(
        customerName: String,
        amount: Double,
        isPayment: Boolean,
        description: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.recordCustomerCreditAction(
                userId = currentUserId,
                customerName = customerName,
                amount = amount,
                isPayment = isPayment,
                description = description
            )
            _isBusy.value = false
            _actionMessage.value = if (result.isSuccess) {
                if (isPayment) "Recorded ₹${formatWholeOrDecimal(amount)} payment from $customerName."
                else "Added ₹${formatWholeOrDecimal(amount)} pending udhaar for $customerName."
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "Failed to update customer credit."
            }
        }
    }

    fun deleteCustomer(customerId: String) {
        viewModelScope.launch {
            val result = repository.deleteCustomer(currentUserId, customerId)
            _actionMessage.value = if (result.isSuccess) "Customer removed." else result.exceptionOrNull()?.localizedMessage
        }
    }

    fun loadSampleData() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.loadSampleData(currentUserId)
            _isBusy.value = false
            _actionMessage.value = if (result.isSuccess) {
                "Loaded demonstration grocery shop data (marked as DEMO)."
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "Could not load sample data."
            }
        }
    }

    fun clearSampleData() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.clearSampleData(currentUserId)
            _isBusy.value = false
            _actionMessage.value = if (result.isSuccess) {
                "Cleared all demonstration records."
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "Could not clear sample data."
            }
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun readDailySummaryAloud() {
        val metrics = dashboardMetrics.value
        val lang = _voiceState.value.selectedLanguage
        val ttsEnabled = (settingsState.value as? UiState.Success)?.data?.ttsEnabled ?: true
        val summary = "Your total sales today are ${formatWholeOrDecimal(metrics.todaySales)} rupees, " +
            "expenses are ${formatWholeOrDecimal(metrics.todayExpenses)} rupees, " +
            "and estimated profit is ${formatWholeOrDecimal(metrics.estimatedProfit)} rupees."
        _voiceState.value = _voiceState.value.copy(assistantResponse = summary)
        onSpeak(summary, lang, ttsEnabled)
    }

    private fun buildAnalyticsReply(intent: VoiceQueryIntent): String {
        val metrics = dashboardMetrics.value
        return when (intent) {
            VoiceQueryIntent.TODAY_SALES -> {
                "Your total sales today are ${formatWholeOrDecimal(metrics.todaySales)} rupees."
            }
            VoiceQueryIntent.TODAY_PROFIT -> {
                val profit = metrics.estimatedProfit
                if (profit >= 0) {
                    "Your estimated profit today is ${formatWholeOrDecimal(profit)} rupees, based on ${formatWholeOrDecimal(metrics.todaySales)} rupees in sales and ${formatWholeOrDecimal(metrics.todayExpenses)} rupees in expenses."
                } else {
                    "Today's expenses exceed sales by ${formatWholeOrDecimal(-profit)} rupees."
                }
            }
            VoiceQueryIntent.LOW_STOCK -> {
                val low = metrics.lowStockProducts
                if (low.isEmpty()) {
                    "All ${metrics.totalProductsCount} inventory products are well stocked above minimum levels."
                } else {
                    val names = low.take(4).joinToString(", ") { "${it.name} (${it.quantity} ${it.unit})" }
                    "${low.size} products are running low: $names."
                }
            }
            VoiceQueryIntent.PENDING_PAYMENTS -> {
                val top = metrics.topCustomers.filter { it.pendingBalance > 0 }
                if (top.isEmpty()) {
                    "No customers have pending payments right now."
                } else {
                    val first = top.first()
                    "Total pending customer payments are ${formatWholeOrDecimal(metrics.totalPendingCredit)} rupees. ${first.name} has ${formatWholeOrDecimal(first.pendingBalance)} rupees pending."
                }
            }
        }
    }

    private fun computeDashboardMetrics(
        transactions: List<TransactionRecord>,
        products: List<InventoryProduct>,
        customers: List<CustomerCredit>
    ): DashboardMetrics {
        val startOfToday = startOfDayMillis(System.currentTimeMillis(), 0)
        val todayTxs = transactions.filter { it.timestampMillis >= startOfToday }

        val todaySales = todayTxs
            .filter { it.transactionType() == TransactionType.SALE }
            .sumOf { it.amount }
        val todayExpenses = todayTxs
            .filter { it.transactionType() == TransactionType.EXPENSE }
            .sumOf { it.amount }
        val estimatedProfit = todaySales - todayExpenses
        val totalPending = customers.sumOf { it.pendingBalance }
        val lowStock = products.filter { it.lowStock() }

        // Build 7-day chart from oldest (6 days ago) to today
        val dayFmt = SimpleDateFormat("EEE", Locale.US)
        val sevenDays = (6 downTo 0).map { daysAgo ->
            val dayStart = startOfDayMillis(System.currentTimeMillis(), -daysAgo)
            val dayEnd = dayStart + 86_400_000L
            val dayTxs = transactions.filter { it.timestampMillis in dayStart until dayEnd }
            val sales = dayTxs.filter { it.transactionType() == TransactionType.SALE }.sumOf { it.amount }
            val expenses = dayTxs.filter { it.transactionType() == TransactionType.EXPENSE }.sumOf { it.amount }
            DailyChartPoint(
                dayLabel = if (daysAgo == 0) "Today" else dayFmt.format(Date(dayStart)),
                sales = sales,
                expenses = expenses
            )
        }

        return DashboardMetrics(
            todaySales = todaySales,
            todayExpenses = todayExpenses,
            estimatedProfit = estimatedProfit,
            totalPendingCredit = totalPending,
            activeCreditCustomersCount = customers.count { it.pendingBalance > 0 },
            totalProductsCount = products.size,
            lowStockProducts = lowStock,
            recentTransactions = transactions.take(5),
            topCustomers = customers.sortedByDescending { it.pendingBalance }.take(4),
            sevenDayChart = sevenDays
        )
    }

    private fun startOfDayMillis(nowMillis: Long, dayOffset: Int): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, dayOffset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun formatWholeOrDecimal(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value)

    private fun <T> unwrapFirestoreError(error: Throwable, fallback: String): UiState<T> {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallback, rootError)
        return UiState.Error(rootError.localizedMessage ?: fallback)
    }

    private companion object {
        const val TAG = "VyapaarVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
