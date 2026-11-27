package machine.code.offliecafepos.feature.order

import machine.code.offliecafepos.feature.api.Catalog
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneId

data class PricingLine(
    val category: String, val unitPricePoisha: Long, val quantity: Int
)

data class OrderPrice(
    val bakeryDiscountPoisha: Long,
    val happyHourDiscountPoisha: Long,
    val subtotalPoisha: Long,
    val orderDiscountPoisha: Long,
    val orderDiscountLabel: String?,
    val vatPoisha: Long,
    val payablePoisha: Long,
    val couponMessage: String?
)

fun priceOrder(
    lines: List<PricingLine>, catalog: Catalog, coupon: String?, serverTime: Instant
): OrderPrice {
    val rules = catalog.promotions
    val time = serverTime.atZone(ZoneId.of("Asia/Dhaka")).toLocalTime()

    val bakeryLines =
        lines.filter { it.category == rules.bakeryCategory }.sortedBy { it.unitPricePoisha }

    var freeUnits = bakeryLines.sumOf { it.quantity.toLong() } / rules.bakeryUnitsPerFreeUnit

    var bakeryDiscount = 0L
    for (line in bakeryLines) {
        if (freeUnits == 0L) break
        val count = minOf(freeUnits, line.quantity.toLong())
        bakeryDiscount += line.unitPricePoisha * count
        freeUnits -= count
    }

    val happyHour = time >= rules.happyHourStart && time < rules.happyHourEnd
    val happyHourDiscount = if (happyHour) {
        lines.filter { it.category == rules.happyHourCategory }.sumOf {
            percent(it.unitPricePoisha * it.quantity, rules.happyHourPercent)
        }
    } else {
        0L
    }

    val subtotal =
        lines.sumOf { it.unitPricePoisha * it.quantity } - bakeryDiscount - happyHourDiscount

    val thresholdDiscount = if (subtotal >= rules.thresholdPoisha) {
        rules.thresholdDiscountPoisha
    } else {
        0L
    }

    val validCoupon = coupon.equals(
        rules.couponCode, ignoreCase = true
    ) && serverTime.isBefore(rules.couponExpiresAt)

    val couponDiscount = if (validCoupon) {
        percent(subtotal, rules.couponPercent).coerceAtMost(rules.couponCapPoisha)
    } else {
        0L
    }

    val discount = maxOf(thresholdDiscount, couponDiscount)
    val discountLabel = when {
        discount == 0L -> null
        thresholdDiscount >= couponDiscount -> "T1 · Order discount"
        else -> rules.couponCode
    }

    val couponMessage = when {
        coupon == null -> null
        !coupon.equals(rules.couponCode, ignoreCase = true) -> "Invalid coupon."
        !validCoupon -> "Coupon expired."
        couponDiscount <= thresholdDiscount -> "Order discount selected."
        else -> "Coupon applied."
    }

    val discountedSubtotal = subtotal - discount
    val vat = percent(discountedSubtotal, rules.vatPercent)
    val payable = BigDecimal.valueOf(discountedSubtotal + vat, 2).setScale(0, RoundingMode.HALF_UP)
        .movePointRight(2).longValueExact()

    return OrderPrice(
        bakeryDiscountPoisha = bakeryDiscount,
        happyHourDiscountPoisha = happyHourDiscount,
        subtotalPoisha = subtotal,
        orderDiscountPoisha = discount,
        orderDiscountLabel = discountLabel,
        vatPoisha = vat,
        payablePoisha = payable,
        couponMessage = couponMessage
    )
}

private fun percent(poisha: Long, rate: Int): Long =
    BigDecimal.valueOf(poisha).multiply(BigDecimal.valueOf(rate.toLong())).movePointLeft(2)
        .setScale(0, RoundingMode.HALF_UP).longValueExact()