package ua.ovdp.tracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ua.ovdp.tracker.data.local.PositionWithDetails
import ua.ovdp.tracker.data.model.PositionStatus
import ua.ovdp.tracker.domain.FinanceCalculator
import ua.ovdp.tracker.domain.NumberParser
import ua.ovdp.tracker.ui.components.DatePickerField
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EarlySaleForecastScreen(
    positions: List<PositionWithDetails>,
    preselectedPositionId: Long?
) {
    val activePositions = remember(positions) {
        positions.filter { it.position.status == PositionStatus.ACTIVE && it.remainingQuantity > 0 }
    }

    var selectedPosition by remember(activePositions, preselectedPositionId) {
        mutableStateOf(
            activePositions.firstOrNull { it.position.id == preselectedPositionId }
                ?: activePositions.firstOrNull()
        )
    }

    var dropdownExpanded by remember { mutableStateOf(false) }
    var quantityInput by remember(selectedPosition) {
        mutableStateOf((selectedPosition?.remainingQuantity ?: 1).toString())
    }
    var plannedSaleDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var expectedPrice by remember(selectedPosition) {
        mutableStateOf((selectedPosition?.issue?.nominalPerBond ?: 1000.0).toString())
    }
    var saleCommission by remember { mutableStateOf("0.0") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Прогноз втрат при достроковому продажі",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        if (activePositions.isEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Немає активних позицій ОВДП для розрахунку прогнозу.",
                    modifier = Modifier.padding(16.dp)
                )
            }
            return@Column
        }

        ExposedDropdownMenuBox(
            expanded = dropdownExpanded,
            onExpandedChange = { dropdownExpanded = it }
        ) {
            OutlinedTextField(
                value = selectedPosition?.let { "${it.issue.isin} (${it.remainingQuantity} шт.)" } ?: "",
                onValueChange = {},
                readOnly = true,
                label = { Text("Оберіть позицію ОВДП") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = dropdownExpanded,
                onDismissRequest = { dropdownExpanded = false }
            ) {
                activePositions.forEach { pos ->
                    DropdownMenuItem(
                        text = { Text("${pos.issue.isin} • ${pos.position.brokerName} (${pos.remainingQuantity} шт.)") },
                        onClick = {
                            selectedPosition = pos
                            dropdownExpanded = false
                        }
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = quantityInput,
                onValueChange = { quantityInput = it },
                label = { Text("Кількість (шт.)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            DatePickerField(
                value = plannedSaleDate,
                onDateSelected = { plannedSaleDate = it },
                label = "Планова дата продажу",
                modifier = Modifier.weight(1f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = expectedPrice,
                onValueChange = { expectedPrice = it },
                label = { Text("Очікувана ціна (за 1 шт.)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = saleCommission,
                onValueChange = { saleCommission = it },
                label = { Text("Комісія брокера") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        val current = selectedPosition
        if (current != null) {
            val forecast = FinanceCalculator.forecastEarlySale(
                details = current,
                quantityToSell = quantityInput.toIntOrNull() ?: current.remainingQuantity,
                plannedSaleDate = plannedSaleDate,
                expectedSalePricePerBond = NumberParser.parseDecimalOrNull(expectedPrice) ?: current.issue.nominalPerBond,
                saleCommission = NumberParser.parseDecimalOrNull(saleCommission) ?: 0.0
            )

            val isLoss = forecast.netLossFromEarlySale > 0.0
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (isLoss) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isLoss) "Прогнозовані втрати при продажі" else "Прогнозована вигода при продажі",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${formatMoney(kotlin.math.abs(forecast.netLossFromEarlySale), forecast.currency)} (${String.format(Locale.US, "%.1f", kotlin.math.abs(forecast.lossPercentOfHoldProfit))}% від доходу до погашення)",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Недоотримані майбутні купони: ${formatMoney(forecast.lostFutureCoupons, forecast.currency)}")
                    Text("Різниця ціни до номіналу (з комісією): ${formatMoney(forecast.capitalDifferenceVsNominal, forecast.currency)}")
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Порівняння сценаріїв (${forecast.quantityToSell} шт.)", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text("1. Утримання до погашення (${current.issue.maturityDate}):", fontWeight = FontWeight.SemiBold)
                    Text("• Номінал при погашенні: ${formatMoney(forecast.holdMaturityNominal, forecast.currency)}")
                    Text("• Отримані + майбутні купони: ${formatMoney(forecast.holdAlreadyReceivedCoupons + forecast.holdFutureCoupons, forecast.currency)}")
                    Text("• Чистий прибуток: ${formatMoney(forecast.holdNetProfit, forecast.currency)}")
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("2. Достроковий продаж ($plannedSaleDate):", fontWeight = FontWeight.SemiBold)
                    Text("• Виручка (за мінусом комісії): ${formatMoney(forecast.earlySaleNetProceeds, forecast.currency)}")
                    Text("• Вже отримані купони: ${formatMoney(forecast.holdAlreadyReceivedCoupons, forecast.currency)}")
                    Text("• Чистий результат: ${formatMoney(forecast.earlySaleNetProfit, forecast.currency)}")
                }
            }
        }
    }
}
