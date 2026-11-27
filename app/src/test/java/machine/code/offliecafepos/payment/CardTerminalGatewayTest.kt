package machine.code.offliecafepos.payment

import com.devsstream.terminal.LegacyCardTerminal
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardTerminalGatewayTest {

    @Test
    fun declines1013AsInsufficientFunds() = runBlocking {
        val terminal = LegacyCardTerminal()
        val gateway = CardTerminalGateway(terminal)
        val ref = "declined-1013"

        val result = gateway.charge(101_300L, ref)

        assertEquals(CardResult.Declined("INSUFFICIENT_FUNDS"), result)
        assertEquals("DECLINED", terminal.queryStatus(ref))
        assertEquals(1, terminal.attempts(ref))
    }

    @Test
    fun approves1055WithoutChargingAgain() = runBlocking {
        val terminal = LegacyCardTerminal()
        val gateway = CardTerminalGateway(terminal)
        val ref = "double-callback-1055"

        val result = gateway.charge(105_500L, ref)

        assertTrue(result is CardResult.Approved)
        assertEquals("APPROVED", terminal.queryStatus(ref))
        assertEquals(1, terminal.attempts(ref))
    }

    @Test
    fun recovers1077ApprovalWhenCallbackNeverArrives() = runBlocking {
        val terminal = LegacyCardTerminal()
        val gateway = CardTerminalGateway(terminal)
        val ref = "missing-callback-1077"

        val result = gateway.charge(107_700L, ref)

        assertTrue(result is CardResult.Approved)
        assertEquals("APPROVED", terminal.queryStatus(ref))
        assertEquals(1, terminal.attempts(ref))
    }

//    @Test
//    fun approvesAfterMissingCallbackWithoutChargingAgain() {
//        runBlocking {
//            val terminal = LegacyCardTerminal()
//            val gateway = CardTerminalGateway(terminal)
//            val ref = "test-missing-callback"
//
//            val result = gateway.charge(
//                amountPoisha = 107_700L, ref = ref
//            )
//
//            assertTrue(result is CardResult.Approved)
//            assertEquals("APPROVED", terminal.queryStatus(ref))
//            assertEquals(1, terminal.attempts(ref))
//        }
//    }
}