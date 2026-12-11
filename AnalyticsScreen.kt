package ua.ovdp.tracker.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ua.ovdp.tracker.data.model.CurrencyCode
import ua.ovdp.tracker.domain.CategoryBreakdownItem
import ua.ovdp.tracker.domain.CurrencyIncomeSummary
import ua.ovdp.tracker.domain.PortfolioAnalytics

private val ChartPalette = listOf(
    Color(0xFF0B57D0),
    Color(0xFF146C2E),
    Color(0xFFB38B00),
    Color(0xFF8E24AA),
    Color(0xFFD84315),
    Color(0xFF00838F),
    Color(0xFF5D4037)
)

@Composable
fun AnalyticsScreen(analytics: PortfolioAnalytics) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Аналітика портфеля",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Всього позицій: ${analytics.totalPositions} (активних: ${analytics.activePositions})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Text(
                text = "Отримані та заплановані доходи",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (analytics.byCurrency.isEmpty()) {
            item {
                Text("Додайте позиції ОВДП, щоб побачити діаграми та аналітику доходів.")
            }
        } else {
            items(analytics.byCurrency) { summary ->
                CurrencyIncomeCard(summary)
            }
        }

        item {
            Text(
                text = "Інвестиції за брокерами",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        if (analytics.byBroker.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Додайте хоча б одну позицію ОВДП, щоб побачити таблицю та діаграму по брокерах.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            item {
                BrokerBarChartCard(brokers = analytics.byBroker)
            }
            item {
                BrokerTableCard(brokers = analytics.byBroker)
            }
        }

        if (analytics.byOvdpType.isNotEmpty()) {
            item {
                Text(
                    text = "Діаграма за видами ОВДП",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            item {
                DonutBreakdownChartCard(
                    items = analytics.byOvdpType,
                    totalPositions = analytics.totalPositions
                )
            }
        }

        if (analytics.byTermCategory.isNotEmpty()) {
            item {
                Text(
                    text = "Діаграма за терміном дії",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            item {
                DonutBreakdownChartCard(
                    items = analytics.byTermCategory,
                    totalPositions = analytics.totalPositions
                )
            }
        }
    }
}

@Composable
private fun BrokerBarChartCard(brokers: List<CategoryBreakdownItem>) {
    val activeCurrencies = CurrencyCode.entries.filter { curr ->
        brokers.any { (it.investedByCurrency[curr] ?: 0.0) > 0.0 }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Стовпчикова діаграма по брокерах",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            activeCurrencies.forEach { currency ->
                val entries = brokers
                    .mapNotNull { item ->
                        val amount = item.investedByCurrency[currency] ?: 0.0
                        if (amount > 0.0) item.label to amount else null
                    }
                    .sortedByDescending { it.second }

                if (entries.isNotEmpty()) {
                    val maxVal = entries.maxOf { it.second }.coerceAtLeast(1.0).toFloat()
                    Text(
                        text = currency.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )

                    entries.forEachIndexed { index, (brokerName, amount) ->
                        val barColor = ChartPalette[index % ChartPalette.size]
                        val ratio = (amount.toFloat() / maxVal).coerceIn(0f, 1f)

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = brokerName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = formatMoney(amount, currency),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                            ) {
                                drawRect(
                                    color = barColor.copy(alpha = 0.16f),
                                    topLeft = Offset.Zero,
                                    size = size
                                )
                                drawRect(
                                    color = barColor,
                                    topLeft = Offset.Zero,
                                    size = Size(size.width * ratio, size.height)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrokerTableCard(brokers: List<CategoryBreakdownItem>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Таблиця інвестицій по брокерах",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Брокер",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1.4f)
                )
                Text(
                    text = "Поз.",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.5f)
                )
                Text(
                    text = "Сума інвестицій",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1.5f)
                )
            }

            brokers.forEach { broker ->
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = broker.label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1.4f)
                    )
                    Text(
                        text = "${broker.count}",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.5f)
                    )
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.weight(1.5f)
                    ) {
                        broker.investedByCurrency.forEach { (curr, amount) ->
                            Text(
                                text = formatMoney(amount, curr),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrencyIncomeCard(summary: CurrencyIncomeSummary) {
    val received = summary.totalReceivedIncome.coerceAtLeast(0.0)
    val planned = summary.totalPlannedIncome.coerceAtLeast(0.0)
    val maxBar = maxOf(received, planned, summary.investedAmount, 1.0).toFloat()
    val totalIncome = (received + planned).coerceAtLeast(0.01)
    val receivedRatio = (received / totalIncome).toFloat().coerceIn(0f, 1f)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = summary.currency.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
            ) {
                val barHeight = 16.dp.toPx()
                val gap = 12.dp.toPx()
                val values = listOf(
                    summary.investedAmount.toFloat() to Color(0xFF0B57D0),
                    received.toFloat() to Color(0xFF146C2E),
                    planned.toFloat() to Color(0xFFB38B00)
                )
                values.forEachIndexed { idx, (v, color) ->
                    val y = idx * (barHeight + gap)
                    drawRect(
                        color = color.copy(alpha = 0.16f),
                        topLeft = Offset(0f, y),
                        size = Size(size.width, barHeight)
                    )
                    val w = ((v / maxBar) * size.width).coerceIn(0f, size.width)
                    drawRect(
                        color = color,
                        topLeft = Offset(0f, y),
                        size = Size(w, barHeight)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                LegendDotText(Color(0xFF0B57D0), "Вкладено:")
                Text(formatMoney(summary.investedAmount, summary.currency), fontWeight = FontWeight.SemiBold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                LegendDotText(Color(0xFF146C2E), "Отриманий дохід:")
                Text(formatMoney(summary.totalReceivedIncome, summary.currency), color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.SemiBold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                LegendDotText(Color(0xFFB38B00), "Запланований дохід:")
                Text(formatMoney(summary.totalPlannedIncome, summary.currency), fontWeight = FontWeight.SemiBold)
            }
            Text(
                text = "Купони (отримано / очікується): ${formatMoney(summary.receivedCoupons, summary.currency)} / ${formatMoney(summary.plannedCoupons, summary.currency)}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Частка вже отриманого доходу: ${(receivedRatio * 100).toInt()}%",
                style = MaterialTheme.typography.bodySmall
            )
            LinearProgressIndicator(
                progress = { receivedRatio },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DonutBreakdownChartCard(
    items: List<CategoryBreakdownItem>,
    totalPositions: Int
) {
    val total = totalPositions.coerceAtLeast(1).toFloat()

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Canvas(modifier = Modifier.size(116.dp)) {
                val strokeWidth = 22.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                var startAngle = -90f

                items.forEachIndexed { index, item ->
                    val sweep = (item.count / total) * 360f
                    drawArc(
                        color = ChartPalette[index % ChartPalette.size],
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items.forEachIndexed { index, item ->
                    val pct = ((item.count / total) * 100).toInt()
                    val color = ChartPalette[index % ChartPalette.size]
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(color, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${item.label} ($pct%)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        item.investedByCurrency.forEach { (curr, amount) ->
                            Text(
                                text = "${item.count} поз. • ${formatMoney(amount, curr)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDotText(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
