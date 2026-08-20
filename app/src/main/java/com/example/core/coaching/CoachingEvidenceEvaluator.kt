package com.example.core.coaching

import com.example.data.local.entity.CoachingEventEntity
import com.example.data.local.entity.CoachingInterventionEntity
import kotlin.math.abs

/**
 * Deterministic evaluator and aggregator for coaching intervention outcomes, adherence, and evidence strength.
 *
 * Enforces clean separation between adherence (did the user execute?) and effectiveness (did the metric or state improve?).
 * Strictly deterministic: identical inputs produce identical outputs without probabilistic model drift.
 */
object CoachingEvidenceEvaluator {

    /**
     * Categorizes metric change relative to baseline and optimization direction.
     */
    fun classifyMetricOutcome(
        baseline: Double,
        outcome: Double,
        direction: MetricDirection,
        targetValue: Double? = null,
        tolerance: Double = 0.01
    ): InterventionOutcomeType {
        val change = outcome - baseline
        return when (direction) {
            MetricDirection.HIGHER_IS_BETTER -> {
                when {
                    change > tolerance -> InterventionOutcomeType.IMPROVED
                    change < -tolerance -> InterventionOutcomeType.WORSENED
                    else -> InterventionOutcomeType.UNCHANGED
                }
            }
            MetricDirection.LOWER_IS_BETTER -> {
                when {
                    change < -tolerance -> InterventionOutcomeType.IMPROVED
                    change > tolerance -> InterventionOutcomeType.WORSENED
                    else -> InterventionOutcomeType.UNCHANGED
                }
            }
            MetricDirection.TARGET_RANGE -> {
                if (targetValue != null) {
                    val oldDist = abs(baseline - targetValue)
                    val newDist = abs(outcome - targetValue)
                    when {
                        newDist < oldDist - tolerance -> InterventionOutcomeType.IMPROVED
                        newDist > oldDist + tolerance -> InterventionOutcomeType.WORSENED
                        else -> InterventionOutcomeType.UNCHANGED
                    }
                } else {
                    InterventionOutcomeType.UNCHANGED
                }
            }
        }
    }

    /**
     * Maps an observation count to an [EvidenceStrength] classification.
     *
     * Thresholds (observational scaffolding, not clinical claims):
     * - INSUFFICIENT: < 2 observations
     * - LOW: 2 to 3 observations
     * - MODERATE: 4 to 6 observations
     * - STRONG: > 6 observations
     */
    fun computeEvidenceStrength(observationCount: Int): EvidenceStrength {
        return when {
            observationCount < 2 -> EvidenceStrength.INSUFFICIENT
            observationCount in 2..3 -> EvidenceStrength.LOW
            observationCount in 4..6 -> EvidenceStrength.MODERATE
            else -> EvidenceStrength.STRONG
        }
    }

    /**
     * Synthesizes an [EffectivenessSignal] from an [InterventionOutcome].
     *
     * Adherence and effectiveness are evaluated separately.
     */
    fun computeEffectivenessSignal(
        outcome: InterventionOutcome,
        direction: MetricDirection = MetricDirection.HIGHER_IS_BETTER,
        totalObservations: Int = 1
    ): EffectivenessSignal {
        val classification = if (outcome.baselineValue != null && outcome.outcomeValue != null) {
            classifyMetricOutcome(outcome.baselineValue, outcome.outcomeValue, direction)
        } else {
            outcome.outcomeType
        }

        val strength = computeEvidenceStrength(totalObservations)

        return EffectivenessSignal(
            interventionId = outcome.interventionId,
            adherenceScore = outcome.adherenceScore,
            metricChange = outcome.metricChange,
            userReportedEffectiveness = outcome.userReportedEffectiveness,
            outcomeClassification = classification,
            evidenceStrength = strength
        )
    }

    /**
     * Computes an aggregate [InterventionEvidence] record for a technique from underlying local entities.
     */
    fun aggregateInterventionEvidence(
        techniqueId: String,
        category: CoachingTechniqueCategory,
        interventions: List<CoachingInterventionEntity>,
        events: List<CoachingEventEntity>,
        outcomes: List<InterventionOutcome>
    ): InterventionEvidence {
        val filteredInterventions = interventions.filter { it.techniqueId == techniqueId }
        val filteredInterventionIds = filteredInterventions.map { it.id }.toSet()
        val filteredEvents = events.filter { it.interventionId in filteredInterventionIds }
        val filteredOutcomes = outcomes.filter { it.interventionId in filteredInterventionIds }

        var timesOffered = 0
        var timesAccepted = 0
        var timesModified = 0
        var timesDeclined = 0
        var timesCompleted = 0
        var timesAbandoned = 0

        for (i in filteredInterventions) {
            when (i.status.uppercase()) {
                "OFFERED" -> timesOffered++
                "ACCEPTED" -> timesAccepted++
                "MODIFIED" -> timesModified++
                "DECLINED" -> timesDeclined++
                "COMPLETED" -> {
                    timesAccepted++
                    timesCompleted++
                }
                "ABANDONED" -> {
                    timesAccepted++
                    timesAbandoned++
                }
                "ACTIVE" -> timesAccepted++
            }
        }

        val timesExecuted = filteredEvents.count { it.eventType.equals("EXECUTED", ignoreCase = true) }
        val timesSkipped = filteredEvents.count { it.eventType.equals("SKIPPED", ignoreCase = true) }

        val totalExecutionAttempts = timesExecuted + timesSkipped
        val averageAdherence = if (totalExecutionAttempts > 0) {
            timesExecuted.toDouble() / totalExecutionAttempts.toDouble()
        } else {
            null
        }

        var positiveOutcomes = 0
        var neutralOutcomes = 0
        var negativeOutcomes = 0
        val effectivenessValues = mutableListOf<Double>()

        for (outcome in filteredOutcomes) {
            outcome.userReportedEffectiveness?.let { effectivenessValues.add(it) }
            when (outcome.outcomeType) {
                InterventionOutcomeType.IMPROVED,
                InterventionOutcomeType.USER_REPORTED_SUCCESS,
                InterventionOutcomeType.COMPLETED -> positiveOutcomes++
                InterventionOutcomeType.UNCHANGED,
                InterventionOutcomeType.PARTIAL,
                InterventionOutcomeType.EXECUTED -> neutralOutcomes++
                InterventionOutcomeType.WORSENED,
                InterventionOutcomeType.USER_REPORTED_FAILURE,
                InterventionOutcomeType.ABANDONED,
                InterventionOutcomeType.SKIPPED -> negativeOutcomes++
                InterventionOutcomeType.NO_DATA -> {}
            }
        }

        val averageEffectiveness = if (effectivenessValues.isNotEmpty()) {
            effectivenessValues.average()
        } else {
            null
        }

        val observationCount = filteredOutcomes.size.coerceAtLeast(filteredInterventions.size)
        val evidenceStrength = computeEvidenceStrength(observationCount)

        return InterventionEvidence(
            techniqueId = techniqueId,
            category = category,
            timesOffered = timesOffered,
            timesAccepted = timesAccepted,
            timesModified = timesModified,
            timesDeclined = timesDeclined,
            timesExecuted = timesExecuted,
            timesSkipped = timesSkipped,
            timesCompleted = timesCompleted,
            timesAbandoned = timesAbandoned,
            averageAdherence = averageAdherence,
            averageEffectiveness = averageEffectiveness,
            positiveOutcomes = positiveOutcomes,
            neutralOutcomes = neutralOutcomes,
            negativeOutcomes = negativeOutcomes,
            evidenceStrength = evidenceStrength
        )
    }

    /**
     * Derives a user-specific summary of evidence for a given technique.
     */
    fun aggregateUserTechniqueEvidence(
        techniqueId: String,
        interventions: List<CoachingInterventionEntity>,
        events: List<CoachingEventEntity>,
        outcomes: List<InterventionOutcome>
    ): UserTechniqueEvidence {
        val filteredInterventions = interventions.filter { it.techniqueId == techniqueId }
        val filteredInterventionIds = filteredInterventions.map { it.id }.toSet()
        val filteredEvents = events.filter { it.interventionId in filteredInterventionIds }
        val filteredOutcomes = outcomes.filter { it.interventionId in filteredInterventionIds }

        val timesExecuted = filteredEvents.count { it.eventType.equals("EXECUTED", ignoreCase = true) }
        val timesSkipped = filteredEvents.count { it.eventType.equals("SKIPPED", ignoreCase = true) }
        val totalAttempts = timesExecuted + timesSkipped
        val averageAdherence = if (totalAttempts > 0) timesExecuted.toDouble() / totalAttempts.toDouble() else null

        var successful = 0
        var unsuccessful = 0
        val effectivenessScores = mutableListOf<Double>()

        for (o in filteredOutcomes) {
            o.userReportedEffectiveness?.let { effectivenessScores.add(it) }
            when (o.outcomeType) {
                InterventionOutcomeType.IMPROVED,
                InterventionOutcomeType.USER_REPORTED_SUCCESS,
                InterventionOutcomeType.COMPLETED -> successful++
                InterventionOutcomeType.WORSENED,
                InterventionOutcomeType.USER_REPORTED_FAILURE,
                InterventionOutcomeType.ABANDONED -> unsuccessful++
                else -> {}
            }
        }

        val averageEffectiveness = if (effectivenessScores.isNotEmpty()) effectivenessScores.average() else null
        val totalObservations = filteredOutcomes.size.coerceAtLeast(filteredInterventions.size)
        val lastUsedAt = filteredInterventions.maxOfOrNull { it.startDate }

        return UserTechniqueEvidence(
            techniqueId = techniqueId,
            observations = totalObservations,
            successfulOutcomes = successful,
            unsuccessfulOutcomes = unsuccessful,
            averageAdherence = averageAdherence,
            averageEffectiveness = averageEffectiveness,
            lastUsedAt = lastUsedAt,
            evidenceStrength = computeEvidenceStrength(totalObservations)
        )
    }
}
