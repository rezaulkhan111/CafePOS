package machine.code.offliecafepos.presentation.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import machine.code.offliecafepos.data.OrderLineEntity
import machine.code.offliecafepos.data.local.order.OrderEntity
import machine.code.offliecafepos.presentation.CatalogUiState
import machine.code.offliecafepos.presentation.CatalogVM
import machine.code.offliecafepos.presentation.navigation.CafePosNavigation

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
fun CafePosAppScreen() {
    val catalogVM: CatalogVM = hiltViewModel()
    val catalogState by catalogVM.state.collectAsStateWithLifecycle()
    var checkout by remember { mutableStateOf<CafePosCheckout?>(null) }

    CheckoutRecoveryScreen(
        onStartNewOrder = {
            checkout = null
            catalogVM.startNewOrder()
        }) {
        when (val current = catalogState) {
            CatalogUiState.Loading -> {
                CircularProgressIndicator(modifier = Modifier.padding(16.dp))
            }

            CatalogUiState.Failed -> {
                Column(Modifier.padding(16.dp)) {
                    Text("Could not load products.")
                    TextButton(onClick = catalogVM::load) {
                        Text("Retry")
                    }
                }
            }

            is CatalogUiState.Ready -> {
                val customization = current.customization
                val draft = current.draft

                CafePosNavigation(catalog = { openOrder, openSales ->
                    BackHandler(
                        enabled = customization != null, onBack = catalogVM::closeCustomization
                    )

                    if (customization != null) {
                        CustomizeProductView(
                            state = customization,
                            onBack = catalogVM::closeCustomization,
                            onSizeSelected = catalogVM::selectSize,
                            onOptionQuantityChanged = catalogVM::setOptionQuantity,
                            onAddToOrder = catalogVM::addSelectedProductToOrder
                        )
                    } else {
                        Column(Modifier.fillMaxSize()) {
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
                                products = current.products,
                                onProductClick = catalogVM::selectProduct,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }, order = { goBack, openCheckout ->
                    DraftOrderView(
                        state = draft,
                        onBackToProducts = goBack,
                        onQuantityChange = catalogVM::changeQuantity,
                        onRemoveLine = catalogVM::removeLine,
                        onCouponChange = catalogVM::setCouponInput,
                        onApplyCoupon = catalogVM::applyCoupon,
                        onCheckout = {
                            catalogVM.freezeCheckout()?.let { frozen ->
                                checkout = frozen
                                openCheckout()
                            }
                        })
                }, checkout = { goBack, finishOrder ->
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
                            onReturnToDraftOrder = {
                                checkout = null
                                goBack()
                            },
                            onStartNewOrder = {
                                checkout = null
                                catalogVM.startNewOrder()
                                finishOrder()
                            })
                    }
                }, sales = { goBack ->
                    SalesSummaryScreen(onBack = goBack)
                })
            }
        }
    }
}