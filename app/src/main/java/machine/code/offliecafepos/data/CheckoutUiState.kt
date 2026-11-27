package machine.code.offliecafepos.data

data class CheckoutUiState(
    val payablePoisha: Long,
    val method: CheckoutMethod = CheckoutMethod.CASH,
    val stage: CheckoutStage = CheckoutStage.PROCESSING,
    val cardInput: String = "",
    val cashInput: String = "",
    val cashDuePoisha: Long? = null,
    val changePoisha: Long? = null,
    val receiptNumber: String? = null,
    val message: String? = null,
    val canSubmit: Boolean = false
)