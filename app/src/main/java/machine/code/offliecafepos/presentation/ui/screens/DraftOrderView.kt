package machine.code.offliecafepos.presentation.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.math.BigDecimal

data class DraftOrderLineUi(
    val lineId: String,
    val productName: String,
    val selectionSummary: String,
    val quantity: Int,
    val unitPricePoisha: Long,
    val lineTotalPoisha: Long
)

data class DraftOrderTotalsUi(
    val bakeryDiscountPoisha: Long,
    val happyHourDiscountPoisha: Long,
    val subtotalPoisha: Long,
    val orderDiscountPoisha: Long,
    val orderDiscountLabel: String?,
    val vatPoisha: Long,
    val payablePoisha: Long
)

data class DraftOrderUiState(
    val lines: List<DraftOrderLineUi> = emptyList(),
    val couponInput: String = "",
    val couponMessage: String? = null,
    val totals: DraftOrderTotalsUi? = null,
    val canCheckout: Boolean = false
)

@Composable
fun DraftOrderView(
    state: DraftOrderUiState,
    onBackToProducts: () -> Unit,
    onQuantityChange: (lineId: String, quantity: Int) -> Unit,
    onRemoveLine: (lineId: String) -> Unit,
    onCouponChange: (String) -> Unit,
    onApplyCoupon: () -> Unit,
    onCheckout: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        TextButton(onClick = onBackToProducts) {
            Text("Back to products")
        }

        Text("Draft order", style = MaterialTheme.typography.headlineSmall)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.lines.isEmpty()) {
                item { Text("Your order is empty.") }
            }

            items(state.lines, key = { it.lineId }) { line ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = line.productName,
                        style = MaterialTheme.typography.titleMedium
                    )

                    if (line.selectionSummary.isNotBlank()) {
                        Text(line.selectionSummary)
                    }

                    AmountRow("Unit price", line.unitPricePoisha)
                    AmountRow("Line total", line.lineTotalPoisha)

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            enabled = line.quantity > 1,
                            onClick = {
                                onQuantityChange(line.lineId, line.quantity - 1)
                            }
                        ) {
                            Text("−")
                        }

                        Text("Qty ${line.quantity}")

                        TextButton(
                            onClick = {
                                onQuantityChange(line.lineId, line.quantity + 1)
                            }
                        ) {
                            Text("+")
                        }

                        TextButton(onClick = { onRemoveLine(line.lineId) }) {
                            Text("Remove")
                        }
                    }

                    HorizontalDivider()
                }
            }

            if (state.lines.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = state.couponInput,
                        onValueChange = onCouponChange,
                        label = { Text("Coupon code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = onApplyCoupon) {
                        Text("Apply coupon")
                    }

                    state.couponMessage?.let { Text(it) }
                }
            }

            state.totals?.let { totals ->
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AmountRow("P1 · Bakery discount", -totals.bakeryDiscountPoisha)
                        AmountRow("P2 · Happy hour discount", -totals.happyHourDiscountPoisha)
                        AmountRow("Subtotal", totals.subtotalPoisha)
                        AmountRow(
                            totals.orderDiscountLabel ?: "Order discount",
                            -totals.orderDiscountPoisha
                        )
                        AmountRow("VAT", totals.vatPoisha)
                        HorizontalDivider()
                        AmountRow("Payable", totals.payablePoisha)
                    }
                }
            }
        }

        Button(
            onClick = onCheckout,
            enabled = state.canCheckout && state.lines.isNotEmpty() && state.totals != null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text("Continue to payment")
        }
    }
}

@Composable
private fun AmountRow(label: String, poisha: Long) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label)
        Text("৳${BigDecimal.valueOf(poisha, 2).toPlainString()}")
    }
}