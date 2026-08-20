package com.example.core.coaching

import org.json.JSONObject

/**
 * Deterministic JSON parser and validator for structured coaching AI responses.
 *
 * Verifies technique IDs against [CoachingStrategyRegistry], enforces bounded durations,
 * validates required fields, and applies [CoachingSafetyPolicy] prior to approving candidate interventions.
 */
object CoachingResponseParser {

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

    /**
     * Parses and validates raw AI/JSON text into a [StructuredCoachingResponse].
     */
    fun parseAndValidate(
        raw: String,
        registry: CoachingStrategyRegistry = CoachingStrategyRegistry
    ): StructuredCoachingResponse {
        val cleaned = cleanJsonMarkdown(raw)
        return try {
            val json = JSONObject(cleaned)
            val responseTypeStr = json.optString("responseType", "NO_INTERVENTION").uppercase()
            val responseType = try {
                CoachingResponseType.valueOf(responseTypeStr)
            } catch (e: Exception) {
                CoachingResponseType.NO_INTERVENTION
            }

            val explanation = json.optString("explanation", "Continuous improvement coaching assessment.").trim()
            val question = json.optString("question").takeIf { it.isNotBlank() }
            val suggestedAction = json.optString("suggestedAction").takeIf { it.isNotBlank() }

            if (responseType != CoachingResponseType.INTERVENTION) {
                return StructuredCoachingResponse(
                    responseType = responseType,
                    recommendation = null,
                    explanation = explanation,
                    question = question,
                    suggestedAction = suggestedAction,
                    isApproved = true
                )
            }

            val interventionObj = json.optJSONObject("intervention")
            if (interventionObj == null) {
                return StructuredCoachingResponse(
                    responseType = CoachingResponseType.NO_INTERVENTION,
                    recommendation = null,
                    explanation = explanation,
                    question = question,
                    suggestedAction = suggestedAction,
                    isApproved = false,
                    rejectionReason = "Missing intervention object in payload."
                )
            }

            val techniqueId = interventionObj.optString("techniqueId", "").trim()
            val registeredTechnique = registry.findById(techniqueId)
            if (registeredTechnique == null) {
                return StructuredCoachingResponse(
                    responseType = CoachingResponseType.INTERVENTION,
                    recommendation = null,
                    explanation = explanation,
                    question = question,
                    suggestedAction = suggestedAction,
                    isApproved = false,
                    rejectionReason = "Unsupported or unknown technique ID: '$techniqueId'."
                )
            }

            val title = interventionObj.optString("title", "").trim()
            val protocol = interventionObj.optString("protocol", "").trim()
            val targetMetric = interventionObj.optString("targetMetric", "").trim()
            val durationDays = interventionObj.optInt("durationDays", 0)
            val rationale = interventionObj.optString("rationale", "Evidence-based behavioral coaching protocol.").trim()
            val expectedOutcome = interventionObj.optString("expectedOutcome", "Process variance reduction.").trim()
            val cue = interventionObj.optString("cue").takeIf { it.isNotBlank() }
            val confidence = interventionObj.optDouble("confidence", 0.85).coerceIn(0.0, 1.0)
            val personalizationReason = interventionObj.optString("personalizationReason").takeIf { it.isNotBlank() }

            // Field completeness validation
            if (title.isBlank() || protocol.isBlank()) {
                return StructuredCoachingResponse(
                    responseType = CoachingResponseType.INTERVENTION,
                    recommendation = null,
                    explanation = explanation,
                    isApproved = false,
                    rejectionReason = "Intervention title and protocol cannot be blank."
                )
            }

            if (targetMetric.isBlank()) {
                return StructuredCoachingResponse(
                    responseType = CoachingResponseType.INTERVENTION,
                    recommendation = null,
                    explanation = explanation,
                    isApproved = false,
                    rejectionReason = "Intervention target metric cannot be blank."
                )
            }

            if (durationDays < 1 || durationDays > 90) {
                return StructuredCoachingResponse(
                    responseType = CoachingResponseType.INTERVENTION,
                    recommendation = null,
                    explanation = explanation,
                    isApproved = false,
                    rejectionReason = "Duration ($durationDays days) must be bounded between 1 and 90 days."
                )
            }

            // Safety Validation via CoachingSafetyPolicy
            val safetyCheckText = "$title $protocol $expectedOutcome"
            val safetyResult = CoachingSafetyPolicy.evaluateQuery(safetyCheckText)
            if (!safetyResult.allowed) {
                val rejectedRecommendation = InterventionRecommendation(
                    techniqueId = registeredTechnique.id,
                    category = registeredTechnique.category,
                    title = title,
                    rationale = rationale,
                    protocol = protocol,
                    cue = cue,
                    targetMetric = targetMetric,
                    durationDays = durationDays,
                    expectedOutcome = expectedOutcome,
                    confidence = confidence,
                    safetyStatus = CoachingSafetyStatus.REJECTED,
                    personalizationReason = personalizationReason
                )
                return StructuredCoachingResponse(
                    responseType = CoachingResponseType.INTERVENTION,
                    recommendation = rejectedRecommendation,
                    explanation = explanation,
                    isApproved = false,
                    rejectionReason = safetyResult.reason
                )
            }

            val safetyStatus = if (safetyResult.requiresCaution) {
                CoachingSafetyStatus.CAUTION
            } else {
                CoachingSafetyStatus.SAFE
            }

            val approvedRecommendation = InterventionRecommendation(
                techniqueId = registeredTechnique.id,
                category = registeredTechnique.category,
                title = title,
                rationale = rationale,
                protocol = protocol,
                cue = cue,
                targetMetric = targetMetric,
                durationDays = durationDays,
                expectedOutcome = expectedOutcome,
                confidence = confidence,
                safetyStatus = safetyStatus,
                personalizationReason = personalizationReason
            )

            StructuredCoachingResponse(
                responseType = CoachingResponseType.INTERVENTION,
                recommendation = approvedRecommendation,
                explanation = explanation,
                question = question,
                suggestedAction = suggestedAction,
                isApproved = true
            )
        } catch (e: Exception) {
            parseFallback(raw)
        }
    }

    private fun parseFallback(raw: String): StructuredCoachingResponse {
        val trimmed = raw.trim()
        return StructuredCoachingResponse(
            responseType = CoachingResponseType.NO_INTERVENTION,
            recommendation = null,
            explanation = if (trimmed.isNotBlank()) trimmed else "No structured intervention recommendation generated.",
            question = null,
            suggestedAction = null,
            isApproved = false,
            rejectionReason = "Malformed JSON payload; parsed as unstructured text."
        )
    }
}
