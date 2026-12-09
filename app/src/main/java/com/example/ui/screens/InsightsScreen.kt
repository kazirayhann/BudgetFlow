package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BudgetCategory
import com.example.data.BudgetFormatters
import com.example.data.SupportedCurrency
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.viewmodel.CategorySpendSummary
import com.example.viewmodel.DailySpendPoint
import com.example.viewmodel.MonthlyBudgetSnapshot
import kotlin.math.roundToInt

@Composable
fun InsightsScreen(
    snapshot: MonthlyBudgetSnapshot,
    userDisplayName: String,
    userEmail: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onCurrencySelected: (SupportedCurrency) -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember(snapshot.monthKey) { mutableStateOf<BudgetCategory?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "insights_header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.insights_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                MonthSelectorBar(
                    monthKey = snapshot.monthKey,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onJumpToCurrent = onJumpToCurrentMonth
                )
            }
        }

        // 2x2 Key Metric Grid
        item(key = "metrics_grid") {
            val financeColors = LocalFinanceColors.current
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InsightStatCard(
                        label = stringResource(R.string.insights_savings_rate),
                        value = snapshot.savingsRatePercent?.let { "$it%" } ?: "—",
                        valueColor = when {
                            snapshot.savingsRatePercent == null -> MaterialTheme.colorScheme.onSurface
                            snapshot.savingsRatePercent >= 20 -> financeColors.income
                            snapshot.savingsRatePercent >= 0 -> financeColors.warning
                            else -> financeColors.expense
                        },
                        modifier = Modifier.weight(1f)
                    )
                    InsightStatCard(
                        label = stringResource(R.string.insights_daily_avg),
                        value = BudgetFormatters.formatCompactMoney(snapshot.avgDailySpendCents, snapshot.currency),
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InsightStatCard(
                        label = stringResource(R.string.insights_largest_expense),
                        value = snapshot.largestExpense?.let {
                            BudgetFormatters.formatCompactMoney(it.amountCents, snapshot.currency)
                        } ?: "—",
                        subtitle = snapshot.largestExpense?.title,
                        valueColor = financeColors.expense,
                        modifier = Modifier.weight(1f)
                    )
                    InsightStatCard(
                        label = stringResource(R.string.insights_entries_count),
                        value = snapshot.transactions.size.toString(),
                        subtitle = "${snapshot.categorySpending.size} active categories",
                        valueColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Category Breakdown Donut Chart
        item(key = "category_breakdown") {
            if (snapshot.categorySpending.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.DonutLarge,
                    title = stringResource(R.string.insights_breakdown_title),
                    subtitle = stringResource(R.string.insights_empty_chart)
                )
            } else {
                CategoryBreakdownCard(
                    categories = snapshot.categorySpending,
                    totalExpenseCents = snapshot.totalExpenseCents,
                    currency = snapshot.currency,
                    selectedCategory = selectedCategory,
                    onSelectCategory = { cat ->
                        selectedCategory = if (selectedCategory == cat) null else cat
                    }
                )
            }
        }

        // Daily Spending Rhythm Bar Chart
        if (snapshot.totalExpenseCents > 0L) {
            item(key = "daily_rhythm") {
                DailySpendingRhythmCard(
                    dailyPoints = snapshot.dailySpending,
                    currency = snapshot.currency
                )
            }
        }

        // Account & Preferences Card
        item(key = "account_preferences") {
            AccountPreferencesCard(
                displayName = userDisplayName,
                email = userEmail,
                selectedCurrency = snapshot.currency,
                onCurrencySelected = onCurrencySelected,
                onSignOutClick = onSignOutClick
            )
        }
    }
}

@Composable
private fun InsightStatCard(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = LocalFinanceColors.current.cardElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CategoryBreakdownCard(
    categories: List<CategorySpendSummary>,
    totalExpenseCents: Long,
    currency: SupportedCurrency,
    selectedCategory: BudgetCategory?,
    onSelectCategory: (BudgetCategory) -> Unit
) {
    val activeSummary = categories.firstOrNull { it.category == selectedCategory }
    val financeColors = LocalFinanceColors.current

    Surface(
        shape = MaterialTheme.shapes.large,
        color = financeColors.cardElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.insights_breakdown_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(180.dp)) {
                    val strokeWidth = 24.dp.toPx()
                    val inset = strokeWidth / 2f
                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                    var startAngle = -90f
                    val gapDegrees = if (categories.size > 1) 2.5f else 0f

                    categories.forEach { item ->
                        val rawSweep = item.shareFraction * 360f
                        val sweep = (rawSweep - gapDegrees).coerceAtLeast(1.5f)
                        val isHighlighted = selectedCategory == null || selectedCategory == item.category
                        drawArc(
                            color = item.category.accentColor.copy(alpha = if (isHighlighted) 1f else 0.25f),
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                        startAngle += rawSweep
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = activeSummary?.category?.displayName ?: "Total Spent",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = BudgetFormatters.formatCompactMoney(
                            activeSummary?.spentCents ?: totalExpenseCents,
                            currency
                        ),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (activeSummary != null) {
                        Text(
                            text = "${(activeSummary.shareFraction * 100f).roundToInt()}% share",
                            style = MaterialTheme.typography.labelSmall,
                            color = activeSummary.category.accentColor
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { item ->
                    val isSelected = selectedCategory == item.category
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else androidx.compose.ui.graphics.Color.Transparent
                            )
                            .clickable { onSelectCategory(item.category) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(item.category.accentColor)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = item.category.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${(item.shareFraction * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = BudgetFormatters.formatMoney(item.spentCents, currency),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailySpendingRhythmCard(
    dailyPoints: List<DailySpendPoint>,
    currency: SupportedCurrency
) {
    val peakPoint = dailyPoints.maxByOrNull { it.spentCents }
    val maxSpend = (peakPoint?.spentCents ?: 1L).coerceAtLeast(1L)
    val barColor = MaterialTheme.colorScheme.primary
    val peakColor = LocalFinanceColors.current.expense
    val emptyBarColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Surface(
        shape = MaterialTheme.shapes.large,
        color = LocalFinanceColors.current.cardElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.insights_daily_rhythm_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (peakPoint != null && peakPoint.spentCents > 0L) {
                    Text(
                        text = "Peak Day ${peakPoint.dayOfMonth}: ${BudgetFormatters.formatCompactMoney(peakPoint.spentCents, currency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = peakColor
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
            ) {
                if (dailyPoints.isEmpty()) return@Canvas
                val count = dailyPoints.size
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.62f).coerceAtLeast(3.dp.toPx())
                val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

                dailyPoints.forEachIndexed { index, point ->
                    val x = index * slotWidth + (slotWidth - barWidth) / 2f
                    val fraction = point.spentCents.toFloat() / maxSpend.toFloat()
                    val barHeight = if (point.spentCents > 0L) {
                        (size.height * fraction).coerceAtLeast(6.dp.toPx())
                    } else {
                        4.dp.toPx()
                    }
                    val color = when {
                        point.spentCents <= 0L -> emptyBarColor
                        point == peakPoint -> peakColor
                        else -> barColor
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Day 1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Mid-month", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Day ${dailyPoints.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AccountPreferencesCard(
    displayName: String,
    email: String,
    selectedCurrency: SupportedCurrency,
    onCurrencySelected: (SupportedCurrency) -> Unit,
    onSignOutClick: () -> Unit
) {
    val financeColors = LocalFinanceColors.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = financeColors.cardElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.profile_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.profile_synced_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName.ifBlank { "BudgetFlow Member" },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (email.isNotBlank()) {
                        Text(
                            text = email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.profile_currency_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(items = SupportedCurrency.entries, key = { it.code }) { currency ->
                        val selected = currency == selectedCurrency
                        FilterChip(
                            selected = selected,
                            onClick = { onCurrencySelected(currency) },
                            label = {
                                Text(
                                    text = "${currency.symbol} ${currency.code}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("currency_chip_${currency.code.lowercase()}")
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onSignOutClick,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.profile_sign_out),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
