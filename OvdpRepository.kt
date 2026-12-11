package ua.ovdp.tracker.data.repository

import kotlinx.coroutines.flow.Flow
import ua.ovdp.tracker.data.local.BrokerEntity
import ua.ovdp.tracker.data.local.CouponPaymentEntity
import ua.ovdp.tracker.data.local.EarlySaleEntity
import ua.ovdp.tracker.data.local.OvdpDao
import ua.ovdp.tracker.data.local.OvdpIssueEntity
import ua.ovdp.tracker.data.local.OvdpPositionEntity
import ua.ovdp.tracker.data.local.PositionWithDetails
import ua.ovdp.tracker.data.model.PositionStatus
import ua.ovdp.tracker.data.remote.NbuApiService
import ua.ovdp.tracker.data.remote.NbuOvdpRegistryItem

class OvdpRepository(
    private val dao: OvdpDao,
    private val nbuApiService: NbuApiService
) {
    val allPositions: Flow<List<PositionWithDetails>> = dao.observeAllPositionsWithDetails()
    val allIssues: Flow<List<OvdpIssueEntity>> = dao.observeAllIssues()
    val allBrokers: Flow<List<BrokerEntity>> = dao.observeAllBrokers()

    fun observePosition(id: Long): Flow<PositionWithDetails?> = dao.observePositionById(id)

    suspend fun savePositionWithIssueAndCoupons(
        issue: OvdpIssueEntity,
        position: OvdpPositionEntity,
        coupons: List<CouponPaymentEntity>
    ): Long {
        dao.upsertIssue(issue)
        val posId = if (position.id == 0L) {
            dao.insertPosition(position)
        } else {
            dao.updatePosition(position)
            dao.deleteCouponsForPosition(position.id)
            position.id
        }
        val boundCoupons = coupons.map { it.copy(id = 0, positionId = posId) }
        if (boundCoupons.isNotEmpty()) {
            dao.insertCoupons(boundCoupons)
        }
        return posId
    }

    suspend fun deletePosition(position: OvdpPositionEntity) {
        dao.deletePosition(position)
    }

    suspend fun toggleCouponReceived(coupon: CouponPaymentEntity, received: Boolean, receivedDate: String?) {
        dao.updateCoupon(
            coupon.copy(
                isReceived = received,
                receivedDate = if (received) receivedDate else null
            )
        )
    }

    suspend fun markPositionMatured(position: OvdpPositionEntity) {
        dao.updatePosition(position.copy(status = PositionStatus.MATURED))
    }

    suspend fun recordEarlySale(
        positionDetails: PositionWithDetails,
        saleDate: String,
        quantitySold: Int,
        salePricePerBond: Double,
        saleCommission: Double,
        brokerName: String,
        notes: String
    ) {
        val sale = EarlySaleEntity(
            positionId = positionDetails.position.id,
            saleDate = saleDate,
            quantitySold = quantitySold,
            salePricePerBond = salePricePerBond,
            saleCommission = saleCommission,
            brokerName = brokerName,
            notes = notes
        )
        dao.insertEarlySale(sale)

        val newSoldTotal = positionDetails.totalSoldQuantity + quantitySold
        if (newSoldTotal >= positionDetails.position.quantity) {
            dao.updatePosition(positionDetails.position.copy(status = PositionStatus.SOLD_EARLY))
        }
    }

    suspend fun addBroker(name: String, defaultCommissionPercent: Double) {
        dao.insertBroker(BrokerEntity(name = name.trim(), defaultCommissionPercent = defaultCommissionPercent))
    }

    suspend fun deleteBroker(broker: BrokerEntity) {
        dao.deleteBroker(broker)
    }

    suspend fun fetchPublicRegistryFromNbu(): Result<List<NbuOvdpRegistryItem>> {
        return nbuApiService.fetchOvdpRegistry()
    }
}
