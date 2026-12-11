package ua.ovdp.tracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ua.ovdp.tracker.data.local.CouponPaymentEntity
import ua.ovdp.tracker.data.local.OvdpPositionEntity
import ua.ovdp.tracker.data.local.PositionWithDetails
import ua.ovdp.tracker.data.model.PositionStatus
import ua.ovdp.tracker.domain.NumberParser
import ua.ovdp.tracker.ui.components.DatePickerField
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PositionDetailScreen(
    details: PositionWithDetails?,
    onBack: () -> Unit,
    onEditClick: (Long) -> Unit,
    onToggleCoupon: (CouponPaymentEntity, Boolean) -> Unit,
    onMarkMatured: (OvdpPositionEntity) -> Unit,
    onRecordEarlySale: (PositionWithDetails, String, Int, Double, Double, String, String) -> Unit,
    onOpenForecast: (Long) -> Unit,
    onDelete: (OvdpPositionEntity) -> Unit
) {
    if (details == null) {
        Scaffold { p ->
            Column(modifier = Modifier.padding(p).padding(16.dp)) {
                Text("Позицію не знайдено")
            }
        }
        return
    }

    val pos = details.position
    val issue = details.issue
    var showEarlySaleDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(issue.isin) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = { onEditClick(pos.id) }) {
                        Icon(Icons.Default.Edit, contentDescription = "Редагувати")
                    }
                    IconButton(onClick = { onDelete(pos) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Видалити")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(issue.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Статус: ${pos.status.title}")
                        Text("Вид: ${issue.ovdpType.title} • ${issue.termCategory.title}")
                        Text("Брокер: ${pos.brokerName}")
                        Text("Купівля: ${pos.purchaseDate} • ${pos.quantity} шт. по ${formatMoney(pos.purchasePricePerBond, issue.currency)}")
                        Text("Комісія при купівлі: ${formatMoney(pos.purchaseCommission, issue.currency)}")
                        Text("Залишок у портфелі: ${details.remainingQuantity} шт.")
                        Text("Ставка купону: ${issue.couponRatePercent}% • Номінал: ${formatMoney(issue.nominalPerBond, issue.currency)}")
                        Text("Дата погашення: ${issue.maturityDate}")
                        if (pos.notes.isNotBlank()) {
                            Text("Нотатки: ${pos.notes}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (pos.status == PositionStatus.ACTIVE && details.remainingQuantity > 0) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onOpenForecast(pos.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Прогнозувати втрати при достроковому продажі")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { showEarlySaleDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Достроковий продаж")
                            }
                            OutlinedButton(
                                onClick = { onMarkMatured(pos) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Погашено")
                            }
                        }
                    }
                }
            }

            if (details.earlySales.isNotEmpty()) {
                item {
                    Text("Історія дострокових продажів", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                items(details.earlySales) { sale ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Дата: ${sale.saleDate} • ${sale.quantitySold} шт.", fontWeight = FontWeight.SemiBold)
                            Text("Ціна продажу: ${formatMoney(sale.salePricePerBond, issue.currency)} • Комісія: ${formatMoney(sale.saleCommission, issue.currency)}")
                            Text("Брокер: ${sale.brokerName}")
                        }
                    }
                }
            }

            item {
                Text("Графік купонних виплат (${details.coupons.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            items(details.coupons.sortedBy { it.paymentDate }, key = { it.id }) { coupon ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isPastDue = !coupon.isReceived && coupon.paymentDate <= LocalDate.now().toString()
                        Column(modifier = Modifier.weight(1f)) {
                            Text(coupon.paymentDate, fontWeight = FontWeight.SemiBold)
                            Text(
                                "На 1 шт.: ${formatMoney(coupon.amountPerBond, issue.currency)} • Всього: ${formatMoney(coupon.amountPerBond * pos.quantity, issue.currency)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (isPastDue) {
                                Text(
                                    text = "Виплата минула — відмітьте отримання",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Checkbox(
                            checked = coupon.isReceived,
                            onCheckedChange = { onToggleCoupon(coupon, it) }
                        )
                    }
                }
            }
        }
    }

    if (showEarlySaleDialog) {
        var saleDate by remember { mutableStateOf(LocalDate.now().toString()) }
        var qtySold by remember { mutableStateOf(details.remainingQuantity.toString()) }
        var salePrice by remember { mutableStateOf(issue.nominalPerBond.toString()) }
        var saleComm by remember { mutableStateOf("0.0") }

        AlertDialog(
            onDismissRequest = { showEarlySaleDialog = false },
            title = { Text("Фіксація дострокового продажу") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DatePickerField(
                        value = saleDate,
                        onDateSelected = { saleDate = it },
                        label = "Дата продажу"
                    )
                    OutlinedTextField(
                        value = qtySold,
                        onValueChange = { qtySold = it },
                        label = { Text("Кількість (макс. ${details.remainingQuantity})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = salePrice,
                        onValueChange = { salePrice = it },
                        label = { Text("Ціна продажу за 1 шт.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = saleComm,
                        onValueChange = { saleComm = it },
                        label = { Text("Комісія при продажі") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val qty = (qtySold.toIntOrNull() ?: 1).coerceIn(1, details.remainingQuantity)
                    onRecordEarlySale(
                        details,
                        saleDate,
                        qty,
                        NumberParser.parseDecimalOrNull(salePrice) ?: issue.nominalPerBond,
                        NumberParser.parseDecimalOrNull(saleComm) ?: 0.0,
                        pos.brokerName,
                        ""
                    )
                    showEarlySaleDialog = false
                }) {
                    Text("Зберегти продаж")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEarlySaleDialog = false }) {
                    Text("Скасувати")
                }
            }
        )
    }
}
