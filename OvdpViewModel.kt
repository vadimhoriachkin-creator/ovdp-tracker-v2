package ua.ovdp.tracker.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ua.ovdp.tracker.data.backup.BackupManager
import ua.ovdp.tracker.data.local.BrokerEntity
import ua.ovdp.tracker.data.local.CouponPaymentEntity
import ua.ovdp.tracker.data.local.OvdpIssueEntity
import ua.ovdp.tracker.data.local.OvdpPositionEntity
import ua.ovdp.tracker.data.local.PositionWithDetails
import ua.ovdp.tracker.data.remote.NbuOvdpRegistryItem
import ua.ovdp.tracker.data.repository.OvdpRepository
import ua.ovdp.tracker.data.security.PinManager
import ua.ovdp.tracker.domain.FinanceCalculator
import ua.ovdp.tracker.domain.PortfolioAnalytics
import java.time.LocalDate

class OvdpViewModel(
    private val repository: OvdpRepository,
    private val backupManager: BackupManager,
    private val pinManager: PinManager
) : ViewModel() {

    val positions: StateFlow<List<PositionWithDetails>> = repository.allPositions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val brokers: StateFlow<List<BrokerEntity>> = repository.allBrokers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val analytics: StateFlow<PortfolioAnalytics> = positions
        .map { FinanceCalculator.calculateAnalytics(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            FinanceCalculator.calculateAnalytics(emptyList())
        )

    private val _isPinEnabled = MutableStateFlow(pinManager.isPinEnabled())
    val isPinEnabled: StateFlow<Boolean> = _isPinEnabled.asStateFlow()

    private val _isUnlocked = MutableStateFlow(!pinManager.isPinEnabled())
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

    private val _nbuRegistry = MutableStateFlow<List<NbuOvdpRegistryItem>>(emptyList())
    val nbuRegistry: StateFlow<List<NbuOvdpRegistryItem>> = _nbuRegistry.asStateFlow()

    private val _isLoadingNbu = MutableStateFlow(false)
    val isLoadingNbu: StateFlow<Boolean> = _isLoadingNbu.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun observePosition(id: Long) = repository.observePosition(id)

    fun verifyPin(input: String) {
        if (pinManager.verifyPin(input)) {
            _isUnlocked.value = true
            _pinError.value = null
        } else {
            _pinError.value = "Невірний PIN-код"
        }
    }

    fun setPin(newPin: String) {
        pinManager.setPin(newPin)
        _isPinEnabled.value = true
        _isUnlocked.value = true
        _statusMessage.value = "PIN-код встановлено"
    }

    fun disablePin() {
        pinManager.disablePin()
        _isPinEnabled.value = false
        _isUnlocked.value = true
        _statusMessage.value = "PIN-код вимкнено"
    }

    fun savePosition(
        issue: OvdpIssueEntity,
        position: OvdpPositionEntity,
        coupons: List<CouponPaymentEntity>,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            repository.savePositionWithIssueAndCoupons(issue, position, coupons)
            _statusMessage.value = "Позицію ${issue.isin} збережено"
            onSaved()
        }
    }

    fun deletePosition(position: OvdpPositionEntity, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deletePosition(position)
            _statusMessage.value = "Позицію видалено"
            onDeleted()
        }
    }

    fun toggleCouponReceived(coupon: CouponPaymentEntity, received: Boolean) {
        viewModelScope.launch {
            repository.toggleCouponReceived(
                coupon = coupon,
                received = received,
                receivedDate = if (received) LocalDate.now().toString() else null
            )
        }
    }

    fun markPositionMatured(position: OvdpPositionEntity) {
        viewModelScope.launch {
            repository.markPositionMatured(position)
            _statusMessage.value = "Позицію позначено як погашену"
        }
    }

    fun recordEarlySale(
        details: PositionWithDetails,
        saleDate: String,
        quantitySold: Int,
        salePricePerBond: Double,
        saleCommission: Double,
        brokerName: String,
        notes: String
    ) {
        viewModelScope.launch {
            repository.recordEarlySale(
                positionDetails = details,
                saleDate = saleDate,
                quantitySold = quantitySold,
                salePricePerBond = salePricePerBond,
                saleCommission = saleCommission,
                brokerName = brokerName,
                notes = notes
            )
            _statusMessage.value = "Достроковий продаж зафіксовано"
        }
    }

    fun fetchNbuRegistry() {
        viewModelScope.launch {
            _isLoadingNbu.value = true
            repository.fetchPublicRegistryFromNbu()
                .onSuccess { list ->
                    _nbuRegistry.value = list
                    _statusMessage.value = "Завантажено ${list.size} випусків ОВДП з реєстру НБУ"
                }
                .onFailure { err ->
                    _statusMessage.value = "Помилка завантаження з НБУ: ${err.localizedMessage ?: "немає зв'язку"}"
                }
            _isLoadingNbu.value = false
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            backupManager.exportToUri(uri)
                .onSuccess { count ->
                    _statusMessage.value = "Резервну копію збережено ($count позицій)"
                }
                .onFailure { err ->
                    _statusMessage.value = "Помилка збереження: ${err.localizedMessage}"
                }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            backupManager.importFromUri(uri)
                .onSuccess { count ->
                    _statusMessage.value = "Дані відновлено ($count позицій)"
                }
                .onFailure { err ->
                    _statusMessage.value = "Помилка читання файлу: ${err.localizedMessage}"
                }
        }
    }

    fun addBroker(name: String, commissionPercent: Double) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addBroker(name, commissionPercent)
            _statusMessage.value = "Брокера «$name» додано"
        }
    }

    fun deleteBroker(broker: BrokerEntity) {
        viewModelScope.launch {
            repository.deleteBroker(broker)
        }
    }

    class Factory(
        private val repository: OvdpRepository,
        private val backupManager: BackupManager,
        private val pinManager: PinManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OvdpViewModel(repository, backupManager, pinManager) as T
        }
    }
}
