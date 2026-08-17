package com.example.feature.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.analytics.CapabilityValidity
import com.example.core.analytics.ChartReliability
import com.example.core.analytics.ParetoItem
import com.example.core.analytics.SPCFinding
import com.example.core.analytics.StatisticsEngine
import com.example.data.local.entity.InsightEntity
import com.example.data.local.entity.ObservationEntity
import com.example.data.local.entity.ProjectEntity
import com.example.data.repository.LifeSigmaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class SPCDataPoint(
    val index: Int,
    val value: Double,
    val timestamp: Long,
    val isOutOfControl: Boolean
)

data class InsightsUiState(
    val projects: List<ProjectEntity> = emptyList(),
    val selectedProjectId: Long? = null,
    val observations: List<ObservationEntity> = emptyList(),
    val spcPoints: List<SPCDataPoint> = emptyList(),
    val mean: Double = 0.0,
    val ucl: Double = 0.0,
    val lcl: Double = 0.0,
    val standardDeviation: Double = 0.0,
    val cpk: Double = 0.0,
    val sigmaLevel: Double = 0.0,
    val capabilityValidity: CapabilityValidity = CapabilityValidity.VALID,
    val capabilityExplanation: String = "",
    val chartReliability: ChartReliability = ChartReliability.STABLE,
    val isProcessInControl: Boolean = true,
    val spcFindings: List<SPCFinding> = emptyList(),
    val paretoItems: List<ParetoItem> = emptyList(),
    val insights: List<InsightEntity> = emptyList(),
    val isAnalyzing: Boolean = false
)

class InsightsViewModel(
    private val repository: LifeSigmaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(InsightsUiState())
    val uiState: StateFlow<InsightsUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            combine(
                repository.allProjectsFlow,
                repository.allObservationsFlow,
                repository.allInsightsFlow
            ) { projects: List<ProjectEntity>, observations: List<ObservationEntity>, insights: List<InsightEntity> ->
                val selectedProjId = _uiState.value.selectedProjectId ?: projects.firstOrNull()?.id

                // Filter energy observations or metric #1
                val energyObs = observations.filter { it.metricId == 1L }.sortedBy { it.timestamp }
                val timeValues = energyObs.map { it.timestamp to it.numericValue }

                // Run formal I-MR Control Chart Calculation via StatisticsEngine
                val imrResult = StatisticsEngine.calculateIMRChart(timeValues)

                // Convert points for UI chart canvas
                val spcPoints = imrResult.points.map { pt ->
                    SPCDataPoint(
                        index = pt.index,
                        value = pt.value,
                        timestamp = pt.timestamp,
                        isOutOfControl = pt.isOutOfControlX || pt.ruleViolations.isNotEmpty()
                    )
                }

                // Process Capability with explicit USL (9.5) and LSL (6.0)
                val usl = 9.5
                val lsl = 6.0
                val capabilityResult = StatisticsEngine.calculateProcessCapability(
                    imrResult = imrResult,
                    usl = usl,
                    lsl = lsl
                )

                // Pareto Analysis of Friction Drivers
                val paretoRaw = mapOf(
                    "Late Screen Exposure past 10:15 PM" to 14,
                    "Inconsistent Bedtime Variance (> 45m)" to 9,
                    "High Glycemic Late Dinner" to 5,
                    "Caffeine Ingestion past 2:00 PM" to 3,
                    "Overtraining / Lack of Active Recovery" to 2
                )
                val paretoItems = StatisticsEngine.calculatePareto(paretoRaw)

                InsightsUiState(
                    projects = projects,
                    selectedProjectId = selectedProjId,
                    observations = observations,
                    spcPoints = spcPoints,
                    mean = imrResult.meanX,
                    ucl = imrResult.uclX,
                    lcl = imrResult.lclX,
                    standardDeviation = imrResult.estimatedSigma,
                    cpk = capabilityResult.cpk ?: 0.0,
                    sigmaLevel = capabilityResult.sigmaLevel ?: 0.0,
                    capabilityValidity = capabilityResult.validity,
                    capabilityExplanation = capabilityResult.explanation,
                    chartReliability = imrResult.reliability,
                    isProcessInControl = imrResult.isProcessInControl,
                    spcFindings = imrResult.findings,
                    paretoItems = paretoItems,
                    insights = insights
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun selectProject(projectId: Long) {
        _uiState.value = _uiState.value.copy(selectedProjectId = projectId)
    }

    fun triggerAIStatisticalAnalysis() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isAnalyzing = true)
            val currentProj = _uiState.value.projects.firstOrNull { it.id == _uiState.value.selectedProjectId }
            if (currentProj != null) {
                repository.generateDMAICGuidance(
                    projectId = currentProj.id,
                    userQuery = "Generate comprehensive SPC variance analysis, identify special vs common cause variation, and output Pareto root causes."
                )
            }
            _uiState.value = _uiState.value.copy(isAnalyzing = false)
        }
    }
}
