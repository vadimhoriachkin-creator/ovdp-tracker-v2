package ua.ovdp.tracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ua.ovdp.tracker.data.model.CurrencyCode
import ua.ovdp.tracker.data.model.OvdpType
import ua.ovdp.tracker.data.model.PositionStatus
import ua.ovdp.tracker.data.model.TermCategory

class OvdpTypeConverters {
    @TypeConverter fun fromCurrency(value: CurrencyCode): String = value.name
    @TypeConverter fun toCurrency(value: String): CurrencyCode = CurrencyCode.valueOf(value)

    @TypeConverter fun fromOvdpType(value: OvdpType): String = value.name
    @TypeConverter fun toOvdpType(value: String): OvdpType = OvdpType.valueOf(value)

    @TypeConverter fun fromTermCategory(value: TermCategory): String = value.name
    @TypeConverter fun toTermCategory(value: String): TermCategory = TermCategory.valueOf(value)

    @TypeConverter fun fromPositionStatus(value: PositionStatus): String = value.name
    @TypeConverter fun toPositionStatus(value: String): PositionStatus = PositionStatus.valueOf(value)
}

@Database(
    entities = [
        OvdpIssueEntity::class,
        OvdpPositionEntity::class,
        CouponPaymentEntity::class,
        EarlySaleEntity::class,
        BrokerEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(OvdpTypeConverters::class)
abstract class OvdpDatabase : RoomDatabase() {
    abstract fun ovdpDao(): OvdpDao

    companion object {
        @Volatile
        private var INSTANCE: OvdpDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "INSERT INTO brokers (name, defaultCommissionPercent) " +
                        "SELECT 'Укргазбанк', 0.0 " +
                        "WHERE NOT EXISTS (SELECT 1 FROM brokers WHERE name = 'Укргазбанк')"
                )
            }
        }

        fun getInstance(context: Context): OvdpDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    OvdpDatabase::class.java,
                    "ovdp_tracker.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                INSTANCE?.ovdpDao()?.insertBrokers(defaultBrokers())
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }

        fun defaultBrokers(): List<BrokerEntity> = listOf(
            BrokerEntity(name = "ПриватБанк", defaultCommissionPercent = 0.0),
            BrokerEntity(name = "Monobank", defaultCommissionPercent = 0.0),
            BrokerEntity(name = "Укргазбанк", defaultCommissionPercent = 0.0),
            BrokerEntity(name = "ICU", defaultCommissionPercent = 0.0),
            BrokerEntity(name = "Універ Капітал", defaultCommissionPercent = 0.0),
            BrokerEntity(name = "КІНТО", defaultCommissionPercent = 0.0),
            BrokerEntity(name = "Дія (партнери)", defaultCommissionPercent = 0.0),
            BrokerEntity(name = "Sense Bank", defaultCommissionPercent = 0.0)
        )
    }
}
