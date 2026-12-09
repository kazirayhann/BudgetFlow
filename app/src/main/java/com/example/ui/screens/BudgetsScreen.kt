package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BudgetCategory
import com.example.data.BudgetFormatters
import com.example.data.SupportedCurrency
import com.example.ui.components.AnimatedBudgetProgressBar
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.viewmodel.BudgetProgressItem
import com.example.viewmodel.MonthlyBudgetSnapshot
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetsScreen(
    snapshot: MonthlyBudgetSnapshot,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onAddBudgetClick: (BudgetCategory?) -> Unit,
    onEditBudgetClick: (BudgetProgressItem) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "budgets_header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.budgets_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    FilledTonalButton(
                        onClick = { onAddBudgetClick(null) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_budget_limit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.budgets_add_button),
                            style = MaterialTheme.typography.labelLarge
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

        if (snapshot.budgetProgressList.isNotEmpty()) {
            item(key = "overall_budget_card") {
                OverallBudgetSummaryCard(snapshot = snapshot)
            }

            items(
                items = snapshot.budgetProgressList,
                key = { it.budget.id.ifBlank { it.category.name } }
            ) { item ->
                CategoryBudgetCard(
                    item = item,
                    currency = snapshot.currency,
                    onEditClick = { onEditBudgetClick(item) }
                )
            }
        } else {
            item(key = "empty_budgets") {
                EmptyStateCard(
                    icon = Icons.Rounded.TrackChanges,
                    title = stringResource(R.string.budgets_empty_title),
                    subtitle = stringResource(R.string.budgets_empty_subtitle),
                    actionLabel = stringResource(R.string.budgets_add_button),
                    onAction = { onAddBudgetClick(BudgetCategory.GROCERIES) }
                )
            }
        }

        if (snapshot.unbudgetedCategories.isNotEmpty()) {
            item(key = "unbudgeted_quick_add") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.budgets_unbudgeted_header),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        snapshot.unbudgetedCategories.forEach { category ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = LocalFinanceColors.current.cardElevated,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onAddBudgetClick(category) }
                                    .testTag("quick_budget_${category.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = category.icon,
                                        contentDescription = null,
                                        tint = category.accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = category.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add ${category.displayName} budget",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverallBudgetSummaryCard(snapshot: MonthlyBudgetSnapshot) {
    val financeColors = LocalFinanceColors.current
    val totalLimit = snapshot.totalBudgetLimitCents.coerceAtLeast(1L)
    val spentInBudgeted = snapshot.totalBudgetedSpentCents
    val remaining = snapshot.totalBudgetLimitCents - spentInBudgeted
    val ratio = spentInBudgeted.toFloat() / totalLimit.toFloat()
    val animatedSweep by animateFloatAsState(
        targetValue = ratio.coerceIn(0f, 1f) * 360f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "overall_budget_ring"
    )
    val ringColor = when {
        ratio >= 1f -> financeColors.expense
        ratio >= 0.8f -> financeColors.warning
        else -> financeColors.income
    }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Surface(
        shape = MaterialTheme.shapes.large,
        color = financeColors.cardElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier.size(92.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 10.dp.toPx()
                    val inset = strokeWidth / 2f
                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${(ratio * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ringColor
                    )
                    Text(
                        text = "used",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BudgetMetricRow(
                    label = stringResource(R.string.budgets_total_allocated),
                    value = BudgetFormatters.formatMoney(snapshot.totalBudgetLimitCents, snapshot.currency),
                    valueColor = MaterialTheme.colorScheme.onSurface
                )
                BudgetMetricRow(
                    label = stringResource(R.string.budgets_total_spent),
                    value = BudgetFormatters.formatMoney(spentInBudgeted, snapshot.currency),
                    valueColor = MaterialTheme.colorScheme.onSurface
                )
                BudgetMetricRow(
                    label = if (remaining >= 0L) stringResource(R.string.budgets_remaining) else stringResource(R.string.budgets_over_budget),
                    value = BudgetFormatters.formatMoney(abs(remaining), snapshot.currency),
                    valueColor = if (remaining >= 0L) financeColors.income else financeColors.expense
                )
            }
        }
    }
}

@Composable
private fun BudgetMetricRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = valueColor
        )
    }
}

@Composable
private fun CategoryBudgetCard(
    item: BudgetProgressItem,
    currency: SupportedCurrency,
    onEditClick: () -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val statusColor = when {
        item.overBudget -> financeColors.expense
        item.approachingLimit -> financeColors.warning
        else -> financeColors.income
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = financeColors.cardElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (item.overBudget) financeColors.expense.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onEditClick)
            .testTag("budget_card_${item.category.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryIconBadge(category = item.category)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.category.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (item.overBudget) {
                            "${BudgetFormatters.formatMoney(abs(item.remainingCents), currency)} over limit"
                        } else {
                            "${BudgetFormatters.formatMoney(item.remainingCents, currency)} left"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor
                    )
                }
                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit ${item.category.displayName} budget",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedBudgetProgressBar(
                progress = item.clampedProgress,
                barColor = statusColor,
                height = 10.dp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${BudgetFormatters.formatMoney(item.spentCents, currency)} spent",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "of ${BudgetFormatters.formatMoney(item.limitCents, currency)} (${(item.ratio * 100f).roundToInt()}%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
