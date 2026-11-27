package machine.code.offliecafepos.data.repository

import androidx.room.withTransaction
import machine.code.offliecafepos.core.time.businessDateAt
import machine.code.offliecafepos.data.local.CafePosDatabase
import machine.code.offliecafepos.data.local.order.OrderEntity
import machine.code.offliecafepos.data.OrderLineEntity
import machine.code.offliecafepos.data.PaymentEntity
import machine.code.offliecafepos.data.ReceiptCounterEntity

import java.time.Instant
import java.time.format.DateTimeFormatter

class CompletedOrderRepository(
    private val database: CafePosDatabase
) {
    private val orderDao = database.orderDao()
    private val receiptDao = database.receiptCounterDao()

    suspend fun completeOrder(
        order: OrderEntity, lines: List<OrderLineEntity>, payments: List<PaymentEntity>
    ): OrderEntity = database.withTransaction {
        val existing = orderDao.findByClientId(order.clientOrderId)

        if (existing?.receiptNumber != null) {
            return@withTransaction existing
        }

        require(lines.isNotEmpty())
        require(lines.all { it.clientOrderId == order.clientOrderId && it.quantity > 0 })
        require(lines.map { it.lineId }.distinct().size == lines.size)

        require(payments.all { it.clientOrderId == order.clientOrderId })
        require(payments.all { it.appliedPoisha > 0 })
        require(payments.map { it.paymentId }.distinct().size == payments.size)

        val coveredPoisha = payments.fold(0L) { total, payment ->
            Math.addExact(total, payment.appliedPoisha)
        }
        require(coveredPoisha == order.payablePoisha) {
            "Payment amounts must cover the order payable."
        }

        val frozenServerTime = Instant.ofEpochMilli(order.serverTimeEpochMillis)
        val dateKey = businessDateAt(frozenServerTime).format(DateTimeFormatter.BASIC_ISO_DATE)

        receiptDao.initialize(ReceiptCounterEntity(businessDate = dateKey))
        receiptDao.increment(dateKey)

        val sequence = receiptDao.sequenceFor(dateKey)
        val receiptNumber = "T1-$dateKey-${sequence.toString().padStart(4, '0')}"

        val completedOrder = order.copy(
            receiptNumber = receiptNumber,
            businessDate = dateKey,
            syncStatus = "PENDING",
            syncSequence = database.orderSyncDao().nextSequence()
        )

        orderDao.saveCompletedOrder(completedOrder)
        orderDao.saveLines(lines)
        orderDao.savePayments(payments)

        completedOrder
    }

    suspend fun findCompletedOrder(clientOrderId: String): OrderEntity? =
        orderDao.findByClientId(clientOrderId)?.takeIf { it.receiptNumber != null }
}