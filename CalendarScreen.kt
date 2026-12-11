package ua.ovdp.tracker.ui.screens

import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ua.ovdp.tracker.data.local.CouponPaymentEntity
import ua.ovdp.tracker.data.local.PositionWithDetails
import ua.ovdp.tracker.data.model.CurrencyCode
import ua.ovdp.tracker.data.model.PositionStatus
import java.time.LocalDate

private data class CalendarEventItem(
    val date: String,
    val title: String,
    val subtitle: String,
    val amount: Double,
    val currency: CurrencyCode,
    val isMaturity: Boolean,
    val isPastDueUnreceived: Boolean = false,
    val couponEntity: CouponPaymentEntity? = null
)

@Composable
fun CalendarScreen(
    positions: List<PositionWithDetails>,
    onToggleCoupon: (CouponPaymentEntity, Boolean) -> Unit
) {
    val todayStr = remember { LocalDate.now().toString() }
    val isDark = isSystemInDarkTheme()

    val events = remember(positions, todayStr) {
        val list = mutableListOf<CalendarEventItem>()
        positions.forEach { item ->
            val qty = if (item.position.status == PositionStatus.ACTIVE) item.remainingQuantity else item.position.quantity
            item.coupons.forEach { coupon ->
                val isPastDue = !coupon.isReceived && coupon.paymentDate <= todayStr
                list.add(
                    CalendarEventItem(
                        date = coupon.paymentDate,
                        title = "Купон • ${item.issue.isin}",
                        subtitle = "${item.position.brokerName} • $qty шт.",
                        amount = coupon.amountPerBond * qty,
                        currency = item.issue.currency,
                        isMaturity = false,
                        isPastDueUnreceived = isPastDue,
                        couponEntity = coupon
                    )
                )
            }
            if (item.remainingQuantity > 0) {
                list.add(
                    CalendarEventItem(
                        date = item.issue.maturityDate,
                        title = "Погашення • ${item.issue.isin}",
                        subtitle = "${item.position.brokerName} • ${item.remainingQuantity} шт.",
                        amount = item.issue.nominalPerBond * item.remainingQuantity,
                        currency = item.issue.currency,
                        isMaturity = true
                    )
                )
            }
        }
        list.sortedBy { it.date }
    }

    val pastDueContainer = if (isDark) Color(0xFF4D3800) else Color(0xFFFFECB3)
    val pastDueAccent = if (isDark) Color(0xFFFFD54F) else Color(0xFF8D5500)
    val receivedContainer = if (isDark) Color(0xFF14331C) else Color(0xFFE6F4EA)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Календар купонів і погашень",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        if (events.isEmpty()) {
            item {
                Text(
                    text = "Немає запланованих подій. Додайте ОВДП у портфель.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            items(events) { event ->
                val cardColors = when {
                    event.isMaturity -> CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    event.isPastDueUnreceived -> CardDefaults.cardColors(containerColor = pastDueContainer)
                    event.couponEntity?.isReceived == true -> CardDefaults.cardColors(containerColor = receivedContainer)
                    else -> CardDefaults.cardColors()
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = cardColors
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = event.date,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (event.isPastDueUnreceived) pastDueAccent else MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = event.subtitle,
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (event.isPastDueUnreceived) {
                                Text(
                                    text = "Виплата вже минула — поставте відмітку про отримання",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = pastDueAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else if (event.couponEntity?.isReceived == true) {
                                Text(
                                    text = "Отримано (враховано в доході)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = formatMoney(event.amount, event.currency),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (event.couponEntity != null) {
                                Checkbox(
                                    checked = event.couponEntity.isReceived,
                                    onCheckedChange = { checked ->
                                        onToggleCoupon(event.couponEntity, checked)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
