package machine.code.offliecafepos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.devsstream.terminal.LegacyCardTerminal
import machine.code.offliecafepos.core.businessDateAt
import machine.code.offliecafepos.data.CafePosDatabase
import machine.code.offliecafepos.feature.CafePosAppView
import machine.code.offliecafepos.feature.CatalogUiState
import machine.code.offliecafepos.feature.CatalogVM
import machine.code.offliecafepos.feature.api.CatalogApi
import machine.code.offliecafepos.payment.CardTerminalGateway
import machine.code.offliecafepos.repository.CardPaymentRepository
import machine.code.offliecafepos.repository.CompletedOrderRepository
import machine.code.offliecafepos.ui.theme.OfflieCafePOSTheme
import java.time.Instant

class MainActivity : ComponentActivity() {

    val app by lazy { application as CafePosApplication }

    val catalogApi by lazy { app.fakeServerApi }

    val completedOrderRepository by lazy {
        CompletedOrderRepository(database)
    }

    val cardPaymentRepository by lazy {
        CardPaymentRepository(database, cardTerminalGateway)
    }

    val serverNow: () -> Instant? = {
        app.serverClock.now()
    }

    val database: CafePosDatabase by lazy {
        app.database
    }

    companion object {
        val cardTerminalGateway by lazy {
            CardTerminalGateway(LegacyCardTerminal())
        }

        // Deterministic test fixture for TC-06: 20 November 2026, 15:30 in Asia/Dhaka
        val TC06_FIXED_TIMESTAMP: Instant = Instant.parse("2026-11-20T09:30:00Z")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OfflieCafePOSTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.safeDrawingPadding()) {
                        CafePosHomeView(
                            database = database,
                            catalogApi = catalogApi,
                            serverNow = serverNow,
                            completedOrders = completedOrderRepository,
                            cardPayments = cardPaymentRepository
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun CafePosHomeView(
    database: CafePosDatabase,
    catalogApi: CatalogApi,
    serverNow: () -> Instant?,
    completedOrders: CompletedOrderRepository,
    cardPayments: CardPaymentRepository
) {
    val catalogViewModel: CatalogVM = viewModel(
        factory = viewModelFactory {
            initializer { CatalogVM(catalogApi, serverNow) }
        })

    val state by catalogViewModel.state.collectAsStateWithLifecycle()

    when (val current = state) {
        CatalogUiState.Loading -> CircularProgressIndicator()

        CatalogUiState.Failed -> Column {
            Text("Could not load products.")
            TextButton(onClick = catalogViewModel::load) {
                Text("Retry")
            }
        }

        is CatalogUiState.Ready -> CafePosAppView(
            products = current.products,
            customization = current.customization,
            draft = current.draft,
            businessDate = serverNow()?.let(::businessDateAt),
            actions = catalogViewModel,
            database = database,
            completedOrders = completedOrders,
            cardPayments = cardPayments
        )
    }
}
