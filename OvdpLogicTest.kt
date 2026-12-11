package ua.ovdp.tracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ua.ovdp.tracker.data.local.CouponPaymentEntity
import ua.ovdp.tracker.data.local.OvdpIssueEntity
import ua.ovdp.tracker.data.local.OvdpPositionEntity
import ua.ovdp.tracker.data.local.PositionWithDetails
import ua.ovdp.tracker.data.model.CurrencyCode
import ua.ovdp.tracker.data.model.OvdpType
import ua.ovdp.tracker.data.model.TermCategory
import ua.ovdp.tracker.domain.FinanceCalculator
import ua.ovdp.tracker.domain.NumberParser

class OvdpLogicTest {

    @Test
    fun parseDecimalHandlesCommaDotAndSpaces() {
        assertEquals(954.25, NumberParser.parseDecimalOrNull("954,25")!!, 0.0001)
        assertEquals(1025.50, NumberParser.parseDecimalOrNull("1 025,50")!!, 0.0001)
        assertEquals(987.65, NumberParser.parseDecimalOrNull("987.65")!!, 0.0001)
        assertNull(NumberParser.parseDecimalOrNull("abc"))
    }

    @Test
    fun purchasePriceAndBrokerAnalyticsCalculatedCorrectly() {
        val issue = OvdpIssueEntity(
            isin = "UA4000227193",
            name = "Військові ОВДП",
            ovdpType = OvdpType.MILITARY,
            currency = CurrencyCode.UAH,
            nominalPerBond = 1000.0,
            couponRatePercent = 16.0,
            couponPeriodDays = 182,
            issueDate = "2026-01-10",
            maturityDate = "2027-01-10",
            termCategory = TermCategory.SHORT_TERM
        )
        val posMono = OvdpPositionEntity(
            id = 1L,
            isin = issue.isin,
            brokerName = "Monobank",
            purchaseDate = "2026-02-01",
            quantity = 10,
            purchasePricePerBond = 945.50,
            purchaseCommission = 15.0
        )
        val posUgb = OvdpPositionEntity(
            id = 2L,
            isin = issue.isin,
            brokerName = "Укргазбанк",
            purchaseDate = "2026-03-01",
            quantity = 5,
            purchasePricePerBond = 980.0,
            purchaseCommission = 0.0
        )
        val coupons = listOf(
            CouponPaymentEntity(id = 1L, positionId = 1L, paymentDate = "2026-07-12", amountPerBond = 80.0),
            CouponPaymentEntity(id = 2L, positionId = 1L, paymentDate = "2027-01-10", amountPerBond = 80.0)
        )
        val d1 = PositionWithDetails(posMono, issue, coupons, emptyList())
        val d2 = PositionWithDetails(posUgb, issue, emptyList(), emptyList())

        val analytics = FinanceCalculator.calculateAnalytics(listOf(d1, d2))
        val uah = analytics.byCurrency.first()
        assertEquals(14370.0, uah.investedAmount, 0.01)

        val monoRow = analytics.byBroker.first { it.label == "Monobank" }
        val ugbRow = analytics.byBroker.first { it.label == "Укргазбанк" }
        assertEquals(9470.0, monoRow.investedByCurrency[CurrencyCode.UAH]!!, 0.01)
        assertEquals(4900.0, ugbRow.investedByCurrency[CurrencyCode.UAH]!!, 0.01)

        val forecast = FinanceCalculator.forecastEarlySale(
            details = d1,
            quantityToSell = 10,
            plannedSaleDate = "2026-06-01",
            expectedSalePricePerBond = 960.0,
            saleCommission = 10.0
        )
        assertEquals(9470.0, forecast.holdPurchaseCost, 0.01)
    }

    @Test
    fun pastCouponIncludedInScheduleAndMovesToReceivedIncome() {
        val schedule = FinanceCalculator.generateCouponSchedule(
            purchaseDateStr = "2025-01-01",
            maturityDateStr = "2027-01-01",
            nominalPerBond = 1000.0,
            couponRatePercent = 16.0,
            periodDays = 182
        )
        assert(schedule.any { it.paymentDate < "2026-12-09" })

        val issue = OvdpIssueEntity(
            isin = "UA4000999999",
            name = "Тест купону",
            ovdpType = OvdpType.STANDARD,
            currency = CurrencyCode.UAH,
            nominalPerBond = 1000.0,
            couponRatePercent = 16.0,
            couponPeriodDays = 182,
            issueDate = "2025-01-01",
            maturityDate = "2027-01-01",
            termCategory = TermCategory.MEDIUM_TERM
        )
        val pos = OvdpPositionEntity(
            id = 3L,
            isin = issue.isin,
            brokerName = "ПриватБанк",
            purchaseDate = "2025-01-01",
            quantity = 2,
            purchasePricePerBond = 1000.0
        )
        val receivedPastCoupon = schedule.first().copy(id = 10L, positionId = 3L, isReceived = true)
        val analytics = FinanceCalculator.calculateAnalytics(
            listOf(PositionWithDetails(pos, issue, listOf(receivedPastCoupon), emptyList()))
        )
        val uah = analytics.byCurrency.first()
        assertEquals(receivedPastCoupon.amountPerBond * 2, uah.receivedCoupons, 0.01)
    }
}
