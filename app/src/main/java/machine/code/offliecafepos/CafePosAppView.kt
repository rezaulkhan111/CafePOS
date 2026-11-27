package machine.code.offliecafepos

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import machine.code.offliecafepos.data.local.CafePosDatabase
import machine.code.offliecafepos.data.local.order.OrderEntity
import machine.code.offliecafepos.data.OrderLineEntity
import machine.code.offliecafepos.data.sync.OrderSyncScheduler
import machine.code.offliecafepos.feature.CatalogProductRow
import machine.code.offliecafepos.feature.CatalogView
import machine.code.offliecafepos.feature.CheckoutRecoveryScreen
import machine.code.offliecafepos.feature.CheckoutScreen
import machine.code.offliecafepos.feature.CustomizeProductUiState
import machine.code.offliecafepos.feature.CustomizeProductView
import machine.code.offliecafepos.feature.DraftOrderUiState
import machine.code.offliecafepos.feature.DraftOrderView
import machine.code.offliecafepos.feature.SalesSummaryView
import machine.code.offliecafepos.navigation.CafePosNavigation
import machine.code.offliecafepos.data.repository.CardPaymentRepository
import machine.code.offliecafepos.data.repository.CompletedOrderRepository
import java.time.LocalDate

data class CafePosCheckout(
    val order: OrderEntity, val lines: List<OrderLineEntity>
)

interface CafePosActions {
    fun selectProduct(productId: String)
    fun closeCustomization()
    fun selectSize(sizeId: String)
    fun setOptionQuantity(groupId: String, optionId: String, quantity: Int)
    fun addSelectedProductToOrder()
    fun changeQuantity(lineId: String, quantity: Int)
    fun removeLine(lineId: String)
    fun setCouponInput(input: String)
    fun applyCoupon()
    fun freezeCheckout(): CafePosCheckout?
    fun startNewOrder()
}

@Composable
fun CafePosAppView(
    products: List<CatalogProductRow>,
    customization: CustomizeProductUiState?,
    draft: DraftOrderUiState,
    businessDate: LocalDate?,
    actions: CafePosActions,
    database: CafePosDatabase,
    completedOrders: CompletedOrderRepository,
    cardPayments: CardPaymentRepository
) {
    val context = LocalContext.current.applicationContext
    val syncScheduler = remember(context) { OrderSyncScheduler(context) }
    val syncDao = remember(database) { database.orderSyncDao() }
    val salesDao = remember(database) { database.salesSummaryDao() }
    val scope = rememberCoroutineScope()

    var checkout by remember { mutableStateOf<CafePosCheckout?>(null) }

    CheckoutRecoveryScreen(
        database = database,
        completedOrderRepository = completedOrders,
        cardPaymentRepository = cardPayments
    ) {
        CafePosNavigation(
            catalog = { openOrder, openSales ->
                BackHandler(enabled = customization != null) {
                    actions.closeCustomization()
                }

                if (customization != null) {
                    CustomizeProductView(
                        state = customization,
                        onBack = actions::closeCustomization,
                        onSizeSelected = actions::selectSize,
                        onOptionQuantityChanged = actions::setOptionQuantity,
                        onAddToOrder = actions::addSelectedProductToOrder
                    )
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row {
                            val itemCount = draft.lines.sumOf { it.quantity }

                            TextButton(onClick = openOrder) {
                                Text("View order ($itemCount)")
                            }

                            TextButton(onClick = openSales) {
                                Text("Sales summary")
                            }
                        }

                        CatalogView(
                            products = products,
                            onProductClick = actions::selectProduct,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            order = { goBack, openCheckout ->
                DraftOrderView(
                    state = draft,
                    onBackToProducts = goBack,
                    onQuantityChange = actions::changeQuantity,
                    onRemoveLine = actions::removeLine,
                    onCouponChange = actions::setCouponInput,
                    onApplyCoupon = actions::applyCoupon,
                    onCheckout = {
                        actions.freezeCheckout()?.let { frozen ->
                            checkout = frozen
                            openCheckout()
                        }
                    }
                )
            },
            checkout = { goBack, finishOrder ->
                val frozen = checkout

                if (frozen == null) {
                    BackHandler(onBack = goBack)
                    TextButton(onClick = goBack) {
                        Text("Return to draft order")
                    }
                } else {
                    CheckoutScreen(
                        frozenOrder = frozen.order,
                        frozenOrderLines = frozen.lines,
                        completedOrderRepository = completedOrders,
                        cardPaymentRepository = cardPayments,
                        onReturnToDraftOrder = {
                            checkout = null
                            goBack()
                        },
                        onStartNewOrder = {
                            actions.startNewOrder()
                            checkout = null
                            finishOrder()
                        }
                    )
                }
            },
            sales = { goBack ->
                SalesSummaryView(
                    dao = salesDao,
                    initialBusinessDate = businessDate ?: LocalDate.of(2026, 11, 20),
                    onBack = goBack,
                    syncDao = syncDao,
                    onRetryOrder = { clientOrderId ->
                        scope.launch {
                            syncScheduler.retry(clientOrderId, syncDao)
                        }
                    }
                )
            }
        )
    }
}