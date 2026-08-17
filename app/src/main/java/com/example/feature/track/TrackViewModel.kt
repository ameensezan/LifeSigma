package com.example.feature.track

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.ObservationEntity
import com.example.data.repository.LifeSigmaRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class TrackUiState(
    val observations: List<ObservationEntity> = emptyList(),
    val isLoggingSuccess: Boolean = false,
    val lastLogTimestamp: Long? = null
)

class TrackViewModel(
    private val repository: LifeSigmaRepository
) : ViewModel() {

    private val _isLoggingSuccess = MutableStateFlow(false)

    val uiState: StateFlow<TrackUiState> = combine(
        repository.allObservationsFlow,
        _isLoggingSuccess
    ) { observations, isSuccess ->
        TrackUiState(
            observations = observations,
            isLoggingSuccess = isSuccess,
            lastLogTimestamp = observations.firstOrNull()?.timestamp
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TrackUiState()
    )

    fun submitDailyCheckIn(
        energy: Double,
        sleepHours: Double,
        exerciseDone: Boolean,
        focusRating: Double,
        notes: String?
    ) {
        viewModelScope.launch {
            repository.logDailyCheckIn(energy, sleepHours, exerciseDone, focusRating, notes)
            _isLoggingSuccess.value = true
        }
    }

    fun resetSuccess() {
        _isLoggingSuccess.value = false
    }
}

class TrackViewModelFactory(private val repository: LifeSigmaRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return TrackViewModel(repository) as T
    }
}
