package machine.code.offliecafepos.data.repository

import androidx.room.withTransaction
import machine.code.offliecafepos.data.local.CafePosDatabase
import machine.code.offliecafepos.data.CardAttemptEntity
import machine.code.offliecafepos.data.local.order.OrderEntity
import machine.code.offliecafepos.data.OrderLineEntity
import machine.code.offliecafepos.payment.CardResult
import machine.code.offliecafepos.payment.CardTerminalGateway
import java.util.UUID

class CardPaymentRepository(
    private val database: CafePosDatabase,
    private val terminal: CardTerminalGateway
) {
    private val orderDao = database.orderDao()
    private val attemptDao = database.cardAttemptDao()

    suspend fun startCardPayment(
        order: OrderEntity,
        lines: List<OrderLineEntity>,
        amountPoisha: Long
    ): CardAttemptEntity {
        val attempt = database.withTransaction {
            val savedOrder = orderDao.findByClientId(order.clientOrderId)
            check(savedOrder?.receiptNumber == null) {
                "This order has already been completed."
            }

            val existing = findBlockingAttempt(order.clientOrderId)
            if (existing != null) return@withTransaction existing

            val frozenOrder = savedOrder ?: order
            require(amountPoisha in 1..frozenOrder.payablePoisha)
            if (savedOrder == null) {
                require(lines.isNotEmpty())
                require(lines.all {
                    it.clientOrderId == order.clientOrderId && it.quantity > 0
                })

                orderDao.saveCompletedOrder(frozenOrder)
                orderDao.saveLines(lines)
            }

            val prepared = CardAttemptEntity(
                cardRef = UUID.randomUUID().toString(),
                clientOrderId = order.clientOrderId,
                amountPoisha = amountPoisha
            )
            attemptDao.insert(prepared)
            prepared
        }

        return if (attempt.status == "PREPARED" &&
            attemptDao.claimForDispatch(attempt.cardRef) == 1
        ) {
            val result = terminal.charge(attempt.amountPoisha, attempt.cardRef)
            saveResult(attempt.cardRef, result)
        } else {
            requireNotNull(attemptDao.findByRef(attempt.cardRef))
        }
    }

    suspend fun recoverCardPayment(clientOrderId: String): CardAttemptEntity? {
        val attempt = findBlockingAttempt(clientOrderId) ?: return null

        return when (attempt.status) {
            "DISPATCHED", "UNKNOWN" -> {
                val result = terminal.queryStatus(attempt.cardRef)
                saveResult(attempt.cardRef, result)
            }

            else -> attempt
        }
    }

    private suspend fun findBlockingAttempt(clientOrderId: String): CardAttemptEntity? {
        val attempts = attemptDao.findBlockingAttempts(clientOrderId)
        check(attempts.size <= 1) {
            "This order has multiple active card attempts."
        }
        return attempts.firstOrNull()
    }

    private suspend fun saveResult(ref: String, result: CardResult): CardAttemptEntity {
        when (result) {
            is CardResult.Approved -> attemptDao.markApproved(ref, result.authCode)
            is CardResult.Declined -> attemptDao.markDeclined(ref, result.reason)
            CardResult.Unknown -> attemptDao.markUnknown(ref)
        }

        return requireNotNull(attemptDao.findByRef(ref))
    }

    suspend fun loadFrozenCheckout(
        clientOrderId: String
    ): Pair<OrderEntity, List<OrderLineEntity>> = database.withTransaction {
        val order = requireNotNull(orderDao.findByClientId(clientOrderId))
        order to orderDao.findLines(clientOrderId)
    }
}