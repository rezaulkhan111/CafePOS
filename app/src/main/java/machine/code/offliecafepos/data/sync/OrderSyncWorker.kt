package machine.code.offliecafepos.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import machine.code.offliecafepos.data.local.CafePosDatabase
import machine.code.offliecafepos.data.local.order.OrderEntity
import machine.code.offliecafepos.data.OrderLineEntity
import machine.code.offliecafepos.data.PaymentEntity
import java.io.IOException

data class OrderUploadSnapshot(
    val order: OrderEntity, val lines: List<OrderLineEntity>, val payments: List<PaymentEntity>
)

fun interface OrderUploader {
    /** Return the server order number for both new and duplicate responses. */
    suspend fun upload(snapshot: OrderUploadSnapshot): String
}

interface OrderSyncDependencies {
    val database: CafePosDatabase
    val orderUploader: OrderUploader
}

class OrderSyncWorker(
    context: Context, params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val dependencies = applicationContext as OrderSyncDependencies
        val database = dependencies.database
        val syncDao = database.orderSyncDao()

        while (true) {
            val order = syncDao.oldestPending() ?: return Result.success()
            val clientId = order.clientOrderId
            val snapshot = OrderUploadSnapshot(
                order = order,
                lines = database.orderDao().findLines(clientId),
                payments = syncDao.findPayments(clientId)
            )

            val serverOrderNo = try {
                dependencies.orderUploader.upload(snapshot)
            } catch (error: IOException) {
                syncDao.recordFailure(clientId)

                if (syncDao.oldestPending()?.clientOrderId == clientId) {
                    return Result.retry()
                }

                continue
            }

            syncDao.markSynced(clientId, serverOrderNo)
        }
    }
}