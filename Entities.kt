package ua.ovdp.tracker.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import kotlinx.serialization.Serializable
import ua.ovdp.tracker.data.model.CurrencyCode
import ua.ovdp.tracker.data.model.OvdpType
import ua.ovdp.tracker.data.model.PositionStatus
import ua.ovdp.tracker.data.model.TermCategory

@Serializable
@Entity(tableName = "ovdp_issues")
data class OvdpIssueEntity(
    @PrimaryKey
    val isin: String,
    val name: String,
    val ovdpType: OvdpType,
    val currency: CurrencyCode,
    val nominalPerBond: Double,
    val couponRatePercent: Double,
    val couponPeriodDays: Int,
    val issueDate: String,      // yyyy-MM-dd
    val maturityDate: String,   // yyyy-MM-dd
    val termCategory: TermCategory
)

@Serializable
@Entity(
    tableName = "ovdp_positions",
    foreignKeys = [
        ForeignKey(
            entity = OvdpIssueEntity::class,
            parentColumns = ["isin"],
            childColumns = ["isin"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("isin")]
)
data class OvdpPositionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val isin: String,
    val brokerName: String,
    val purchaseDate: String, // yyyy-MM-dd
    val quantity: Int,
    val purchasePricePerBond: Double,
    val purchaseCommission: Double = 0.0,
    val notes: String = "",
    val status: PositionStatus = PositionStatus.ACTIVE
)

@Serializable
@Entity(
    tableName = "coupon_payments",
    foreignKeys = [
        ForeignKey(
            entity = OvdpPositionEntity::class,
            parentColumns = ["id"],
            childColumns = ["positionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("positionId")]
)
data class CouponPaymentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val positionId: Long,
    val paymentDate: String, // yyyy-MM-dd
    val amountPerBond: Double,
    val isReceived: Boolean = false,
    val receivedDate: String? = null
)

@Serializable
@Entity(
    tableName = "early_sales",
    foreignKeys = [
        ForeignKey(
            entity = OvdpPositionEntity::class,
            parentColumns = ["id"],
            childColumns = ["positionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("positionId")]
)
data class EarlySaleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val positionId: Long,
    val saleDate: String, // yyyy-MM-dd
    val quantitySold: Int,
    val salePricePerBond: Double,
    val saleCommission: Double = 0.0,
    val brokerName: String,
    val notes: String = ""
)

@Serializable
@Entity(tableName = "brokers")
data class BrokerEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val defaultCommissionPercent: Double = 0.0
)

data class PositionWithDetails(
    @Embedded val position: OvdpPositionEntity,
    @Relation(
        parentColumn = "isin",
        entityColumn = "isin"
    )
    val issue: OvdpIssueEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "positionId"
    )
    val coupons: List<CouponPaymentEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "positionId"
    )
    val earlySales: List<EarlySaleEntity>
) {
    val totalSoldQuantity: Int
        get() = earlySales.sumOf { it.quantitySold }

    val remainingQuantity: Int
        get() = (position.quantity - totalSoldQuantity).coerceAtLeast(0)

    val totalPurchaseCost: Double
        get() = position.quantity * position.purchasePricePerBond + position.purchaseCommission
}
