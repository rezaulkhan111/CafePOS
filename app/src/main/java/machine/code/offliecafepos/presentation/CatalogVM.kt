package machine.code.offliecafepos.presentation

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import machine.code.offliecafepos.core.time.ServerClock
import machine.code.offliecafepos.presentation.ui.screens.CafePosActions
import machine.code.offliecafepos.presentation.ui.screens.CafePosCheckout
import machine.code.offliecafepos.data.local.order.OrderEntity
import machine.code.offliecafepos.data.OrderLineEntity
import machine.code.offliecafepos.feature.api.Catalog
import machine.code.offliecafepos.feature.api.CatalogApi
import machine.code.offliecafepos.feature.api.CatalogProduct
import machine.code.offliecafepos.feature.api.RuleType
import machine.code.offliecafepos.feature.order.OrderPrice
import machine.code.offliecafepos.feature.order.PricingLine
import machine.code.offliecafepos.feature.order.priceOrder
import machine.code.offliecafepos.presentation.ui.screens.CatalogProductRow
import machine.code.offliecafepos.presentation.ui.screens.CustomizeGroupSection
import machine.code.offliecafepos.presentation.ui.screens.CustomizeOptionRow
import machine.code.offliecafepos.presentation.ui.screens.CustomizeProductUiState
import machine.code.offliecafepos.presentation.ui.screens.CustomizeSizeRow
import machine.code.offliecafepos.presentation.ui.screens.DraftOrderLineUi
import machine.code.offliecafepos.presentation.ui.screens.DraftOrderTotalsUi
import machine.code.offliecafepos.presentation.ui.screens.DraftOrderUiState
import java.io.IOException
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import kotlin.collections.iterator
import kotlin.coroutines.cancellation.CancellationException

data class ProductSelection(
    val sizeId: String? = null, val optionQuantities: Map<String, Int> = emptyMap()
)

data class SelectionViolation(val id: String, val message: String)

fun validate(
    selection: ProductSelection, product: CatalogProduct, catalog: Catalog
): List<SelectionViolation> = buildList {
    if (product.sizes.isNotEmpty() && product.sizes.none { it.id == selection.sizeId }) {
        add(SelectionViolation("size", "Select a size."))
    } else if (product.sizes.isEmpty() && selection.sizeId != null) {
        add(SelectionViolation("size", "This product has no sizes."))
    }

    val groups = product.groupIds.map(catalog.groups::getValue)
    val allowedIds = groups.flatMap { it.options }.map { it.id }.toSet()

    for ((id, quantity) in selection.optionQuantities) {
        if (id !in allowedIds || quantity < 0) {
            add(SelectionViolation(id, "Invalid modifier selection: $id."))
        }
    }

    val selectedIds =
        selection.optionQuantities.filter { (id, quantity) -> id in allowedIds && quantity > 0 }.keys

    for (group in groups) {
        val quantities =
            group.options.map { selection.optionQuantities[it.id] ?: 0 }.filter { it > 0 }

        group.max?.let { max ->
            if (quantities.sumOf { it.toLong() } > max) {
                add(SelectionViolation(group.id, "${group.name} allows at most $max units."))
            }
        }

        group.maxDistinct?.let { max ->
            if (quantities.size > max) {
                add(
                    SelectionViolation(
                        group.id, "${group.name} allows at most $max different options."
                    )
                )
            }
        }

        group.maxPerOption?.let { max ->
            if (quantities.any { it > max }) {
                add(SelectionViolation(group.id, "${group.name} allows at most $max per option."))
            }
        }
    }

    for (rule in catalog.rules) {
        if (rule.sourceOptionId !in selectedIds) continue
        val targetSelected = rule.targetOptionIds.any { it in selectedIds }
        val violated = when (rule.type) {
            RuleType.REQUIRES -> !targetSelected
            RuleType.EXCLUDES -> targetSelected
        }
        if (violated) add(SelectionViolation(rule.id, rule.message))
    }
}

sealed interface CatalogUiState {
    data object Loading : CatalogUiState
    data object Failed : CatalogUiState

    data class Ready(
        val products: List<CatalogProductRow>,
        val customization: CustomizeProductUiState?,
        val draft: DraftOrderUiState
    ) : CatalogUiState
}

@HiltViewModel
class CatalogVM @Inject constructor(
    private val api: CatalogApi, private val serverClock: ServerClock
) : ViewModel(), CafePosActions {

    val serverTime = serverClock.now()
    private val _state = MutableStateFlow<CatalogUiState>(CatalogUiState.Loading)
    val state = _state.asStateFlow()

    private var catalog: Catalog? = null
    private var selectedProduct: CatalogProduct? = null
    private var selection = ProductSelection()
    private var draftLines = emptyList<DraftLine>()
    private var couponInput = ""

    init {
        load()
    }

    private var appliedCoupon: String? = null
    private var currentQuote: CafePosCheckout? = null
    private var clientOrderId: String? = null

    override fun applyCoupon() {
        appliedCoupon = couponInput.trim().takeIf { it.isNotEmpty() }
        publish()
    }

    override fun freezeCheckout(): CafePosCheckout? = currentQuote

    override fun startNewOrder() {
        draftLines = emptyList()
        couponInput = ""
        appliedCoupon = null
        currentQuote = null
        clientOrderId = null
        closeCustomization()
    }

    private fun buildDraftUi(catalog: Catalog): DraftOrderUiState {
        val rows = draftLines.map { it.toUi(catalog) }
        val serverTime = serverClock.now()

        if (rows.isEmpty() || serverTime == null) {
            currentQuote = null
            return DraftOrderUiState(
                lines = rows,
                couponInput = couponInput,
                couponMessage = if (rows.isNotEmpty() && serverTime == null) {
                    "Server time is unavailable."
                } else {
                    null
                }
            )
        }

        val price = priceOrder(
            lines = draftLines.zip(rows).map { (line, row) ->
                PricingLine(
                    category = line.product.category,
                    unitPricePoisha = row.unitPricePoisha,
                    quantity = row.quantity
                )
            }, catalog = catalog, coupon = appliedCoupon, serverTime = serverTime
        )

        val orderId = clientOrderId ?: UUID.randomUUID().toString().also {
            clientOrderId = it
        }

        currentQuote = CafePosCheckout(
            order = OrderEntity(
                clientOrderId = orderId,
                serverTimeEpochMillis = serverTime.toEpochMilli(),
                catalogVersion = catalog.version,
                payablePoisha = price.payablePoisha,
                pricingSnapshotJson = price.toSnapshotJson()
            ), lines = draftLines.zip(rows).map { (line, row) ->
                val sizeStr =
                    if (line.selection.sizeId != null) "\"${line.selection.sizeId}\"" else "null"
                val optsStr =
                    line.selection.optionQuantities.entries.joinToString(",") { "\"${it.key}\":${it.value}" }
                val selectionJson = """{"sizeId":$sizeStr,"options":{$optsStr}}"""

                OrderLineEntity(
                    clientOrderId = orderId,
                    lineId = row.lineId,
                    productId = line.product.id,
                    productName = row.productName,
                    selectionSnapshotJson = selectionJson,
                    quantity = row.quantity,
                    unitPricePoisha = row.unitPricePoisha,
                    lineTotalPoisha = row.lineTotalPoisha
                )
            })

        return DraftOrderUiState(
            lines = rows,
            couponInput = couponInput,
            couponMessage = price.couponMessage,
            totals = DraftOrderTotalsUi(
                bakeryDiscountPoisha = price.bakeryDiscountPoisha,
                happyHourDiscountPoisha = price.happyHourDiscountPoisha,
                subtotalPoisha = price.subtotalPoisha,
                orderDiscountPoisha = price.orderDiscountPoisha,
                orderDiscountLabel = price.orderDiscountLabel,
                vatPoisha = price.vatPoisha,
                payablePoisha = price.payablePoisha
            ),
            canCheckout = true
        )
    }

    private fun OrderPrice.toSnapshotJson(): String {
        val labelStr = if (orderDiscountLabel != null) "\"$orderDiscountLabel\"" else "null"
        return """{"bakeryDiscountPoisha":$bakeryDiscountPoisha,"happyHourDiscountPoisha":$happyHourDiscountPoisha,"subtotalPoisha":$subtotalPoisha,"orderDiscountPoisha":$orderDiscountPoisha,"orderDiscountLabel":$labelStr,"vatPoisha":$vatPoisha,"payablePoisha":$payablePoisha}"""
    }

    fun load() {
        viewModelScope.launch {
            _state.value = CatalogUiState.Loading

            try {
                val loadedCatalog = api.getCatalog()

                Log.d("CafePOS", "Catalog returned ${loadedCatalog.products.size} products")

                catalog = loadedCatalog

                closeCustomization()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e("CatalogVM", "Failed to load catalog", error)
                _state.value = CatalogUiState.Failed
            }
        }
    }

    override fun selectProduct(productId: String) {
        selectedProduct = catalog?.products?.firstOrNull { it.id == productId } ?: return
        selection = ProductSelection()
        publish()
    }

    override fun closeCustomization() {
        selectedProduct = null
        selection = ProductSelection()
        publish()
    }

    override fun selectSize(sizeId: String) {
        val product = selectedProduct ?: return
        if (product.sizes.none { it.id == sizeId }) return

        selection = selection.copy(sizeId = sizeId)
        publish()
    }

    override fun setOptionQuantity(groupId: String, optionId: String, quantity: Int) {
        val product = selectedProduct ?: return
        val group = catalog?.groups?.get(groupId) ?: return
        if (groupId !in product.groupIds || group.options.none { it.id == optionId }) return
        if (quantity < 0) return

        val quantities = selection.optionQuantities
        selection = selection.copy(
            optionQuantities = if (quantity == 0) quantities - optionId
            else quantities + (optionId to quantity)
        )
        publish()
    }

    override fun addSelectedProductToOrder() {
        val currentCatalog = catalog ?: return
        val product = selectedProduct ?: return
        if (validate(selection, product, currentCatalog).isNotEmpty()) return

        draftLines = draftLines + DraftLine(
            id = UUID.randomUUID().toString(),
            product = product,
            selection = selection,
            quantity = 1
        )
        closeCustomization()
    }

    override fun changeQuantity(lineId: String, quantity: Int) {
        if (quantity < 1) return
        draftLines = draftLines.map {
            if (it.id == lineId) it.copy(quantity = quantity) else it
        }
        publish()
    }

    override fun removeLine(lineId: String) {
        draftLines = draftLines.filterNot { it.id == lineId }
        publish()
    }

    override fun setCouponInput(input: String) {
        couponInput = input
        publish()
    }

    private fun publish() {
        val currentCatalog = catalog ?: return

        _state.value = CatalogUiState.Ready(
            products = currentCatalog.products.map {
            CatalogProductRow(
                it.id, it.name, it.basePricePoisha
            )
        }, customization = selectedProduct?.let { product ->
            CustomizeProductUiState(
                productName = product.name,
                basePricePoisha = product.basePricePoisha,
                sizes = product.sizes.map {
                    CustomizeSizeRow(
                        it.id, it.name, it.pricePoisha
                    )
                },
                selectedSizeId = selection.sizeId,
                groups = product.groupIds.map { id ->
                    val group = currentCatalog.groups.getValue(id)
                    CustomizeGroupSection(
                        group.id, group.name, group.options.map {
                            CustomizeOptionRow(
                                it.id,
                                it.name,
                                it.pricePoisha,
                                selection.optionQuantities[it.id] ?: 0
                            )
                        })
                },
                violations = validate(selection, product, currentCatalog).map { it.message })
        }, draft = buildDraftUi(currentCatalog)
        )
    }

    private data class DraftLine(
        val id: String,
        val product: CatalogProduct,
        val selection: ProductSelection,
        val quantity: Int
    ) {
        fun toUi(catalog: Catalog): DraftOrderLineUi {
            val size = product.sizes.firstOrNull { it.id == selection.sizeId }
            val options = product.groupIds.flatMap { catalog.groups.getValue(it).options }
                .filter { (selection.optionQuantities[it.id] ?: 0) > 0 }

            val unitPrice = product.basePricePoisha + (size?.pricePoisha ?: 0L) + options.sumOf {
                it.pricePoisha * selection.optionQuantities.getValue(it.id)
            }

            val description = buildList {
                size?.let { add(it.name) }
                options.forEach {
                    add("${it.name} ×${selection.optionQuantities.getValue(it.id)}")
                }
            }.joinToString(", ")

            return DraftOrderLineUi(
                lineId = id,
                productName = product.name,
                selectionSummary = description,
                quantity = quantity,
                unitPricePoisha = unitPrice,
                lineTotalPoisha = unitPrice * quantity
            )
        }
    }
}