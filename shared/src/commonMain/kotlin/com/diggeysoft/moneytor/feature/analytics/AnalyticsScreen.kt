package com.diggeysoft.moneytor.feature.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diggeysoft.moneytor.core.designsystem.CategoryIcons
import com.diggeysoft.moneytor.core.designsystem.MoneytorThemeTokens
import com.diggeysoft.moneytor.core.designsystem.tabular
import com.diggeysoft.moneytor.core.ui.PeriodNavigatorBar
import com.diggeysoft.moneytor.domain.analytics.CategoryBreakdownItem
import com.diggeysoft.moneytor.domain.analytics.PeriodSummary
import com.diggeysoft.moneytor.domain.analytics.PeriodTrendPoint
import com.diggeysoft.moneytor.domain.currency.CurrencyFormatter
import com.diggeysoft.moneytor.domain.model.CurrencyCode
import kotlin.math.roundToInt

@Composable
fun AnalyticsScreen(
    summary: PeriodSummary,
    trends: List<PeriodTrendPoint>,
    isCurrentPeriod: Boolean,
    onPrevPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onResetPeriod: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MoneytorThemeTokens.colors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            PeriodNavigatorBar(
                label = summary.window.label,
                intervalLabel = summary.window.interval.label,
                isCurrentPeriod = isCurrentPeriod,
                onPrevious = onPrevPeriod,
                onNext = onNextPeriod,
                onResetCurrent = onResetPeriod,
            )
        }

        // Donut chart card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = "Pengeluaran per Kategori",
                        style = MaterialTheme.typography.titleMedium,
                    )

                    if (summary.expenseBreakdown.isEmpty()) {
                        Text(
                            text = "Belum ada data pengeluaran pada periode ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = semantic.mutedText,
                        )
                    } else {
                        DonutChartWithCenterLabel(
                            items = summary.expenseBreakdown,
                            totalExpenseMinor = summary.totalExpenseMinor,
                            currency = summary.activeCurrency,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            summary.expenseBreakdown.forEach { item ->
                                CategoryLegendRow(
                                    item = item,
                                    currency = summary.activeCurrency,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Trend Bar Chart card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Tren ${summary.window.interval.label} (${trends.size} periode)",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LegendDot("Masuk", semantic.income)
                            LegendDot("Keluar", semantic.expense)
                        }
                    }

                    TrendBarChart(
                        points = trends,
                        currency = summary.activeCurrency,
                        incomeColor = semantic.income,
                        expenseColor = semantic.expense,
                        gridColor = semantic.cardBorder,
                        labelColor = semantic.mutedText,
                    )
                }
            }
        }
    }
}

@Composable
private fun DonutChartWithCenterLabel(
    items: List<CategoryBreakdownItem>,
    totalExpenseMinor: Long,
    currency: CurrencyCode,
) {
    val semantic = MoneytorThemeTokens.colors
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(190.dp)) {
            val strokeWidth = 28.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth),
            )

            var startAngle = -90f
            val gapDegrees = if (items.size > 1) 2.5f else 0f
            for (item in items) {
                val rawSweep = item.shareFraction * 360f
                val sweep = (rawSweep - gapDegrees).coerceAtLeast(1f)
                drawArc(
                    color = CategoryIcons.colorFromHex(item.category.colorHex),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                )
                startAngle += rawSweep
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Total Keluar",
                style = MaterialTheme.typography.labelSmall,
                color = semantic.mutedText,
            )
            Text(
                text = CurrencyFormatter.formatCompact(totalExpenseMinor, currency),
                style = MaterialTheme.typography.titleLarge.tabular(),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun CategoryLegendRow(
    item: CategoryBreakdownItem,
    currency: CurrencyCode,
) {
    val semantic = MoneytorThemeTokens.colors
    val pct = (item.shareFraction * 100f).roundToInt()

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(CategoryIcons.colorFromHex(item.category.colorHex)),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = item.category.name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "$pct%",
            style = MaterialTheme.typography.labelLarge.tabular(),
            color = semantic.mutedText,
            modifier = Modifier.padding(end = 10.dp),
        )
        Text(
            text = CurrencyFormatter.format(item.spentMinor, currency),
            style = MaterialTheme.typography.titleMedium.tabular(),
        )
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MoneytorThemeTokens.colors.mutedText,
        )
    }
}

@Composable
private fun TrendBarChart(
    points: List<PeriodTrendPoint>,
    currency: CurrencyCode,
    incomeColor: Color,
    expenseColor: Color,
    gridColor: Color,
    labelColor: Color,
) {
    val maxVal = points.maxOfOrNull { maxOf(it.incomeMinor, it.expenseMinor) }
        ?.coerceAtLeast(1L) ?: 1L

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Maks: ${CurrencyFormatter.formatCompact(maxVal, currency)}",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = labelColor,
            )
            Text(
                text = currency.code,
                style = MaterialTheme.typography.labelSmall,
                color = labelColor,
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
        ) {
            val count = points.size.coerceAtLeast(1)
            val chartHeight = size.height
            val groupWidth = size.width / count

            // Horizontal guide lines
            for (step in 0..2) {
                val y = chartHeight * (step / 2f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            val barWidth = (groupWidth * 0.28f).coerceAtMost(22.dp.toPx())
            val barGap = 4.dp.toPx()
            val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

            points.forEachIndexed { idx, pt ->
                val centerX = groupWidth * idx + groupWidth / 2f

                val incHeight = (pt.incomeMinor.toFloat() / maxVal.toFloat()) * (chartHeight - 6.dp.toPx())
                if (incHeight > 1f) {
                    drawRoundRect(
                        color = incomeColor,
                        topLeft = Offset(centerX - barWidth - barGap / 2f, chartHeight - incHeight),
                        size = Size(barWidth, incHeight),
                        cornerRadius = radius,
                    )
                }

                val expHeight = (pt.expenseMinor.toFloat() / maxVal.toFloat()) * (chartHeight - 6.dp.toPx())
                if (expHeight > 1f) {
                    drawRoundRect(
                        color = expenseColor,
                        topLeft = Offset(centerX + barGap / 2f, chartHeight - expHeight),
                        size = Size(barWidth, expHeight),
                        cornerRadius = radius,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            points.forEach { pt ->
                Text(
                    text = pt.window.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
