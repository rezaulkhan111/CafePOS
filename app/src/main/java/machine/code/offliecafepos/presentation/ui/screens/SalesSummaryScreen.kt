package machine.code.offliecafepos.presentation.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.math.BigDecimal
import machine.code.offliecafepos.presentation.SalesSummaryUiState
import machine.code.offliecafepos.presentation.SalesSummaryVM

@Composable
fun SalesSummaryScreen(
    onBack: () -> Unit, viewModel: SalesSummaryVM = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    SalesSummaryContent(
        state = state,
        onPreviousDay = viewModel::previousDay,
        onNextDay = viewModel::nextDay,
        onRetryOrder = viewModel::retryOrder,
        onBack = onBack
    )
}

@Composable
fun SalesSummaryContent(
    state: SalesSummaryUiState,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onRetryOrder: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) { Text("Back") }
        Text("Sales summary", style = MaterialTheme.typography.headlineSmall)
        Text("${state.date} · Asia/Dhaka")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onPreviousDay) { Text("Previous day") }
            TextButton(onClick = onNextDay) { Text("Next day") }
        }

        HorizontalDivider()

        val totals = state.totals
        if (totals == null) {
            Text(state.summaryError ?: "Loading sales…")
        } else {
            SummaryRow("Total payable", formatBdt(totals.payablePoisha))
            SummaryRow("Orders", totals.orderCount.toString())
            SummaryRow("Cash", formatBdt(totals.cashPoisha))
            SummaryRow("Card", formatBdt(totals.cardPoisha))
            SummaryRow("Not yet synced", totals.unsyncedCount.toString())
            SummaryRow(
                "Top item",
                totals.topItemName?.let { "$it · ${totals.topItemUnits} units" } ?: "No items sold")
        }

        state.uploadsError?.let { Text(it) }
        state.retryError?.let { Text(it) }

        FailedOrdersScreen(
            orders = state.failedUploads, retryingIds = state.retryingIds, onRetry = onRetryOrder
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Text(value)
    }
}

private fun formatBdt(poisha: Long): String = "৳${BigDecimal.valueOf(poisha, 2).toPlainString()}"