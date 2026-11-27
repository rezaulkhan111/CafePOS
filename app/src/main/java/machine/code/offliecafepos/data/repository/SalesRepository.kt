package machine.code.offliecafepos.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import machine.code.offliecafepos.data.local.CafePosDatabase
import machine.code.offliecafepos.data.sync.OrderSyncScheduler
import javax.inject.Inject

data class SalesTotals(
    val payablePoisha: Long,
    val orderCount: Int,
    val cashPoisha: Long,
    val cardPoisha: Long,
    val unsyncedCount: Int,
    val topItemName: String?,
    val topItemUnits: Long
)

data class FailedUpload(
    val clientOrderId: String, val receiptNumber: String?, val attempts: Int
)

class SalesRepository @Inject constructor(
    database: CafePosDatabase, private val scheduler: OrderSyncScheduler
) {
    private val salesDao = database.salesSummaryDao()
    private val syncDao = database.orderSyncDao()

    fun observeDay(dateKey: String): Flow<SalesTotals> =
        salesDao.observeDay(dateKey).map { summary ->
            SalesTotals(
                payablePoisha = summary.totalPayablePoisha,
                orderCount = summary.orderCount,
                cashPoisha = summary.cashPoisha,
                cardPoisha = summary.cardPoisha,
                unsyncedCount = summary.unsyncedCount,
                topItemName = summary.topItemName,
                topItemUnits = summary.topItemUnits
            )
        }

    fun observeFailedUploads(): Flow<List<FailedUpload>> =
        syncDao.observeFailedOrders().map { orders ->
            orders.map { order ->
                FailedUpload(
                    clientOrderId = order.clientOrderId,
                    receiptNumber = order.receiptNumber,
                    attempts = order.syncAttempts
                )
            }
        }

    suspend fun retryOrder(clientOrderId: String) {
        scheduler.retry(clientOrderId, syncDao)
    }
}