package machine.code.offliecafepos.presentation.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import machine.code.offliecafepos.data.CheckoutStage
import machine.code.offliecafepos.data.local.order.OrderEntity
import machine.code.offliecafepos.data.OrderLineEntity
import machine.code.offliecafepos.data.repository.CardPaymentRepository
import machine.code.offliecafepos.data.repository.CompletedOrderRepository
import machine.code.offliecafepos.presentation.CheckoutVM

@Composable
fun CheckoutScreen(
    frozenOrder: OrderEntity,
    frozenOrderLines: List<OrderLineEntity>,
    onReturnToDraftOrder: () -> Unit,
    onStartNewOrder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val checkoutVM = hiltViewModel<CheckoutVM, CheckoutVM.Factory>(
        key = "checkout-${frozenOrder.clientOrderId}", creationCallback = { factory ->
            factory.create(
                order = frozenOrder, lines = frozenOrderLines
            )
        })

    val state by checkoutVM.uiState.collectAsStateWithLifecycle()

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
        onMethodSelected = checkoutVM::selectMethod,
        onCardAmountChanged = checkoutVM::setCardAmount,
        onCashTenderedChanged = checkoutVM::setCashTendered,
        onSubmit = checkoutVM::submitPayment,
        onCheckPaymentStatus = checkoutVM::checkPaymentStatus,
        onNewOrder = onStartNewOrder,
        modifier = modifier
    )
}