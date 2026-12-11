package ua.ovdp.tracker.data.backup

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ua.ovdp.tracker.data.local.BrokerEntity
import ua.ovdp.tracker.data.local.CouponPaymentEntity
import ua.ovdp.tracker.data.local.EarlySaleEntity
import ua.ovdp.tracker.data.local.OvdpDao
import ua.ovdp.tracker.data.local.OvdpIssueEntity
import ua.ovdp.tracker.data.local.OvdpPositionEntity
import java.time.Instant

@Serializable
data class OvdpBackupPayload(
    val version: Int = 1,
    val exportedAt: String,
    val issues: List<OvdpIssueEntity>,
    val positions: List<OvdpPositionEntity>,
    val coupons: List<CouponPaymentEntity>,
    val earlySales: List<EarlySaleEntity>,
    val brokers: List<BrokerEntity>
)

class BackupManager(
    private val context: Context,
    private val dao: OvdpDao
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = OvdpBackupPayload(
                exportedAt = Instant.now().toString(),
                issues = dao.getAllIssuesOnce(),
                positions = dao.getAllPositionsOnce(),
                coupons = dao.getAllCouponsOnce(),
                earlySales = dao.getAllEarlySalesOnce(),
                brokers = dao.getAllBrokersOnce()
            )
            val encoded = json.encodeToString(payload)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(encoded.toByteArray(Charsets.UTF_8))
            } ?: error("Не вдалося відкрити файл для запису")

            payload.positions.size
        }
    }

    suspend fun importFromUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Не вдалося прочитати вибраний файл")

            val payload = json.decodeFromString<OvdpBackupPayload>(raw)
            dao.replaceAllData(
                issues = payload.issues,
                positions = payload.positions,
                coupons = payload.coupons,
                sales = payload.earlySales,
                brokers = payload.brokers
            )
            payload.positions.size
        }
    }
}
