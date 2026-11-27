package machine.code.offliecafepos.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import machine.code.offliecafepos.data.local.CafePosDatabase
import machine.code.offliecafepos.data.local.order.OrderEntity
import machine.code.offliecafepos.data.OrderLineEntity
import machine.code.offliecafepos.data.repository.CardPaymentRepository
import machine.code.offliecafepos.data.repository.CompletedOrderRepository

private sealed interface CheckoutRecoveryState {
    data object Loading : CheckoutRecoveryState
    data object Ready : CheckoutRecoveryState
    data object Failed : CheckoutRecoveryState

    data class Resume(
        val order: OrderEntity, val lines: List<OrderLineEntity>
    ) : CheckoutRecoveryState
}

@Composable
fun CheckoutRecoveryScreen(
    database: CafePosDatabase,
    completedOrderRepository: CompletedOrderRepository,
    cardPaymentRepository: CardPaymentRepository,
    content: @Composable () -> Unit
) {
    var state by remember(database) {
        mutableStateOf<CheckoutRecoveryState>(CheckoutRecoveryState.Loading)
    }
    var reload by remember(database) { mutableIntStateOf(0) }

    LaunchedEffect(database, reload) {
        state = CheckoutRecoveryState.Loading

        try {
            state = database.withTransaction {
                val dao = database.orderDao()
                val order = dao.findCheckoutToResume()

                if (order == null) {
                    CheckoutRecoveryState.Ready
                } else {
                    val lines = dao.findLines(order.clientOrderId)
                    check(lines.isNotEmpty()) { "Saved checkout has no order lines." }
                    CheckoutRecoveryState.Resume(order, lines)
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            state = CheckoutRecoveryState.Failed
        }
    }

    when (val current = state) {
        CheckoutRecoveryState.Loading -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
                Text("Checking for a saved checkout…")
            }
        }

        CheckoutRecoveryState.Failed -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Could not load saved checkout.")
                Button(onClick = { reload++ }) {
                    Text("Retry")
                }
            }
        }

        CheckoutRecoveryState.Ready -> content()

        is CheckoutRecoveryState.Resume -> {
            CheckoutScreen(
                frozenOrder = current.order,
                frozenOrderLines = current.lines,
                completedOrderRepository = completedOrderRepository,
                cardPaymentRepository = cardPaymentRepository,
                onReturnToDraftOrder = { reload++ },
                onStartNewOrder = { reload++ })
        }
    }
}