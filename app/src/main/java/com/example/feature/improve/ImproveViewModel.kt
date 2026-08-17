package com.example.feature.improve

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.dmaic.DMAICPhase
import com.example.core.dmaic.PhaseTransitionResult
import com.example.data.local.entity.*
import com.example.data.repository.LifeSigmaRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ImproveUiState(
    val projects: List<ProjectEntity> = emptyList(),
    val queuedProblems: List<ProblemEntity> = emptyList(),
    val domains: List<DomainEntity> = emptyList(),
    val selectedProject: ProjectEntity? = null,
    val transitionMessage: String? = null,
    val transitionBlockers: List<String> = emptyList()
)

class ImproveViewModel(
    private val repository: LifeSigmaRepository
) : ViewModel() {

    val uiState: StateFlow<ImproveUiState> = combine(
        repository.allProjectsFlow,
        repository.queuedProblemsFlow,
        repository.domainsFlow
    ) { projects, problems, domains ->
        ImproveUiState(
            projects = projects,
            queuedProblems = problems,
            domains = domains,
            selectedProject = projects.firstOrNull()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ImproveUiState()
    )

    fun getProjectCTQ(projectId: Long): Flow<CTQEntity?> = repository.getCTQForProject(projectId)
    fun getProjectDrivers(projectId: Long): Flow<List<DriverEntity>> = repository.getDriversForProject(projectId)
    fun getProjectExperiments(projectId: Long): Flow<List<ExperimentEntity>> = repository.getExperimentsForProject(projectId)
    fun getProjectFMEA(projectId: Long): Flow<List<FMEAItemEntity>> = repository.getFMEAForProject(projectId)
    fun getProjectControlPlans(projectId: Long): Flow<List<ControlPlanEntity>> = repository.getControlPlansForProject(projectId)

    fun advancePhase(projectId: Long, targetPhase: DMAICPhase, onResult: (PhaseTransitionResult) -> Unit) {
        viewModelScope.launch {
            val result = repository.transitionProjectPhase(projectId, targetPhase)
            onResult(result)
        }
    }

    fun addProblem(title: String, description: String, domainId: Long, impact: Int, frequency: Int, urgency: Int) {
        viewModelScope.launch {
            repository.addProblem(title, description, domainId, impact, frequency, urgency)
        }
    }

    fun promoteProblem(problem: ProblemEntity, target: Double, unit: String) {
        viewModelScope.launch {
            repository.promoteProblemToProject(problem, target, unit)
        }
    }

    fun addDriver(projectId: Long, category: String, description: String, isRootCause: Boolean) {
        viewModelScope.launch {
            repository.addDriver(
                DriverEntity(
                    projectId = projectId,
                    category = category,
                    description = description,
                    isRootCause = isRootCause,
                    paretoCount = 1
                )
            )
        }
    }

    fun incrementDriver(id: Long) {
        viewModelScope.launch {
            repository.incrementDriverCount(id)
        }
    }

    fun addExperiment(experiment: ExperimentEntity) {
        viewModelScope.launch {
            repository.createExperiment(experiment)
        }
    }

    fun updateExperimentDecision(experiment: ExperimentEntity, decision: String, notes: String?) {
        viewModelScope.launch {
            repository.updateExperiment(experiment.copy(decision = decision, decisionNotes = notes))
        }
    }

    fun addFMEAItem(item: FMEAItemEntity) {
        viewModelScope.launch {
            repository.addFMEAItem(item)
        }
    }

    fun saveControlPlan(plan: ControlPlanEntity) {
        viewModelScope.launch {
            repository.setControlPlan(plan)
        }
    }
}

class ImproveViewModelFactory(private val repository: LifeSigmaRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return ImproveViewModel(repository) as T
    }
}
