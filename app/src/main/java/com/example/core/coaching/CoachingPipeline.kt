package com.example.core.coaching

import com.example.data.repository.CoachingRepository

/**
 * End-to-end deterministic coaching pipeline coordinating strategy selection, candidate formulation,
 * safety validation, conversational presentation contracts, and user decision persistence.
 *
 * Enforces clean separation between intelligence, policy, presentation, and persistence.
 */
object CoachingPipeline {

    /**
     * Evaluates context and formulates a candidate [StructuredCoachingResponse].
     */
    fun evaluateAndFormulate(
        context: CoachingContext,
        preference: CoachingPreference = CoachingPreference(),
        activeInterventionCount: Int = 0,
        recentAdherence: Double? = null,
        orchestrator: CoachingOrchestrator = CoachingOrchestrator,
        registry: CoachingStrategyRegistry = CoachingStrategyRegistry
    ): StructuredCoachingResponse {
        // 1. Authoritative Safety Pre-Check via CoachingSafetyPolicy
        val safetyResult = CoachingSafetyPolicy.evaluate(context)
        if (!safetyResult.allowed) {
            return StructuredCoachingResponse(
                responseType = CoachingResponseType.NO_INTERVENTION,
                recommendation = null,
                explanation = "Behavioral coaching paused for safety reasons.",
                isApproved = false,
                rejectionReason = safetyResult.reason
            )
        }

        // 2. Strategy Orchestration
        val decision = orchestrator.orchestrate(context, registry)
        if (!decision.shouldCoach || decision.primaryTechniqueId == null) {
            return StructuredCoachingResponse(
                responseType = CoachingResponseType.NO_INTERVENTION,
                recommendation = null,
                explanation = decision.selectionReason,
                question = null,
                suggestedAction = null,
                isApproved = true
            )
        }

        val technique = registry.findById(decision.primaryTechniqueId)
        if (technique == null) {
            return StructuredCoachingResponse(
                responseType = CoachingResponseType.NO_INTERVENTION,
                recommendation = null,
                explanation = "Selected technique '${decision.primaryTechniqueId}' could not be resolved.",
                isApproved = false,
                rejectionReason = "Unresolved technique ID."
            )
        }

        // Formulate Candidate Recommendation
        val targetMetric = context.relevantMetricName
            ?: context.projectContext?.ctqRequirement?.takeIf { it.isNotBlank() }
            ?: "Daily Consistency Score"

        val style = preference.coachingStyle.uppercase()
        val personalizationReason = buildPersonalizationReason(style, activeInterventionCount, recentAdherence)

        val (title, protocol, cue, duration, question) = formulateTechniqueDetails(
            technique = technique,
            targetMetric = targetMetric,
            style = style
        )

        val recommendation = InterventionRecommendation(
            techniqueId = technique.id,
            category = technique.category,
            title = title,
            rationale = "Targeted ${technique.displayName} protocol to reduce behavioral friction.",
            protocol = protocol,
            cue = cue,
            targetMetric = targetMetric,
            durationDays = duration,
            expectedOutcome = "Measurable reduction in process variance and stable execution.",
            confidence = 0.88,
            safetyStatus = if (safetyResult.requiresCaution) CoachingSafetyStatus.CAUTION else CoachingSafetyStatus.SAFE,
            personalizationReason = personalizationReason
        )

        return StructuredCoachingResponse(
            responseType = CoachingResponseType.INTERVENTION,
            recommendation = recommendation,
            explanation = "Based on your current progress, a focused ${technique.displayName.lowercase()} protocol is recommended.",
            question = question,
            suggestedAction = "Would you like to try this for $duration days?",
            isApproved = true
        )
    }

    /**
     * Translates a domain recommendation into an [AashanPresentationCard] for conversational presentation.
     */
    fun buildPresentationCard(recommendation: InterventionRecommendation): AashanPresentationCard {
        return AashanPresentationCard(
            headline = "Suggested Practice: ${recommendation.title}",
            techniqueDisplayName = recommendation.category.name.replace("_", " "),
            protocol = recommendation.protocol,
            cue = recommendation.cue,
            durationDays = recommendation.durationDays,
            targetMetric = recommendation.targetMetric,
            followUpQuestion = "Would you like to accept this protocol, adapt it, or decline?",
            allowedActions = listOf("ACCEPT", "MODIFY", "DECLINE")
        )
    }

    /**
     * Persists the user's explicit decision regarding a candidate intervention.
     */
    suspend fun handleUserDecision(
        recommendation: InterventionRecommendation,
        decision: UserInterventionDecision,
        projectId: Long? = null,
        repository: CoachingRepository
    ): Long {
        val status = when (decision) {
            UserInterventionDecision.ACCEPT -> "ACCEPTED"
            UserInterventionDecision.MODIFY -> "MODIFIED"
            UserInterventionDecision.DECLINE -> "DECLINED"
        }

        val intervention = CoachingIntervention(
            techniqueId = recommendation.techniqueId,
            title = recommendation.title,
            protocol = recommendation.protocol,
            targetMetric = recommendation.targetMetric,
            durationDays = recommendation.durationDays,
            guardrails = emptyList(),
            cue = recommendation.cue
        )

        val interventionId = repository.recordIntervention(
            intervention = intervention,
            projectId = projectId,
            status = status
        )

        // Record consented event if telemetry is enabled
        if (repository.isTelemetryConsentGranted()) {
            val eventType = when (decision) {
                UserInterventionDecision.ACCEPT -> "ACCEPTED"
                UserInterventionDecision.MODIFY -> "MODIFIED"
                UserInterventionDecision.DECLINE -> "REJECTED"
            }
            repository.recordEvent(
                interventionId = interventionId,
                eventType = eventType,
                rawReflection = "User selected $status for ${recommendation.title}"
            )
        }

        return interventionId
    }

    private fun buildPersonalizationReason(
        style: String,
        activeCount: Int,
        recentAdherence: Double?
    ): String {
        val adherenceNote = recentAdherence?.let { " Recent adherence: ${(it * 100).toInt()}%." } ?: ""
        val activeNote = if (activeCount > 0) " (1 of ${activeCount + 1} active/candidate practices)" else ""
        return "Tailored using $style coaching style.$adherenceNote$activeNote"
    }

    private data class FormulatedDetails(
        val title: String,
        val protocol: String,
        val cue: String?,
        val durationDays: Int,
        val question: String
    )

    private fun formulateTechniqueDetails(
        technique: CoachingTechnique,
        targetMetric: String,
        style: String
    ): FormulatedDetails {
        return when (technique.id) {
            "IMPLEMENTATION_PLANNING" -> FormulatedDetails(
                title = "Implementation Anchor",
                protocol = "When cue occurs, execute 5 minutes of focused preparation for $targetMetric.",
                cue = "Specific daily context anchor",
                durationDays = 7,
                question = if (style == "SOCRATIC") "Where in your daily routine would this anchor fit best?" else "Does this implementation plan fit your schedule?"
            )
            "BEHAVIORAL_ACTIVATION" -> FormulatedDetails(
                title = "Micro-Start Initiation",
                protocol = "Commit to just 2 minutes of $targetMetric initiation to break friction.",
                cue = "When feeling start resistance",
                durationDays = 5,
                question = "Can you commit to a 2-minute start today?"
            )
            "COGNITIVE_REFRAMING" -> FormulatedDetails(
                title = "Variance Reinterpretation",
                protocol = "Record missed days as process variance data rather than personal failure.",
                cue = "Upon noticing friction or missed target",
                durationDays = 7,
                question = "What environmental factor influenced today's result?"
            )
            "SOCRATIC_CLARIFICATION" -> FormulatedDetails(
                title = "Goal Clarification Exercise",
                protocol = "Define one explicit measurable unit and time boundary for $targetMetric.",
                cue = "Before starting next cycle",
                durationDays = 3,
                question = "How will you know unequivocally that this target succeeded?"
            )
            "MOTIVATIONAL_REFLECTION" -> FormulatedDetails(
                title = "Value Alignment Check-in",
                protocol = "Reflect on how improving $targetMetric connects to your core continuous improvement goals.",
                cue = "Weekly review or low adherence",
                durationDays = 7,
                question = "Why is making progress on $targetMetric meaningful to you?"
            )
            "BOUNDED_EXPERIMENT" -> FormulatedDetails(
                title = "7-Day Bounded Experiment",
                protocol = "Test isolated change for 7 days while tracking $targetMetric with fixed guardrails.",
                cue = "Daily experiment window",
                durationDays = 7,
                question = "Are you ready to run this 7-day trial?"
            )
            else -> FormulatedDetails(
                title = "${technique.displayName} Practice",
                protocol = "Apply standard ${technique.displayName} protocol for $targetMetric.",
                cue = null,
                durationDays = 7,
                question = "Does this practice feel manageable?"
            )
        }
    }
}
