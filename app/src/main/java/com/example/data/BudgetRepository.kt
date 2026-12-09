package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BudgetRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireMatchingUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user operation." }
        return uid
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireMatchingUserId(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeTransactionsForMonth(
        userId: String,
        monthKey: String
    ): Flow<List<TransactionRecord>> = flow {
        val uid = requireMatchingUserId(userId)
        val path = "users/$uid/transactions"
        emitAll(
            db.collection("users").document(uid).collection("transactions")
                .whereEqualTo("monthKey", monthKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TransactionRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<TransactionRecord> { it.transactionDateMillis }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBudgetsForMonth(
        userId: String,
        monthKey: String
    ): Flow<List<CategoryBudget>> = flow {
        val uid = requireMatchingUserId(userId)
        val path = "users/$uid/budgets"
        emitAll(
            db.collection("users").document(uid).collection("budgets")
                .whereEqualTo("monthKey", monthKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CategoryBudget::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.resolvedCategory().displayName }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireMatchingUserId(userId)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "currencyCode" to SupportedCurrency.USD.code,
                    "monthlyIncomeGoalCents" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCurrency(
        userId: String,
        currency: SupportedCurrency,
        fallbackDisplayName: String = ""
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireMatchingUserId(userId)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "currencyCode" to currency.code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to fallbackDisplayName.trim().take(80),
                    "currencyCode" to currency.code,
                    "monthlyIncomeGoalCents" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addTransaction(
        userId: String,
        title: String,
        type: TransactionType,
        category: BudgetCategory,
        amountCents: Long,
        transactionDateMillis: Long,
        note: String?
    ): Result<Unit> {
        var docPath = "users/$userId/transactions"
        return try {
            val uid = requireMatchingUserId(userId)
            val cleanTitle = title.trim()
            require(cleanTitle.length in 1..80) { "Title must be between 1 and 80 characters." }
            require(category.type == type) { "Category must match transaction type." }
            require(amountCents in 1L..100_000_000_000L) { "Amount must be positive." }
            require(transactionDateMillis in 1L..4_102_444_800_000L) { "Invalid transaction date." }
            val cleanNote = note?.trim()?.take(240)?.takeIf { it.isNotEmpty() }
            val monthKey = BudgetFormatters.monthKeyFromMillis(transactionDateMillis)

            val docRef = db.collection("users").document(uid).collection("transactions").document()
            docPath = docRef.path

            val rawPayload: Map<String, Any?> = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "type" to type.name,
                "category" to category.name,
                "amountCents" to amountCents,
                "monthKey" to monthKey,
                "transactionDateMillis" to transactionDateMillis,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(
        userId: String,
        transactionId: String,
        title: String,
        type: TransactionType,
        category: BudgetCategory,
        amountCents: Long,
        transactionDateMillis: Long,
        note: String?
    ): Result<Unit> {
        val docPath = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireMatchingUserId(userId)
            require(transactionId.isNotBlank()) { "Transaction ID must not be blank." }
            val cleanTitle = title.trim()
            require(cleanTitle.length in 1..80) { "Title must be between 1 and 80 characters." }
            require(category.type == type) { "Category must match transaction type." }
            require(amountCents in 1L..100_000_000_000L) { "Amount must be positive." }
            require(transactionDateMillis in 1L..4_102_444_800_000L) { "Invalid transaction date." }
            val cleanNote = note?.trim()?.take(240)?.takeIf { it.isNotEmpty() }
            val monthKey = BudgetFormatters.monthKeyFromMillis(transactionDateMillis)

            val docRef = db.collection("users").document(uid)
                .collection("transactions").document(transactionId)

            val updates = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "type" to type.name,
                "category" to category.name,
                "amountCents" to amountCents,
                "monthKey" to monthKey,
                "transactionDateMillis" to transactionDateMillis,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            updates["note"] = cleanNote ?: FieldValue.delete()

            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        val docPath = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireMatchingUserId(userId)
            require(transactionId.isNotBlank()) { "Transaction ID must not be blank." }
            db.collection("users").document(uid)
                .collection("transactions").document(transactionId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertBudget(
        userId: String,
        category: BudgetCategory,
        monthKey: String,
        limitCents: Long
    ): Result<Unit> {
        val budgetId = "${monthKey}_${category.name}"
        val docPath = "users/$userId/budgets/$budgetId"
        return try {
            val uid = requireMatchingUserId(userId)
            require(category.type == TransactionType.EXPENSE) { "Budgets apply to expense categories only." }
            require(limitCents in 1L..100_000_000_000L) { "Budget limit must be positive." }
            require(MONTH_KEY_REGEX.matches(monthKey)) { "Invalid month key format." }

            val docRef = db.collection("users").document(uid)
                .collection("budgets").document(budgetId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "limitCents" to limitCents,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "category" to category.name,
                    "monthKey" to monthKey,
                    "limitCents" to limitCents,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit> {
        val docPath = "users/$userId/budgets/$budgetId"
        return try {
            val uid = requireMatchingUserId(userId)
            require(budgetId.isNotBlank()) { "Budget ID must not be blank." }
            db.collection("users").document(uid)
                .collection("budgets").document(budgetId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private companion object {
        val MONTH_KEY_REGEX = Regex("^[0-9]{4}-(0[1-9]|1[0-2])$")
    }
}
