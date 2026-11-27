package machine.code.offliecafepos.data.remote

import kotlinx.coroutines.delay
import machine.code.offliecafepos.core.time.ServerClock
import machine.code.offliecafepos.data.sync.OrderUploadSnapshot
import machine.code.offliecafepos.data.sync.OrderUploader
import machine.code.offliecafepos.feature.api.Catalog
import machine.code.offliecafepos.feature.api.CatalogApi
import machine.code.offliecafepos.feature.api.FakeCatalogApi
import java.io.IOException
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

data class CatalogResponse(
    val catalog: Catalog,
    val version: Int,
    val serverTime: Instant
)

data class PostOrderResponse(
    val serverOrderNo: String,
    val serverTime: Instant,
    val duplicate: Boolean
)

class FakeServerApi(
    private val clock: ServerClock = ServerClock()
) : CatalogApi, OrderUploader {

    var isTestMode: Boolean = false
    var useCatalogV2: Boolean = false
    var forceIOException: Boolean = false
    var forceHttp500AfterSave: Boolean = false

    // Persistent server-side saved orders keyed by clientOrderId
    private val savedServerOrders = ConcurrentHashMap<String, String>()

    override suspend fun getCatalog(): Catalog {
        val serverTime = clock.now()
        clock.syncWithServerTime(serverTime)
        return getCatalogResponse().catalog
    }

    fun getCatalogResponse(): CatalogResponse {
        val serverTime = clock.now()
        val baseCatalog = FakeCatalogApi().let {
            // Get appendix A
            val field = FakeCatalogApi::class.java.getDeclaredField("appendixA")
            field.isAccessible = true
            field.get(null) as Catalog
        }

        val catalog = if (useCatalogV2) {
            val updatedProducts = baseCatalog.products.map { product ->
                if (product.id == "latte") {
                    product.copy(basePricePoisha = 24_000L) // BDT 240
                } else product
            }
            baseCatalog.copy(products = updatedProducts, version = 2)
        } else {
            baseCatalog
        }

        return CatalogResponse(
            catalog = catalog,
            version = catalog.version,
            serverTime = serverTime
        )
    }

    suspend fun postOrder(snapshot: OrderUploadSnapshot): PostOrderResponse {
        if (!isTestMode) {
            delay(Random.nextLong(300, 2000))
        }

        if (forceIOException || (!isTestMode && Random.nextDouble() < 0.20)) {
            throw IOException("Simulated network failure (IOException)")
        }

        val clientId = snapshot.order.clientOrderId
        val existingOrderNo = savedServerOrders[clientId]

        val isDuplicate = existingOrderNo != null
        val serverOrderNo = existingOrderNo ?: "SERVER-${savedServerOrders.size + 1001}".also {
            savedServerOrders[clientId] = it
        }

        if (forceHttp500AfterSave || (!isTestMode && Random.nextDouble() < 0.10)) {
            throw IOException("HTTP 500: Server Error after order save")
        }

        return PostOrderResponse(
            serverOrderNo = serverOrderNo,
            serverTime = clock.now(),
            duplicate = isDuplicate
        )
    }

    override suspend fun upload(snapshot: OrderUploadSnapshot): String {
        return postOrder(snapshot).serverOrderNo
    }

    fun isOrderSavedOnServer(clientOrderId: String): Boolean {
        return savedServerOrders.containsKey(clientOrderId)
    }

    fun getServerOrderNo(clientOrderId: String): String? {
        return savedServerOrders[clientOrderId]
    }

    fun clearServerState() {
        savedServerOrders.clear()
    }
}
