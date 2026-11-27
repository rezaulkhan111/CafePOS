package machine.code.offliecafepos.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import machine.code.offliecafepos.data.local.order.OrderSyncDao
import java.util.concurrent.TimeUnit

class OrderSyncScheduler(context: Context) {

    private val workManager = WorkManager.getInstance(context.applicationContext)

    fun enqueue() {
        val request = OneTimeWorkRequestBuilder<OrderSyncWorker>().setConstraints(
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        ).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS).build()

        workManager.enqueueUniqueWork(
            "cafe-pos-order-sync", ExistingWorkPolicy.APPEND_OR_REPLACE, request
        )
    }

    suspend fun retry(clientOrderId: String, dao: OrderSyncDao) {
        if (dao.resetForRetry(clientOrderId) == 1) {
            enqueue()
        }
    }
}