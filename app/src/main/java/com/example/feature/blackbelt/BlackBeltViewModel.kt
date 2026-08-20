package com.example.feature.blackbelt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ai.AIConfig
import com.example.core.ai.AIProviderState
import com.example.core.ai.AIResponse
import com.example.core.ai.CloudDiagnosticResult
import com.example.core.ai.MinimalProjectContext
import com.example.core.coaching.*
import com.example.data.local.entity.ProjectEntity
import com.example.data.repository.LifeSigmaRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

data class ChatMessage(
    val id: String,
    val sender: String, // "USER" or "BLACK_BELT"
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val aiResponse: AIResponse? = null,
    val candidateIntervention: InterventionRecommendation? = null,
    val interventionDecisionStatus: String? = null // "OFFERED", "ACCEPTED", "MODIFIED", "DECLINED"
)

data class BlackBeltUiState(
    val messages: List<ChatMessage> = emptyList(),
    val projects: List<ProjectEntity> = emptyList(),
    val selectedProjectId: Long? = null,
    val isLoading: Boolean = false,
    val providerState: AIProviderState = AIProviderState.UNCONFIGURED,
    val modelName: String = AIConfig.DEFAULT_MODEL_NAME,
    val isDiagnosing: Boolean = false,
    val diagnosticResult: CloudDiagnosticResult? = null,
    val showDiagnosticsDialog: Boolean = false
)

class BlackBeltViewModel(
    private val repository: LifeSigmaRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main
) : ViewModel() {

    private val _uiState = MutableStateFlow(BlackBeltUiState())
    val uiState: StateFlow<BlackBeltUiState> = _uiState.asStateFlow()

    init {
        val initialProviderState = repository.getAIProviderState()
        _uiState.value = _uiState.value.copy(providerState = initialProviderState)

        viewModelScope.launch(dispatcher) {
            repository.allProjectsFlow.collect { projects ->
                val currentSelected = _uiState.value.selectedProjectId ?: projects.firstOrNull()?.id
                _uiState.value = _uiState.value.copy(
                    projects = projects,
                    selectedProjectId = currentSelected
                )
            }
        }

        // Initial welcome message from Aashan
        val initialMsg = ChatMessage(
            id = "welcome",
            sender = "BLACK_BELT",
            text = com.example.ui.presentation.UiPresentation.Messages.AASHAN_GREETING
        )
        _uiState.value = _uiState.value.copy(messages = listOf(initialMsg))
    }

    fun selectProject(id: Long) {
        _uiState.value = _uiState.value.copy(selectedProjectId = id)
    }

    fun toggleDiagnosticsDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showDiagnosticsDialog = show)
    }

    fun runCloudDiagnostics() {
        _uiState.value = _uiState.value.copy(isDiagnosing = true)
        viewModelScope.launch(dispatcher) {
            val result = repository.runCloudDiagnostic()
            val updatedState = repository.getAIProviderState()
            _uiState.value = _uiState.value.copy(
                diagnosticResult = result,
                providerState = updatedState,
                isDiagnosing = false
            )
        }
    }

    fun sendMessage(query: String) {
        if (query.isBlank()) return
        val userMsg = ChatMessage(
            id = System.currentTimeMillis().toString(),
            sender = "USER",
            text = query
        )

        _uiState.value = _uiState.value.copy(
            messages = _uiState.value.messages + userMsg,
            isLoading = true
        )

        viewModelScope.launch(dispatcher) {
            val projectId = _uiState.value.selectedProjectId ?: 1L
            val aiResult = repository.generateDMAICGuidance(projectId, query)

            // Evaluate structured coaching pipeline
            val project = repository.getProject(projectId)
            val ctq = repository.getCTQ(projectId)
            val preferences = repository.coachingRepository.getPreferences()
            val activeCount = repository.coachingRepository.getActiveInterventionCount()
            val recentAdherence = repository.coachingRepository.getRecentAdherenceSummary()

            val minimalContext = project?.let { p ->
                MinimalProjectContext(
                    projectId = p.id,
                    projectTitle = p.title,
                    domain = "Continuous Improvement",
                    phase = p.phase.name,
                    ctqRequirement = ctq?.requirement ?: "",
                    ctqTarget = ctq?.targetValue ?: 0.0,
                    baselineMean = ctq?.baselineValue,
                    currentMean = ctq?.currentValue,
                    observationCount = 0
                )
            }

            val coachingContext = CoachingContext(
                userQuery = query,
                projectContext = minimalContext,
                recentAdherenceSummary = recentAdherence,
                activeInterventionCount = activeCount,
                coachingStylePreference = preferences.coachingStyle,
                relevantMetricName = ctq?.name
            )

            val coachingResponse = CoachingPipeline.evaluateAndFormulate(
                context = coachingContext,
                preference = preferences,
                activeInterventionCount = activeCount,
                recentAdherence = recentAdherence
            )

            val candidate = if (coachingResponse.isApproved && coachingResponse.responseType == CoachingResponseType.INTERVENTION) {
                coachingResponse.recommendation
            } else null

            val aiMsg = ChatMessage(
                id = (System.currentTimeMillis() + 1).toString(),
                sender = "BLACK_BELT",
                text = aiResult.content,
                aiResponse = aiResult,
                candidateIntervention = candidate,
                interventionDecisionStatus = if (candidate != null) "OFFERED" else null
            )

            val updatedProviderState = repository.getAIProviderState()
            _uiState.value = _uiState.value.copy(
                messages = _uiState.value.messages + aiMsg,
                isLoading = false,
                providerState = updatedProviderState
            )
        }
    }

    fun acceptIntervention(messageId: String, recommendation: InterventionRecommendation) {
        viewModelScope.launch(dispatcher) {
            val projectId = _uiState.value.selectedProjectId ?: 1L
            CoachingPipeline.handleUserDecision(
                recommendation = recommendation,
                decision = UserInterventionDecision.ACCEPT,
                projectId = projectId,
                repository = repository.coachingRepository
            )
            updateMessageInterventionStatus(messageId, "ACCEPTED")
        }
    }

    fun modifyIntervention(messageId: String, modifiedRecommendation: InterventionRecommendation) {
        viewModelScope.launch(dispatcher) {
            val projectId = _uiState.value.selectedProjectId ?: 1L
            CoachingPipeline.handleUserDecision(
                recommendation = modifiedRecommendation,
                decision = UserInterventionDecision.MODIFY,
                projectId = projectId,
                repository = repository.coachingRepository
            )
            updateMessageInterventionStatus(messageId, "MODIFIED")
        }
    }

    fun declineIntervention(messageId: String, recommendation: InterventionRecommendation) {
        viewModelScope.launch(dispatcher) {
            val projectId = _uiState.value.selectedProjectId ?: 1L
            CoachingPipeline.handleUserDecision(
                recommendation = recommendation,
                decision = UserInterventionDecision.DECLINE,
                projectId = projectId,
                repository = repository.coachingRepository
            )
            updateMessageInterventionStatus(messageId, "DECLINED")
        }
    }

    private fun updateMessageInterventionStatus(messageId: String, status: String) {
        _uiState.value = _uiState.value.copy(
            messages = _uiState.value.messages.map { msg ->
                if (msg.id == messageId) {
                    msg.copy(interventionDecisionStatus = status)
                } else {
                    msg
                }
            }
        )
    }
}
