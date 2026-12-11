package ua.ovdp.tracker.domain

import ua.ovdp.tracker.data.local.CouponPaymentEntity
import ua.ovdp.tracker.data.local.PositionWithDetails
import ua.ovdp.tracker.data.model.CurrencyCode
import ua.ovdp.tracker.data.model.OvdpType
import ua.ovdp.tracker.data.model.PositionStatus
import ua.ovdp.tracker.data.model.TermCategory
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class CurrencyIncomeSummary(
    val currency: CurrencyCode,
    val investedAmount: Double,
    val nominalValueActive: Double,
    val receivedCoupons: Double,
    val plannedCoupons: Double,
    val realizedCapitalGain: Double,
    val plannedCapitalGain: Double
) {
    val totalReceivedIncome: Double get() = receivedCoupons + realizedCapitalGain
    val totalPlannedIncome: Double get() = plannedCoupons + plannedCapitalGain
}

data class CategoryBreakdownItem(
    val label: String,
    val count: Int,
    val investedByCurrency: Map<CurrencyCode, Double>
)

data class PortfolioAnalytics(
    val byCurrency: List<CurrencyIncomeSummary>,
    val byOvdpType: List<CategoryBreakdownItem>,
    val byTermCategory: List<CategoryBreakdownItem>,
    val byBroker: List<CategoryBreakdownItem>,
    val totalPositions: Int,
    val activePositions: Int
)

data class EarlySaleForecastResult(
    val currency: CurrencyCode,
    val quantityToSell: Int,
    val holdPurchaseCost: Double,
    val holdAlreadyReceivedCoupons: Double,
    val holdFutureCoupons: Double,
    val holdMaturityNominal: Double,
    val holdNetProfit: Double,
    val earlySaleGrossProceeds: Double,
    val earlySaleCommission: Double,
    val earlySaleNetProceeds: Double,
    val earlySaleNetProfit: Double,
    val lostFutureCoupons: Double,
    val capitalDifferenceVsNominal: Double,
    val netLossFromEarlySale: Double,
    val lossPercentOfHoldProfit: Double
)

object FinanceCalculator {

    fun calculateAnalytics(positions: List<PositionWithDetails>): PortfolioAnalytics {
        val currencySummaries = CurrencyCode.entries.mapNotNull { currency ->
            val currPositions = positions.filter { it.issue.currency == currency }
            if (currPositions.isEmpty()) return@mapNotNull null

            var invested = 0.0
            var nominalActive = 0.0
            var receivedCoupons = 0.0
            var plannedCoupons = 0.0
            var realizedCapGain = 0.0
            var plannedCapGain = 0.0

            currPositions.forEach { item ->
                val pos = item.position
                val activeQty = item.remainingQuantity
                invested += item.totalPurchaseCost

                if (pos.status == PositionStatus.ACTIVE && activeQty > 0) {
                    nominalActive += activeQty * item.issue.nominalPerBond
                    val proportionalCost = activeQty * pos.purchasePricePerBond
                    plannedCapGain += (activeQty * item.issue.nominalPerBond) - proportionalCost
                }

                item.coupons.forEach { coupon ->
                    val qtyForCoupon = if (coupon.isReceived) pos.quantity else activeQty
                    val amount = coupon.amountPerBond * qtyForCoupon
                    if (coupon.isReceived) {
                        receivedCoupons += amount
                    } else if (pos.status == PositionStatus.ACTIVE && activeQty > 0) {
                        plannedCoupons += amount
                    }
                }

                item.earlySales.forEach { sale ->
                    val costBasis = sale.quantitySold * pos.purchasePricePerBond
                    val proceeds = (sale.quantitySold * sale.salePricePerBond) - sale.saleCommission
                    realizedCapGain += (proceeds - costBasis)
                }

                if (pos.status == PositionStatus.MATURED && activeQty > 0) {
                    val costBasis = activeQty * pos.purchasePricePerBond + pos.purchaseCommission
                    val maturityProceeds = activeQty * item.issue.nominalPerBond
                    realizedCapGain += (maturityProceeds - costBasis)
                }
            }

            CurrencyIncomeSummary(
                currency = currency,
                investedAmount = invested,
                nominalValueActive = nominalActive,
                receivedCoupons = receivedCoupons,
                plannedCoupons = plannedCoupons,
                realizedCapitalGain = realizedCapGain,
                plannedCapitalGain = plannedCapGain
            )
        }

        val byType = OvdpType.entries.map { type ->
            val matching = positions.filter { it.issue.ovdpType == type }
            val byCurr = matching.groupBy { it.issue.currency }
                .mapValues { (_, list) -> list.sumOf { it.totalPurchaseCost } }
            CategoryBreakdownItem(
                label = type.title,
                count = matching.size,
                investedByCurrency = byCurr
            )
        }.filter { it.count > 0 }

        val byTerm = TermCategory.entries.map { term ->
            val matching = positions.filter { it.issue.termCategory == term }
            val byCurr = matching.groupBy { it.issue.currency }
                .mapValues { (_, list) -> list.sumOf { it.totalPurchaseCost } }
            CategoryBreakdownItem(
                label = term.title,
                count = matching.size,
                investedByCurrency = byCurr
            )
        }.filter { it.count > 0 }

        val byBroker = positions
            .groupBy { it.position.brokerName.ifBlank { "Не вказано" } }
            .map { (broker, matching) ->
                val byCurr = matching.groupBy { it.issue.currency }
                    .mapValues { (_, list) -> list.sumOf { it.totalPurchaseCost } }
                CategoryBreakdownItem(
                    label = broker,
                    count = matching.size,
                    investedByCurrency = byCurr
                )
            }
            .sortedByDescending { item -> item.investedByCurrency.values.sum() }

        return PortfolioAnalytics(
            byCurrency = currencySummaries,
            byOvdpType = byType,
            byTermCategory = byTerm,
            byBroker = byBroker,
            totalPositions = positions.size,
            activePositions = positions.count { it.position.status == PositionStatus.ACTIVE }
        )
    }

    fun forecastEarlySale(
        details: PositionWithDetails,
        quantityToSell: Int,
        plannedSaleDate: String,
        expectedSalePricePerBond: Double,
        saleCommission: Double
    ): EarlySaleForecastResult {
        val qty = quantityToSell.coerceIn(1, details.remainingQuantity.coerceAtLeast(1))
        val pos = details.position
        val issue = details.issue

        val proportionalPurchaseCommission = if (pos.quantity > 0) {
            pos.purchaseCommission * (qty.toDouble() / pos.quantity.toDouble())
        } else 0.0

        val holdPurchaseCost = qty * pos.purchasePricePerBond + proportionalPurchaseCommission

        val saleLocalDate = runCatching { LocalDate.parse(plannedSaleDate) }.getOrElse { LocalDate.now() }

        val alreadyReceivedCoupons = details.coupons
            .filter { it.isReceived || parseDateOrNull(it.paymentDate)?.isBefore(saleLocalDate) == true }
            .sumOf { it.amountPerBond * qty }

        val futureCoupons = details.coupons
            .filter { !it.isReceived && parseDateOrNull(it.paymentDate)?.isBefore(saleLocalDate) != true }
            .sumOf { it.amountPerBond * qty }

        val holdMaturityNominal = qty * issue.nominalPerBond
        val holdNetProfit = holdMaturityNominal + alreadyReceivedCoupons + futureCoupons - holdPurchaseCost

        val grossProceeds = qty * expectedSalePricePerBond
        val netProceeds = grossProceeds - saleCommission
        val earlySaleNetProfit = netProceeds + alreadyReceivedCoupons - holdPurchaseCost

        val netLoss = holdNetProfit - earlySaleNetProfit
        val capitalDiff = holdMaturityNominal - netProceeds
        val lossPct = if (holdNetProfit > 0.0) (netLoss / holdNetProfit) * 100.0 else 0.0

        return EarlySaleForecastResult(
            currency = issue.currency,
            quantityToSell = qty,
            holdPurchaseCost = holdPurchaseCost,
            holdAlreadyReceivedCoupons = alreadyReceivedCoupons,
            holdFutureCoupons = futureCoupons,
            holdMaturityNominal = holdMaturityNominal,
            holdNetProfit = holdNetProfit,
            earlySaleGrossProceeds = grossProceeds,
            earlySaleCommission = saleCommission,
            earlySaleNetProceeds = netProceeds,
            earlySaleNetProfit = earlySaleNetProfit,
            lostFutureCoupons = futureCoupons,
            capitalDifferenceVsNominal = capitalDiff,
            netLossFromEarlySale = netLoss,
            lossPercentOfHoldProfit = lossPct
        )
    }

    fun generateCouponSchedule(
        purchaseDateStr: String,
        maturityDateStr: String,
        nominalPerBond: Double,
        couponRatePercent: Double,
        periodDays: Int
    ): List<CouponPaymentEntity> {
        val purchaseDate = parseDateOrNull(purchaseDateStr) ?: LocalDate.now()
        val maturityDate = parseDateOrNull(maturityDateStr) ?: return emptyList()
        if (!maturityDate.isAfter(purchaseDate) || couponRatePercent <= 0.0 || periodDays <= 0) {
            return emptyList()
        }

        val dates = mutableListOf<LocalDate>()
        var cursor = maturityDate
        while (cursor.isAfter(purchaseDate)) {
            dates.add(cursor)
            cursor = cursor.minusDays(periodDays.toLong())
        }

        val couponAmount = nominalPerBond * (couponRatePercent / 100.0) * (periodDays / 365.0)
        val roundedAmount = Math.round(couponAmount * 100.0) / 100.0

        return dates.sorted().map { d ->
            CouponPaymentEntity(
                positionId = 0,
                paymentDate = d.toString(),
                amountPerBond = roundedAmount,
                isReceived = false
            )
        }
    }

    fun inferTermCategory(startStr: String, maturityStr: String): TermCategory {
        val start = parseDateOrNull(startStr) ?: LocalDate.now()
        val end = parseDateOrNull(maturityStr) ?: return TermCategory.MEDIUM_TERM
        val days = ChronoUnit.DAYS.between(start, end)
        return when {
            days <= 366 -> TermCategory.SHORT_TERM
            days <= 1826 -> TermCategory.MEDIUM_TERM
            else -> TermCategory.LONG_TERM
        }
    }

    private fun parseDateOrNull(raw: String): LocalDate? =
        runCatching { LocalDate.parse(raw.trim()) }.getOrNull()
}
