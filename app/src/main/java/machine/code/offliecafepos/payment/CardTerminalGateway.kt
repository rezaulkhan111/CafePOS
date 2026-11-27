package machine.code.offliecafepos.payment

import com.devsstream.terminal.LegacyCardTerminal
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull

class CardTerminalGateway(
    private val terminal: LegacyCardTerminal
) {
    // Call only after Room has recorded this attempt and granted dispatch.
    suspend fun charge(amountPoisha: Long, ref: String): CardResult {
        require(amountPoisha > 0)
        require(ref.isNotBlank())
        currentCoroutineContext().ensureActive()

        val result = CompletableDeferred<CardResult>()

        return try {
            terminal.charge(
                amountPoisha,
                ref,
                object : LegacyCardTerminal.Callback {
                    override fun onApproved(authCode: String) {
                        result.complete(CardResult.Approved(authCode))
                    }

                    override fun onDeclined(reason: String) {
                        result.complete(CardResult.Declined(reason))
                    }
                }
            )

            withTimeoutOrNull(15_000L) { result.await() }
                ?: queryStatus(ref)
        } finally {
            result.cancel()
        }
    }

    // Recovery for an existing attempt uses this function.
    fun queryStatus(ref: String): CardResult {
        require(ref.isNotBlank())

        return when (terminal.queryStatus(ref)) {
            "APPROVED" -> CardResult.Approved(authCode = null)
            "DECLINED" -> CardResult.Declined(reason = null)
            else -> CardResult.Unknown
        }
    }
}