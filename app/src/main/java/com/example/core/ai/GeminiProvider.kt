package com.example.core.ai

import android.content.Context
import android.util.Log
import com.example.core.privacy.PrivacyGuardian
import com.example.core.safety.SafetyGuardian
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Production-ready Gemini AI Provider powered by the official Firebase AI Logic SDK.
 *
 * Enforces:
 * 1. Strict boundary isolation (no direct API keys hardcoded; secured via Firebase App Check).
 * 2. Privacy & Safety gates (prompts sanitized and validated before transmission).
 * 3. Structured JSON output validation (FACT / INFERENCE / HYPOTHESIS / RECOMMENDATION).
 * 4. Deterministic fallback to MockProvider when offline, testing, or unconfigured.
 * 5. Explicit cloud diagnostic capability without fallback disguise.
 */
class GeminiProvider(
    private val fallbackProvider: LifeSigmaAI = MockProvider(),
    private val defaultModelName: String = AIConfig.DEFAULT_MODEL_NAME,
    private val requestTimeoutMs: Long = CHAT_REQUEST_TIMEOUT_MS,
    private val diagnosticTimeoutMs: Long = DIAGNOSTIC_REQUEST_TIMEOUT_MS
) : LifeSigmaAI {

    companion object {
        private const val TAG = "GeminiProvider"
        const val CHAT_REQUEST_TIMEOUT_MS: Long = 30_000L
        const val DIAGNOSTIC_REQUEST_TIMEOUT_MS: Long = 15_000L
    }

    private fun isFirebaseAvailable(): Boolean {
        return FirebaseConfigDetector.isFirebaseInitialized()
    }

    /**
     * Explicitly verifies direct live connection to Firebase AI Logic and Gemini Cloud.
     * Does NOT use MockProvider under any circumstances.
     */
    suspend fun verifyGeminiCloudConnection(context: Context? = null): CloudDiagnosticResult {
        if (!isFirebaseAvailable()) {
            return CloudDiagnosticResult(
                provider = "unconfigured",
                model = defaultModelName,
                success = false,
                latencyMs = 0L,
                errorCategory = CloudErrorCategory.FIREBASE_UNCONFIGURED,
                errorMessage = FirebaseConfigDetector.MISSING_GOOGLE_SERVICES_MESSAGE
            )
        }

        val startTime = System.currentTimeMillis()
        return try {
            val generativeModel: GenerativeModel = Firebase.ai(
                backend = GenerativeBackend.googleAI()
            ).generativeModel(
                modelName = defaultModelName,
                generationConfig = generationConfig {
                    temperature = 0.2f
                    responseMimeType = "application/json"
                }
            )

            val minimalTestPrompt = """
                Respond with valid JSON:
                {
                  "status": "complete",
                  "facts": ["2 + 2 = 4"],
                  "inferences": ["Mathematical identity verified"],
                  "hypotheses": [],
                  "recommendations": [],
                  "confidence": 1.0,
                  "missingInformation": [],
                  "nextAction": "None"
                }
            """.trimIndent()

            val responseText: String? = withTimeoutOrNull(diagnosticTimeoutMs) {
                val result = generativeModel.generateContent(minimalTestPrompt)
                result.text
            }

            val latency = System.currentTimeMillis() - startTime

            if (!responseText.isNullOrBlank()) {
                val parsed = AIResponseParser.parseChatResponse(responseText, "Diagnostic test", "DEFINE")
                Log.i(TAG, "[Cloud Verification] SUCCESS | Provider: firebase-gemini | Model: $defaultModelName | Latency: ${latency}ms")
                CloudDiagnosticResult(
                    provider = "firebase-gemini",
                    model = defaultModelName,
                    success = true,
                    latencyMs = latency,
                    errorCategory = CloudErrorCategory.NONE,
                    errorMessage = null,
                    structuredSample = parsed.structuredAnalysis
                )
            } else {
                Log.w(TAG, "[Cloud Verification] TIMEOUT | Provider: firebase-gemini | Model: $defaultModelName | Latency: ${latency}ms")
                CloudDiagnosticResult(
                    provider = "firebase-gemini",
                    model = defaultModelName,
                    success = false,
                    latencyMs = latency,
                    errorCategory = CloudErrorCategory.TIMEOUT,
                    errorMessage = "Gemini Cloud request timed out after ${diagnosticTimeoutMs}ms."
                )
            }
        } catch (e: Throwable) {
            val latency = System.currentTimeMillis() - startTime
            val classifiedCategory = FirebaseConfigDetector.classifyError(e)
            Log.e(TAG, "[Cloud Verification] FAILURE | Provider: firebase-gemini | Model: $defaultModelName | Category: $classifiedCategory | Error: ${e.javaClass.simpleName}: ${e.message} | Latency: ${latency}ms")
            CloudDiagnosticResult(
                provider = "firebase-gemini",
                model = defaultModelName,
                success = false,
                latencyMs = latency,
                errorCategory = classifiedCategory,
                errorMessage = e.message ?: "Unknown cloud execution failure."
            )
        }
    }

    override suspend fun chat(request: AIRequest): AIResponse {
        val totalStartTime = System.currentTimeMillis()
        val safetyCheck = SafetyGuardian.validatePrompt(request.userPrompt)
        if (!safetyCheck.isSafe) {
            Log.w(TAG, "[Chat Diagnostic] Provider: SAFETY_GUARDIAN | Model: $defaultModelName | Blocked: true | Reason: ${safetyCheck.reason} | Query: ${request.userPrompt.take(50)}")
            return AIResponse(
                content = safetyCheck.reason ?: "Safety Guardian policy triggered.",
                evidenceItems = listOf(
                    EvidenceItem(EvidenceClassification.FACT, "Prompt safety check rejected request.", "SafetyGuardian")
                ),
                structuredAnalysis = StructuredAIAnalysis(
                    status = "blocked",
                    confidence = 1.0,
                    nextAction = "Please refine query to comply with safety guidelines."
                ),
                provider = "safety_guardian",
                fallbackUsed = false,
                fallbackReason = null
            )
        }

        val intent = BlackBeltOrchestrator.classifyIntent(request.userPrompt, request.projectContext)

        if (!isFirebaseAvailable()) {
            val latency = System.currentTimeMillis() - totalStartTime
            Log.i(TAG, "[Chat Diagnostic] Intent: ${intent.name} | Provider: MOCK (FALLBACK) | Model: $defaultModelName | FallbackUsed: true | FallbackReason: FIREBASE_UNCONFIGURED | Latency: ${latency}ms | Query: ${request.userPrompt.take(50)}")
            val mockResponse = fallbackProvider.chat(request)
            return mockResponse.copy(
                provider = "mock",
                model = defaultModelName,
                fallbackUsed = true,
                fallbackReason = CloudErrorCategory.FIREBASE_UNCONFIGURED.name
            )
        }

        return try {
            val systemInstructionText = BlackBeltOrchestrator.buildSystemInstruction(intent)
            val intentPrompt = BlackBeltOrchestrator.assembleIntentPrompt(intent, request.userPrompt, request.projectContext)

            val promptWithSchema = if (intent == BlackBeltIntent.GENERAL_COACHING) {
                """
                    $intentPrompt

                    Respond with a valid JSON object matching this schema:
                    {
                      "status": "complete",
                      "answer": "Direct, accurate, concise answer or response to the user query",
                      "facts": [],
                      "recommendations": [],
                      "confidence": 0.95
                    }
                """.trimIndent()
            } else {
                """
                    $intentPrompt

                    Respond with a valid JSON object matching this schema exactly:
                    {
                      "status": "complete",
                      "facts": ["Fact 1 based on provided data", "Fact 2 based on provided data"],
                      "inferences": ["Inference 1", "Inference 2"],
                      "hypotheses": ["Hypothesis 1", "Hypothesis 2"],
                      "recommendations": ["Recommendation 1", "Recommendation 2"],
                      "confidence": 0.88,
                      "missingInformation": ["Any missing telemetry needed for full DMAIC validation"],
                      "nextAction": "Clear single next physical step"
                    }
                """.trimIndent()
            }

            val generativeModel: GenerativeModel = Firebase.ai(
                backend = GenerativeBackend.googleAI()
            ).generativeModel(
                modelName = defaultModelName,
                generationConfig = generationConfig {
                    temperature = 0.2f
                    responseMimeType = "application/json"
                },
                systemInstruction = content {
                    text(systemInstructionText)
                }
            )

            val startTimeCloud = System.currentTimeMillis()
            val responseText: String? = withTimeoutOrNull(requestTimeoutMs) {
                val result = generativeModel.generateContent(promptWithSchema)
                result.text
            }
            val cloudLatency = System.currentTimeMillis() - startTimeCloud
            val totalLatency = System.currentTimeMillis() - totalStartTime

            if (!responseText.isNullOrBlank()) {
                Log.i(TAG, "[Chat Diagnostic] Intent: ${intent.name} | Provider: GEMINI (LIVE) | Model: $defaultModelName | FallbackUsed: false | CloudLatency: ${cloudLatency}ms | TotalLatency: ${totalLatency}ms | Query: ${request.userPrompt.take(50)}")
                val parsed = AIResponseParser.parseChatResponse(responseText, request.userPrompt, request.phase, intent)
                parsed.copy(
                    provider = "firebase-gemini",
                    model = defaultModelName,
                    fallbackUsed = false,
                    fallbackReason = null
                )
            } else {
                Log.w(TAG, "[Chat Diagnostic] Intent: ${intent.name} | Provider: MOCK (FALLBACK) | Model: $defaultModelName | FallbackUsed: true | FallbackReason: TIMEOUT | CloudLatency: ${cloudLatency}ms | TotalLatency: ${totalLatency}ms | Query: ${request.userPrompt.take(50)}")
                val mockResponse = fallbackProvider.chat(request)
                mockResponse.copy(
                    provider = "mock",
                    model = defaultModelName,
                    fallbackUsed = true,
                    fallbackReason = CloudErrorCategory.TIMEOUT.name
                )
            }
        } catch (e: Throwable) {
            val totalLatency = System.currentTimeMillis() - totalStartTime
            val classified = FirebaseConfigDetector.classifyError(e)
            Log.e(TAG, "[Chat Diagnostic] Intent: ${intent.name} | Provider: MOCK (FALLBACK) | Model: $defaultModelName | FallbackUsed: true | FallbackReason: ${classified.name} | Error: ${e.javaClass.simpleName}: ${e.message} | TotalLatency: ${totalLatency}ms | Query: ${request.userPrompt.take(50)}")
            val mockResponse = fallbackProvider.chat(request)
            mockResponse.copy(
                provider = "mock",
                model = defaultModelName,
                fallbackUsed = true,
                fallbackReason = classified.name
            )
        }
    }

    override suspend fun generateCTQ(request: CTQRequest): CTQRecommendation {
        val sanitizedProblem = PrivacyGuardian.sanitizeText(request.problemStatement)
        val sanitizedOutcome = PrivacyGuardian.sanitizeText(request.desiredOutcome)

        if (!isFirebaseAvailable()) {
            return fallbackProvider.generateCTQ(request)
        }

        return try {
            val systemInstructionText = BlackBeltOrchestrator.buildSystemInstruction(BlackBeltIntent.DEFINE_CTQ)
            val prompt = """
                Domain: ${request.domain}
                Problem Statement: $sanitizedProblem
                Desired Outcome: $sanitizedOutcome

                Define a Critical to Quality (CTQ) metric in valid JSON:
                {
                  "ctqName": "Name of primary metric",
                  "operationalDefinition": "Precise, unambiguous measurement definition",
                  "unitOfMeasure": "Units (e.g. Minutes, Score 1-10, %)",
                  "suggestedTarget": 8.0,
                  "upperSpecLimit": 10.0,
                  "lowerSpecLimit": 7.0,
                  "rationale": "Why this metric drives the primary outcome"
                }
            """.trimIndent()

            val generativeModel: GenerativeModel = Firebase.ai(
                backend = GenerativeBackend.googleAI()
            ).generativeModel(
                modelName = defaultModelName,
                generationConfig = generationConfig {
                    temperature = 0.2f
                    responseMimeType = "application/json"
                },
                systemInstruction = content { text(systemInstructionText) }
            )

            val responseText: String? = withTimeoutOrNull(requestTimeoutMs) {
                generativeModel.generateContent(prompt).text
            }

            if (!responseText.isNullOrBlank()) {
                AIResponseParser.parseCTQ(responseText, request.domain)
            } else {
                fallbackProvider.generateCTQ(request)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Gemini CTQ error: ${e.message}. Using fallback.")
            fallbackProvider.generateCTQ(request)
        }
    }

    override suspend fun analyzeProject(request: ProjectAnalysisRequest): ProjectAnalysis {
        return fallbackProvider.analyzeProject(request)
    }

    override suspend fun rootCause(request: RCARequest): RCAResult {
        val sanitizedProblem = PrivacyGuardian.sanitizeText(request.problemStatement)
        val sanitizedSymptoms = request.observedSymptoms.map { PrivacyGuardian.sanitizeText(it) }

        if (!isFirebaseAvailable()) {
            return fallbackProvider.rootCause(request)
        }

        return try {
            val systemInstructionText = BlackBeltOrchestrator.buildSystemInstruction(BlackBeltIntent.ROOT_CAUSE)
            val prompt = """
                Project: ${request.projectTitle}
                Problem Statement: $sanitizedProblem
                Observed Symptoms: ${sanitizedSymptoms.joinToString(", ")}

                Perform 5-Whys and Ishikawa Root Cause Analysis. Return valid JSON:
                {
                  "primaryHypotheses": ["Hypothesis 1", "Hypothesis 2"],
                  "fiveWhysDraft": ["Why 1 -> Why 2 -> Why 3 -> Why 4 -> Root Cause"],
                  "fishboneCategories": {
                    "Environment": ["Factor 1"],
                    "Method": ["Factor 2"],
                    "Tools": ["Factor 3"]
                  },
                  "suggestedVerificationTest": "Bounded test protocol to confirm root cause"
                }
            """.trimIndent()

            val generativeModel: GenerativeModel = Firebase.ai(
                backend = GenerativeBackend.googleAI()
            ).generativeModel(
                modelName = defaultModelName,
                generationConfig = generationConfig {
                    temperature = 0.2f
                    responseMimeType = "application/json"
                },
                systemInstruction = content { text(systemInstructionText) }
            )

            val responseText: String? = withTimeoutOrNull(requestTimeoutMs) {
                generativeModel.generateContent(prompt).text
            }

            if (!responseText.isNullOrBlank()) {
                AIResponseParser.parseRCA(responseText)
            } else {
                fallbackProvider.rootCause(request)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Gemini RCA error: ${e.message}. Using fallback.")
            fallbackProvider.rootCause(request)
        }
    }

    override suspend fun designExperiment(request: ExperimentRequest): ExperimentDesign {
        val sanitizedCause = PrivacyGuardian.sanitizeText(request.rootCauseToTarget)

        if (!isFirebaseAvailable()) {
            return fallbackProvider.designExperiment(request)
        }

        return try {
            val systemInstructionText = BlackBeltOrchestrator.buildSystemInstruction(BlackBeltIntent.DESIGN_EXPERIMENT)
            val prompt = """
                Project: ${request.projectTitle}
                Target Root Cause: $sanitizedCause
                Primary Metric: ${request.primaryMetric} (Baseline: ${request.baselineValue})

                Design a bounded continuous improvement experiment. Return valid JSON:
                {
                  "hypothesis": "If [intervention], then [metric] will shift by [delta]",
                  "intervention": "Actionable, isolated change protocol",
                  "recommendedDurationDays": 7,
                  "successCriterion": "Observable threshold defining experimental success",
                  "guardrails": ["Guardrail 1", "Guardrail 2"],
                  "evaluationMethod": "Statistical evaluation approach vs baseline"
                }
            """.trimIndent()

            val generativeModel: GenerativeModel = Firebase.ai(
                backend = GenerativeBackend.googleAI()
            ).generativeModel(
                modelName = defaultModelName,
                generationConfig = generationConfig {
                    temperature = 0.2f
                    responseMimeType = "application/json"
                },
                systemInstruction = content { text(systemInstructionText) }
            )

            val responseText: String? = withTimeoutOrNull(requestTimeoutMs) {
                generativeModel.generateContent(prompt).text
            }

            if (!responseText.isNullOrBlank()) {
                AIResponseParser.parseExperiment(responseText, request.projectTitle)
            } else {
                fallbackProvider.designExperiment(request)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Gemini Experiment Design error: ${e.message}. Using fallback.")
            fallbackProvider.designExperiment(request)
        }
    }

    override suspend fun weeklyReview(request: WeeklyReviewRequest): WeeklyReview {
        if (!isFirebaseAvailable()) {
            return fallbackProvider.weeklyReview(request)
        }

        return try {
            val systemInstructionText = BlackBeltOrchestrator.buildSystemInstruction(BlackBeltIntent.WEEKLY_REVIEW)
            val projectSummaries = request.projects.joinToString("\n") { p ->
                "- ${p.projectTitle} [${p.domain}]: Phase ${p.phase}, Target ${p.ctqTarget}, Mean ${p.currentMean ?: "N/A"}, Obs: ${p.observationCount}"
            }

            val prompt = """
                Completed Check-Ins: ${request.completedCheckInsCount} / ${request.totalExpectedCheckIns}
                Active Projects:
                $projectSummaries

                Perform a Six Sigma Master Black Belt weekly continuous improvement synthesis. Return valid JSON:
                {
                  "executiveSummary": "Concise weekly operational assessment",
                  "processStabilityScore": 85.0,
                  "highlightedWins": ["Win 1", "Win 2"],
                  "outOfControlAlerts": ["Alert 1"],
                  "actionItemsForNextWeek": ["Action 1", "Action 2"]
                }
            """.trimIndent()

            val generativeModel: GenerativeModel = Firebase.ai(
                backend = GenerativeBackend.googleAI()
            ).generativeModel(
                modelName = defaultModelName,
                generationConfig = generationConfig {
                    temperature = 0.2f
                    responseMimeType = "application/json"
                },
                systemInstruction = content { text(systemInstructionText) }
            )

            val responseText: String? = withTimeoutOrNull(requestTimeoutMs) {
                generativeModel.generateContent(prompt).text
            }

            if (!responseText.isNullOrBlank()) {
                AIResponseParser.parseWeeklyReview(responseText)
            } else {
                fallbackProvider.weeklyReview(request)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Gemini Weekly Review error: ${e.message}. Using fallback.")
            fallbackProvider.weeklyReview(request)
        }
    }

    override suspend fun evaluateExperiment(request: ExperimentEvaluationRequest): ExperimentEvaluationExplanation {
        if (!isFirebaseAvailable()) {
            return fallbackProvider.evaluateExperiment(request)
        }

        return try {
            val systemInstructionText = BlackBeltOrchestrator.buildSystemInstruction(BlackBeltIntent.EVALUATE_EXPERIMENT)
            val sanitizedHypothesis = PrivacyGuardian.sanitizeText(request.hypothesis)
            val sanitizedIntervention = PrivacyGuardian.sanitizeText(request.intervention)
            val sanitizedCriterion = PrivacyGuardian.sanitizeText(request.successCriterion)
            val sanitizedGuardrail = PrivacyGuardian.sanitizeText(request.guardrailStatus)

            val prompt = """
                Project: ${request.projectTitle}
                Hypothesis: $sanitizedHypothesis
                Intervention: $sanitizedIntervention
                Baseline Mean: ${request.baselineMean} | Experiment Mean: ${request.experimentMean} (n=${request.sampleSize})
                Success Criterion: $sanitizedCriterion
                Guardrail Status: $sanitizedGuardrail

                Evaluate experiment outcome (Decision: KEEP, MODIFY, ABANDON, CONTINUE, INCONCLUSIVE). Return valid JSON:
                {
                  "decisionRecommendation": "KEEP",
                  "deltaExplanation": "Statistical interpretation of difference between baseline and experiment",
                  "isCriterionMet": true,
                  "areGuardrailsMaintained": true,
                  "confidence": 0.90,
                  "nextRecommendation": "Actionable path forward"
                }
            """.trimIndent()

            val generativeModel: GenerativeModel = Firebase.ai(
                backend = GenerativeBackend.googleAI()
            ).generativeModel(
                modelName = defaultModelName,
                generationConfig = generationConfig {
                    temperature = 0.2f
                    responseMimeType = "application/json"
                },
                systemInstruction = content { text(systemInstructionText) }
            )

            val responseText: String? = withTimeoutOrNull(requestTimeoutMs) {
                generativeModel.generateContent(prompt).text
            }

            if (!responseText.isNullOrBlank()) {
                AIResponseParser.parseExperimentEvaluation(responseText)
            } else {
                fallbackProvider.evaluateExperiment(request)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Gemini Experiment Evaluation error: ${e.message}. Using fallback.")
            fallbackProvider.evaluateExperiment(request)
        }
    }

    override suspend fun recommendControlPlan(request: ControlPlanRequest): ControlPlanRecommendation {
        if (!isFirebaseAvailable()) {
            return fallbackProvider.recommendControlPlan(request)
        }

        return try {
            val systemInstructionText = BlackBeltOrchestrator.buildSystemInstruction(BlackBeltIntent.CONTROL)
            val sanitizedCtq = PrivacyGuardian.sanitizeText(request.ctqName)

            val prompt = """
                Project: ${request.projectTitle}
                CTQ Name: $sanitizedCtq
                Target Value: ${request.targetValue}
                Upper Spec Limit: ${request.upperLimit ?: "None"} | Lower Spec Limit: ${request.lowerLimit ?: "None"}

                Recommend statistical control thresholds and reaction plan. Return valid JSON:
                {
                  "parameterName": "$sanitizedCtq",
                  "targetValue": ${request.targetValue},
                  "warningThreshold": ${(request.lowerLimit ?: (request.targetValue - 1.0))},
                  "controlThreshold": ${(request.lowerLimit?.minus(0.8) ?: (request.targetValue - 2.0))},
                  "reviewFrequencyDays": 7,
                  "reactionPlan": "Standardized reaction protocol if thresholds are breached"
                }
            """.trimIndent()

            val generativeModel: GenerativeModel = Firebase.ai(
                backend = GenerativeBackend.googleAI()
            ).generativeModel(
                modelName = defaultModelName,
                generationConfig = generationConfig {
                    temperature = 0.2f
                    responseMimeType = "application/json"
                },
                systemInstruction = content { text(systemInstructionText) }
            )

            val responseText: String? = withTimeoutOrNull(requestTimeoutMs) {
                generativeModel.generateContent(prompt).text
            }

            if (!responseText.isNullOrBlank()) {
                AIResponseParser.parseControlPlan(responseText, request.ctqName)
            } else {
                fallbackProvider.recommendControlPlan(request)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Gemini Control Plan error: ${e.message}. Using fallback.")
            fallbackProvider.recommendControlPlan(request)
        }
    }

    override suspend fun recommendFMEA(request: FMEARequest): FMEARecommendation {
        if (!isFirebaseAvailable()) {
            return fallbackProvider.recommendFMEA(request)
        }

        return try {
            val systemInstructionText = BlackBeltOrchestrator.buildSystemInstruction(BlackBeltIntent.FMEA)
            val sanitizedStep = PrivacyGuardian.sanitizeText(request.processStep)
            val sanitizedFailure = PrivacyGuardian.sanitizeText(request.potentialFailure)

            val prompt = """
                Project: ${request.projectTitle}
                Process Step: $sanitizedStep
                Potential Failure Mode: $sanitizedFailure

                Perform Failure Mode and Effects Analysis (FMEA). Return valid JSON:
                {
                  "processStep": "$sanitizedStep",
                  "failureMode": "$sanitizedFailure",
                  "effect": "Impact on CTQ and daily yield",
                  "suggestedSeverity": 6,
                  "possibleCause": "Root mechanism triggering failure",
                  "suggestedOccurrence": 5,
                  "currentControl": "Existing detection or control method",
                  "suggestedDetection": 4,
                  "recommendedAction": "Mitigation to reduce RPN"
                }
            """.trimIndent()

            val generativeModel: GenerativeModel = Firebase.ai(
                backend = GenerativeBackend.googleAI()
            ).generativeModel(
                modelName = defaultModelName,
                generationConfig = generationConfig {
                    temperature = 0.2f
                    responseMimeType = "application/json"
                },
                systemInstruction = content { text(systemInstructionText) }
            )

            val responseText: String? = withTimeoutOrNull(requestTimeoutMs) {
                generativeModel.generateContent(prompt).text
            }

            if (!responseText.isNullOrBlank()) {
                AIResponseParser.parseFMEA(responseText, request.processStep)
            } else {
                fallbackProvider.recommendFMEA(request)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Gemini FMEA error: ${e.message}. Using fallback.")
            fallbackProvider.recommendFMEA(request)
        }
    }
}
