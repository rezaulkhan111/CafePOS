package machine.code.offliecafepos.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import machine.code.offliecafepos.core.time.ServerClock
import machine.code.offliecafepos.core.time.businessDateAt
import machine.code.offliecafepos.data.repository.FailedUpload
import machine.code.offliecafepos.data.repository.SalesRepository
import machine.code.offliecafepos.data.repository.SalesTotals
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

data class SalesSummaryUiState(
    val date: LocalDate,
    val totals: SalesTotals? = null,
    val failedUploads: List<FailedUpload> = emptyList(),
    val retryingIds: Set<String> = emptySet(),
    val summaryError: String? = null,
    val uploadsError: String? = null,
    val retryError: String? = null
)

@HiltViewModel
class SalesSummaryVM @Inject constructor(
    private val repository: SalesRepository, serverClock: ServerClock
) : ViewModel() {
    private val initialDate: LocalDate =
        serverClock.now().let(::businessDateAt) ?: LocalDate.of(2026, 11, 20)

    private val _state = MutableStateFlow(SalesSummaryUiState(date = initialDate))
    val state = _state.asStateFlow()

    private var dayJob: Job? = null

    init {
        loadDay(initialDate)

        viewModelScope.launch {
            try {
                repository.observeFailedUploads().collect { uploads ->
                    _state.update { it.copy(failedUploads = uploads) }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.update { it.copy(uploadsError = "Could not load failed uploads.") }
            }
        }
    }

    fun previousDay() = loadDay(_state.value.date.minusDays(1))

    fun nextDay() = loadDay(_state.value.date.plusDays(1))

    fun retryOrder(clientOrderId: String) {
        if (clientOrderId in _state.value.retryingIds) return

        _state.update {
            it.copy(retryingIds = it.retryingIds + clientOrderId, retryError = null)
        }

        viewModelScope.launch {
            try {
                repository.retryOrder(clientOrderId)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.update { it.copy(retryError = "Could not retry the upload.") }
            } finally {
                _state.update { it.copy(retryingIds = it.retryingIds - clientOrderId) }
            }
        }
    }

    private fun loadDay(date: LocalDate) {
        dayJob?.cancel()
        _state.update { it.copy(date = date, totals = null, summaryError = null) }

        dayJob = viewModelScope.launch {
            val dateKey = date.format(DateTimeFormatter.BASIC_ISO_DATE)

            try {
                repository.observeDay(dateKey).collect { totals ->
                    _state.update { it.copy(totals = totals) }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.update { it.copy(summaryError = "Could not load sales.") }
            }
        }
    }
}