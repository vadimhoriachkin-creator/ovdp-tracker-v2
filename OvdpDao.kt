package ua.ovdp.tracker.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface OvdpDao {

    @Transaction
    @Query("SELECT * FROM ovdp_positions ORDER BY purchaseDate DESC")
    fun observeAllPositionsWithDetails(): Flow<List<PositionWithDetails>>

    @Transaction
    @Query("SELECT * FROM ovdp_positions WHERE id = :positionId")
    fun observePositionById(positionId: Long): Flow<PositionWithDetails?>

    @Query("SELECT * FROM ovdp_issues ORDER BY maturityDate ASC")
    fun observeAllIssues(): Flow<List<OvdpIssueEntity>>

    @Query("SELECT * FROM brokers ORDER BY name ASC")
    fun observeAllBrokers(): Flow<List<BrokerEntity>>

    @Upsert
    suspend fun upsertIssue(issue: OvdpIssueEntity)

    @Upsert
    suspend fun upsertIssues(issues: List<OvdpIssueEntity>)

    @Insert
    suspend fun insertPosition(position: OvdpPositionEntity): Long

    @Update
    suspend fun updatePosition(position: OvdpPositionEntity)

    @Delete
    suspend fun deletePosition(position: OvdpPositionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoupons(coupons: List<CouponPaymentEntity>)

    @Update
    suspend fun updateCoupon(coupon: CouponPaymentEntity)

    @Query("DELETE FROM coupon_payments WHERE positionId = :positionId")
    suspend fun deleteCouponsForPosition(positionId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEarlySale(sale: EarlySaleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEarlySales(sales: List<EarlySaleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBroker(broker: BrokerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBrokers(brokers: List<BrokerEntity>)

    @Delete
    suspend fun deleteBroker(broker: BrokerEntity)

    @Query("SELECT * FROM ovdp_issues")
    suspend fun getAllIssuesOnce(): List<OvdpIssueEntity>

    @Query("SELECT * FROM ovdp_positions")
    suspend fun getAllPositionsOnce(): List<OvdpPositionEntity>

    @Query("SELECT * FROM coupon_payments")
    suspend fun getAllCouponsOnce(): List<CouponPaymentEntity>

    @Query("SELECT * FROM early_sales")
    suspend fun getAllEarlySalesOnce(): List<EarlySaleEntity>

    @Query("SELECT * FROM brokers")
    suspend fun getAllBrokersOnce(): List<BrokerEntity>

    @Query("DELETE FROM coupon_payments")
    suspend fun clearCoupons()

    @Query("DELETE FROM early_sales")
    suspend fun clearEarlySales()

    @Query("DELETE FROM ovdp_positions")
    suspend fun clearPositions()

    @Query("DELETE FROM ovdp_issues")
    suspend fun clearIssues()

    @Query("DELETE FROM brokers")
    suspend fun clearBrokers()

    @Transaction
    suspend fun replaceAllData(
        issues: List<OvdpIssueEntity>,
        positions: List<OvdpPositionEntity>,
        coupons: List<CouponPaymentEntity>,
        sales: List<EarlySaleEntity>,
        brokers: List<BrokerEntity>
    ) {
        clearCoupons()
        clearEarlySales()
        clearPositions()
        clearIssues()
        clearBrokers()

        if (brokers.isNotEmpty()) insertBrokers(brokers)
        if (issues.isNotEmpty()) upsertIssues(issues)
        positions.forEach { insertPosition(it) }
        if (coupons.isNotEmpty()) insertCoupons(coupons)
        if (sales.isNotEmpty()) insertEarlySales(sales)
    }
}
