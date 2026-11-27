package machine.code.offliecafepos.presentation.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import machine.code.offliecafepos.core.time.businessDateAt
import machine.code.offliecafepos.presentation.CatalogUiState
import machine.code.offliecafepos.presentation.CatalogVM
import machine.code.offliecafepos.presentation.CheckoutRecoveryVM

@Composable
fun CafePosHomeScreen(
    catalogVM: CatalogVM = hiltViewModel(), recoveryVM: CheckoutRecoveryVM = hiltViewModel()
) {
    val state by catalogVM.state.collectAsStateWithLifecycle()

    when (val current = state) {
        CatalogUiState.Loading -> CircularProgressIndicator()

        CatalogUiState.Failed -> Column {
            Text("Could not load products.")
            TextButton(onClick = catalogVM::load) {
                Text("Retry")
            }
        }

        is CatalogUiState.Ready -> CafePosAppScreen()
    }
}