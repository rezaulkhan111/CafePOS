package machine.code.offliecafepos.feature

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import machine.code.offliecafepos.data.local.order.DailySalesSummary
import machine.code.offliecafepos.data.local.order.SalesSummaryDao
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import androidx.compose.runtime.key
import machine.code.offliecafepos.data.local.order.OrderSyncDao

@Composable
fun SalesSummaryView(
    dao: SalesSummaryDao,
    initialBusinessDate: LocalDate,
    onBack: () -> Unit,
    syncDao: OrderSyncDao,
    onRetryOrder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedDateText by rememberSaveable(initialBusinessDate.toString()) {
        mutableStateOf(initialBusinessDate.toString())
    }

    val selectedDate = LocalDate.parse(selectedDateText)
    val dateKey = selectedDate.format(DateTimeFormatter.BASIC_ISO_DATE)
    val summaryFlow = remember(dao, dateKey) { dao.observeDay(dateKey) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("Back")
        }

        Text(
            text = "Sales summary", style = MaterialTheme.typography.headlineSmall
        )
        Text("$selectedDate · Asia/Dhaka")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = {
                selectedDateText = selectedDate.minusDays(1).toString()
            }) {
                Text("Previous day")
            }

            TextButton(onClick = {
                selectedDateText = selectedDate.plusDays(1).toString()
            }) {
                Text("Next day")
            }
        }

        HorizontalDivider()

        key(dao, dateKey) {
            val summary by summaryFlow.collectAsStateWithLifecycle(
                initialValue = null
            )

            val result = summary
            if (result == null) {
                Text("Loading sales…")
            } else {
                SummaryRows(result)
            }
        }

        FailedOrdersView(
            dao = syncDao, onRetry = onRetryOrder
        )
    }
}

@Composable
private fun SummaryRows(summary: DailySalesSummary) {
    SummaryRow("Total payable", formatBdt(summary.totalPayablePoisha))
    SummaryRow("Orders", summary.orderCount.toString())
    SummaryRow("Cash", formatBdt(summary.cashPoisha))
    SummaryRow("Card", formatBdt(summary.cardPoisha))
    SummaryRow("Not yet synced", summary.unsyncedCount.toString())

    val topItem = summary.topItemName?.let { name ->
        "$name · ${summary.topItemUnits} units"
    }

    SummaryRow("Top item", topItem ?: "No items sold")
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