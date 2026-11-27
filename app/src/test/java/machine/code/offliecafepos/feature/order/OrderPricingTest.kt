package machine.code.offliecafepos.feature.order

import machine.code.offliecafepos.feature.api.Catalog
import machine.code.offliecafepos.feature.api.FakeCatalogApi
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Instant

class OrderPricingTest {

    private lateinit var catalog: Catalog

    @Before
    fun setUp() {
        catalog = FakeCatalogApi().let {
            val field = FakeCatalogApi::class.java.getDeclaredField("appendixA")
            field.isAccessible = true
            field.get(null) as Catalog
        }
    }

    @Test
    fun tc05_unitPricesAndLineTotals() {
        // Latte Large (22,000 + 5,000) + Oat (6,000) = 33,000 poisha. Qty 3 -> 99,000 poisha.
        val lines = listOf(
            PricingLine("BEVERAGE", unitPricePoisha = 33_000L, quantity = 3)
        )
        val price = priceOrder(lines, catalog, coupon = null, serverTime = Instant.parse("2026-11-20T08:00:00Z"))

        assertEquals(99_000L, lines.sumOf { it.unitPricePoisha * it.quantity })
        assertEquals(104_000L, price.payablePoisha)
    }

    @Test
    fun tc06_fullPricingScenario_nov20_1530_withDEVS10() {
        // 20 Nov 2026, 15:30 Asia/Dhaka (09:30 UTC)
        val serverTime = Instant.parse("2026-11-20T09:30:00Z")

        val lines = listOf(
            // 2 Large Lattes with Oat, Extra shot, Vanilla: 22,000 + 5,000 + 6,000 + 5,000 + 3,000 = 41,000 poisha each. Qty 2.
            PricingLine("BEVERAGE", unitPricePoisha = 41_000L, quantity = 2),
            // 2 Croissants @ 15,000 poisha
            PricingLine("BAKERY", unitPricePoisha = 15_000L, quantity = 2),
            // 2 Brownies @ 12,000 poisha
            PricingLine("BAKERY", unitPricePoisha = 12_000L, quantity = 2)
        )

        val result = priceOrder(lines, catalog, coupon = "DEVS10", serverTime = serverTime)

        // P1: 1 free Brownie @ 12,000 poisha (120.00 BDT)
        assertEquals(12_000L, result.bakeryDiscountPoisha)
        // P2: 10% of 82,000 = 8,200 poisha (82.00 BDT)
        assertEquals(8_200L, result.happyHourDiscountPoisha)
        // Subtotal: 136,000 - 12,000 - 8,200 = 115,800 poisha (1,158.00 BDT)
        assertEquals(115_800L, result.subtotalPoisha)
        // Coupon DEVS10: 10% of 115,800 = 11,580 poisha (115.80 BDT)
        assertEquals(11_580L, result.orderDiscountPoisha)
        assertEquals("DEVS10", result.orderDiscountLabel)
        // VAT: 5% of (115,800 - 11,580) = 5% of 104,220 = 5,211 poisha (52.11 BDT)
        assertEquals(5_211L, result.vatPoisha)
        // Payable: 104,220 + 5,211 = 109,431 -> Rounded to BDT = 109,400 poisha (BDT 1,094)
        assertEquals(109_400L, result.payablePoisha)
    }

    @Test
    fun tc07_happyHourExactBoundaries() {
        val beverageLine = listOf(PricingLine("BEVERAGE", unitPricePoisha = 20_000L, quantity = 1))

        // Exact start: 15:00:00 Asia/Dhaka (09:00:00 UTC) -> P2 applies
        val exactStart = Instant.parse("2026-11-20T09:00:00Z")
        val priceStart = priceOrder(beverageLine, catalog, coupon = null, serverTime = exactStart)
        assertEquals(2_000L, priceStart.happyHourDiscountPoisha)

        // Just before end: 16:59:59 Asia/Dhaka (10:59:59 UTC) -> P2 applies
        val justBeforeEnd = Instant.parse("2026-11-20T10:59:59Z")
        val priceBeforeEnd = priceOrder(beverageLine, catalog, coupon = null, serverTime = justBeforeEnd)
        assertEquals(2_000L, priceBeforeEnd.happyHourDiscountPoisha)

        // Exact end: 17:00:00 Asia/Dhaka (11:00:00 UTC) -> P2 does NOT apply (exclusive)
        val exactEnd = Instant.parse("2026-11-20T11:00:00Z")
        val priceEnd = priceOrder(beverageLine, catalog, coupon = null, serverTime = exactEnd)
        assertEquals(0L, priceEnd.happyHourDiscountPoisha)
    }

    @Test
    fun tc08_discountComparisonAndExpiry() {
        val lines = listOf(PricingLine("FOOD", unitPricePoisha = 100_000L, quantity = 1))
        val serverTimeBeforeExpiry = Instant.parse("2026-11-20T10:00:00Z")

        // T1 gives 8,000. DEVS10 gives 10% of 100,000 = 10,000. DEVS10 is larger.
        val priceCouponLarger = priceOrder(lines, catalog, coupon = "DEVS10", serverTime = serverTimeBeforeExpiry)
        assertEquals(10_000L, priceCouponLarger.orderDiscountPoisha)
        assertEquals("DEVS10", priceCouponLarger.orderDiscountLabel)

        // When subtotal is 80,000: T1 is 0. DEVS10 is 8,000. DEVS10 gives 8,000.
        // On a TIE (both 8,000): e.g. T1 gives 8,000, Coupon capped at 8,000. T1 is picked.
        val tieCatalogPromotions = catalog.promotions.copy(couponCapPoisha = 8_000L)
        val tieCatalog = catalog.copy(promotions = tieCatalogPromotions)
        val priceTie = priceOrder(lines, tieCatalog, coupon = "DEVS10", serverTime = serverTimeBeforeExpiry)
        assertEquals(8_000L, priceTie.orderDiscountPoisha)
        assertEquals("T1 · Order discount", priceTie.orderDiscountLabel)

        // Coupon expiry test: 1 Dec 2026 00:00 Asia/Dhaka (30 Nov 2026 18:00:01 UTC)
        val expiredTime = Instant.parse("2026-11-30T18:00:01Z")
        val priceExpired = priceOrder(lines, catalog, coupon = "DEVS10", serverTime = expiredTime)
        assertEquals("Coupon expired.", priceExpired.couponMessage)
        assertEquals(8_000L, priceExpired.orderDiscountPoisha) // Falls back to T1
        assertEquals("T1 · Order discount", priceExpired.orderDiscountLabel)
    }

    @Test
    fun tc09_halfPoishaRoundingAndClockIndependence() {
        // 5% VAT on 30 poisha = 1.5 poisha -> rounds half-up to 2 poisha.
        val line = listOf(PricingLine("FOOD", unitPricePoisha = 30L, quantity = 1))
        val time1 = Instant.parse("2026-11-20T10:00:00Z")
        val price1 = priceOrder(line, catalog, coupon = null, serverTime = time1)

        assertEquals(2L, price1.vatPoisha)

        // Pricing output depends ONLY on serverTime argument, regardless of when executed
        val time2 = Instant.parse("2026-11-20T10:00:00Z")
        val price2 = priceOrder(line, catalog, coupon = null, serverTime = time2)
        assertEquals(price1, price2)
    }
}
