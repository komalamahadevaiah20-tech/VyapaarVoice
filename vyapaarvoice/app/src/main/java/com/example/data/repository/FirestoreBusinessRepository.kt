package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CustomerCredit
import com.example.data.model.InventoryProduct
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.data.model.UserSettings
import com.example.data.model.VoiceLanguage
import com.example.domain.ParsedTransactionDraft
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import java.util.Locale

class FirestoreBusinessRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : BusinessRepository {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun txCol(uid: String) = userDoc(uid).collection("transactions")
    private fun prodCol(uid: String) = userDoc(uid).collection("products")
    private fun custCol(uid: String) = userDoc(uid).collection("customers")

    override fun observeSettings(userId: String): Flow<UserSettings?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    override fun observeTransactions(userId: String): Flow<List<TransactionRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/transactions"
        emitAll(
            txCol(uid)
                .orderBy("timestampMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TransactionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    override fun observeProducts(userId: String): Flow<List<InventoryProduct>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/products"
        emitAll(
            prodCol(uid)
                .orderBy("name", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(InventoryProduct::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    override fun observeCustomers(userId: String): Flow<List<CustomerCredit>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/customers"
        emitAll(
            custCol(uid)
                .orderBy("pendingBalance", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CustomerCredit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    override suspend fun saveSettings(userId: String, settings: UserSettings): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val cleanShopName = settings.shopName.trim().take(60).ifBlank { "My Kirana Store" }
            val validLang = VoiceLanguage.fromTag(settings.preferredLanguage).localeTag
            val existing = userDoc(uid).get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "shopName" to cleanShopName,
                    "preferredLanguage" to validLang,
                    "ttsEnabled" to settings.ttsEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userDoc(uid).set(payload).await()
            } else {
                userDoc(uid).update(
                    mapOf(
                        "shopName" to cleanShopName,
                        "preferredLanguage" to validLang,
                        "ttsEnabled" to settings.ttsEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun confirmAndSaveTransaction(
        userId: String,
        draft: ParsedTransactionDraft
    ): Result<TransactionRecord> {
        var path = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
            require(draft.amount > 0.0 && draft.amount <= 100000000.0) { "Amount must be greater than ₹0" }
            val party = draft.partyOrProduct.trim().take(100)
            require(party.isNotBlank()) { "Product or customer name is required" }

            val nowMillis = System.currentTimeMillis()
            val docRef = txCol(uid).document()
            path = docRef.path

            val cleanCustomer = draft.customerName.trim().take(80).takeIf { it.isNotBlank() }
            val cleanUnit = draft.unit.trim().take(30).takeIf { it.isNotBlank() }
            val cleanQty = draft.quantity.coerceIn(0L, 1000000L)
            val cleanDesc = draft.description.trim().take(300)

            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "type" to draft.type.name,
                "partyOrProduct" to party,
                "customerName" to cleanCustomer,
                "quantity" to cleanQty,
                "unit" to cleanUnit,
                "amount" to draft.amount,
                "description" to cleanDesc,
                "languageCode" to draft.language.localeTag,
                "sampleData" to false,
                "timestampMillis" to nowMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()

            // Side effect 1: Adjust inventory stock on SALE when matching product exists
            if (draft.type == TransactionType.SALE && cleanQty > 0L) {
                adjustMatchingProductStock(uid, party, cleanQty)
            }

            // Side effect 2: Update customer pending balance on CREDIT_ADDED / CREDIT_PAYMENT
            if (draft.type == TransactionType.CREDIT_ADDED || draft.type == TransactionType.CREDIT_PAYMENT) {
                val targetCustomer = cleanCustomer ?: party
                adjustCustomerBalance(
                    uid = uid,
                    customerName = targetCustomer,
                    delta = if (draft.type == TransactionType.CREDIT_ADDED) draft.amount else -draft.amount
                )
            }

            Result.success(
                TransactionRecord(
                    id = docRef.id,
                    userId = uid,
                    type = draft.type.name,
                    partyOrProduct = party,
                    customerName = cleanCustomer ?: "",
                    quantity = cleanQty,
                    unit = cleanUnit ?: "",
                    amount = draft.amount,
                    description = cleanDesc,
                    languageCode = draft.language.localeTag,
                    sampleData = false,
                    timestampMillis = nowMillis
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun adjustMatchingProductStock(uid: String, soldName: String, soldQty: Long) {
        val products = prodCol(uid).get().await()
            .toObjects(InventoryProduct::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val normalizedSold = soldName.trim().lowercase(Locale.ROOT)
        val match = products.firstOrNull { it.name.trim().lowercase(Locale.ROOT) == normalizedSold }
            ?: products.firstOrNull { product ->
                val pName = product.name.trim().lowercase(Locale.ROOT)
                pName.contains(normalizedSold) || normalizedSold.contains(pName)
            }
            ?: return
        val newQty = (match.quantity - soldQty).coerceAtLeast(0L)
        prodCol(uid).document(match.id).update(
            mapOf(
                "quantity" to newQty,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private suspend fun adjustCustomerBalance(uid: String, customerName: String, delta: Double) {
        val customers = custCol(uid).get().await()
            .toObjects(CustomerCredit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val existing = customers.firstOrNull {
            it.name.equals(customerName.trim(), ignoreCase = true)
        }
        if (existing != null) {
            val newBal = (existing.pendingBalance + delta).coerceAtLeast(0.0)
            custCol(uid).document(existing.id).update(
                mapOf(
                    "pendingBalance" to newBal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else if (delta > 0.0) {
            val newDoc = custCol(uid).document()
            newDoc.set(
                mapOf(
                    "userId" to uid,
                    "name" to customerName.trim().take(80),
                    "pendingBalance" to delta,
                    "sampleData" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    override suspend fun updateTransaction(userId: String, tx: TransactionRecord): Result<Unit> {
        val path = "users/$userId/transactions/${tx.id}"
        return try {
            val uid = requireUserId(userId)
            require(tx.id.isNotBlank()) { "Transaction ID is required" }
            require(tx.amount > 0.0 && tx.amount <= 100000000.0) { "Amount must be > 0" }
            val party = tx.partyOrProduct.trim().take(100)
            require(party.isNotBlank()) { "Product or customer name is required" }

            val updates = mapOf<String, Any?>(
                "type" to TransactionType.fromRaw(tx.type).name,
                "partyOrProduct" to party,
                "customerName" to tx.customerName.trim().take(80).takeIf { it.isNotBlank() },
                "quantity" to tx.quantity.coerceIn(0L, 1000000L),
                "unit" to tx.unit.trim().take(30).takeIf { it.isNotBlank() },
                "amount" to tx.amount,
                "description" to tx.description.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            txCol(uid).document(tx.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        val path = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId(userId)
            require(transactionId.isNotBlank()) { "Transaction ID is required" }
            txCol(uid).document(transactionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun upsertProduct(userId: String, product: InventoryProduct): Result<Unit> {
        var path = "users/$userId/products"
        return try {
            val uid = requireUserId(userId)
            val cleanName = product.name.trim().take(80)
            require(cleanName.isNotBlank()) { "Product name is required" }
            val cleanUnit = product.unit.trim().take(30).ifBlank { "pcs" }
            val cleanQty = product.quantity.coerceIn(0L, 1000000L)
            val cleanMin = product.minStockLevel.coerceIn(0L, 1000000L)
            val cleanPrice = product.sellingPrice.coerceIn(0.0, 10000000.0)

            if (product.id.isBlank()) {
                val docRef = prodCol(uid).document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "quantity" to cleanQty,
                        "minStockLevel" to cleanMin,
                        "sellingPrice" to cleanPrice,
                        "unit" to cleanUnit,
                        "sampleData" to product.sampleData,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                path = "users/$uid/products/${product.id}"
                prodCol(uid).document(product.id).update(
                    mapOf(
                        "name" to cleanName,
                        "quantity" to cleanQty,
                        "minStockLevel" to cleanMin,
                        "sellingPrice" to cleanPrice,
                        "unit" to cleanUnit,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteProduct(userId: String, productId: String): Result<Unit> {
        val path = "users/$userId/products/$productId"
        return try {
            val uid = requireUserId(userId)
            require(productId.isNotBlank())
            prodCol(uid).document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun upsertCustomer(userId: String, customer: CustomerCredit): Result<Unit> {
        var path = "users/$userId/customers"
        return try {
            val uid = requireUserId(userId)
            val cleanName = customer.name.trim().take(80)
            require(cleanName.isNotBlank()) { "Customer name is required" }
            val cleanPhone = customer.phone.trim().take(20).takeIf { it.isNotBlank() }
            val cleanBal = customer.pendingBalance.coerceIn(0.0, 100000000.0)

            if (customer.id.isBlank()) {
                val docRef = custCol(uid).document()
                path = docRef.path
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "name" to cleanName,
                    "phone" to cleanPhone,
                    "pendingBalance" to cleanBal,
                    "sampleData" to customer.sampleData,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            } else {
                path = "users/$uid/customers/${customer.id}"
                val updates = mapOf<String, Any?>(
                    "name" to cleanName,
                    "phone" to cleanPhone,
                    "pendingBalance" to cleanBal,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                custCol(uid).document(customer.id).update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun recordCustomerCreditAction(
        userId: String,
        customerName: String,
        amount: Double,
        isPayment: Boolean,
        description: String
    ): Result<Unit> {
        val draft = ParsedTransactionDraft(
            type = if (isPayment) TransactionType.CREDIT_PAYMENT else TransactionType.CREDIT_ADDED,
            partyOrProduct = customerName.trim(),
            customerName = customerName.trim(),
            quantity = 0L,
            unit = "",
            amount = amount,
            description = description.ifBlank {
                if (isPayment) "Received ₹${amount.toInt()} from $customerName"
                else "Added ₹${amount.toInt()} pending udhaar for $customerName"
            },
            language = VoiceLanguage.ENGLISH
        )
        return confirmAndSaveTransaction(userId, draft).map { }
    }

    override suspend fun deleteCustomer(userId: String, customerId: String): Result<Unit> {
        val path = "users/$userId/customers/$customerId"
        return try {
            val uid = requireUserId(userId)
            require(customerId.isNotBlank())
            custCol(uid).document(customerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun loadSampleData(userId: String): Result<Unit> {
        val path = "users/$userId/sampleData"
        return try {
            val uid = requireUserId(userId)
            // Clear existing sample records first so demo data doesn't duplicate
            clearSampleData(uid).getOrThrow()

            val batch = db.batch()
            val cal = Calendar.getInstance()
            val todayMillis = cal.timeInMillis
            val dayMs = 86_400_000L

            val sampleProducts = listOf(
                Triple("Nandini Milk Packets", 4L to 10L, 30.0 to "packets"),
                Triple("Toor Dal (Arhar)", 3L to 8L, 145.0 to "kg"),
                Triple("Sona Masoori Rice", 28L to 10L, 62.0 to "kg"),
                Triple("Sunflower Cooking Oil", 5L to 6L, 150.0 to "liters"),
                Triple("Tata Salt 1kg", 22L to 8L, 28.0 to "packets"),
                Triple("Parle-G Family Pack", 18L to 5L, 50.0 to "packets"),
                Triple("Aashirvaad Atta 5kg", 2L to 4L, 240.0 to "bags")
            )
            sampleProducts.forEachIndexed { idx, (name, stockPair, priceUnit) ->
                val ref = prodCol(uid).document("demo_prod_$idx")
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "name" to name,
                        "quantity" to stockPair.first,
                        "minStockLevel" to stockPair.second,
                        "sellingPrice" to priceUnit.first,
                        "unit" to priceUnit.second,
                        "sampleData" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val sampleCustomers = listOf(
                Triple("Ramesh Shetty", "9845012345", 850.0),
                Triple("Kavitha Devi", "9880145678", 420.0),
                Triple("Suresh Kumar", "9741298765", 1250.0),
                Triple("Anitha Sharma", "9900234567", 180.0)
            )
            sampleCustomers.forEachIndexed { idx, (name, phone, bal) ->
                val ref = custCol(uid).document("demo_cust_$idx")
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "name" to name,
                        "phone" to phone,
                        "pendingBalance" to bal,
                        "sampleData" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            data class DemoTx(
                val type: TransactionType,
                val party: String,
                val qty: Long,
                val unit: String,
                val amt: Double,
                val desc: String,
                val daysAgo: Int,
                val customer: String = ""
            )

            val demoTxs = listOf(
                DemoTx(TransactionType.SALE, "Nandini Milk Packets", 18, "packets", 540.0, "Morning dairy counter sale (Demo)", 0),
                DemoTx(TransactionType.SALE, "Sona Masoori Rice", 15, "kg", 930.0, "Bulk rice sale to hostel (Demo)", 0),
                DemoTx(TransactionType.SALE, "Sunflower Cooking Oil", 6, "liters", 900.0, "Cooking oil afternoon sale (Demo)", 0),
                DemoTx(TransactionType.EXPENSE, "Auto Transport", 0, "", 220.0, "Market mandi vegetable delivery (Demo)", 0),
                DemoTx(TransactionType.CREDIT_ADDED, "Ramesh Shetty", 0, "", 350.0, "Monthly ration udhaar (Demo)", 0, "Ramesh Shetty"),
                DemoTx(TransactionType.CREDIT_PAYMENT, "Kavitha Devi", 0, "", 300.0, "UPI credit settlement (Demo)", 0, "Kavitha Devi"),
                DemoTx(TransactionType.SALE, "Aashirvaad Atta 5kg", 8, "bags", 1920.0, "Atta stock sale (Demo)", 1),
                DemoTx(TransactionType.EXPENSE, "Shop Electricity Bill", 0, "", 650.0, "BESCOM monthly bill (Demo)", 1),
                DemoTx(TransactionType.SALE, "Toor Dal (Arhar)", 12, "kg", 1740.0, "Grocery dal sale (Demo)", 2),
                DemoTx(TransactionType.EXPENSE, "Packaging Bags", 0, "", 180.0, "Paper carry bags bundle (Demo)", 2),
                DemoTx(TransactionType.SALE, "Parle-G & Snacks", 25, "packets", 1250.0, "Evening tea snacks sale (Demo)", 3),
                DemoTx(TransactionType.SALE, "Morning Kirana Basket", 14, "pcs", 1680.0, "Walk-in retail sales (Demo)", 4),
                DemoTx(TransactionType.EXPENSE, "Wholesale Restock Fee", 0, "", 480.0, "Loading & tempo charges (Demo)", 4),
                DemoTx(TransactionType.SALE, "Dairy & Staples", 20, "pcs", 2150.0, "Weekend rush sales (Demo)", 5),
                DemoTx(TransactionType.SALE, "Festival Groceries", 16, "pcs", 1890.0, "Dry fruits & sugar sale (Demo)", 6),
                DemoTx(TransactionType.EXPENSE, "Ice & Cold Storage", 0, "", 310.0, "Dairy cooler ice blocks (Demo)", 6)
            )

            demoTxs.forEachIndexed { idx, item ->
                val ref = txCol(uid).document("demo_tx_$idx")
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "type" to item.type.name,
                    "partyOrProduct" to item.party,
                    "customerName" to item.customer.takeIf { it.isNotBlank() },
                    "quantity" to item.qty,
                    "unit" to item.unit.takeIf { it.isNotBlank() },
                    "amount" to item.amt,
                    "description" to item.desc,
                    "languageCode" to VoiceLanguage.ENGLISH.localeTag,
                    "sampleData" to true,
                    "timestampMillis" to (todayMillis - item.daysAgo * dayMs - idx * 60_000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                batch.set(ref, payload)
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun clearSampleData(userId: String): Result<Unit> {
        val path = "users/$userId/clearSampleData"
        return try {
            val uid = requireUserId(userId)
            val batch = db.batch()
            txCol(uid).whereEqualTo("sampleData", true).get().await().documents.forEach { batch.delete(it.reference) }
            prodCol(uid).whereEqualTo("sampleData", true).get().await().documents.forEach { batch.delete(it.reference) }
            custCol(uid).whereEqualTo("sampleData", true).get().await().documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
