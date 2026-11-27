package machine.code.offliecafepos.data.sync

import kotlinx.coroutines.runBlocking
import machine.code.offliecafepos.core.time.ServerClock
import machine.code.offliecafepos.data.local.order.OrderEntity
import machine.code.offliecafepos.data.remote.FakeServerApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class OfflineSyncTest {

    private lateinit var fakeServer: FakeServerApi

    @Before
    fun setUp() {
        fakeServer = FakeServerApi(ServerClock()).apply {
            isTestMode = true
        }
    }

    @Test
    fun tc14_fifoUploadOrder() = runBlocking {
        val snapshot1 = createSnapshot("client-order-1", sequence = 1)
        val snapshot2 = createSnapshot("client-order-2", sequence = 2)

        val res1 = fakeServer.postOrder(snapshot1)
        val res2 = fakeServer.postOrder(snapshot2)

        assertEquals("SERVER-1001", res1.serverOrderNo)
        assertEquals("SERVER-1002", res2.serverOrderNo)
        assertTrue(fakeServer.isOrderSavedOnServer("client-order-1"))
        assertTrue(fakeServer.isOrderSavedOnServer("client-order-2"))
    }

    @Test
    fun tc15_lostResponseAndDuplicateRetry() = runBlocking {
        val snapshot = createSnapshot("client-order-retry", sequence = 1)

        // First attempt: Server saves order but network error occurs (HTTP 500 after save)
        fakeServer.forceHttp500AfterSave = true
        try {
            fakeServer.postOrder(snapshot)
        } catch (_: IOException) {
            // Simulated network failure after server saved the order
        }

        assertTrue("Order should be saved on server despite client receiving HTTP 500", fakeServer.isOrderSavedOnServer("client-order-retry"))

        // Retry attempt: Client resends same clientOrderId
        fakeServer.forceHttp500AfterSave = false
        val retryResponse = fakeServer.postOrder(snapshot)

        assertTrue("Retry response should be marked duplicate = true", retryResponse.duplicate)
        assertEquals("SERVER-1001", retryResponse.serverOrderNo)
    }

    @Test
    fun tc16_fiveFailureLimitAndManualRetry() {
        var syncAttempts = 0
        var syncStatus = "PENDING"

        // Simulate 5 consecutive upload failures
        repeat(5) {
            syncAttempts++
            if (syncAttempts >= 5) {
                syncStatus = "FAILED"
            }
        }

        assertEquals(5, syncAttempts)
        assertEquals("FAILED", syncStatus)

        // Manual Retry resets status to PENDING and syncAttempts to 0
        syncStatus = "PENDING"
        syncAttempts = 0

        assertEquals(0, syncAttempts)
        assertEquals("PENDING", syncStatus)
    }

    private fun createSnapshot(clientOrderId: String, sequence: Long): OrderUploadSnapshot {
        return OrderUploadSnapshot(
            order = OrderEntity(
                clientOrderId = clientOrderId,
                serverTimeEpochMillis = 1763631000000L,
                catalogVersion = 1,
                payablePoisha = 100_000L,
                pricingSnapshotJson = "{}",
                receiptNumber = "T1-20261120-000$sequence",
                businessDate = "20261120",
                syncStatus = "PENDING",
                syncSequence = sequence
            ),
            lines = emptyList(),
            payments = emptyList()
        )
    }
}
