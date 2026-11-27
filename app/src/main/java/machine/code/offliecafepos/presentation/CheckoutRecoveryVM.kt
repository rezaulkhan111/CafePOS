package machine.code.offliecafepos.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import machine.code.offliecafepos.data.repository.CheckoutRecoveryRepository
import machine.code.offliecafepos.data.repository.SavedCheckout
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

sealed interface CheckoutRecoveryState {
    data object Loading : CheckoutRecoveryState
    data object Ready : CheckoutRecoveryState
    data object Failed : CheckoutRecoveryState
    data class Resume(val checkout: SavedCheckout) : CheckoutRecoveryState
}

@HiltViewModel
class CheckoutRecoveryVM @Inject constructor(
    private val repository: CheckoutRecoveryRepository
) : ViewModel() {

    private val _state = MutableStateFlow<CheckoutRecoveryState>(
        CheckoutRecoveryState.Loading
    )
    val state = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        reload()
    }

    fun reload() {
        loadJob?.cancel()
        _state.value = CheckoutRecoveryState.Loading

        loadJob = viewModelScope.launch {
            try {
                val savedCheckout = repository.findSavedCheckout()
                _state.value = if (savedCheckout == null) {
                    CheckoutRecoveryState.Ready
                } else {
                    CheckoutRecoveryState.Resume(savedCheckout)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.value = CheckoutRecoveryState.Failed
            }
        }
    }
}