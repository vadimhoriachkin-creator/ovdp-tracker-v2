package ua.ovdp.tracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ua.ovdp.tracker.data.local.PositionWithDetails
import ua.ovdp.tracker.data.model.CurrencyCode
import ua.ovdp.tracker.data.model.PositionStatus
import java.util.Locale

@Composable
fun PortfolioScreen(
    positions: List<PositionWithDetails>,
    onAddClick: () -> Unit,
    onPositionClick: (Long) -> Unit,
    onEditClick: (Long) -> Unit
) {
    var selectedFilter by remember { mutableStateOf<PositionStatus?>(null) }

    val filtered = remember(positions, selectedFilter) {
        if (selectedFilter == null) positions
        else positions.filter { it.position.status == selectedFilter }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick) {
                Icon(Icons.Default.Add, contentDescription = "Додати ОВДП")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Мій портфель ОВДП",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                PortfolioSummaryCard(positions = positions)
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text("Усі (${positions.size})") }
                    )
                    PositionStatus.entries.forEach { status ->
                        val count = positions.count { it.position.status == status }
                        FilterChip(
                            selected = selectedFilter == status,
                            onClick = { selectedFilter = status },
                            label = { Text("${status.title} ($count)") }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                text = "Позицій поки немає",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Натисніть «+» щоб додати ОВДП вручну або завантажити дані випуску з публічного реєстру НБУ.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.position.id }) { item ->
                    PositionCard(
                        item = item,
                        onClick = { onPositionClick(item.position.id) },
                        onEditClick = { onEditClick(item.position.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PortfolioSummaryCard(positions: List<PositionWithDetails>) {
    val active = positions.filter { it.position.status == PositionStatus.ACTIVE }
    val grouped = CurrencyCode.entries.mapNotNull { curr ->
        val list = active.filter { it.issue.currency == curr }
        if (list.isEmpty()) null
        else Triple(
            curr,
            list.sumOf { it.remainingQuantity * it.position.purchasePricePerBond },
            list.sumOf { it.remainingQuantity * it.issue.nominalPerBond }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Активні інвестиції",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (grouped.isEmpty()) {
                Text(
                    text = "Немає активних облігацій",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                grouped.forEach { (curr, invested, nominal) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${curr.name}: вкладено ${formatMoney(invested, curr)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "номінал ${formatMoney(nominal, curr)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun PositionCard(
    item: PositionWithDetails,
    onClick: () -> Unit,
    onEditClick: () -> Unit
) {
    val pos = item.position
    val issue = item.issue
    val nextCoupon = item.coupons
        .filter { !it.isReceived }
        .minByOrNull { it.paymentDate }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = issue.isin,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${issue.ovdpType.title} • ${pos.brokerName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AssistChip(
                        onClick = onClick,
                        label = { Text(pos.status.title) }
                    )
                    IconButton(onClick = onEditClick) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Редагувати ОВДП"
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Кількість: ${item.remainingQuantity}/${pos.quantity} шт.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Ставка: ${String.format(Locale.US, "%.2f", issue.couponRatePercent)}%",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Ціна купівлі: ${formatMoney(pos.purchasePricePerBond, issue.currency)} / шт. (${pos.purchaseDate})",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Сума інвестиції: ${formatMoney(item.totalPurchaseCost, issue.currency)}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Погашення: ${issue.maturityDate}",
                style = MaterialTheme.typography.bodySmall
            )
            if (nextCoupon != null && pos.status == PositionStatus.ACTIVE) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Наступний купон: ${nextCoupon.paymentDate} (${formatMoney(nextCoupon.amountPerBond * item.remainingQuantity, issue.currency)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

fun formatMoney(amount: Double, currency: CurrencyCode): String {
    return String.format(Locale.US, "%.2f %s", amount, currency.symbol)
}
