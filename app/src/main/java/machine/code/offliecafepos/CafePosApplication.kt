package machine.code.offliecafepos

import android.app.Application
import androidx.room.Room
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

class CafePosApplication : Application(), OrderSyncDependencies {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val database: CafePosDatabase by lazy {
        Room.databaseBuilder(
            applicationContext, CafePosDatabase::class.java, "cafe-pos.db"
        ).build()
    }

    val serverClock: ServerClock by lazy { ServerClock() }

    val fakeServerApi: FakeServerApi by lazy { FakeServerApi(serverClock) }

    override val orderUploader: OrderUploader
        get() = fakeServerApi

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            try {
                val catalog = fakeServerApi.getCatalog()
                val pricer = AppendixBOrderPricerImpl(catalog)
                AppendixBSeeder(database, pricer).seed()

                OrderSyncScheduler(this@CafePosApplication).enqueue()
            } catch (_: Throwable) {
            }
        }
    }
}
