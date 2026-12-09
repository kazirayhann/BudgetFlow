package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BudgetCategory
import com.example.data.BudgetFormatters
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.viewmodel.LedgerFilterState
import com.example.viewmodel.LedgerTypeFilter
import com.example.viewmodel.MonthlyBudgetSnapshot

@Composable
fun LedgerScreen(
    snapshot: MonthlyBudgetSnapshot,
    filter: LedgerFilterState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTypeFilterChange: (LedgerTypeFilter) -> Unit,
    onCategoryFilterChange: (BudgetCategory?) -> Unit,
    onClearFilters: () -> Unit,
    onAddTransactionClick: () -> Unit,
    onTransactionClick: (TransactionRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val filteredTransactions = remember(snapshot.transactions, filter) {
        val q = filter.query.trim().lowercase()
        snapshot.transactions.filter { tx ->
            val typeMatch = when (filter.typeFilter) {
                LedgerTypeFilter.ALL -> true
                LedgerTypeFilter.EXPENSES -> tx.resolvedType() == TransactionType.EXPENSE
                LedgerTypeFilter.INCOME -> tx.resolvedType() == TransactionType.INCOME
            }
            val categoryMatch = filter.categoryFilter == null ||
                tx.resolvedCategory() == filter.categoryFilter
            val queryMatch = q.isEmpty() ||
                tx.title.lowercase().contains(q) ||
                tx.resolvedCategory().displayName.lowercase().contains(q) ||
                (tx.note?.lowercase()?.contains(q) == true)
            typeMatch && categoryMatch && queryMatch
        }
    }

    val groupedByDay = remember(filteredTransactions) {
        filteredTransactions
            .groupBy { BudgetFormatters.dayStartMillis(it.transactionDateMillis) }
            .entries
            .sortedByDescending { it.key }
    }

    val activeCategories = remember(snapshot.transactions, filter.typeFilter) {
        snapshot.transactions
            .filter {
                when (filter.typeFilter) {
                    LedgerTypeFilter.ALL -> true
                    LedgerTypeFilter.EXPENSES -> it.resolvedType() == TransactionType.EXPENSE
                    LedgerTypeFilter.INCOME -> it.resolvedType() == TransactionType.INCOME
                }
            }
            .map { it.resolvedCategory() }
            .distinct()
            .sortedBy { it.displayName }
    }

    val filteredNetCents = remember(filteredTransactions) {
        filteredTransactions.sumOf { tx ->
            if (tx.resolvedType() == TransactionType.INCOME) tx.amountCents else -tx.amountCents
        }
    }

    val financeColors = LocalFinanceColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "ledger_header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.ledger_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                MonthSelectorBar(
                    monthKey = snapshot.monthKey,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onJumpToCurrent = onJumpToCurrentMonth
                )

                OutlinedTextField(
                    value = filter.query,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.ledger_search_placeholder),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (filter.query.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("ledger_clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.common_close_cd)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = financeColors.cardElevated,
                        unfocusedContainerColor = financeColors.cardElevated,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ledger_search_input")
                )

                // Type filter chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val types = listOf(
                        LedgerTypeFilter.ALL to stringResource(R.string.ledger_filter_all),
                        LedgerTypeFilter.EXPENSES to stringResource(R.string.ledger_filter_expenses),
                        LedgerTypeFilter.INCOME to stringResource(R.string.ledger_filter_income)
                    )
                    types.forEach { (typeOption, label) ->
                        val selected = filter.typeFilter == typeOption
                        FilterChip(
                            selected = selected,
                            onClick = { onTypeFilterChange(typeOption) },
                            label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("ledger_filter_${typeOption.name.lowercase()}")
                        )
                    }
                }

                // Category filter chips when entries exist
                if (activeCategories.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(items = activeCategories, key = { it.name }) { category ->
                            val selected = filter.categoryFilter == category
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onCategoryFilterChange(if (selected) null else category)
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = category.icon,
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else category.accentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = category.displayName,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }

                // Summary strip
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${filteredTransactions.size} " +
                                if (filteredTransactions.size == 1) "entry" else "entries",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = BudgetFormatters.formatMoney(
                                amountCents = filteredNetCents,
                                currency = snapshot.currency,
                                showSign = filteredNetCents != 0L,
                                isExpense = filteredNetCents < 0L
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = when {
                                filteredNetCents > 0L -> financeColors.income
                                filteredNetCents < 0L -> financeColors.expense
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }

        if (filteredTransactions.isEmpty()) {
            item(key = "ledger_empty") {
                val hasActiveFilters = filter.query.isNotBlank() ||
                    filter.typeFilter != LedgerTypeFilter.ALL ||
                    filter.categoryFilter != null
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = stringResource(R.string.ledger_empty_title),
                    subtitle = stringResource(R.string.ledger_empty_subtitle),
                    actionLabel = if (hasActiveFilters) "Reset Filters" else "Add Entry",
                    onAction = if (hasActiveFilters) onClearFilters else onAddTransactionClick
                )
            }
        } else {
            groupedByDay.forEach { (dayMillis, dayTransactions) ->
                item(key = "day_header_$dayMillis") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = BudgetFormatters.formatDateHeader(dayMillis),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val dayDelta = dayTransactions.sumOf { tx ->
                            if (tx.resolvedType() == TransactionType.INCOME) tx.amountCents else -tx.amountCents
                        }
                        Text(
                            text = BudgetFormatters.formatMoney(
                                amountCents = dayDelta,
                                currency = snapshot.currency,
                                showSign = dayDelta != 0L,
                                isExpense = dayDelta < 0L
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(
                    items = dayTransactions,
                    key = { it.id.ifBlank { "${it.title}_${it.transactionDateMillis}" } }
                ) { tx ->
                    TransactionRowCard(
                        transaction = tx,
                        currency = snapshot.currency,
                        onClick = { onTransactionClick(tx) }
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(4.dp)) }
    }
}
