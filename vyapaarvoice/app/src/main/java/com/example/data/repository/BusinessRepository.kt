package com.example.data.repository

import com.example.data.model.CustomerCredit
import com.example.data.model.InventoryProduct
import com.example.data.model.TransactionRecord
import com.example.data.model.UserSettings
import com.example.domain.ParsedTransactionDraft
import kotlinx.coroutines.flow.Flow

interface BusinessRepository {
    fun observeSettings(userId: String): Flow<UserSettings?>
    fun observeTransactions(userId: String): Flow<List<TransactionRecord>>
    fun observeProducts(userId: String): Flow<List<InventoryProduct>>
    fun observeCustomers(userId: String): Flow<List<CustomerCredit>>

    suspend fun saveSettings(userId: String, settings: UserSettings): Result<Unit>
    suspend fun confirmAndSaveTransaction(userId: String, draft: ParsedTransactionDraft): Result<TransactionRecord>
    suspend fun updateTransaction(userId: String, tx: TransactionRecord): Result<Unit>
    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit>

    suspend fun upsertProduct(userId: String, product: InventoryProduct): Result<Unit>
    suspend fun deleteProduct(userId: String, productId: String): Result<Unit>

    suspend fun upsertCustomer(userId: String, customer: CustomerCredit): Result<Unit>
    suspend fun recordCustomerCreditAction(
        userId: String,
        customerName: String,
        amount: Double,
        isPayment: Boolean,
        description: String
    ): Result<Unit>
    suspend fun deleteCustomer(userId: String, customerId: String): Result<Unit>

    suspend fun loadSampleData(userId: String): Result<Unit>
    suspend fun clearSampleData(userId: String): Result<Unit>
}
