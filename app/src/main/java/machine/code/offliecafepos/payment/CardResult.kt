package machine.code.offliecafepos.payment

sealed interface CardResult {
    data class Approved(val authCode: String?) : CardResult
    data class Declined(val reason: String?) : CardResult
    object Unknown : CardResult
}