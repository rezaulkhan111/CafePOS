package machine.code.offliecafepos

import android.app.Application
import android.util.Log
import androidx.room.Room
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import machine.code.offliecafepos.core.time.ServerClock
import machine.code.offliecafepos.data.local.CafePosDatabase
import machine.code.offliecafepos.data.seed.AppendixBOrderPricerImpl
import machine.code.offliecafepos.data.local.seed.AppendixBSeeder
import machine.code.offliecafepos.data.sync.OrderSyncDependencies
import machine.code.offliecafepos.data.sync.OrderSyncScheduler
import machine.code.offliecafepos.data.sync.OrderUploader
import machine.code.offliecafepos.data.remote.FakeServerApi
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

@HiltAndroidApp
class CafePosApplication : Application(), OrderSyncDependencies {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Inject
    override lateinit var database: CafePosDatabase

    @Inject
    lateinit var serverClock: ServerClock

    @Inject
    lateinit var fakeServerApi: FakeServerApi

    @Inject
    lateinit var syncScheduler: OrderSyncScheduler

    override val orderUploader: OrderUploader
        get() = fakeServerApi

    override fun onCreate() {
        super.onCreate()

        // Recover pending uploads even if catalog loading or seeding fails.
        syncScheduler.enqueue()

        applicationScope.launch {
            try {
                val catalog = fakeServerApi.getCatalog()
                val pricer = AppendixBOrderPricerImpl(catalog)
                AppendixBSeeder(database, pricer).seed()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e("CafePosApplication", "Appendix B seeding failed", error)
            }
        }
    }
}
