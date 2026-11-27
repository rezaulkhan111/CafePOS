package machine.code.offliecafepos.presentation.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import machine.code.offliecafepos.data.CheckoutMethod
import machine.code.offliecafepos.data.CheckoutStage
import machine.code.offliecafepos.data.CheckoutUiState
import java.math.BigDecimal

@Composable
fun CheckoutView(
    state: CheckoutUiState,
    onBack: () -> Unit,
    onMethodSelected: (CheckoutMethod) -> Unit,
    onCardAmountChanged: (String) -> Unit,
    onCashTenderedChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onCheckPaymentStatus: () -> Unit,
    onNewOrder: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.stage == CheckoutStage.SELECT_TENDER) {
            TextButton(onClick = onBack) { Text("Back to order") }
        }

        Text("Checkout", style = MaterialTheme.typography.headlineSmall)
        Text("Payable ${formatBdt(state.payablePoisha)}")

        when (state.stage) {
            CheckoutStage.SELECT_TENDER -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CheckoutMethod.entries.forEach { method ->
                        FilterChip(
                            selected = state.method == method,
                            onClick = { onMethodSelected(method) },
                            label = { Text(method.label) })
                    }
                }

                when (state.method) {
                    CheckoutMethod.CASH -> AmountInput(
                        label = "Cash tendered (BDT)",
                        value = state.cashInput,
                        onChange = onCashTenderedChanged
                    )

                    CheckoutMethod.CARD -> Text("Card charge ${formatBdt(state.payablePoisha)}")

                    CheckoutMethod.SPLIT -> {
                        AmountInput(
                            label = "Card amount (BDT)",
                            value = state.cardInput,
                            onChange = onCardAmountChanged
                        )
                        state.cashDuePoisha?.let { Text("Cash balance ${formatBdt(it)}") }
                    }
                }

                CheckoutButton(
                    label = if (state.method == CheckoutMethod.CASH) "Confirm cash"
                    else "Charge card", enabled = state.canSubmit, onClick = onSubmit
                )
            }

            CheckoutStage.PROCESSING -> Text("Processing checkout…")

            CheckoutStage.RESUME_CARD -> CheckoutButton(
                label = "Resume card payment", enabled = state.canSubmit, onClick = onSubmit
            )

            CheckoutStage.COLLECT_SPLIT_CASH -> {
                state.cashDuePoisha?.let { Text("Cash due ${formatBdt(it)}") }

                AmountInput(
                    label = "Cash tendered (BDT)",
                    value = state.cashInput,
                    onChange = onCashTenderedChanged
                )

                CheckoutButton("Confirm cash", state.canSubmit, onSubmit)
            }

            CheckoutStage.NEEDS_RECONCILIATION -> CheckoutButton(
                "Check payment status",
                true,
                onCheckPaymentStatus
            )

            CheckoutStage.DONE -> {
                Text("Done", style = MaterialTheme.typography.titleLarge)
                state.receiptNumber?.let { Text("Receipt $it") }
                state.changePoisha?.let { Text("Change ${formatBdt(it)}") }
                CheckoutButton("New order", true, onNewOrder)
            }
        }

        state.message?.let { Text(it) }
    }
}

@Composable
private fun AmountInput(
    label: String, value: String, onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun CheckoutButton(
    label: String, enabled: Boolean, onClick: () -> Unit
) {
    Button(
        onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()
    ) {
        Text(label)
    }
}

private fun formatBdt(poisha: Long): String = "৳${BigDecimal.valueOf(poisha, 2).toPlainString()}"