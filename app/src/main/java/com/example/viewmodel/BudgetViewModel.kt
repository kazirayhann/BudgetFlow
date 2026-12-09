package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BudgetCategory
import com.example.data.BudgetFormatters
import com.example.data.BudgetRepository
import com.example.data.CategoryBudget
import com.example.data.SupportedCurrency
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class CategorySpendSummary(
    val category: BudgetCategory,
    val spentCents: Long,
    val shareFraction: Float,
    val transactionCount: Int
)

data class BudgetProgressItem(
    val budget: CategoryBudget,
    val category: BudgetCategory,
    val spentCents: Long,
    val limitCents: Long
) {
    val remainingCents: Long get() = limitCents - spentCents
    val ratio: Float get() = if (limitCents > 0L) (spentCents.toFloat() / limitCents.toFloat()) else 0f
    val clampedProgress: Float get() = ratio.coerceIn(0f, 1f)
    val overBudget: Boolean get() = spentCents > limitCents
    val approachingLimit: Boolean get() = !overBudget && ratio >= 0.8f
}

data class DailySpendPoint(
    val dayOfMonth: Int,
    val spentCents: Long
)

data class MonthlyBudgetSnapshot(
    val monthKey: String,
    val currency: SupportedCurrency,
    val transactions: List<TransactionRecord>,
    val budgets: List<CategoryBudget>,
    val totalIncomeCents: Long,
    val totalExpenseCents: Long,
    val netBalanceCents: Long,
    val totalBudgetLimitCents: Long,
    val totalBudgetedSpentCents: Long,
    val categorySpending: List<CategorySpendSummary>,
    val budgetProgressList: List<BudgetProgressItem>,
    val unbudgetedCategories: List<BudgetCategory>,
    val dailySpending: List<DailySpendPoint>,
    val savingsRatePercent: Int?,
    val avgDailySpendCents: Long,
    val largestExpense: TransactionRecord?
)

enum class LedgerTypeFilter {
    ALL, EXPENSES, INCOME
}

data class LedgerFilterState(
    val query: String = "",
    val typeFilter: LedgerTypeFilter = LedgerTypeFilter.ALL,
    val categoryFilter: BudgetCategory? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetViewModel(
    private val repository: BudgetRepository,
    private val currentUserId: String,
    private val userDisplayName: String
) : ViewModel() {

    private val _selectedMonthKey = MutableStateFlow(BudgetFormatters.currentMonthKey())
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _retryTrigger = MutableStateFlow(0)

    private val _ledgerFilter = MutableStateFlow(LedgerFilterState())
    val ledgerFilter: StateFlow<LedgerFilterState> = _ledgerFilter.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val profileFlow = _retryTrigger
        .flatMapLatest {
            repository.observeUserProfile(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Profile observation failed, using defaults", firestoreError ?: error)
                    emit(null)
                }
        }

    val dashboardState: StateFlow<UiState<MonthlyBudgetSnapshot>> = combine(
        _selectedMonthKey,
        _retryTrigger
    ) { monthKey, _ -> monthKey }
        .flatMapLatest { monthKey ->
            combine(
                repository.observeTransactionsForMonth(currentUserId, monthKey),
                repository.observeBudgetsForMonth(currentUserId, monthKey),
                profileFlow
            ) { transactions, budgets, profile ->
                buildMonthlySnapshot(monthKey, transactions, budgets, profile)
            }
                .map<MonthlyBudgetSnapshot, UiState<MonthlyBudgetSnapshot>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing monthly budget data", rootError)
                    emit(UiState.Error(rootError.message ?: "Unable to sync budget data."))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, userDisplayName)
        }
    }

    fun shiftMonth(deltaMonths: Int) {
        _selectedMonthKey.value = BudgetFormatters.shiftMonthKey(_selectedMonthKey.value, deltaMonths)
    }

    fun jumpToCurrentMonth() {
        _selectedMonthKey.value = BudgetFormatters.currentMonthKey()
    }

    fun retrySync() {
        _retryTrigger.value += 1
    }

    fun updateSearchQuery(query: String) {
        _ledgerFilter.value = _ledgerFilter.value.copy(query = query)
    }

    fun updateTypeFilter(filter: LedgerTypeFilter) {
        val current = _ledgerFilter.value
        val resetCategory = current.categoryFilter?.let { cat ->
            when (filter) {
                LedgerTypeFilter.ALL -> cat
                LedgerTypeFilter.EXPENSES -> cat.takeIf { it.type == TransactionType.EXPENSE }
                LedgerTypeFilter.INCOME -> cat.takeIf { it.type == TransactionType.INCOME }
            }
        }
        _ledgerFilter.value = current.copy(typeFilter = filter, categoryFilter = resetCategory)
    }

    fun updateCategoryFilter(category: BudgetCategory?) {
        _ledgerFilter.value = _ledgerFilter.value.copy(categoryFilter = category)
    }

    fun clearFilters() {
        _ledgerFilter.value = LedgerFilterState()
    }

    fun saveTransaction(
        existingId: String?,
        title: String,
        type: TransactionType,
        category: BudgetCategory,
        amountCents: Long,
        transactionDateMillis: Long,
        note: String?,
        onSaved: () -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addTransaction(
                    userId = currentUserId,
                    title = title,
                    type = type,
                    category = category,
                    amountCents = amountCents,
                    transactionDateMillis = transactionDateMillis,
                    note = note
                )
            } else {
                repository.updateTransaction(
                    userId = currentUserId,
                    transactionId = existingId,
                    title = title,
                    type = type,
                    category = category,
                    amountCents = amountCents,
                    transactionDateMillis = transactionDateMillis,
                    note = note
                )
            }
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    val savedMonth = BudgetFormatters.monthKeyFromMillis(transactionDateMillis)
                    if (savedMonth != _selectedMonthKey.value) {
                        _selectedMonthKey.value = savedMonth
                    }
                    onSaved()
                    _snackbarEvents.tryEmit(
                        if (existingId.isNullOrBlank()) "Entry saved" else "Entry updated"
                    )
                },
                onFailure = { error ->
                    _snackbarEvents.tryEmit(error.localizedMessage ?: "Could not save entry.")
                }
            )
        }
    }

    fun deleteTransaction(transactionId: String, onDeleted: () -> Unit = {}) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteTransaction(currentUserId, transactionId)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    onDeleted()
                    _snackbarEvents.tryEmit("Entry deleted")
                },
                onFailure = { error ->
                    _snackbarEvents.tryEmit(error.localizedMessage ?: "Could not delete entry.")
                }
            )
        }
    }

    fun saveBudget(
        category: BudgetCategory,
        limitCents: Long,
        onSaved: () -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.upsertBudget(
                userId = currentUserId,
                category = category,
                monthKey = _selectedMonthKey.value,
                limitCents = limitCents
            )
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    onSaved()
                    _snackbarEvents.tryEmit("${category.displayName} budget updated")
                },
                onFailure = { error ->
                    _snackbarEvents.tryEmit(error.localizedMessage ?: "Could not save budget limit.")
                }
            )
        }
    }

    fun deleteBudget(budgetId: String, onDeleted: () -> Unit = {}) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteBudget(currentUserId, budgetId)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    onDeleted()
                    _snackbarEvents.tryEmit("Budget limit removed")
                },
                onFailure = { error ->
                    _snackbarEvents.tryEmit(error.localizedMessage ?: "Could not remove budget limit.")
                }
            )
        }
    }

    fun updateCurrency(currency: SupportedCurrency) {
        viewModelScope.launch {
            val result = repository.updateCurrency(
                userId = currentUserId,
                currency = currency,
                fallbackDisplayName = userDisplayName
            )
            result.fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Currency set to ${currency.code} (${currency.symbol})")
                },
                onFailure = { error ->
                    _snackbarEvents.tryEmit(error.localizedMessage ?: "Could not update currency.")
                }
            )
        }
    }

    private fun buildMonthlySnapshot(
        monthKey: String,
        transactions: List<TransactionRecord>,
        budgets: List<CategoryBudget>,
        profile: UserProfile?
    ): MonthlyBudgetSnapshot {
        val currency = SupportedCurrency.fromCode(profile?.currencyCode ?: SupportedCurrency.USD.code)
        val expenses = transactions.filter { it.resolvedType() == TransactionType.EXPENSE }
        val incomes = transactions.filter { it.resolvedType() == TransactionType.INCOME }

        val totalIncome = incomes.sumOf { it.amountCents }
        val totalExpense = expenses.sumOf { it.amountCents }
        val netBalance = totalIncome - totalExpense

        val spendByCategory = expenses.groupBy { it.resolvedCategory() }
        val categorySpending = spendByCategory.map { (cat, list) ->
            val sum = list.sumOf { it.amountCents }
            val share = if (totalExpense > 0L) sum.toFloat() / totalExpense.toFloat() else 0f
            CategorySpendSummary(
                category = cat,
                spentCents = sum,
                shareFraction = share,
                transactionCount = list.size
            )
        }.sortedByDescending { it.spentCents }

        val budgetProgress = budgets.map { budget ->
            val cat = budget.resolvedCategory()
            val spent = spendByCategory[cat]?.sumOf { it.amountCents } ?: 0L
            BudgetProgressItem(
                budget = budget,
                category = cat,
                spentCents = spent,
                limitCents = budget.limitCents
            )
        }.sortedByDescending { it.ratio }

        val budgetedCategories = budgets.map { it.resolvedCategory() }.toSet()
        val unbudgeted = BudgetCategory.expenseCategories.filterNot { it in budgetedCategories }

        val totalBudgetLimit = budgets.sumOf { it.limitCents }
        val totalBudgetedSpent = budgetProgress.sumOf { it.spentCents }

        val daysCount = BudgetFormatters.daysInMonth(monthKey)
        val dailyMap = expenses.groupBy { BudgetFormatters.dayOfMonth(it.transactionDateMillis) }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } }
        val dailySpending = (1..daysCount).map { day ->
            DailySpendPoint(dayOfMonth = day, spentCents = dailyMap[day] ?: 0L)
        }

        val savingsRate = if (totalIncome > 0L) {
            (((totalIncome - totalExpense).toDouble() / totalIncome.toDouble()) * 100.0).roundToInt()
        } else {
            null
        }

        val activeDays = if (monthKey == BudgetFormatters.currentMonthKey()) {
            BudgetFormatters.dayOfMonth(System.currentTimeMillis()).coerceAtLeast(1)
        } else {
            daysCount
        }
        val avgDailySpend = if (totalExpense > 0L) totalExpense / activeDays else 0L
        val largestExpense = expenses.maxByOrNull { it.amountCents }

        return MonthlyBudgetSnapshot(
            monthKey = monthKey,
            currency = currency,
            transactions = transactions,
            budgets = budgets,
            totalIncomeCents = totalIncome,
            totalExpenseCents = totalExpense,
            netBalanceCents = netBalance,
            totalBudgetLimitCents = totalBudgetLimit,
            totalBudgetedSpentCents = totalBudgetedSpent,
            categorySpending = categorySpending,
            budgetProgressList = budgetProgress,
            unbudgetedCategories = unbudgeted,
            dailySpending = dailySpending,
            savingsRatePercent = savingsRate,
            avgDailySpendCents = avgDailySpend,
            largestExpense = largestExpense
        )
    }

    private companion object {
        const val TAG = "BudgetViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
