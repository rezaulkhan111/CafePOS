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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.devsstream.terminal.LegacyCardTerminal
import dagger.hilt.android.AndroidEntryPoint
import machine.code.offliecafepos.core.time.businessDateAt
import machine.code.offliecafepos.data.local.CafePosDatabase
import machine.code.offliecafepos.presentation.CatalogUiState
import machine.code.offliecafepos.presentation.CatalogVM
import machine.code.offliecafepos.feature.api.CatalogApi
import machine.code.offliecafepos.payment.CardTerminalGateway
import machine.code.offliecafepos.data.repository.CardPaymentRepository
import machine.code.offliecafepos.data.repository.CompletedOrderRepository
import machine.code.offliecafepos.presentation.CheckoutRecoveryVM
import machine.code.offliecafepos.presentation.ui.screens.CafePosHomeScreen
import machine.code.offliecafepos.presentation.ui.theme.OfflieCafePOSTheme
import java.time.Instant

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OfflieCafePOSTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.safeDrawingPadding()) {
                        CafePosHomeScreen()
                    }
                }
            }
        }
    }
}
