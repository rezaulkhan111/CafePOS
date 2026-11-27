package machine.code.offliecafepos.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import machine.code.offliecafepos.data.local.order.OrderSyncDao

@Composable
fun FailedOrdersView(
    dao: OrderSyncDao, onRetry: (clientOrderId: String) -> Unit
) {
    val failedOrdersFlow = remember(dao) { dao.observeFailedOrders() }
    val orders by failedOrdersFlow.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )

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
                Text("${order.syncAttempts} failed attempts")
            }
            TextButton(onClick = { onRetry(order.clientOrderId) }) {
                Text("Retry")
            }
        }
    }
}