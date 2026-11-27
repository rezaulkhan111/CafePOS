package machine.code.offliecafepos.presentation.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.math.BigDecimal

data class CustomizeSizeRow(
    val id: String,
    val name: String,
    val pricePoisha: Long
)

data class CustomizeOptionRow(
    val id: String,
    val name: String,
    val pricePoisha: Long,
    val quantity: Int
)

data class CustomizeGroupSection(
    val id: String,
    val name: String,
    val options: List<CustomizeOptionRow>
)

data class CustomizeProductUiState(
    val productName: String,
    val basePricePoisha: Long,
    val sizes: List<CustomizeSizeRow>,
    val selectedSizeId: String?,
    val groups: List<CustomizeGroupSection>,
    val violations: List<String>
)

@Composable
fun CustomizeProductView(
    state: CustomizeProductUiState,
    onBack: () -> Unit,
    onSizeSelected: (String) -> Unit,
    onOptionQuantityChanged: (groupId: String, optionId: String, quantity: Int) -> Unit,
    onAddToOrder: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("Back to products")
        }

        Text(
            text = state.productName,
            style = MaterialTheme.typography.headlineSmall
        )
        Text("Base price ${formatBdt(state.basePricePoisha)}")

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.sizes.isNotEmpty()) {
                item {
                    Column(Modifier.selectableGroup()) {
                        Text("Size", style = MaterialTheme.typography.titleMedium)

                        state.sizes.forEach { size ->
                            val selected = state.selectedSizeId == size.id

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = selected,
                                        role = Role.RadioButton,
                                        onClick = { onSizeSelected(size.id) }
                                    )
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                RadioButton(selected = selected, onClick = null)
                                Text(
                                    text = size.name,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(formatBdt(size.pricePoisha))
                            }
                        }
                    }
                }
            }

            state.groups.forEach { group ->
                item {
                    Text(group.name, style = MaterialTheme.typography.titleMedium)
                }

                group.options.forEach { option ->
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(option.name)
                                Text(formatBdt(option.pricePoisha))
                            }

                            TextButton(
                                enabled = option.quantity > 0,
                                onClick = {
                                    onOptionQuantityChanged(
                                        group.id, option.id, option.quantity - 1
                                    )
                                }
                            ) {
                                Text("−")
                            }

                            Text(option.quantity.toString())

                            TextButton(
                                onClick = {
                                    onOptionQuantityChanged(
                                        group.id, option.id, option.quantity + 1
                                    )
                                }
                            ) {
                                Text("+")
                            }
                        }
                    }
                }
            }

            state.violations.forEach { message ->
                item {
                    Text(message, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        Button(
            onClick = onAddToOrder,
            enabled = state.violations.isEmpty(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Add to order")
        }
    }
}

private fun formatBdt(poisha: Long): String =
    "৳${BigDecimal.valueOf(poisha, 2).toPlainString()}"