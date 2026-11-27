package machine.code.offliecafepos.data.seed

import machine.code.offliecafepos.data.OrderLineEntity
import machine.code.offliecafepos.data.local.seed.AppendixBLine
import machine.code.offliecafepos.data.local.seed.AppendixBOrderPricer
import machine.code.offliecafepos.data.local.seed.PricedAppendixBOrder
import machine.code.offliecafepos.feature.api.Catalog
import machine.code.offliecafepos.feature.order.PricingLine
import machine.code.offliecafepos.feature.order.priceOrder
import java.time.Instant

class AppendixBOrderPricerImpl(
    private val catalog: Catalog
) : AppendixBOrderPricer {

    override fun price(
        clientOrderId: String,
        lines: List<AppendixBLine>,
        coupon: String?,
        serverTime: Instant
    ): PricedAppendixBOrder {
        val lineEntities = mutableListOf<OrderLineEntity>()
        val pricingLines = mutableListOf<PricingLine>()

        lines.forEachIndexed { index, line ->
            val product = requireNotNull(
                catalog.products.firstOrNull { it.name.equals(line.productName, ignoreCase = true) }
            ) { "Product not found: ${line.productName}" }

            val size = if (line.sizeName != null && product.sizes.isNotEmpty()) {
                requireNotNull(
                    product.sizes.firstOrNull { it.name.equals(line.sizeName, ignoreCase = true) }
                ) { "Size not found: ${line.sizeName}" }
            } else null

            val mappedOptions = mutableMapOf<String, Int>()
            var optionsPricePoisha = 0L

            for ((optName, qty) in line.options) {
                val group = product.groupIds.map { catalog.groups.getValue(it) }
                    .firstOrNull { g -> g.options.any { it.name.equals(optName, ignoreCase = true) } }
                val option = group?.options?.firstOrNull { it.name.equals(optName, ignoreCase = true) }
                requireNotNull(option) { "Option not found: $optName" }
                mappedOptions[option.id] = qty
                optionsPricePoisha += option.pricePoisha * qty
            }

            val unitPricePoisha = product.basePricePoisha + (size?.pricePoisha ?: 0L) + optionsPricePoisha
            val lineTotalPoisha = unitPricePoisha * line.quantity

            val sizeStr = if (size?.id != null) "\"${size.id}\"" else "null"
            val optionsStr = mappedOptions.entries.joinToString(",") { "\"${it.key}\":${it.value}" }
            val selectionJson = """{"sizeId":$sizeStr,"options":{$optionsStr}}"""

            val lineEntity = OrderLineEntity(
                clientOrderId = clientOrderId,
                lineId = "line-${index + 1}",
                productId = product.id,
                productName = product.name,
                selectionSnapshotJson = selectionJson,
                quantity = line.quantity,
                unitPricePoisha = unitPricePoisha,
                lineTotalPoisha = lineTotalPoisha
            )

            lineEntities.add(lineEntity)
            pricingLines.add(
                PricingLine(
                    category = product.category,
                    unitPricePoisha = unitPricePoisha,
                    quantity = line.quantity
                )
            )
        }

        val price = priceOrder(pricingLines, catalog, coupon, serverTime)

        val labelStr = if (price.orderDiscountLabel != null) "\"${price.orderDiscountLabel}\"" else "null"
        val pricingJson = """{"bakeryDiscountPoisha":${price.bakeryDiscountPoisha},"happyHourDiscountPoisha":${price.happyHourDiscountPoisha},"subtotalPoisha":${price.subtotalPoisha},"orderDiscountPoisha":${price.orderDiscountPoisha},"orderDiscountLabel":$labelStr,"vatPoisha":${price.vatPoisha},"payablePoisha":${price.payablePoisha}}"""

        return PricedAppendixBOrder(
            catalogVersion = catalog.version,
            payablePoisha = price.payablePoisha,
            pricingSnapshotJson = pricingJson,
            lines = lineEntities
        )
    }
}
