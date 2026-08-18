package com.example.core.ai

object AIConfig {
    const val DEFAULT_MODEL_NAME: String = "gemini-3.6-flash"
}

enum class AIProviderState(val label: String, val description: String) {
    UNCONFIGURED("UNCONFIGURED", "Firebase is not configured: google-services.json is missing."),
    INITIALIZING("INITIALIZING", "Firebase is currently initializing."),
    CLOUD_READY("CLOUD_READY", "Firebase and Gemini Cloud Inference are operational."),
    CLOUD_ERROR("CLOUD_ERROR", "Firebase is configured but cloud service encountered an error."),
    MOCK_FALLBACK("MOCK_FALLBACK", "Operating in deterministic offline Black Belt mock mode.")
}

enum class CloudErrorCategory {
    NONE,
    FIREBASE_UNCONFIGURED,
    AUTHENTICATION_ERROR,
    APP_CHECK_ERROR,
    MODEL_NOT_FOUND,
    PERMISSION_ERROR,
    NETWORK_ERROR,
    TIMEOUT,
    RATE_LIMIT,
    INVALID_RESPONSE,
    UNKNOWN_ERROR
}

data class CloudDiagnosticResult(
    val provider: String,
    val model: String = AIConfig.DEFAULT_MODEL_NAME,
    val success: Boolean,
    val latencyMs: Long,
    val errorCategory: CloudErrorCategory,
    val errorMessage: String?,
    val timestamp: Long = System.currentTimeMillis(),
    val structuredSample: StructuredAIAnalysis? = null
)

enum class EvidenceClassification(val label: String, val description: String) {
    FACT("FACT", "Directly measured or logged observation in your dataset."),
    INFERENCE("INFERENCE", "Reasonable mathematical or contextual interpretation."),
    HYPOTHESIS("HYPOTHESIS", "Plausible assumption or mechanism that requires an experiment to validate."),
    RECOMMENDATION("RECOMMENDATION", "Actionable, bounded step suggested for your next continuous improvement sprint.")
}

data class EvidenceItem(
    val classification: EvidenceClassification,
    val text: String,
    val sourceMetricOrContext: String? = null
)

data class StructuredAIAnalysis(
    val status: String = "complete",
    val facts: List<String> = emptyList(),
    val inferences: List<String> = emptyList(),
    val hypotheses: List<String> = emptyList(),
    val recommendations: List<String> = emptyList(),
    val confidence: Double = 0.85,
    val missingInformation: List<String> = emptyList(),
    val nextAction: String = ""
)

data class AIRequest(
    val userPrompt: String,
    val projectContext: MinimalProjectContext,
    val phase: String,
    val maxTokens: Int = 1000
)

data class AIResponse(
    val content: String,
    val evidenceItems: List<EvidenceItem>,
    val structuredAnalysis: StructuredAIAnalysis?,
    val disclaimer: String = "Statistical observations indicate associations, not definitive causal proof. Never substitute for medical or professional judgment.",
    val provider: String = "mock",
    val model: String = AIConfig.DEFAULT_MODEL_NAME,
    val fallbackUsed: Boolean = false,
    val fallbackReason: String? = null
)

data class MinimalProjectContext(
    val projectId: Long,
    val projectTitle: String,
    val domain: String,
    val phase: String,
    val ctqRequirement: String,
    val ctqTarget: Double,
    val baselineMean: Double?,
    val currentMean: Double?,
    val observationCount: Int,
    val activeExperimentHypothesis: String? = null,
    val activeExperimentDecision: String? = null,
    val recentMetricAverages: Map<String, Double> = emptyMap(),
    val topRootCauses: List<String> = emptyList(),
    val controlLimits: String? = null
)

data class CTQRequest(
    val domain: String,
    val problemStatement: String,
    val desiredOutcome: String
)

data class CTQRecommendation(
    val ctqName: String,
    val operationalDefinition: String,
    val unitOfMeasure: String,
    val suggestedTarget: Double,
    val upperSpecLimit: Double?,
    val lowerSpecLimit: Double?,
    val rationale: String
)

data class ProjectAnalysisRequest(
    val context: MinimalProjectContext,
    val observationsSummary: String
)

data class ProjectAnalysis(
    val summary: String,
    val evidence: List<EvidenceItem>,
    val dmaicReadinessScore: Double,
    val phaseGateChecklist: List<Pair<String, Boolean>>,
    val suggestedNextStep: String
)

data class RCARequest(
    val projectTitle: String,
    val problemStatement: String,
    val observedSymptoms: List<String>
)

data class RCAResult(
    val primaryHypotheses: List<String>,
    val fiveWhysDraft: List<String>,
    val fishboneCategories: Map<String, List<String>>,
    val suggestedVerificationTest: String
)

data class ExperimentRequest(
    val projectTitle: String,
    val rootCauseToTarget: String,
    val primaryMetric: String,
    val baselineValue: Double
)

data class ExperimentDesign(
    val hypothesis: String,
    val intervention: String,
    val recommendedDurationDays: Int,
    val successCriterion: String,
    val guardrails: List<String>,
    val evaluationMethod: String
)

data class WeeklyReviewRequest(
    val projects: List<MinimalProjectContext>,
    val completedCheckInsCount: Int,
    val totalExpectedCheckIns: Int
)

data class WeeklyReview(
    val executiveSummary: String,
    val processStabilityScore: Double,
    val highlightedWins: List<String>,
    val outOfControlAlerts: List<String>,
    val actionItemsForNextWeek: List<String>
)

enum class BlackBeltIntent(val label: String, val description: String) {
    DEFINE_CTQ("DEFINE_CTQ", "Establish operational definitions, spec limits, and measurable CTQ targets."),
    MEASURE("MEASURE", "Evaluate baseline sampling completeness, measurement cadence, and data missingness."),
    ANALYZE("ANALYZE", "Interpret process capability, Pareto friction distributions, and correlations."),
    ROOT_CAUSE("ROOT_CAUSE", "Conduct 5-Whys and Ishikawa category root-cause analysis."),
    FMEA("FMEA", "Evaluate potential process failure modes, severity, occurrence, and detection mitigations."),
    DESIGN_EXPERIMENT("DESIGN_EXPERIMENT", "Formulate bounded hypothesis, intervention, guardrails, and decision rules."),
    EVALUATE_EXPERIMENT("EVALUATE_EXPERIMENT", "Interpret experimental results against deterministic baseline statistics."),
    CONTROL("CONTROL", "Formulate warning/control limits and standardized reaction plans for threshold breaches."),
    WEEKLY_REVIEW("WEEKLY_REVIEW", "Conduct holistic weekly continuous improvement synthesis and stability audit."),
    GENERAL_COACHING("GENERAL_COACHING", "General Six Sigma Master Black Belt advisory and problem-framing guidance.")
}

data class FMEARequest(
    val projectTitle: String,
    val processStep: String,
    val potentialFailure: String
)

data class FMEARecommendation(
    val processStep: String,
    val failureMode: String,
    val effect: String,
    val suggestedSeverity: Int,
    val possibleCause: String,
    val suggestedOccurrence: Int,
    val currentControl: String,
    val suggestedDetection: Int,
    val recommendedAction: String
)

data class ExperimentEvaluationRequest(
    val projectTitle: String,
    val hypothesis: String,
    val intervention: String,
    val baselineMean: Double,
    val experimentMean: Double,
    val sampleSize: Int,
    val successCriterion: String,
    val guardrailStatus: String
)

data class ExperimentEvaluationExplanation(
    val decisionRecommendation: String, // KEEP, MODIFY, ABANDON, CONTINUE, INCONCLUSIVE
    val deltaExplanation: String,
    val isCriterionMet: Boolean,
    val areGuardrailsMaintained: Boolean,
    val confidence: Double,
    val nextRecommendation: String
)

data class ControlPlanRequest(
    val projectTitle: String,
    val ctqName: String,
    val targetValue: Double,
    val upperLimit: Double?,
    val lowerLimit: Double?
)

data class ControlPlanRecommendation(
    val parameterName: String,
    val targetValue: Double,
    val warningThreshold: Double,
    val controlThreshold: Double,
    val reviewFrequencyDays: Int,
    val reactionPlan: String
)

interface LifeSigmaAI {
    suspend fun chat(request: AIRequest): AIResponse
    suspend fun generateCTQ(request: CTQRequest): CTQRecommendation
    suspend fun analyzeProject(request: ProjectAnalysisRequest): ProjectAnalysis
    suspend fun rootCause(request: RCARequest): RCAResult
    suspend fun designExperiment(request: ExperimentRequest): ExperimentDesign
    suspend fun weeklyReview(request: WeeklyReviewRequest): WeeklyReview
    suspend fun evaluateExperiment(request: ExperimentEvaluationRequest): ExperimentEvaluationExplanation
    suspend fun recommendControlPlan(request: ControlPlanRequest): ControlPlanRecommendation
    suspend fun recommendFMEA(request: FMEARequest): FMEARecommendation
}
