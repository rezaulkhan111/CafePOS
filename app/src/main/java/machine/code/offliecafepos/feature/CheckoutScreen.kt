package machine.code.offliecafepos.feature

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import machine.code.offliecafepos.data.CheckoutStage
import machine.code.offliecafepos.data.local.order.OrderEntity
import machine.code.offliecafepos.data.OrderLineEntity
import machine.code.offliecafepos.data.repository.CardPaymentRepository
import machine.code.offliecafepos.data.repository.CompletedOrderRepository

@Composable
fun CheckoutScreen(
    frozenOrder: OrderEntity,
    frozenOrderLines: List<OrderLineEntity>,
    completedOrderRepository: CompletedOrderRepository,
    cardPaymentRepository: CardPaymentRepository,
    onReturnToDraftOrder: () -> Unit,
    onStartNewOrder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val checkoutViewModel: CheckoutVM = viewModel(
        key = "checkout-${frozenOrder.clientOrderId}",
        factory = viewModelFactory {
            initializer {
                CheckoutVM(
                    order = frozenOrder,
                    lines = frozenOrderLines,
                    completedOrders = completedOrderRepository,
                    cardPayments = cardPaymentRepository
                )
            }
        }
    )

    val state by checkoutViewModel.uiState.collectAsStateWithLifecycle()

    BackHandler {
        when (state.stage) {
            CheckoutStage.SELECT_TENDER -> onReturnToDraftOrder()
            CheckoutStage.DONE -> onStartNewOrder()
            else -> Unit
        }
    }

    CheckoutView(
        state = state,
        onBack = onReturnToDraftOrder,
        onMethodSelected = checkoutViewModel::selectMethod,
        onCardAmountChanged = checkoutViewModel::setCardAmount,
        onCashTenderedChanged = checkoutViewModel::setCashTendered,
        onSubmit = checkoutViewModel::submitPayment,
        onCheckPaymentStatus = checkoutViewModel::checkPaymentStatus,
        onNewOrder = onStartNewOrder,
        modifier = modifier
    )
}