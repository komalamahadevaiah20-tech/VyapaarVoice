package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TransactionType(val label: String) {
    SALE("Sale"),
    EXPENSE("Expense"),
    CREDIT_ADDED("Credit Added"),
    CREDIT_PAYMENT("Credit Payment");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: SALE
    }
}

enum class VoiceLanguage(
    val localeTag: String,
    val displayName: String,
    val shortBadge: String,
    val nativeLabel: String
) {
    ENGLISH("en-IN", "English (India)", "EN", "English"),
    HINDI("hi-IN", "Hindi (भारत)", "HI", "हिन्दी"),
    KANNADA("kn-IN", "Kannada (ಕರ್ನಾಟಕ)", "KN", "ಕನ್ನಡ");

    companion object {
        fun fromTag(tag: String?): VoiceLanguage =
            entries.firstOrNull { it.localeTag == tag } ?: ENGLISH
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserSettings(
    val userId: String = "",
    val shopName: String = "Bharat Kirana Store",
    val preferredLanguage: String = VoiceLanguage.ENGLISH.localeTag,
    val ttsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TransactionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.SALE.name,
    val partyOrProduct: String = "",
    val customerName: String = "",
    val quantity: Long = 0L,
    val unit: String = "",
    val amount: Double = 0.0,
    val description: String = "",
    val languageCode: String = VoiceLanguage.ENGLISH.localeTag,
    val sampleData: Boolean = false,
    val timestampMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun transactionType(): TransactionType = TransactionType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class InventoryProduct(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val quantity: Long = 0L,
    val minStockLevel: Long = 5L,
    val sellingPrice: Double = 0.0,
    val unit: String = "pcs",
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun lowStock(): Boolean = quantity <= minStockLevel
}

@Keep
@IgnoreExtraProperties
data class CustomerCredit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val pendingBalance: Double = 0.0,
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class DailyChartPoint(
    val dayLabel: String,
    val sales: Double,
    val expenses: Double
)

data class DashboardMetrics(
    val todaySales: Double = 0.0,
    val todayExpenses: Double = 0.0,
    val estimatedProfit: Double = 0.0,
    val totalPendingCredit: Double = 0.0,
    val activeCreditCustomersCount: Int = 0,
    val totalProductsCount: Int = 0,
    val lowStockProducts: List<InventoryProduct> = emptyList(),
    val recentTransactions: List<TransactionRecord> = emptyList(),
    val topCustomers: List<CustomerCredit> = emptyList(),
    val sevenDayChart: List<DailyChartPoint> = emptyList()
)
