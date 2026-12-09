package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BudgetFormatters
import com.example.data.SupportedCurrency
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.ui.components.AnimatedBudgetProgressBar
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.viewmodel.CategorySpendSummary
import com.example.viewmodel.MonthlyBudgetSnapshot
import kotlin.math.roundToInt

@Composable
fun OverviewScreen(
    snapshot: MonthlyBudgetSnapshot,
    userFirstName: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onQuickAddExpense: () -> Unit,
    onQuickAddIncome: () -> Unit,
    onQuickSetBudget: () -> Unit,
    onSeeAllTransactions: () -> Unit,
    onOpenBudgets: () -> Unit,
    onTransactionClick: (TransactionRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (userFirstName.isNotBlank()) "Hello, $userFirstName" else "BudgetFlow",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Monthly cashflow overview",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = snapshot.currency.code,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                MonthSelectorBar(
                    monthKey = snapshot.monthKey,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onJumpToCurrent = onJumpToCurrentMonth
                )
            }
        }

        item(key = "hero_balance") {
            HeroBalanceCard(
                snapshot = snapshot,
                onBudgetClick = onOpenBudgets
            )
        }

        item(key = "quick_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    label = stringResource(R.string.overview_quick_expense),
                    icon = Icons.Rounded.ArrowUpward,
                    tint = LocalFinanceColors.current.expense,
                    onClick = onQuickAddExpense,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_expense_button")
                )
                QuickActionTile(
                    label = stringResource(R.string.overview_quick_income),
                    icon = Icons.Rounded.ArrowDownward,
                    tint = LocalFinanceColors.current.income,
                    onClick = onQuickAddIncome,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_income_button")
                )
                QuickActionTile(
                    label = stringResource(R.string.overview_quick_budget),
                    icon = Icons.Rounded.TrackChanges,
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onQuickSetBudget,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_set_budget_button")
                )
            }
        }

        if (snapshot.categorySpending.isNotEmpty()) {
            item(key = "top_categories") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.overview_top_categories),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = snapshot.categorySpending.take(5),
                            key = { it.category.name }
                        ) { summary ->
                            TopCategoryMiniCard(
                                summary = summary,
                                currency = snapshot.currency
                            )
                        }
                    }
                }
            }
        }

        item(key = "recent_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.overview_recent_activity),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (snapshot.transactions.isNotEmpty()) {
                    TextButton(
                        onClick = onSeeAllTransactions,
                        modifier = Modifier.testTag("overview_see_all_button")
                    ) {
                        Text(
                            text = stringResource(R.string.overview_see_all),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (snapshot.transactions.isEmpty()) {
            item(key = "empty_overview") {
                EmptyStateCard(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = stringResource(R.string.overview_empty_title),
                    subtitle = stringResource(R.string.overview_empty_subtitle),
                    actionLabel = "Log First Expense",
                    onAction = onQuickAddExpense
                )
            }
        } else {
            items(
                items = snapshot.transactions.take(5),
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
}

@Composable
private fun HeroBalanceCard(
    snapshot: MonthlyBudgetSnapshot,
    onBudgetClick: () -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val gradientBrush = Brush.linearGradient(
        colors = listOf(financeColors.heroStart, financeColors.heroMid, financeColors.heroEnd)
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(gradientBrush)
            .drawBehind {
                // Subtle editorial geometric aura circles
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = size.height * 0.65f,
                    center = Offset(size.width * 0.92f, size.height * 0.15f)
                )
                drawCircle(
                    color = Color(0xFFF2C97D).copy(alpha = 0.08f),
                    radius = size.height * 0.42f,
                    center = Offset(size.width * 0.08f, size.height * 0.95f)
                )
            }
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.overview_net_balance),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.78f)
                )
                Text(
                    text = BudgetFormatters.formatMoney(
                        amountCents = snapshot.netBalanceCents,
                        currency = snapshot.currency
                    ),
                    style = MaterialTheme.typography.displayMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("hero_net_balance_text")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HeroCashflowPill(
                    label = stringResource(R.string.overview_income),
                    amount = BudgetFormatters.formatCompactMoney(snapshot.totalIncomeCents, snapshot.currency),
                    icon = Icons.Rounded.ArrowDownward,
                    iconTint = Color(0xFF7AE5BE),
                    modifier = Modifier.weight(1f)
                )
                HeroCashflowPill(
                    label = stringResource(R.string.overview_expenses),
                    amount = BudgetFormatters.formatCompactMoney(snapshot.totalExpenseCents, snapshot.currency),
                    icon = Icons.Rounded.ArrowUpward,
                    iconTint = Color(0xFFFFB29E),
                    modifier = Modifier.weight(1f)
                )
            }

            // Monthly budget utilization strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.11f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onBudgetClick)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.overview_monthly_budget),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        val statusText = if (snapshot.totalBudgetLimitCents > 0L) {
                            val pct = ((snapshot.totalExpenseCents.toFloat() / snapshot.totalBudgetLimitCents.toFloat()) * 100f)
                                .roundToInt()
                            "${BudgetFormatters.formatCompactMoney(snapshot.totalExpenseCents, snapshot.currency)} / " +
                                "${BudgetFormatters.formatCompactMoney(snapshot.totalBudgetLimitCents, snapshot.currency)} ($pct%)"
                        } else {
                            stringResource(R.string.overview_no_budget_yet)
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                    if (snapshot.totalBudgetLimitCents > 0L) {
                        val ratio = snapshot.totalExpenseCents.toFloat() / snapshot.totalBudgetLimitCents.toFloat()
                        val barColor = when {
                            ratio >= 1.0f -> Color(0xFFFF9B80)
                            ratio >= 0.8f -> Color(0xFFF2C97D)
                            else -> Color(0xFF7AE5BE)
                        }
                        AnimatedBudgetProgressBar(
                            progress = ratio,
                            barColor = barColor,
                            trackColor = Color.White.copy(alpha = 0.2f),
                            height = 7.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCashflowPill(
    label: String,
    amount: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.12f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f)
                )
                Text(
                    text = amount,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    Surface(
        modifier = modifier
            .height(64.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = financeColors.cardElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TopCategoryMiniCard(
    summary: CategorySpendSummary,
    currency: SupportedCurrency
) {
    val financeColors = LocalFinanceColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = financeColors.cardElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.width(148.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryIconBadge(
                    category = summary.category,
                    size = 36.dp,
                    iconSize = 18.dp
                )
                Text(
                    text = "${(summary.shareFraction * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = summary.category.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = BudgetFormatters.formatMoney(summary.spentCents, currency),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
