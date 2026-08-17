package com.example.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.*
import com.example.data.repository.LifeSigmaRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class HomeUiState(
    val user: UserEntity? = null,
    val activeProject: ProjectEntity? = null,
    val ctq: CTQEntity? = null,
    val activeExperiment: ExperimentEntity? = null,
    val todayCheckInCompleted: Boolean = false,
    val latestInsight: InsightEntity? = null,
    val recentObservationsCount: Int = 0,
    val isBlackBeltOpen: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val repository: LifeSigmaRepository
) : ViewModel() {

    private val _isBlackBeltOpen = MutableStateFlow(false)

    val uiState: StateFlow<HomeUiState> = combine(
        repository.userFlow,
        repository.activeProjectsFlow,
        repository.allObservationsFlow,
        repository.latestInsightFlow,
        _isBlackBeltOpen
    ) { user, activeProjects, observations, latestInsight, isBBOpen ->
        val activeProj = activeProjects.firstOrNull()
        val recentCount = observations.size

        HomeUiState(
            user = user,
            activeProject = activeProj,
            recentObservationsCount = recentCount,
            latestInsight = latestInsight,
            isBlackBeltOpen = isBBOpen
        )
    }.flatMapLatest { baseState ->
        val projId = baseState.activeProject?.id
        if (projId != null) {
            combine(
                repository.getCTQForProject(projId),
                repository.getActiveExperimentFlow(projId)
            ) { ctq, exp ->
                baseState.copy(ctq = ctq, activeExperiment = exp)
            }
        } else {
            flowOf(baseState)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = HomeUiState()
    )

    fun getProjectCTQ(projectId: Long): Flow<CTQEntity?> = repository.getCTQForProject(projectId)
    fun getProjectActiveExperiment(projectId: Long): Flow<ExperimentEntity?> = repository.getActiveExperimentFlow(projectId)

    fun openBlackBelt() {
        _isBlackBeltOpen.value = true
    }

    fun closeBlackBelt() {
        _isBlackBeltOpen.value = false
    }

    fun quickLogCheckIn(energy: Double, sleep: Double, exercise: Boolean, focus: Double) {
        viewModelScope.launch {
            repository.logDailyCheckIn(energy, sleep, exercise, focus)
        }
    }
}

class HomeViewModelFactory(private val repository: LifeSigmaRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return HomeViewModel(repository) as T
    }
}
