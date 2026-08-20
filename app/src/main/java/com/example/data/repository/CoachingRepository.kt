package com.example.data.repository

import com.example.core.coaching.*
import com.example.data.local.dao.CoachingDao
import com.example.data.local.entity.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Repository coordinating local persistence and deterministic aggregation of behavioral coaching data.
 *
 * Enforces explicit telemetry consent and privacy sanitization boundaries before persisting
 * any behavioral lifecycle event or user reflection.
 *
 * Completely decoupled from Gemini, Firebase, and external network telemetry.
 */
class CoachingRepository(
    private val coachingDao: CoachingDao
) {

    /**
     * Reads current coaching preferences. Defaults to telemetryConsentGranted = false.
     */
    suspend fun getPreferences(): CoachingPreference {
        val entity = coachingDao.getPreferences() ?: CoachingPreferenceEntity()
        return entity.toDomain()
    }

    /**
     * Observable stream of coaching preferences.
     */
    fun getPreferencesFlow(): Flow<CoachingPreference> {
        return coachingDao.getPreferencesFlow().map { entity ->
            (entity ?: CoachingPreferenceEntity()).toDomain()
        }
    }

    /**
     * Updates coaching preferences and consent state.
     */
    suspend fun updatePreferences(preference: CoachingPreference) {
        coachingDao.upsertPreferences(preference.toEntity())
    }

    /**
     * Explicitly updates the user's behavioral telemetry consent.
     */
    suspend fun setTelemetryConsent(granted: Boolean) {
        val current = getPreferences()
        updatePreferences(current.copy(telemetryConsentGranted = granted))
    }

    /**
     * Returns true only if the user has explicitly opted into behavioral telemetry.
     */
    suspend fun isTelemetryConsentGranted(): Boolean {
        return coachingDao.getPreferences()?.telemetryConsentGranted ?: false
    }

    /**
     * Persists a proposed or active coaching intervention protocol.
     */
    suspend fun recordIntervention(
        intervention: CoachingIntervention,
        projectId: Long? = null,
        status: String = "OFFERED"
    ): Long {
        val entity = intervention.toEntity(
            projectId = projectId,
            category = "",
            status = status,
            startDate = System.currentTimeMillis()
        )
        return coachingDao.insertIntervention(entity)
    }

    /**
     * Updates an intervention's lifecycle status, end date, or adherence score.
     */
    suspend fun updateInterventionStatus(
        interventionId: Long,
        newStatus: String,
        endDate: Long? = null,
        adherence: Double? = null
    ) {
        val existing = coachingDao.getInterventionById(interventionId) ?: return
        coachingDao.updateIntervention(
            existing.copy(
                status = newStatus,
                endDate = endDate ?: existing.endDate,
                adherenceScore = adherence ?: existing.adherenceScore
            )
        )
    }

    suspend fun getInterventionById(id: Long): CoachingInterventionEntity? {
        return coachingDao.getInterventionById(id)
    }

    suspend fun getActiveInterventions(): List<CoachingInterventionEntity> {
        return coachingDao.getActiveInterventions()
    }

    fun getActiveInterventionsFlow(): Flow<List<CoachingInterventionEntity>> {
        return coachingDao.getActiveInterventionsFlow()
    }

    suspend fun getInterventionsForProject(projectId: Long): List<CoachingInterventionEntity> {
        return coachingDao.getInterventionsForProject(projectId)
    }

    /**
     * Records a behavioral lifecycle event IF AND ONLY IF telemetry consent is explicitly granted.
     *
     * Sanitizes any accompanying reflection note via [CoachingPrivacyPolicy].
     * Returns the generated event ID, or null if telemetry consent is disabled.
     */
    suspend fun recordEvent(
        interventionId: Long,
        eventType: String,
        numericPayload: Double? = null,
        rawReflection: String? = null
    ): Long? {
        // Hard consent boundary: fail safely if telemetry is not consented
        if (!isTelemetryConsentGranted()) {
            return null
        }

        // Privacy sanitization for reflections
        val sanitizedReflection = rawReflection?.let { raw ->
            val context = CoachingContext(userQuery = raw)
            val privacyResult = CoachingPrivacyPolicy.sanitize(context, hasExplicitTelemetryConsent = true)
            privacyResult.sanitizedContext.userQuery
        }

        val eventEntity = CoachingEventEntity(
            interventionId = interventionId,
            eventType = eventType,
            timestamp = System.currentTimeMillis(),
            numericPayload = numericPayload,
            sanitizedReflection = sanitizedReflection
        )

        return coachingDao.insertEvent(eventEntity)
    }

    suspend fun getEventsForIntervention(interventionId: Long): List<CoachingEventEntity> {
        return coachingDao.getEventsForIntervention(interventionId)
    }

    suspend fun getActiveInterventionCount(): Int {
        return coachingDao.getActiveInterventionCount()
    }

    /**
     * Computes recent adherence rate from consented execution events.
     * Returns null if telemetry consent is false or no events exist.
     */
    suspend fun getRecentAdherenceSummary(): Double? {
        if (!isTelemetryConsentGranted()) return null

        val executed = coachingDao.countEventsByType("EXECUTED")
        val skipped = coachingDao.countEventsByType("SKIPPED")
        val total = executed + skipped
        return if (total > 0) executed.toDouble() / total.toDouble() else null
    }

    /**
     * Builds an aggregate, privacy-safe summary of consented coaching telemetry.
     * Returns null if telemetry consent is not granted.
     */
    suspend fun buildCoachingTelemetrySummary(): CoachingTelemetrySummary? {
        if (!isTelemetryConsentGranted()) return null

        val executed = coachingDao.countEventsByType("EXECUTED")
        val skipped = coachingDao.countEventsByType("SKIPPED")
        val total = executed + skipped
        val adherence = if (total > 0) executed.toDouble() / total.toDouble() else null

        val activeCount = coachingDao.getActiveInterventionCount()
        val completedCount = coachingDao.getCompletedInterventionCount()

        return CoachingTelemetrySummary(
            recentAdherenceRate = adherence,
            activeInterventionCount = activeCount,
            completedInterventionCount = completedCount,
            skippedInterventionCount = skipped
        )
    }

    // --- Phase 5H: Outcomes & Evidence Aggregation ---

    /**
     * Persists an evaluated intervention outcome if telemetry consent is granted.
     * Fails safely (returns null) when telemetry consent is disabled.
     */
    suspend fun recordOutcome(outcome: InterventionOutcome): Long? {
        if (!isTelemetryConsentGranted()) return null
        return coachingDao.insertOutcome(outcome.toEntity())
    }

    suspend fun getOutcomesForIntervention(interventionId: Long): List<InterventionOutcome> {
        return coachingDao.getOutcomesForIntervention(interventionId).map { it.toDomain() }
    }

    suspend fun getAllOutcomes(): List<InterventionOutcome> {
        return coachingDao.getAllOutcomes().map { it.toDomain() }
    }

    /**
     * Produces aggregate evidence for a technique across local history.
     */
    suspend fun getTechniqueEvidence(
        techniqueId: String,
        category: CoachingTechniqueCategory = CoachingTechniqueCategory.IMPLEMENTATION_PLANNING
    ): InterventionEvidence {
        val interventions = coachingDao.getAllInterventions()
        val events = coachingDao.getAllEvents()
        val outcomes = getAllOutcomes()
        return CoachingEvidenceEvaluator.aggregateInterventionEvidence(
            techniqueId = techniqueId,
            category = category,
            interventions = interventions,
            events = events,
            outcomes = outcomes
        )
    }

    /**
     * Produces user-specific evidence for a technique.
     */
    suspend fun getUserTechniqueEvidence(techniqueId: String): UserTechniqueEvidence {
        val interventions = coachingDao.getAllInterventions()
        val events = coachingDao.getAllEvents()
        val outcomes = getAllOutcomes()
        return CoachingEvidenceEvaluator.aggregateUserTechniqueEvidence(
            techniqueId = techniqueId,
            interventions = interventions,
            events = events,
            outcomes = outcomes
        )
    }
}
