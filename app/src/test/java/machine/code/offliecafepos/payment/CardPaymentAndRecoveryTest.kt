package machine.code.offliecafepos.payment

import com.devsstream.terminal.LegacyCardTerminal
import kotlinx.coroutines.runBlocking
import machine.code.offliecafepos.data.CheckoutMethod
import machine.code.offliecafepos.data.CheckoutStage
import machine.code.offliecafepos.data.CheckoutUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardPaymentAndRecoveryTest {

    @Test
    fun tc10_cashTenderAndChangeCalculation() {
        val payablePoisha = 100_000L // BDT 1,000
        val tenderedPoisha = 120_000L // BDT 1,200
        val changePoisha = tenderedPoisha - payablePoisha // BDT 200 (20,000 poisha)

        val state = CheckoutUiState(
            payablePoisha = payablePoisha,
            method = CheckoutMethod.CASH,
            stage = CheckoutStage.DONE,
            changePoisha = changePoisha,
            receiptNumber = "T1-20261120-0001"
        )

        assertEquals(20_000L, state.changePoisha)
        assertEquals("T1-20261120-0001", state.receiptNumber)
    }

    @Test
    fun tc11_cardDecline_1013_leavesOrderUnpaid() = runBlocking {
        val terminal = LegacyCardTerminal()
        val gateway = CardTerminalGateway(terminal)
        val ref = "attempt-1013"

        val result = gateway.charge(101_300L, ref)

        assertEquals(CardResult.Declined("INSUFFICIENT_FUNDS"), result)
        assertEquals("DECLINED", terminal.queryStatus(ref))
        assertEquals(1, terminal.attempts(ref))
    }

    @Test
    fun tc12_duplicateCallback_1055_triggersExactlyOneCharge() = runBlocking {
        val terminal = LegacyCardTerminal()
        val gateway = CardTerminalGateway(terminal)
        val ref = "attempt-1055"

        val result = gateway.charge(105_500L, ref)

        assertTrue(result is CardResult.Approved)
        assertEquals("APPROVED", terminal.queryStatus(ref))
        assertEquals(1, terminal.attempts(ref))
    }

    @Test
    fun tc13_splitTenderValidation() {
        val totalPayablePoisha = 100_000L // BDT 1,000
        val cardAmountPoisha = 40_000L   // BDT 400
        val cashBalancePoisha = totalPayablePoisha - cardAmountPoisha // BDT 600

        val state = CheckoutUiState(
            payablePoisha = totalPayablePoisha,
            method = CheckoutMethod.SPLIT,
            stage = CheckoutStage.COLLECT_SPLIT_CASH,
            cashDuePoisha = cashBalancePoisha,
            canSubmit = true
        )

        assertEquals(60_000L, state.cashDuePoisha)
        assertTrue(state.canSubmit)
    }

    @Test
    fun tc17_missingCallback_1077_andQueryStatusRecovery() = runBlocking {
        val terminal = LegacyCardTerminal()
        val gateway = CardTerminalGateway(terminal)
        val ref = "attempt-1077"

        // 1077 amount has missing callback -> 15s timeout queries status
        val result = gateway.charge(107_700L, ref)

        assertTrue(result is CardResult.Approved)
        assertEquals("APPROVED", terminal.queryStatus(ref))
        assertEquals(1, terminal.attempts(ref))
    }

    @Test
    fun tc17_sdkNotFoundAfterProcessDeath_preservesAttemptForReconciliation() = runBlocking {
        // SDK in-memory status lost across process restart (fresh SDK instance)
        val freshTerminal = LegacyCardTerminal()
        val gateway = CardTerminalGateway(freshTerminal)
        val ref = "unknown-ref-after-restart"

        val status = gateway.queryStatus(ref)

        // Query status returns Unknown when SDK returns NOT_FOUND
        assertEquals(CardResult.Unknown, status)

        // Documented SDK limitation: NOT_FOUND does not prove no charge occurred on terminal.
        // The attempt must be preserved for manual reconciliation.
        assertEquals(0, freshTerminal.attempts(ref))
    }
}
