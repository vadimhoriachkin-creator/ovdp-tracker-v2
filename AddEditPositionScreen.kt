package ua.ovdp.tracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ua.ovdp.tracker.data.local.BrokerEntity
import ua.ovdp.tracker.data.local.CouponPaymentEntity
import ua.ovdp.tracker.data.local.OvdpIssueEntity
import ua.ovdp.tracker.data.local.OvdpPositionEntity
import ua.ovdp.tracker.data.local.PositionWithDetails
import ua.ovdp.tracker.data.model.CurrencyCode
import ua.ovdp.tracker.data.model.OvdpType
import ua.ovdp.tracker.data.model.PositionStatus
import ua.ovdp.tracker.data.remote.NbuCouponItem
import ua.ovdp.tracker.data.remote.NbuOvdpRegistryItem
import ua.ovdp.tracker.domain.FinanceCalculator
import ua.ovdp.tracker.domain.NumberParser
import ua.ovdp.tracker.ui.components.DatePickerField
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditPositionScreen(
    existingPosition: PositionWithDetails? = null,
    brokers: List<BrokerEntity>,
    nbuRegistry: List<NbuOvdpRegistryItem>,
    isLoadingNbu: Boolean,
    onRequestNbuFetch: () -> Unit,
    onSave: (OvdpIssueEntity, OvdpPositionEntity, List<CouponPaymentEntity>) -> Unit,
    onBack: () -> Unit
) {
    val isEditMode = existingPosition != null
    val keyId = existingPosition?.position?.id ?: 0L

    var isin by remember(keyId) { mutableStateOf(existingPosition?.issue?.isin ?: "") }
    var name by remember(keyId) { mutableStateOf(existingPosition?.issue?.name ?: "") }
    var ovdpType by remember(keyId) { mutableStateOf(existingPosition?.issue?.ovdpType ?: OvdpType.MILITARY) }
    var currency by remember(keyId) { mutableStateOf(existingPosition?.issue?.currency ?: CurrencyCode.UAH) }
    var nominal by remember(keyId) { mutableStateOf(existingPosition?.issue?.nominalPerBond?.toString() ?: "1000") }
    var ratePercent by remember(keyId) { mutableStateOf(existingPosition?.issue?.couponRatePercent?.toString() ?: "16.5") }
    var couponPeriodDays by remember(keyId) { mutableStateOf(existingPosition?.issue?.couponPeriodDays?.toString() ?: "182") }
    var issueDate by remember(keyId) { mutableStateOf(existingPosition?.issue?.issueDate ?: LocalDate.now().minusMonths(2).toString()) }
    var maturityDate by remember(keyId) { mutableStateOf(existingPosition?.issue?.maturityDate ?: LocalDate.now().plusYears(1).toString()) }

    var selectedBroker by remember(keyId, brokers) {
        mutableStateOf(existingPosition?.position?.brokerName ?: brokers.firstOrNull()?.name ?: "ПриватБанк")
    }
    var purchaseDate by remember(keyId) { mutableStateOf(existingPosition?.position?.purchaseDate ?: LocalDate.now().toString()) }
    var quantity by remember(keyId) { mutableStateOf(existingPosition?.position?.quantity?.toString() ?: "10") }
    var purchasePrice by remember(keyId) { mutableStateOf(existingPosition?.position?.purchasePricePerBond?.toString() ?: "1000.00") }
    var commission by remember(keyId) { mutableStateOf(existingPosition?.position?.purchaseCommission?.toString() ?: "0.00") }
    var notes by remember(keyId) { mutableStateOf(existingPosition?.position?.notes ?: "") }

    var coupons by remember(keyId) { mutableStateOf(existingPosition?.coupons ?: emptyList()) }
    var selectedNbuCoupons by remember(keyId) { mutableStateOf<List<NbuCouponItem>?>(null) }
    var priceError by remember { mutableStateOf<String?>(null) }

    var showNbuConfirmDialog by remember { mutableStateOf(false) }
    var showNbuPickerDialog by remember { mutableStateOf(false) }
    var nbuSearchQuery by remember { mutableStateOf("") }

    var typeExpanded by remember { mutableStateOf(false) }
    var currencyExpanded by remember { mutableStateOf(false) }
    var brokerExpanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isEditMode) "Редагування ОВДП" else "Нова позиція ОВДП") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isEditMode) {
                OutlinedButton(
                    onClick = {
                        if (nbuRegistry.isEmpty()) showNbuConfirmDialog = true
                        else showNbuPickerDialog = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isLoadingNbu) {
                        CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.CloudDownload, contentDescription = null)
                        Text("  Завантажити випуск з реєстру НБУ")
                    }
                }

                if (nbuRegistry.isNotEmpty()) {
                    TextButton(
                        onClick = { showNbuConfirmDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Оновити довідник НБУ (${nbuRegistry.size} випусків)")
                    }
                }
            }

            Text("Параметри випуску", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            OutlinedTextField(
                value = isin,
                onValueChange = { if (!isEditMode) isin = it.uppercase().trim() },
                readOnly = isEditMode,
                label = { Text("ISIN (наприклад, UA4000227193)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Назва / опис випуску") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = it }) {
                OutlinedTextField(
                    value = ovdpType.title,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Вид ОВДП") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                    OvdpType.entries.forEach { t ->
                        DropdownMenuItem(
                            text = { Text(t.title) },
                            onClick = {
                                ovdpType = t
                                typeExpanded = false
                            }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ExposedDropdownMenuBox(
                    expanded = currencyExpanded,
                    onExpandedChange = { currencyExpanded = it },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = currency.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Валюта") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = currencyExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = currencyExpanded, onDismissRequest = { currencyExpanded = false }) {
                        CurrencyCode.entries.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.displayName) },
                                onClick = {
                                    currency = c
                                    currencyExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = nominal,
                    onValueChange = { nominal = it },
                    label = { Text("Номінал") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = ratePercent,
                    onValueChange = { ratePercent = it },
                    label = { Text("Купон (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = couponPeriodDays,
                    onValueChange = { couponPeriodDays = it },
                    label = { Text("Період (днів)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DatePickerField(
                    value = issueDate,
                    onDateSelected = { issueDate = it },
                    label = "Дата випуску",
                    modifier = Modifier.weight(1f)
                )
                DatePickerField(
                    value = maturityDate,
                    onDateSelected = { maturityDate = it },
                    label = "Погашення",
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider()
            Text("Параметри купівлі", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            ExposedDropdownMenuBox(expanded = brokerExpanded, onExpandedChange = { brokerExpanded = it }) {
                OutlinedTextField(
                    value = selectedBroker,
                    onValueChange = { selectedBroker = it },
                    label = { Text("Брокер / банк") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = brokerExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = brokerExpanded, onDismissRequest = { brokerExpanded = false }) {
                    brokers.forEach { b ->
                        DropdownMenuItem(
                            text = { Text(b.name) },
                            onClick = {
                                selectedBroker = b.name
                                brokerExpanded = false
                            }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DatePickerField(
                    value = purchaseDate,
                    onDateSelected = { newDate ->
                        purchaseDate = newDate
                        val nbuList = selectedNbuCoupons
                        if (nbuList != null) {
                            coupons = nbuList
                                .filter { it.paymentDate > newDate }
                                .map { c ->
                                    CouponPaymentEntity(
                                        positionId = 0,
                                        paymentDate = c.paymentDate,
                                        amountPerBond = c.amountPerBond,
                                        isReceived = false
                                    )
                                }
                        } else if (!isEditMode && coupons.isNotEmpty()) {
                            coupons = FinanceCalculator.generateCouponSchedule(
                                purchaseDateStr = newDate,
                                maturityDateStr = maturityDate,
                                nominalPerBond = NumberParser.parseDecimalOrNull(nominal) ?: 1000.0,
                                couponRatePercent = NumberParser.parseDecimalOrNull(ratePercent) ?: 0.0,
                                periodDays = couponPeriodDays.toIntOrNull() ?: 182
                            )
                        }
                    },
                    label = "Дата купівлі",
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = { Text("Кількість (шт.)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = purchasePrice,
                    onValueChange = {
                        purchasePrice = it
                        priceError = null
                    },
                    label = { Text("Ціна купівлі (за 1 шт.)") },
                    isError = priceError != null,
                    supportingText = priceError?.let { err -> { Text(err) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = commission,
                    onValueChange = { commission = it },
                    label = { Text("Комісія (загальна)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Нотатки (необов'язково)") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = {
                    val existingByDate = coupons.associateBy { it.paymentDate }
                    val generated = FinanceCalculator.generateCouponSchedule(
                        purchaseDateStr = purchaseDate,
                        maturityDateStr = maturityDate,
                        nominalPerBond = NumberParser.parseDecimalOrNull(nominal) ?: 1000.0,
                        couponRatePercent = NumberParser.parseDecimalOrNull(ratePercent) ?: 0.0,
                        periodDays = couponPeriodDays.toIntOrNull() ?: 182
                    )
                    coupons = generated.map { c ->
                        val prev = existingByDate[c.paymentDate]
                        if (prev != null) c.copy(isReceived = prev.isReceived, receivedDate = prev.receivedDate)
                        else c
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Оновити графік купонів (${coupons.size} виплат)")
            }

            if (coupons.isNotEmpty()) {
                Text(
                    text = "Купонів у графіку: ${coupons.size} (перший ${coupons.first().paymentDate}, по ${coupons.first().amountPerBond} ${currency.symbol})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    val parsedPrice = NumberParser.parseDecimalOrNull(purchasePrice)
                    if (parsedPrice == null || parsedPrice <= 0.0) {
                        priceError = "Введіть коректну ціну"
                        return@Button
                    }

                    val cleanIsin = isin.ifBlank { "UA_CUSTOM_${System.currentTimeMillis()}" }
                    val parsedNominal = NumberParser.parseDecimalOrNull(nominal) ?: 1000.0
                    val parsedRate = NumberParser.parseDecimalOrNull(ratePercent) ?: 0.0
                    val parsedCommission = NumberParser.parseDecimalOrNull(commission) ?: 0.0

                    val issue = OvdpIssueEntity(
                        isin = cleanIsin,
                        name = name.ifBlank { "ОВДП $cleanIsin" },
                        ovdpType = ovdpType,
                        currency = currency,
                        nominalPerBond = parsedNominal,
                        couponRatePercent = parsedRate,
                        couponPeriodDays = couponPeriodDays.toIntOrNull() ?: 182,
                        issueDate = issueDate,
                        maturityDate = maturityDate,
                        termCategory = FinanceCalculator.inferTermCategory(issueDate, maturityDate)
                    )
                    val pos = OvdpPositionEntity(
                        id = existingPosition?.position?.id ?: 0L,
                        isin = cleanIsin,
                        brokerName = selectedBroker.ifBlank { "Не вказано" },
                        purchaseDate = purchaseDate,
                        quantity = quantity.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                        purchasePricePerBond = parsedPrice,
                        purchaseCommission = parsedCommission,
                        notes = notes,
                        status = existingPosition?.position?.status ?: PositionStatus.ACTIVE
                    )
                    val finalCoupons = if (coupons.isNotEmpty()) coupons else {
                        FinanceCalculator.generateCouponSchedule(
                            purchaseDateStr = purchaseDate,
                            maturityDateStr = maturityDate,
                            nominalPerBond = issue.nominalPerBond,
                            couponRatePercent = issue.couponRatePercent,
                            periodDays = issue.couponPeriodDays
                        )
                    }
                    onSave(issue, pos, finalCoupons)
                },
                enabled = maturityDate.isNotBlank() && (quantity.toIntOrNull() ?: 0) > 0,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isEditMode) "Зберегти зміни" else "Зберегти позицію")
            }
        }
    }

    if (showNbuConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showNbuConfirmDialog = false },
            title = { Text("Завантаження з публічного реєстру") },
            text = {
                Text("Додаток виконає одноразовий HTTPS-запит до відкритого API Депозитарію НБУ (bank.gov.ua/depo_securities?json), щоб отримати перелік випусків ОВДП та дати купонів. Продовжити?")
            },
            confirmButton = {
                Button(onClick = {
                    showNbuConfirmDialog = false
                    onRequestNbuFetch()
                    showNbuPickerDialog = true
                }) {
                    Text("Завантажити")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNbuConfirmDialog = false }) {
                    Text("Скасувати")
                }
            }
        )
    }

    if (showNbuPickerDialog && nbuRegistry.isNotEmpty()) {
        val filteredRegistry = remember(nbuRegistry, nbuSearchQuery) {
            if (nbuSearchQuery.isBlank()) nbuRegistry.take(50)
            else nbuRegistry.filter {
                it.isin.contains(nbuSearchQuery, ignoreCase = true) ||
                    it.description.contains(nbuSearchQuery, ignoreCase = true) ||
                    it.maturityDate.contains(nbuSearchQuery)
            }.take(50)
        }
        AlertDialog(
            onDismissRequest = { showNbuPickerDialog = false },
            title = { Text("Оберіть випуск ОВДП (НБУ)") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = nbuSearchQuery,
                        onValueChange = { nbuSearchQuery = it },
                        label = { Text("Пошук за ISIN або датою") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.height(300.dp)) {
                        items(filteredRegistry) { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        isin = item.isin
                                        name = item.description
                                        ovdpType = item.ovdpType
                                        currency = item.currency
                                        nominal = item.nominal.toString()
                                        ratePercent = item.couponRatePercent.toString()
                                        couponPeriodDays = item.couponPeriodDays.toString()
                                        issueDate = item.issueDate
                                        maturityDate = item.maturityDate
                                        selectedNbuCoupons = item.coupons
                                        coupons = item.coupons
                                            .filter { it.paymentDate > purchaseDate }
                                            .map { c ->
                                                CouponPaymentEntity(
                                                    positionId = 0,
                                                    paymentDate = c.paymentDate,
                                                    amountPerBond = c.amountPerBond,
                                                    isReceived = false
                                                )
                                            }
                                        showNbuPickerDialog = false
                                    }
                                    .padding(vertical = 8.dp)
                            ) {
                                Text(item.isin, fontWeight = FontWeight.Bold)
                                Text(
                                    "${item.currency.name} • ${item.couponRatePercent}% • Погашення: ${item.maturityDate}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNbuPickerDialog = false }) {
                    Text("Закрити")
                }
            }
        )
    }
}
