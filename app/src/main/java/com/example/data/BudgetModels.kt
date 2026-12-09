package com.example.data

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.CatDining
import com.example.ui.theme.CatEducation
import com.example.ui.theme.CatEntertainment
import com.example.ui.theme.CatFreelance
import com.example.ui.theme.CatGifts
import com.example.ui.theme.CatGroceries
import com.example.ui.theme.CatHealth
import com.example.ui.theme.CatHousing
import com.example.ui.theme.CatInvestments
import com.example.ui.theme.CatOtherExpense
import com.example.ui.theme.CatOtherIncome
import com.example.ui.theme.CatSalary
import com.example.ui.theme.CatShopping
import com.example.ui.theme.CatSubscriptions
import com.example.ui.theme.CatTransport
import com.example.ui.theme.CatTravel
import com.example.ui.theme.CatUtilities
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Currency
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class TransactionType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income");

    companion object {
        fun fromRaw(raw: String): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class BudgetCategory(
    val displayName: String,
    val type: TransactionType,
    val icon: ImageVector,
    val accentColor: Color
) {
    // Expense categories
    GROCERIES("Groceries", TransactionType.EXPENSE, Icons.Rounded.ShoppingCart, CatGroceries),
    DINING("Dining", TransactionType.EXPENSE, Icons.Rounded.Restaurant, CatDining),
    HOUSING("Housing", TransactionType.EXPENSE, Icons.Rounded.Home, CatHousing),
    TRANSPORT("Transport", TransactionType.EXPENSE, Icons.Rounded.DirectionsBus, CatTransport),
    UTILITIES("Utilities", TransactionType.EXPENSE, Icons.Rounded.ElectricBolt, CatUtilities),
    ENTERTAINMENT("Entertainment", TransactionType.EXPENSE, Icons.Rounded.Movie, CatEntertainment),
    HEALTH("Health", TransactionType.EXPENSE, Icons.Rounded.LocalHospital, CatHealth),
    SHOPPING("Shopping", TransactionType.EXPENSE, Icons.Rounded.ShoppingBag, CatShopping),
    TRAVEL("Travel", TransactionType.EXPENSE, Icons.Rounded.Flight, CatTravel),
    SUBSCRIPTIONS("Subscriptions", TransactionType.EXPENSE, Icons.Rounded.Subscriptions, CatSubscriptions),
    EDUCATION("Education", TransactionType.EXPENSE, Icons.Rounded.School, CatEducation),
    OTHER_EXPENSE("Other", TransactionType.EXPENSE, Icons.Rounded.MoreHoriz, CatOtherExpense),

    // Income categories
    SALARY("Salary", TransactionType.INCOME, Icons.Rounded.AccountBalance, CatSalary),
    FREELANCE("Freelance", TransactionType.INCOME, Icons.Rounded.Work, CatFreelance),
    INVESTMENTS("Investments", TransactionType.INCOME, Icons.Rounded.TrendingUp, CatInvestments),
    GIFTS("Gifts", TransactionType.INCOME, Icons.Rounded.CardGiftcard, CatGifts),
    OTHER_INCOME("Other Income", TransactionType.INCOME, Icons.Rounded.Payments, CatOtherIncome);

    companion object {
        val expenseCategories: List<BudgetCategory> = entries.filter { it.type == TransactionType.EXPENSE }
        val incomeCategories: List<BudgetCategory> = entries.filter { it.type == TransactionType.INCOME }

        fun forType(type: TransactionType): List<BudgetCategory> =
            if (type == TransactionType.EXPENSE) expenseCategories else incomeCategories

        fun fromRaw(raw: String, fallbackType: TransactionType = TransactionType.EXPENSE): BudgetCategory =
            entries.firstOrNull { it.name == raw }
                ?: if (fallbackType == TransactionType.INCOME) OTHER_INCOME else OTHER_EXPENSE
    }
}

enum class SupportedCurrency(
    val code: String,
    val symbol: String,
    val label: String,
    val usesDecimals: Boolean = true
) {
    USD("USD", "$", "US Dollar"),
    EUR("EUR", "€", "Euro"),
    GBP("GBP", "£", "British Pound"),
    BDT("BDT", "৳", "Bangladeshi Taka"),
    INR("INR", "₹", "Indian Rupee"),
    JPY("JPY", "¥", "Japanese Yen", usesDecimals = false),
    CAD("CAD", "CA$", "Canadian Dollar"),
    AUD("AUD", "A$", "Australian Dollar");

    companion object {
        fun fromCode(code: String): SupportedCurrency =
            entries.firstOrNull { it.code == code } ?: USD
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val currencyCode: String = SupportedCurrency.USD.code,
    val monthlyIncomeGoalCents: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TransactionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val category: String = BudgetCategory.OTHER_EXPENSE.name,
    val amountCents: Long = 0L,
    val monthKey: String = "",
    val transactionDateMillis: Long = 0L,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedType(): TransactionType = TransactionType.fromRaw(type)
    fun resolvedCategory(): BudgetCategory = BudgetCategory.fromRaw(category, resolvedType())
}

@Keep
@IgnoreExtraProperties
data class CategoryBudget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = BudgetCategory.GROCERIES.name,
    val monthKey: String = "",
    val limitCents: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCategory(): BudgetCategory = BudgetCategory.fromRaw(category, TransactionType.EXPENSE)
}

object BudgetFormatters {

    fun currentMonthKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun monthKeyFromMillis(epochMillis: Long): String = currentMonthKey(epochMillis)

    fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)) - 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun formatMonthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return monthKey
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: return monthKey) - 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun formatShortMonthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return monthKey
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: return monthKey) - 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun formatMoney(
        amountCents: Long,
        currency: SupportedCurrency,
        showSign: Boolean = false,
        isExpense: Boolean = false
    ): String {
        val absMajor = abs(amountCents) / 100.0
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = if (currency.usesDecimals) 2 else 0
            maximumFractionDigits = if (currency.usesDecimals) 2 else 0
            isGroupingUsed = true
        }
        val formatted = nf.format(absMajor)
        val prefix = when {
            showSign && isExpense -> "-${currency.symbol}"
            showSign && !isExpense -> "+${currency.symbol}"
            amountCents < 0L -> "-${currency.symbol}"
            else -> currency.symbol
        }
        return "$prefix$formatted"
    }

    fun formatCompactMoney(amountCents: Long, currency: SupportedCurrency): String {
        val absMajor = abs(amountCents) / 100.0
        val sign = if (amountCents < 0L) "-" else ""
        return when {
            absMajor >= 1_000_000.0 -> String.format(Locale.US, "%s%s%.1fM", sign, currency.symbol, absMajor / 1_000_000.0)
            absMajor >= 10_000.0 -> String.format(Locale.US, "%s%s%.1fk", sign, currency.symbol, absMajor / 1_000.0)
            else -> formatMoney(amountCents, currency)
        }
    }

    fun parseAmountToCents(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value <= 0.0 || value > 1_000_000_000.0) return null
        val cents = (value * 100.0).roundToLong()
        return cents.takeIf { it in 1L..100_000_000_000L }
    }

    fun centsToInputString(cents: Long, currency: SupportedCurrency): String {
        if (cents <= 0L) return ""
        val major = cents / 100.0
        return if (currency.usesDecimals) {
            String.format(Locale.US, "%.2f", major)
        } else {
            String.format(Locale.US, "%.0f", major)
        }
    }

    fun formatDateHeader(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val target = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val today = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val yesterday = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return when {
            target.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                target.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) -> "Today"
            target.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
                target.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
            else -> SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(epochMillis))
        }
    }

    fun formatDatePill(epochMillis: Long): String {
        return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(epochMillis))
    }

    fun dayStartMillis(epochMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun daysInMonth(monthKey: String): Int {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return 30
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: return 30) - 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun dayOfMonth(epochMillis: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        return cal.get(Calendar.DAY_OF_MONTH)
    }
}
