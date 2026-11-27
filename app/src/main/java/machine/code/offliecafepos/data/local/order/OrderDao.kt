package machine.code.offliecafepos.data.local.order

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import machine.code.offliecafepos.data.OrderLineEntity
import machine.code.offliecafepos.data.PaymentEntity

@Dao
interface OrderDao {
    @Query(
        """
        SELECT * FROM orders
        WHERE clientOrderId = :clientOrderId
        LIMIT 1
        """
    )
    suspend fun findByClientId(clientOrderId: String): OrderEntity?

    @Upsert
    suspend fun saveCompletedOrder(order: OrderEntity)

    @Upsert
    suspend fun saveLines(lines: List<OrderLineEntity>)

    @Upsert
    suspend fun savePayments(payments: List<PaymentEntity>)

    @Query("SELECT * FROM order_lines WHERE clientOrderId = :clientOrderId")
    suspend fun findLines(clientOrderId: String): List<OrderLineEntity>

    @Query(
        """
    SELECT orders.*
    FROM orders
    WHERE orders.receiptNumber IS NULL
      AND EXISTS (
          SELECT 1
          FROM card_attempts
          WHERE card_attempts.clientOrderId = orders.clientOrderId
            AND card_attempts.status IN (
                'PREPARED', 'DISPATCHED', 'UNKNOWN', 'APPROVED'
            )
      )
    ORDER BY orders.serverTimeEpochMillis, orders.clientOrderId
    LIMIT 1
    """
    )
    suspend fun findCheckoutToResume(): OrderEntity?
}