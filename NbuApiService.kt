package ua.ovdp.tracker.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import ua.ovdp.tracker.data.model.CurrencyCode
import ua.ovdp.tracker.data.model.OvdpType
import ua.ovdp.tracker.data.model.TermCategory
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

data class NbuCouponItem(
    val paymentDate: String, // yyyy-MM-dd
    val amountPerBond: Double
)

data class NbuOvdpRegistryItem(
    val isin: String,
    val description: String,
    val currency: CurrencyCode,
    val nominal: Double,
    val couponRatePercent: Double,
    val couponPeriodDays: Int,
    val issueDate: String,
    val maturityDate: String,
    val ovdpType: OvdpType,
    val termCategory: TermCategory,
    val coupons: List<NbuCouponItem>
)

/**
 * Завантажує публічний довідник цінних паперів Депозитарію НБУ:
 * https://bank.gov.ua/depo_securities?json
 * Викликається виключно за явним запитом користувача.
 */
class NbuApiService {

    companion object {
        private const val NBU_DEPO_URL = "https://bank.gov.ua/depo_securities?json"
    }

    suspend fun fetchOvdpRegistry(): Result<List<NbuOvdpRegistryItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(NBU_DEPO_URL)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/json")
            }

            try {
                val responseCode = connection.responseCode
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    error("Сервер НБУ повернув код $responseCode")
                }

                val body = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use {
                    it.readText()
                }

                parseNbuSecuritiesJson(body)
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun parseNbuSecuritiesJson(rawJson: String): List<NbuOvdpRegistryItem> {
        val jsonArray = JSONArray(rawJson)
        val result = mutableListOf<NbuOvdpRegistryItem>()

        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.optJSONObject(i) ?: continue
            val cpType = obj.optString("cptype", "")
            // DCP — облігації внутрішньої державної позики (ОВДП)
            if (!cpType.equals("DCP", ignoreCase = true)) continue

            val isin = obj.optString("cpcode", "").trim()
            if (isin.isBlank()) continue

            val valCode = obj.optString("val_code", "UAH").uppercase()
            val currency = when (valCode) {
                "USD" -> CurrencyCode.USD
                "EUR" -> CurrencyCode.EUR
                else -> CurrencyCode.UAH
            }

            val nominal = obj.optDouble("nominal", 1000.0).takeIf { !it.isNaN() && it > 0 } ?: 1000.0
            val rate = obj.optDouble("auk_proc", 0.0).takeIf { !it.isNaN() } ?: 0.0
            val payPeriod = obj.optInt("pay_period", 182).takeIf { it > 0 } ?: 182
            val descr = obj.optString("cpdescr", "ОВДП $isin").ifBlank { "ОВДП $isin" }

            val issueDate = normalizeDate(obj.optString("razm_date", ""))
            val maturityDate = normalizeDate(obj.optString("pgs_date", ""))
            if (maturityDate.isBlank()) continue

            val ovdpType = when {
                currency != CurrencyCode.UAH -> OvdpType.CURRENCY
                descr.contains("військ", ignoreCase = true) -> OvdpType.MILITARY
                descr.contains("індекс", ignoreCase = true) -> OvdpType.INDEXED
                else -> OvdpType.STANDARD
            }

            val termCategory = inferTermCategory(issueDate, maturityDate)

            val couponsList = mutableListOf<NbuCouponItem>()
            val paymentsArr = obj.optJSONArray("payments")
            if (paymentsArr != null) {
                for (j in 0 until paymentsArr.length()) {
                    val pObj = paymentsArr.optJSONObject(j) ?: continue
                    val payType = pObj.optInt("pay_type", 1)
                    // 1 — сплата відсоткового доходу (купону)
                    if (payType == 1) {
                        val payDate = normalizeDate(pObj.optString("pay_date", ""))
                        val payVal = pObj.optDouble("pay_val", 0.0)
                        if (payDate.isNotBlank() && !payVal.isNaN() && payVal > 0.0) {
                            couponsList.add(NbuCouponItem(payDate, payVal))
                        }
                    }
                }
            }

            result.add(
                NbuOvdpRegistryItem(
                    isin = isin,
                    description = descr,
                    currency = currency,
                    nominal = nominal,
                    couponRatePercent = rate,
                    couponPeriodDays = payPeriod,
                    issueDate = issueDate.ifBlank { LocalDate.now().toString() },
                    maturityDate = maturityDate,
                    ovdpType = ovdpType,
                    termCategory = termCategory,
                    coupons = couponsList.sortedBy { it.paymentDate }
                )
            )
        }
        return result.sortedBy { it.maturityDate }
    }

    private fun normalizeDate(raw: String): String {
        val cleaned = raw.trim().substringBefore("T")
        if (cleaned.isBlank()) return ""
        val formatters = listOf(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd.MM.yyyy"),
            DateTimeFormatter.ofPattern("yyyyMMdd")
        )
        for (fmt in formatters) {
            try {
                return LocalDate.parse(cleaned, fmt).toString()
            } catch (_: Exception) {
            }
        }
        return ""
    }

    private fun inferTermCategory(issueDateStr: String, maturityDateStr: String): TermCategory {
        return try {
            val start = if (issueDateStr.isNotBlank()) LocalDate.parse(issueDateStr) else LocalDate.now()
            val end = LocalDate.parse(maturityDateStr)
            val days = ChronoUnit.DAYS.between(start, end)
            when {
                days <= 366 -> TermCategory.SHORT_TERM
                days <= 1826 -> TermCategory.MEDIUM_TERM
                else -> TermCategory.LONG_TERM
            }
        } catch (_: Exception) {
            TermCategory.MEDIUM_TERM
        }
    }
}
