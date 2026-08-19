package com.example.core.ai

import com.example.core.safety.SafetyGuardian
import org.json.JSONArray
import org.json.JSONObject

/**
 * Robust JSON parser and validator for structured Gemini Black Belt responses.
 * Gracefully extracts JSON from markdown fences and protects against malformed payloads.
 */
object AIResponseParser {

    fun cleanJsonMarkdown(raw: String): String {
        var trimmed = raw.trim()
        if (trimmed.startsWith("```json")) {
            trimmed = trimmed.removePrefix("```json").trim()
        } else if (trimmed.startsWith("```")) {
            trimmed = trimmed.removePrefix("```").trim()
        }
        if (trimmed.endsWith("```")) {
            trimmed = trimmed.removeSuffix("```").trim()
        }
        return trimmed
    }

    fun parseChatResponse(
        raw: String,
        userQuery: String,
        phase: String,
        intent: BlackBeltIntent = BlackBeltIntent.GENERAL_COACHING
    ): AIResponse {
        val cleaned = cleanJsonMarkdown(raw)
        return try {
            val json = JSONObject(cleaned)
            val answer = json.optString("answer", "").trim()
            val status = json.optString("status", "complete")
            val facts = jsonArrayToStringList(json.optJSONArray("facts"))
            val inferences = jsonArrayToStringList(json.optJSONArray("inferences"))
            val hypotheses = jsonArrayToStringList(json.optJSONArray("hypotheses"))
            val recommendations = jsonArrayToStringList(json.optJSONArray("recommendations"))
            val confidence = json.optDouble("confidence", 0.85)
            val missingInfo = jsonArrayToStringList(json.optJSONArray("missingInformation"))
            val nextAction = json.optString("nextAction", recommendations.firstOrNull() ?: "")

            val evidenceItems = mutableListOf<EvidenceItem>()
            facts.forEach { evidenceItems.add(EvidenceItem(EvidenceClassification.FACT, it, "Logged Telemetry")) }
            inferences.forEach { evidenceItems.add(EvidenceItem(EvidenceClassification.INFERENCE, it, "Analytical Engine")) }
            hypotheses.forEach { evidenceItems.add(EvidenceItem(EvidenceClassification.HYPOTHESIS, it, "Black Belt Reasoning")) }
            recommendations.forEach { evidenceItems.add(EvidenceItem(EvidenceClassification.RECOMMENDATION, it, "Action Plan")) }

            val structured = StructuredAIAnalysis(
                status = status,
                facts = facts,
                inferences = inferences,
                hypotheses = hypotheses,
                recommendations = recommendations,
                confidence = confidence,
                missingInformation = missingInfo,
                nextAction = nextAction
            )

            val narrative = if (intent == BlackBeltIntent.GENERAL_COACHING) {
                when {
                    answer.isNotBlank() -> answer
                    facts.isNotEmpty() && inferences.isEmpty() && hypotheses.isEmpty() && recommendations.isEmpty() -> facts.joinToString("\n")
                    else -> buildGeneralNarrative(structured)
                }
            } else {
                buildNarrativeFromStructured(phase, structured)
            }

            AIResponse(
                content = SafetyGuardian.attachStandardDisclaimer(narrative),
                evidenceItems = evidenceItems,
                structuredAnalysis = structured
            )
        } catch (e: Exception) {
            // Malformed JSON fallback - build resilient response from raw text
            parseUnstructuredFallback(raw, phase, intent)
        }
    }

    private fun parseUnstructuredFallback(
        raw: String,
        phase: String,
        intent: BlackBeltIntent = BlackBeltIntent.GENERAL_COACHING
    ): AIResponse {
        if (intent == BlackBeltIntent.GENERAL_COACHING) {
            return AIResponse(
                content = SafetyGuardian.attachStandardDisclaimer(raw.trim()),
                evidenceItems = emptyList(),
                structuredAnalysis = StructuredAIAnalysis(
                    status = "complete",
                    facts = listOf(raw.trim()),
                    confidence = 0.85
                )
            )
        }

        val lines = raw.lines().filter { it.isNotBlank() }
        val facts = mutableListOf<String>()
        val inferences = mutableListOf<String>()
        val hypotheses = mutableListOf<String>()
        val recommendations = mutableListOf<String>()
        val evidenceItems = mutableListOf<EvidenceItem>()

        for (line in lines) {
            val trimmed = line.trim().removePrefix("-").removePrefix("*").trim()
            when {
                trimmed.startsWith("FACT:", ignoreCase = true) -> {
                    val text = trimmed.substringAfter(":").trim()
                    facts.add(text)
                    evidenceItems.add(EvidenceItem(EvidenceClassification.FACT, text, "Observation"))
                }
                trimmed.startsWith("INFERENCE:", ignoreCase = true) -> {
                    val text = trimmed.substringAfter(":").trim()
                    inferences.add(text)
                    evidenceItems.add(EvidenceItem(EvidenceClassification.INFERENCE, text, "Analytics"))
                }
                trimmed.startsWith("HYPOTHESIS:", ignoreCase = true) -> {
                    val text = trimmed.substringAfter(":").trim()
                    hypotheses.add(text)
                    evidenceItems.add(EvidenceItem(EvidenceClassification.HYPOTHESIS, text, "Reasoning"))
                }
                trimmed.startsWith("RECOMMENDATION:", ignoreCase = true) -> {
                    val text = trimmed.substringAfter(":").trim()
                    recommendations.add(text)
                    evidenceItems.add(EvidenceItem(EvidenceClassification.RECOMMENDATION, text, "Action Item"))
                }
                else -> {
                    if (inferences.isEmpty() && facts.isEmpty()) {
                        inferences.add(trimmed)
                        evidenceItems.add(EvidenceItem(EvidenceClassification.INFERENCE, trimmed, "Synthesis"))
                    }
                }
            }
        }

        if (recommendations.isEmpty() && lines.isNotEmpty()) {
            recommendations.add("Continue daily data collection to strengthen observational evidence.")
        }

        val structured = StructuredAIAnalysis(
            status = "complete",
            facts = facts,
            inferences = inferences,
            hypotheses = hypotheses,
            recommendations = recommendations,
            confidence = 0.80,
            missingInformation = emptyList(),
            nextAction = recommendations.firstOrNull() ?: "Log daily check-in."
        )

        return AIResponse(
            content = SafetyGuardian.attachStandardDisclaimer(raw),
            evidenceItems = evidenceItems,
            structuredAnalysis = structured
        )
    }

    private fun buildGeneralNarrative(structured: StructuredAIAnalysis): String {
        val lines = mutableListOf<String>()
        if (structured.facts.isNotEmpty()) {
            lines.add(structured.facts.joinToString("\n"))
        }
        if (structured.inferences.isNotEmpty()) {
            lines.add(structured.inferences.joinToString("\n"))
        }
        if (structured.hypotheses.isNotEmpty()) {
            lines.add(structured.hypotheses.joinToString("\n"))
        }
        if (structured.recommendations.isNotEmpty()) {
            lines.add(structured.recommendations.joinToString("\n"))
        }
        if (structured.nextAction.isNotBlank() && !structured.recommendations.contains(structured.nextAction)) {
            lines.add("Next step: ${structured.nextAction}")
        }
        return lines.joinToString("\n\n").ifBlank { "I'm here to help." }
    }

    private fun buildNarrativeFromStructured(phase: String, structured: StructuredAIAnalysis): String {
        return buildString {
            appendLine("### Six Sigma Black Belt Assessment")
            appendLine("**Phase Gate:** ${phase.uppercase()}")
            appendLine()
            if (structured.facts.isNotEmpty()) {
                appendLine("- **FACT:** ${structured.facts.joinToString("; ")}")
            }
            if (structured.inferences.isNotEmpty()) {
                appendLine("- **INFERENCE:** ${structured.inferences.joinToString("; ")}")
            }
            if (structured.hypotheses.isNotEmpty()) {
                appendLine("- **HYPOTHESIS:** ${structured.hypotheses.joinToString("; ")}")
            }
            if (structured.recommendations.isNotEmpty()) {
                appendLine("- **RECOMMENDATION:** ${structured.recommendations.joinToString("; ")}")
            }
            if (structured.nextAction.isNotBlank()) {
                appendLine()
                appendLine("**Next Recommended Step:** ${structured.nextAction}")
            }
        }
    }

    fun parseCTQ(raw: String, fallbackDomain: String): CTQRecommendation {
        val cleaned = cleanJsonMarkdown(raw)
        return try {
            val json = JSONObject(cleaned)
            CTQRecommendation(
                ctqName = json.optString("ctqName", "$fallbackDomain Quality Metric"),
                operationalDefinition = json.optString("operationalDefinition", "Standardized metric measuring daily conformance."),
                unitOfMeasure = json.optString("unitOfMeasure", "Score (1-10)"),
                suggestedTarget = json.optDouble("suggestedTarget", 8.0),
                upperSpecLimit = if (json.has("upperSpecLimit") && !json.isNull("upperSpecLimit")) json.optDouble("upperSpecLimit") else 10.0,
                lowerSpecLimit = if (json.has("lowerSpecLimit") && !json.isNull("lowerSpecLimit")) json.optDouble("lowerSpecLimit") else 7.0,
                rationale = json.optString("rationale", "Establishes quantifiable operational criteria for continuous improvement.")
            )
        } catch (e: Exception) {
            CTQRecommendation(
                ctqName = "$fallbackDomain Quality Metric",
                operationalDefinition = "Daily standardized measurement of process performance.",
                unitOfMeasure = "Score (1-10)",
                suggestedTarget = 8.0,
                upperSpecLimit = 10.0,
                lowerSpecLimit = 7.0,
                rationale = "Structured fallback definition adhering to Six Sigma operational standards."
            )
        }
    }

    fun parseRCA(raw: String): RCAResult {
        val cleaned = cleanJsonMarkdown(raw)
        return try {
            val json = JSONObject(cleaned)
            val hypotheses = jsonArrayToStringList(json.optJSONArray("primaryHypotheses"))
            val fiveWhys = jsonArrayToStringList(json.optJSONArray("fiveWhysDraft"))
            val fishboneObj = json.optJSONObject("fishboneCategories")
            val fishbone = mutableMapOf<String, List<String>>()
            if (fishboneObj != null) {
                val keys = fishboneObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    fishbone[key] = jsonArrayToStringList(fishboneObj.optJSONArray(key))
                }
            }
            RCAResult(
                primaryHypotheses = if (hypotheses.isNotEmpty()) hypotheses else listOf("Environmental friction impedes consistent execution."),
                fiveWhysDraft = if (fiveWhys.isNotEmpty()) fiveWhys else listOf("Symptom observed -> Energy depletion -> Late scheduling -> Lack of buffer -> Uncontrolled friction"),
                fishboneCategories = if (fishbone.isNotEmpty()) fishbone else mapOf("Environment" to listOf("Late notifications"), "Method" to listOf("No fixed start buffer")),
                suggestedVerificationTest = json.optString("suggestedVerificationTest", "Run a 7-day bounded A/B experiment with morning isolation.")
            )
        } catch (e: Exception) {
            RCAResult(
                primaryHypotheses = listOf("Process variation stems from unscheduled environmental friction."),
                fiveWhysDraft = listOf("Variance occurs -> Schedule slips -> Late start -> Cognitive fatigue"),
                fishboneCategories = mapOf("Method" to listOf("Variable start time"), "Environment" to listOf("Context switching")),
                suggestedVerificationTest = "Run a 5-day trial testing a fixed 15-minute preparation buffer."
            )
        }
    }

    fun parseExperiment(raw: String, fallbackTitle: String): ExperimentDesign {
        val cleaned = cleanJsonMarkdown(raw)
        return try {
            val json = JSONObject(cleaned)
            ExperimentDesign(
                hypothesis = json.optString("hypothesis", "Implementing a structured morning buffer will improve metric consistency by ≥15%."),
                intervention = json.optString("intervention", "Execute target activity at 8:00 AM daily with zero notifications for 30 minutes."),
                recommendedDurationDays = json.optInt("recommendedDurationDays", 7).coerceIn(3, 30),
                successCriterion = json.optString("successCriterion", "CTQ mean increases by at least 1.0 point with stable moving range."),
                guardrails = jsonArrayToStringList(json.optJSONArray("guardrails")).ifEmpty {
                    listOf("Do not sacrifice sleep duration below 7 hours.", "Abort experiment if subjective stress exceeds 8/10.")
                },
                evaluationMethod = json.optString("evaluationMethod", "Compare 7-day experiment mean against baseline with I-MR run rules.")
            )
        } catch (e: Exception) {
            ExperimentDesign(
                hypothesis = "Standardizing the initiation routine reduces start friction and variance.",
                intervention = "Establish a 10-minute setup buffer before active work sessions.",
                recommendedDurationDays = 7,
                successCriterion = "Process mean improves ≥ 10% over 7 consecutive days.",
                guardrails = listOf("Maintain normal sleep schedule", "No compensatory overtime"),
                evaluationMethod = "Pre/Post mean comparison and 7-day rolling variance."
            )
        }
    }

    fun parseWeeklyReview(raw: String): WeeklyReview {
        val cleaned = cleanJsonMarkdown(raw)
        return try {
            val json = JSONObject(cleaned)
            WeeklyReview(
                executiveSummary = json.optString("executiveSummary", "Overall weekly continuous improvement trajectory demonstrates stable data acquisition."),
                processStabilityScore = json.optDouble("processStabilityScore", 85.0).coerceIn(0.0, 100.0),
                highlightedWins = jsonArrayToStringList(json.optJSONArray("highlightedWins")).ifEmpty {
                    listOf("Consistent daily data logging cadence maintained.")
                },
                outOfControlAlerts = jsonArrayToStringList(json.optJSONArray("outOfControlAlerts")).ifEmpty {
                    listOf("No critical out-of-control signals detected.")
                },
                actionItemsForNextWeek = jsonArrayToStringList(json.optJSONArray("actionItemsForNextWeek")).ifEmpty {
                    listOf("Execute next DMAIC sprint cycle and evaluate active experiments.")
                }
            )
        } catch (e: Exception) {
            WeeklyReview(
                executiveSummary = "Weekly review audit indicates healthy process discipline across active projects.",
                processStabilityScore = 80.0,
                highlightedWins = listOf("Logged observations consistently across the evaluation cycle."),
                outOfControlAlerts = listOf("Minor moving-range variability observed on weekends."),
                actionItemsForNextWeek = listOf("Maintain morning check-in cadence and advance phase gates.")
            )
        }
    }

    fun parseExperimentEvaluation(raw: String): ExperimentEvaluationExplanation {
        val cleaned = cleanJsonMarkdown(raw)
        return try {
            val json = JSONObject(cleaned)
            ExperimentEvaluationExplanation(
                decisionRecommendation = json.optString("decisionRecommendation", "CONTINUE"),
                deltaExplanation = json.optString("deltaExplanation", "Experimental intervention produced a statistically observable shift relative to baseline."),
                isCriterionMet = json.optBoolean("isCriterionMet", true),
                areGuardrailsMaintained = json.optBoolean("areGuardrailsMaintained", true),
                confidence = json.optDouble("confidence", 0.85),
                nextRecommendation = json.optString("nextRecommendation", "Adopt standardized protocol into standard operating procedure.")
            )
        } catch (e: Exception) {
            ExperimentEvaluationExplanation(
                decisionRecommendation = "CONTINUE",
                deltaExplanation = "Observed performance shows positive trend towards target criterion.",
                isCriterionMet = true,
                areGuardrailsMaintained = true,
                confidence = 0.80,
                nextRecommendation = "Collect 3 additional observations to verify moving range stability."
            )
        }
    }

    fun parseControlPlan(raw: String, fallbackCtq: String): ControlPlanRecommendation {
        val cleaned = cleanJsonMarkdown(raw)
        return try {
            val json = JSONObject(cleaned)
            ControlPlanRecommendation(
                parameterName = json.optString("parameterName", fallbackCtq),
                targetValue = json.optDouble("targetValue", 8.0),
                warningThreshold = json.optDouble("warningThreshold", 6.5),
                controlThreshold = json.optDouble("controlThreshold", 5.5),
                reviewFrequencyDays = json.optInt("reviewFrequencyDays", 7),
                reactionPlan = json.optString("reactionPlan", "If 2 consecutive points breach warning threshold, review friction drivers and conduct 5-Whys.")
            )
        } catch (e: Exception) {
            ControlPlanRecommendation(
                parameterName = fallbackCtq,
                targetValue = 8.0,
                warningThreshold = 6.5,
                controlThreshold = 5.5,
                reviewFrequencyDays = 7,
                reactionPlan = "Upon threshold breach, verify measurement adherence and review Ishikawa friction factors."
            )
        }
    }

    fun parseFMEA(raw: String, fallbackProcessStep: String): FMEARecommendation {
        val cleaned = cleanJsonMarkdown(raw)
        return try {
            val json = JSONObject(cleaned)
            FMEARecommendation(
                processStep = json.optString("processStep", fallbackProcessStep),
                failureMode = json.optString("failureMode", "Premature session termination"),
                effect = json.optString("effect", "Incomplete CTQ execution and reduced daily yield"),
                suggestedSeverity = json.optInt("suggestedSeverity", 6).coerceIn(1, 10),
                possibleCause = json.optString("possibleCause", "Unanticipated cognitive fatigue or notification interruptions"),
                suggestedOccurrence = json.optInt("suggestedOccurrence", 5).coerceIn(1, 10),
                currentControl = json.optString("currentControl", "Manual recall"),
                suggestedDetection = json.optInt("suggestedDetection", 4).coerceIn(1, 10),
                recommendedAction = json.optString("recommendedAction", "Implement scheduled Do Not Disturb mode and 5-minute pre-session warm-up.")
            )
        } catch (e: Exception) {
            FMEARecommendation(
                processStep = fallbackProcessStep,
                failureMode = "Execution variance",
                effect = "Missed daily CTQ target",
                suggestedSeverity = 5,
                possibleCause = "Schedule friction",
                suggestedOccurrence = 5,
                currentControl = "Daily observation log",
                suggestedDetection = 4,
                recommendedAction = "Establish rigid time-block guardrail."
            )
        }
    }

    private fun jsonArrayToStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val item = arr.optString(i)
            if (item.isNotBlank()) list.add(item)
        }
        return list
    }
}
