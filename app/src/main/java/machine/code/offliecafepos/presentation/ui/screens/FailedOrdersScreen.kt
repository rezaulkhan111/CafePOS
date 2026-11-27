package machine.code.offliecafepos.presentation.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import machine.code.offliecafepos.data.repository.FailedUpload
import kotlin.collections.forEach

@Composable
fun FailedOrdersScreen(
    orders: List<FailedUpload>, retryingIds: Set<String>, onRetry: (String) -> Unit
) {
    if (orders.isEmpty()) return

    Text("Failed uploads", style = MaterialTheme.typography.titleMedium)

    orders.forEach { order ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(order.receiptNumber ?: order.clientOrderId)
                Text("${order.attempts} failed attempts")
            }

            TextButton(
                enabled = order.clientOrderId !in retryingIds,
                onClick = { onRetry(order.clientOrderId) }) {
                Text("Retry")
            }
        }
    }
}