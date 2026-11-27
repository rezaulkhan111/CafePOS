package machine.code.offliecafepos.data.local.order

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import machine.code.offliecafepos.data.PaymentEntity

@Dao
interface OrderSyncDao {

    @Query("SELECT COALESCE(MAX(syncSequence), 0) + 1 FROM orders")
    suspend fun nextSequence(): Long

    @Query(
        """
        SELECT * FROM orders
        WHERE syncStatus = 'PENDING' AND receiptNumber IS NOT NULL
        ORDER BY syncSequence
        LIMIT 1
        """
    )
    suspend fun oldestPending(): OrderEntity?

    @Query("SELECT * FROM payments WHERE clientOrderId = :clientOrderId")
    suspend fun findPayments(clientOrderId: String): List<PaymentEntity>

    @Query(
        """
        UPDATE orders
        SET syncStatus = 'SYNCED', serverOrderNo = :serverOrderNo
        WHERE clientOrderId = :clientOrderId AND syncStatus = 'PENDING'
        """
    )
    suspend fun markSynced(clientOrderId: String, serverOrderNo: String)

    @Query(
        """
        UPDATE orders
        SET syncAttempts = syncAttempts + 1,
            syncStatus = CASE
                WHEN syncAttempts + 1 >= 5 THEN 'FAILED'
                ELSE 'PENDING'
            END
        WHERE clientOrderId = :clientOrderId AND syncStatus = 'PENDING'
        """
    )
    suspend fun recordFailure(clientOrderId: String)

    @Query(
        """
        SELECT * FROM orders
        WHERE syncStatus = 'FAILED'
        ORDER BY syncSequence
        """
    )
    fun observeFailedOrders(): Flow<List<OrderEntity>>

    @Query(
        """
        UPDATE orders
        SET syncStatus = 'PENDING', syncAttempts = 0
        WHERE clientOrderId = :clientOrderId AND syncStatus = 'FAILED'
        """
    )
    suspend fun resetForRetry(clientOrderId: String): Int
}