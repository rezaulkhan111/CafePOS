package machine.code.offliecafepos.feature.api

import java.time.Instant
import java.time.LocalTime

data class CatalogSize(
    val id: String, val name: String, val pricePoisha: Long
)

data class CatalogOption(
    val id: String, val name: String, val pricePoisha: Long
)

data class CatalogGroup(
    val id: String,
    val name: String,
    val options: List<CatalogOption>,
    val max: Int? = null,
    val maxDistinct: Int? = null,
    val maxPerOption: Int? = null
)

data class CatalogProduct(
    val id: String,
    val name: String,
    val basePricePoisha: Long,
    val category: String,
    val sizes: List<CatalogSize> = emptyList(),
    val groupIds: List<String> = emptyList()
)

enum class RuleType { REQUIRES, EXCLUDES }

data class CatalogRule(
    val id: String,
    val sourceOptionId: String,
    val targetOptionIds: Set<String>,
    val type: RuleType,
    val message: String
)

data class Catalog(
    val products: List<CatalogProduct>,
    val groups: Map<String, CatalogGroup>,
    val rules: List<CatalogRule>,
    val version: Int,
    val promotions: CatalogPromotions
)

data class CatalogPromotions(
    val bakeryCategory: String,
    val bakeryUnitsPerFreeUnit: Int,
    val happyHourCategory: String,
    val happyHourStart: LocalTime,
    val happyHourEnd: LocalTime,
    val happyHourPercent: Int,
    val thresholdPoisha: Long,
    val thresholdDiscountPoisha: Long,
    val couponCode: String,
    val couponPercent: Int,
    val couponCapPoisha: Long,
    val couponExpiresAt: Instant,
    val vatPercent: Int
)

interface CatalogApi {
    suspend fun getCatalog(): Catalog
}

class FakeCatalogApi : CatalogApi {
    override suspend fun getCatalog(): Catalog = appendixA

    private companion object {
        fun sizes(largePrice: Long) = listOf(
            CatalogSize("regular", "Regular", 0L), CatalogSize("large", "Large", largePrice)
        )

        val milk = CatalogGroup(
            "milk", "Milk", listOf(
                CatalogOption("oat", "Oat", 6_000L), CatalogOption("almond", "Almond", 7_000L)
            ), max = 1
        )

        val shots = CatalogGroup(
            "shots", "Shots", listOf(CatalogOption("extra-shot", "Extra shot", 5_000L)), max = 2
        )

        val syrup = CatalogGroup(
            "syrup", "Syrup", listOf(
                CatalogOption("vanilla", "Vanilla", 3_000L),
                CatalogOption("caramel", "Caramel", 3_000L),
                CatalogOption("hazelnut", "Hazelnut", 3_500L)
            ), maxDistinct = 2, maxPerOption = 1
        )

        val coffeeGroups = listOf(milk.id, shots.id, syrup.id)

        val appendixA = Catalog(
            products = listOf(
                CatalogProduct(
                    "americano", "Americano", 18_000L, "BEVERAGE", sizes(4_000L), coffeeGroups
                ),
                CatalogProduct(
                    "latte", "Latte", 22_000L, "BEVERAGE", sizes(5_000L), coffeeGroups
                ),
                CatalogProduct(
                    "iced-tea", "Iced Tea", 12_000L, "BEVERAGE", sizes(3_000L), listOf(syrup.id)
                ),
                CatalogProduct("chicken-sandwich", "Chicken Sandwich", 32_000L, "FOOD"),
                CatalogProduct("veg-wrap", "Veg Wrap", 26_000L, "FOOD"),
                CatalogProduct("croissant", "Croissant", 15_000L, "BAKERY"),
                CatalogProduct("brownie", "Brownie", 12_000L, "BAKERY")
            ), groups = listOf(milk, shots, syrup).associateBy { it.id }, rules = listOf(
                CatalogRule(
                    "R1",
                    "hazelnut",
                    setOf("oat", "almond"),
                    RuleType.REQUIRES,
                    "Hazelnut requires Oat or Almond."
                ), CatalogRule(
                    "R2",
                    "almond",
                    setOf("caramel"),
                    RuleType.EXCLUDES,
                    "Almond cannot be combined with Caramel."
                )
            ), version = 1, promotions = CatalogPromotions(
                bakeryCategory = "BAKERY",
                bakeryUnitsPerFreeUnit = 3,
                happyHourCategory = "BEVERAGE",
                happyHourStart = LocalTime.of(15, 0),
                happyHourEnd = LocalTime.of(17, 0),
                happyHourPercent = 10,
                thresholdPoisha = 100_000L,
                thresholdDiscountPoisha = 8_000L,
                couponCode = "DEVS10",
                couponPercent = 10,
                couponCapPoisha = 12_000L,
                couponExpiresAt = Instant.parse("2026-11-30T18:00:00Z"),
                vatPercent = 5
            )
        )
    }
}