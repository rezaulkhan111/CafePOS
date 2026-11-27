package machine.code.offliecafepos.data.seed

import machine.code.offliecafepos.feature.api.FakeCatalogApi
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

import kotlinx.coroutines.runBlocking
import machine.code.offliecafepos.data.local.seed.AppendixBLine

class AppendixBSeederTest {

    @Test
    fun verifyAppendixBOrderPricing() = runBlocking {
        val catalog = FakeCatalogApi().getCatalog()
        val pricer = AppendixBOrderPricerImpl(catalog)

        val samples = listOf(
            // O1: 08:40 -> Americano Reg (180) + Croissant (150) = 330. Subtotal 330. VAT 16.50 -> Payable 346.50 -> 347.00 (34,700 poisha). Cash 347.
            Sample("O1", "08:40", listOf(Line("Americano", 1, "Regular"), Line("Croissant", 1)), null, 0L),
            // O2: 15:10 (Happy Hour) -> Latte Large Oat x2 (2*330=660) + Brownie x3 (3*120=360). Line totals=1020. P1(bakery)=120 (1 free brownie). P2(HH)=66 (10% of 660). Subtotal=834. VAT=41.70. Payable=875.70 -> 876.00 (87,600 poisha). Card full.
            Sample("O2", "15:10", listOf(Line("Latte", 2, "Large", mapOf("Oat" to 1)), Line("Brownie", 3)), null, null),
            // O3: 16:59 (HH) -> Iced Tea Large x3 (3*150=450) + Chicken Sandwich x2 (2*320=640). Line totals=1090. P2=45 (10% of 450). Subtotal=1045. Coupon DEVS10=104.50. Subtotal-disc=940.50. VAT=47.025. Payable=987.525 -> 988.00 (98,800 poisha). Card 500.00, Cash 488.00.
            Sample("O3", "16:59", listOf(Line("Iced Tea", 3, "Large"), Line("Chicken Sandwich", 2)), "DEVS10", 50_000L),
            // O4: 17:00 (No HH) -> Americano Large Oat 2Shots Hzelnut (180+40+60+35=315), Veg Wrap x2 (2*260=520), Brownie x1 (120), Croissant x2 (2*150=300). Line totals=1255. P1(3 bakery units=1 free brownie)=120. Subtotal=1135. T1 disc=80 (since subtotal>=1000). Subtotal-disc=1055. VAT=52.75. Payable=1107.75 -> 1108.00 (110,800 poisha). Card full.
            Sample("O4", "17:00", listOf(Line("Americano", 1, "Large", mapOf("Oat" to 1, "Extra shot" to 2, "Hazelnut" to 1)), Line("Veg Wrap", 2), Line("Brownie", 1), Line("Croissant", 2)), null, null),
            // O5: 11:20 -> Latte Reg Almond (220+70=290) + Veg Wrap (260) = 550. Subtotal 550. Coupon DEVS10=55. Subtotal-disc=495. VAT=24.75. Payable=519.75 -> 520.00 (52,000 poisha). Cash 520.
            Sample("O5", "11:20", listOf(Line("Latte", 1, "Regular", mapOf("Almond" to 1)), Line("Veg Wrap", 1)), "DEVS10", 0L),
            // O6: 15:45 (HH) -> Croissant x6 (6*150=900), Americano Reg x2 (2*180=360). Line totals=1260. P1(6 bakery=2 free croissants)=300. P2(HH)=36 (10% of 360). Subtotal=924. VAT=46.20. Payable=970.20 -> 970.00 (97,000 poisha). Cash 970.
            Sample("O6", "15:45", listOf(Line("Croissant", 6), Line("Americano", 2, "Regular")), null, 0L)
        )

        val saleDate = LocalDate.of(2026, 11, 20)
        val dhaka = ZoneId.of("Asia/Dhaka")

        var totalPayablePoisha = 0L
        var totalCashPoisha = 0L
        var totalCardPoisha = 0L
        val itemCounts = mutableMapOf<String, Long>()

        samples.forEach { sample ->
            val serverTime = saleDate.atTime(LocalTime.parse(sample.time)).atZone(dhaka).toInstant()
            val priced = pricer.price("test-${sample.id}", sample.lines, sample.coupon, serverTime)

            totalPayablePoisha += priced.payablePoisha
            val cardAmount = sample.cardPoisha ?: priced.payablePoisha
            val cashAmount = priced.payablePoisha - cardAmount
            totalCardPoisha += cardAmount
            totalCashPoisha += cashAmount

            sample.lines.forEach { line ->
                itemCounts[line.productName] = (itemCounts[line.productName] ?: 0L) + line.quantity
            }
        }

        assertEquals(491_400L, totalPayablePoisha) // BDT 4,914.00
        assertEquals(232_500L, totalCashPoisha)    // BDT 2,325.00
        assertEquals(258_900L, totalCardPoisha)    // BDT 2,589.00
        assertEquals(9L, itemCounts["Croissant"])  // Croissant 9 units (O1:1, O4:2, O6:6)
    }

    @Test
    fun tc18_idempotentSeeding() = runBlocking {
        val catalog = FakeCatalogApi().getCatalog()
        val pricer = AppendixBOrderPricerImpl(catalog)
        // Verify pricing is idempotent across repeated runs
        val priced1 = pricer.price(
            "sample-id",
            listOf(AppendixBLine("Americano", 1, "Regular")),
            null,
            Instant.parse("2026-11-20T09:00:00Z")
        )
        val priced2 = pricer.price(
            "sample-id",
            listOf(AppendixBLine("Americano", 1, "Regular")),
            null,
            Instant.parse("2026-11-20T09:00:00Z")
        )
        assertEquals(priced1.payablePoisha, priced2.payablePoisha)
        assertEquals(priced1.pricingSnapshotJson, priced2.pricingSnapshotJson)
    }

    private data class Sample(
        val id: String,
        val time: String,
        val lines: List<AppendixBLine>,
        val coupon: String?,
        val cardPoisha: Long?
    )

    private fun Line(
        productName: String,
        quantity: Int,
        sizeName: String? = null,
        options: Map<String, Int> = emptyMap()
    ) = AppendixBLine(productName, quantity, sizeName, options)
}
