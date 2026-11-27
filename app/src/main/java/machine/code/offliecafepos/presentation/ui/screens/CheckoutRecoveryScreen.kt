package machine.code.offliecafepos.presentation.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import machine.code.offliecafepos.presentation.CheckoutRecoveryState
import machine.code.offliecafepos.presentation.CheckoutRecoveryVM

@Composable
fun CheckoutRecoveryScreen(
    onStartNewOrder: () -> Unit, content: @Composable () -> Unit
) {
    val viewModel: CheckoutRecoveryVM = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    when (val current = state) {
        CheckoutRecoveryState.Loading -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
                Text("Checking for a saved checkout…")
            }
        }

        CheckoutRecoveryState.Failed -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Could not load saved checkout.")
                Button(onClick = viewModel::reload) {
                    Text("Retry")
                }
            }
        }

        CheckoutRecoveryState.Ready -> content()

        is CheckoutRecoveryState.Resume -> {
            CheckoutScreen(
                frozenOrder = current.checkout.order,
                frozenOrderLines = current.checkout.lines,
                onReturnToDraftOrder = viewModel::reload,
                onStartNewOrder = {
                    onStartNewOrder()
                    viewModel.reload()
                })
        }
    }
}