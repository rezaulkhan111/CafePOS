package machine.code.offliecafepos.data.local.seed

import androidx.room.withTransaction
import machine.code.offliecafepos.data.local.CafePosDatabase
import machine.code.offliecafepos.data.local.order.OrderEntity
import machine.code.offliecafepos.data.OrderLineEntity
import machine.code.offliecafepos.data.PaymentEntity
import machine.code.offliecafepos.data.ReceiptCounterEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.collections.all
import kotlin.collections.map

data class AppendixBLine(
    val productName: String,
    val quantity: Int,
    val sizeName: String? = null,
    val options: Map<String, Int> = emptyMap()
)

data class PricedAppendixBOrder(
    val catalogVersion: Int,
    val payablePoisha: Long,
    val pricingSnapshotJson: String,
    val lines: List<OrderLineEntity>
)

/**
 * Implement this using the original Appendix A catalog and priceOrder().
 * Each returned line must use the supplied clientOrderId and a stable line ID.
 */
fun interface AppendixBOrderPricer {
    fun price(
        clientOrderId: String, lines: List<AppendixBLine>, coupon: String?, serverTime: Instant
    ): PricedAppendixBOrder
}

class AppendixBSeeder(
    private val database: CafePosDatabase, private val pricer: AppendixBOrderPricer
) {
    suspend fun seed(): Int = database.withTransaction {
        val orders = database.orderDao()
        val receipts = database.receiptCounterDao()
        val sync = database.orderSyncDao()
        val dateKey = SALE_DATE.format(DateTimeFormatter.BASIC_ISO_DATE)
        var inserted = 0

        for (sample in samples.sortedBy { it.time }) {
            val clientId = "appendix-b-${sample.id}"
            if (orders.findByClientId(clientId) != null) continue

            val serverTime =
                SALE_DATE.atTime(LocalTime.parse(sample.time)).atZone(DHAKA).toInstant()
            val priced = pricer.price(clientId, sample.lines, sample.coupon, serverTime)

            check(priced.lines.size == sample.lines.size)
            check(priced.lines.all { it.clientOrderId == clientId })
            check(priced.lines.map { it.lineId }.distinct().size == priced.lines.size)

            val cardAmount = sample.cardPoisha ?: priced.payablePoisha
            require(cardAmount in 0L..priced.payablePoisha)
            val cashAmount = priced.payablePoisha - cardAmount

            val payments = buildList {
                if (cardAmount > 0L) {
                    add(
                        PaymentEntity(
                            clientOrderId = clientId,
                            paymentId = "card",
                            method = "CARD",
                            appliedPoisha = cardAmount
                        )
                    )
                }
                if (cashAmount > 0L) {
                    add(
                        PaymentEntity(
                            clientOrderId = clientId,
                            paymentId = "cash",
                            method = "CASH",
                            appliedPoisha = cashAmount,
                            cashTenderedPoisha = cashAmount
                        )
                    )
                }
            }

            receipts.initialize(ReceiptCounterEntity(businessDate = dateKey))
            receipts.increment(dateKey)
            val sequence = receipts.sequenceFor(dateKey).toString().padStart(4, '0')

            orders.saveCompletedOrder(
                OrderEntity(
                    clientOrderId = clientId,
                    serverTimeEpochMillis = serverTime.toEpochMilli(),
                    catalogVersion = priced.catalogVersion,
                    payablePoisha = priced.payablePoisha,
                    pricingSnapshotJson = priced.pricingSnapshotJson,
                    receiptNumber = "T1-$dateKey-$sequence",
                    businessDate = dateKey,
                    syncStatus = "SYNCED",
                    syncSequence = sync.nextSequence()
                )
            )
            orders.saveLines(priced.lines)
            orders.savePayments(payments)
            inserted++
        }

        inserted
    }

    private data class Sample(
        val id: String,
        val time: String,
        val lines: List<AppendixBLine>,
        val coupon: String? = null,
        // Null means the full payable was paid by card.
        val cardPoisha: Long? = 0L
    )

    private companion object {
        val SALE_DATE: LocalDate = LocalDate.of(2026, 11, 20)
        val DHAKA: ZoneId = ZoneId.of("Asia/Dhaka")

        val samples = listOf(
            Sample(
                "O1", "08:40", listOf(
                    AppendixBLine("Americano", 1, "Regular"), AppendixBLine("Croissant", 1)
                )
            ), Sample(
                "O2", "15:10", listOf(
                    AppendixBLine("Latte", 2, "Large", mapOf("Oat" to 1)),
                    AppendixBLine("Brownie", 3)
                ), cardPoisha = null
            ), Sample(
                "O3", "16:59", listOf(
                    AppendixBLine("Iced Tea", 3, "Large"), AppendixBLine("Chicken Sandwich", 2)
                ), coupon = "DEVS10", cardPoisha = 50_000L
            ), Sample(
                "O4", "17:00", listOf(
                    AppendixBLine(
                        "Americano",
                        1,
                        "Large",
                        mapOf("Oat" to 1, "Extra shot" to 2, "Hazelnut" to 1)
                    ),
                    AppendixBLine("Veg Wrap", 2),
                    AppendixBLine("Brownie", 1),
                    AppendixBLine("Croissant", 2)
                ), cardPoisha = null
            ), Sample(
                "O5", "11:20", listOf(
                    AppendixBLine("Latte", 1, "Regular", mapOf("Almond" to 1)),
                    AppendixBLine("Veg Wrap", 1)
                ), coupon = "DEVS10"
            ), Sample(
                "O6", "15:45", listOf(
                    AppendixBLine("Croissant", 6), AppendixBLine("Americano", 2, "Regular")
                )
            )
        )
    }
}