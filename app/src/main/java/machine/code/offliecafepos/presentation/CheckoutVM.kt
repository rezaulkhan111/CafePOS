package machine.code.offliecafepos.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import machine.code.offliecafepos.data.CardAttemptEntity
import machine.code.offliecafepos.data.CheckoutMethod
import machine.code.offliecafepos.data.CheckoutStage
import machine.code.offliecafepos.data.CheckoutUiState
import machine.code.offliecafepos.data.OrderLineEntity
import machine.code.offliecafepos.data.PaymentEntity
import machine.code.offliecafepos.data.local.order.OrderEntity
import machine.code.offliecafepos.data.repository.CardPaymentRepository
import machine.code.offliecafepos.data.repository.CompletedOrderRepository
import kotlin.coroutines.cancellation.CancellationException

@HiltViewModel(assistedFactory = CheckoutVM.Factory::class)
class CheckoutVM @AssistedInject constructor(
    @Assisted private val order: OrderEntity,
    @Assisted private val lines: List<OrderLineEntity>,
    private val completedOrders: CompletedOrderRepository,
    private val cardPayments: CardPaymentRepository
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            order: OrderEntity, lines: List<OrderLineEntity>
        ): CheckoutVM
    }

    private val _uiState = MutableStateFlow(
        CheckoutUiState(payablePoisha = order.payablePoisha)
    )
    val uiState = _uiState.asStateFlow()

    private var activeAttempt: CardAttemptEntity? = null

    init {
        runPaymentAction { restorePayment() }
    }

    fun selectMethod(method: CheckoutMethod) {
        val state = _uiState.value
        if (state.stage != CheckoutStage.SELECT_TENDER) return

        updateInputs(
            state.copy(method = method, cardInput = "", cashInput = "", message = null)
        )
    }

    fun setCardAmount(value: String) {
        val state = _uiState.value
        if (state.stage != CheckoutStage.SELECT_TENDER) return

        updateInputs(state.copy(cardInput = value))
    }

    fun setCashTendered(value: String) {
        val state = _uiState.value
        if (state.stage != CheckoutStage.SELECT_TENDER && state.stage != CheckoutStage.COLLECT_SPLIT_CASH) return

        updateInputs(state.copy(cashInput = value))
    }

    fun submitPayment() {
        val state = _uiState.value
        if (!state.canSubmit) return

        when (state.stage) {
            CheckoutStage.SELECT_TENDER -> submitNewTender(state)

            CheckoutStage.RESUME_CARD -> {
                val attempt = activeAttempt ?: return
                runPaymentAction { startCard(attempt.amountPoisha) }
            }

            CheckoutStage.COLLECT_SPLIT_CASH -> {
                val attempt = activeAttempt ?: return
                val cash = parseBdt(state.cashInput) ?: return
                runPaymentAction { finishApprovedCard(attempt, cash) }
            }

            else -> Unit
        }
    }

    fun checkPaymentStatus() {
        if (_uiState.value.stage != CheckoutStage.NEEDS_RECONCILIATION) return
        runPaymentAction { restorePayment() }
    }

    private fun submitNewTender(state: CheckoutUiState) {
        when (state.method) {
            CheckoutMethod.CASH -> {
                val cash = parseBdt(state.cashInput) ?: return
                runPaymentAction { finishCash(cash) }
            }

            CheckoutMethod.CARD -> runPaymentAction { startCard(state.payablePoisha) }

            CheckoutMethod.SPLIT -> {
                val card = parseBdt(state.cardInput) ?: return
                runPaymentAction { startCard(card) }
            }
        }
    }

    private suspend fun restorePayment() {
        val completed = completedOrders.findCompletedOrder(order.clientOrderId)
        if (completed != null) {
            showDone(completed)
            return
        }

        showAttempt(cardPayments.recoverCardPayment(order.clientOrderId))
    }

    private suspend fun startCard(amountPoisha: Long) {
        showAttempt(cardPayments.startCardPayment(order, lines, amountPoisha))
    }

    private suspend fun showAttempt(attempt: CardAttemptEntity?) {
        activeAttempt = attempt?.takeUnless { it.status == "DECLINED" }
        val state = _uiState.value

        when (attempt?.status) {
            null, "DECLINED" -> {
                updateInputs(
                    state.copy(
                        stage = CheckoutStage.SELECT_TENDER,
                        cashInput = "",
                        message = if (attempt == null) null
                        else attempt.declineReason ?: "Card declined."
                    )
                )
            }

            "PREPARED" -> {
                _uiState.value = state.copy(
                    stage = CheckoutStage.RESUME_CARD,
                    canSubmit = true,
                    message = "Resume the saved card payment."
                )
            }

            "APPROVED" -> {
                val (savedOrder, _) = cardPayments.loadFrozenCheckout(order.clientOrderId)
                val cashDue = savedOrder.payablePoisha - attempt.amountPoisha
                check(cashDue >= 0)

                if (cashDue == 0L) {
                    finishApprovedCard(attempt)
                } else {
                    updateInputs(
                        state.copy(
                            payablePoisha = savedOrder.payablePoisha,
                            method = CheckoutMethod.SPLIT,
                            stage = CheckoutStage.COLLECT_SPLIT_CASH,
                            cashInput = "",
                            cashDuePoisha = cashDue,
                            message = "Card approved."
                        )
                    )
                }
            }

            else -> showReconciliation(
                "Check the saved card payment before accepting another tender."
            )
        }
    }

    private suspend fun finishCash(tendered: Long) {
        val payment = cashPayment(order.payablePoisha, tendered)
        val completed = completedOrders.completeOrder(order, lines, listOf(payment))
        showDone(completed, tendered - completed.payablePoisha)
    }

    private suspend fun finishApprovedCard(
        attempt: CardAttemptEntity, cashTendered: Long? = null
    ) {
        val (savedOrder, savedLines) = cardPayments.loadFrozenCheckout(order.clientOrderId)

        val cashDue = savedOrder.payablePoisha - attempt.amountPoisha
        check(cashDue >= 0)

        val card = PaymentEntity(
            clientOrderId = savedOrder.clientOrderId,
            paymentId = "card-${attempt.cardRef}",
            method = "CARD",
            appliedPoisha = attempt.amountPoisha,
            cardRef = attempt.cardRef,
            authCode = attempt.authCode
        )

        val payments = if (cashDue == 0L) {
            listOf(card)
        } else {
            listOf(card, cashPayment(cashDue, requireNotNull(cashTendered)))
        }

        val completed = completedOrders.completeOrder(savedOrder, savedLines, payments)
        showDone(completed, cashTendered?.minus(cashDue))
    }

    private fun cashPayment(applied: Long, tendered: Long): PaymentEntity {
        require(tendered >= applied)

        return PaymentEntity(
            clientOrderId = order.clientOrderId,
            paymentId = "cash",
            method = "CASH",
            appliedPoisha = applied,
            cashTenderedPoisha = tendered
        )
    }

    private fun updateInputs(state: CheckoutUiState) {
        val cash = parseBdt(state.cashInput)
        val card = parseBdt(state.cardInput)

        val cashDue = when {
            state.stage == CheckoutStage.COLLECT_SPLIT_CASH -> state.cashDuePoisha

            state.method == CheckoutMethod.SPLIT && card != null && card in 1 until state.payablePoisha -> state.payablePoisha - card

            else -> null
        }

        val canSubmit = when {
            state.stage == CheckoutStage.COLLECT_SPLIT_CASH -> cash != null && cashDue != null && cash >= cashDue

            state.method == CheckoutMethod.CASH -> cash != null && cash >= state.payablePoisha

            state.method == CheckoutMethod.CARD -> state.payablePoisha > 0
            else -> cashDue != null
        }

        _uiState.value = state.copy(cashDuePoisha = cashDue, canSubmit = canSubmit)
    }

    private fun showDone(completed: OrderEntity, change: Long? = null) {
        _uiState.value = CheckoutUiState(
            payablePoisha = completed.payablePoisha,
            stage = CheckoutStage.DONE,
            receiptNumber = completed.receiptNumber,
            changePoisha = change
        )
    }

    private fun showReconciliation(message: String) {
        _uiState.value = _uiState.value.copy(
            stage = CheckoutStage.NEEDS_RECONCILIATION, canSubmit = false, message = message
        )
    }

    private fun runPaymentAction(action: suspend () -> Unit) {
        _uiState.value = _uiState.value.copy(
            stage = CheckoutStage.PROCESSING, canSubmit = false, message = null
        )

        viewModelScope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                showReconciliation("Could not confirm checkout. Check the saved payment status.")
            }
        }
    }

    private fun parseBdt(input: String): Long? {
        val value = input.trim()
        if (!BDT_PATTERN.matches(value)) return null

        return try {
            value.toBigDecimal().movePointRight(2).longValueExact()
        } catch (error: ArithmeticException) {
            null
        }
    }

    private companion object {
        val BDT_PATTERN = Regex("[0-9]+(?:\\.[0-9]{1,2})?")
    }
}