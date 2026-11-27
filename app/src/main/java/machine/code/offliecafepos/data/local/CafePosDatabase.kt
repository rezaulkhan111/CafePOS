package machine.code.offliecafepos.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import machine.code.offliecafepos.data.local.payment.CardAttemptDao
import machine.code.offliecafepos.data.CardAttemptEntity
import machine.code.offliecafepos.data.local.order.OrderDao
import machine.code.offliecafepos.data.local.order.OrderEntity
import machine.code.offliecafepos.data.OrderLineEntity
import machine.code.offliecafepos.data.local.order.OrderSyncDao
import machine.code.offliecafepos.data.PaymentEntity
import machine.code.offliecafepos.data.local.receipt.ReceiptCounterDao
import machine.code.offliecafepos.data.ReceiptCounterEntity
import machine.code.offliecafepos.data.local.order.SalesSummaryDao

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