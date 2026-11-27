package machine.code.offliecafepos.data.repository

import androidx.room.withTransaction
import machine.code.offliecafepos.data.OrderLineEntity
import machine.code.offliecafepos.data.local.CafePosDatabase
import machine.code.offliecafepos.data.local.order.OrderEntity
import javax.inject.Inject

data class SavedCheckout(
    val order: OrderEntity, val lines: List<OrderLineEntity>
)

class CheckoutRecoveryRepository @Inject constructor(
    private val database: CafePosDatabase
) {
    suspend fun findSavedCheckout(): SavedCheckout? = database.withTransaction {
        val dao = database.orderDao()
        val order = dao.findCheckoutToResume() ?: return@withTransaction null
        val lines = dao.findLines(order.clientOrderId)

        check(lines.isNotEmpty()) { "Saved checkout has no order lines." }

        SavedCheckout(order = order, lines = lines)
    }
}