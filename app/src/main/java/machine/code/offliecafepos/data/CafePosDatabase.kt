package machine.code.offliecafepos.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ReceiptCounterEntity::class, OrderEntity::class, OrderLineEntity::class, PaymentEntity::class, CardAttemptEntity::class],
    version = 1,
    exportSchema = true
)
abstract class CafePosDatabase : RoomDatabase() {
    abstract fun receiptCounterDao(): ReceiptCounterDao
    abstract fun orderDao(): OrderDao
    abstract fun cardAttemptDao(): CardAttemptDao
    abstract fun orderSyncDao(): OrderSyncDao
    abstract fun salesSummaryDao(): SalesSummaryDao
}