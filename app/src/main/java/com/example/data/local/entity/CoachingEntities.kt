package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.core.coaching.CoachingEvent
import com.example.core.coaching.CoachingIntervention
import com.example.core.coaching.CoachingPreference

/**
 * Room entity representing the persistence lifecycle of a coaching intervention.
 *
 * Dedicated strictly to behavioral coaching protocols; does not replace [ExperimentEntity].
 */
@Entity(tableName = "coaching_interventions")
data class CoachingInterventionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long? = null,
    val techniqueId: String,
    val category: String,
    val title: String,
    val protocol: String,
    val cue: String? = null,
    val targetMetric: String,
    val durationDays: Int,
    val status: String = "OFFERED", // OFFERED, ACCEPTED, MODIFIED, DECLINED, ACTIVE, COMPLETED, ABANDONED
    val startDate: Long = System.currentTimeMillis(),
    val endDate: Long? = null,
    val adherenceScore: Double? = null
)

/**
 * Room entity representing a discrete, consented behavioral lifecycle event.
 *
 * Holds minimal execution timestamps, status signals, or privacy-scrubbed reflections.
 * Never stores raw diary text or device identifiers.
 */
@Entity(tableName = "coaching_events")
data class CoachingEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val interventionId: Long,
    val eventType: String, // SHOWN, ACCEPTED, MODIFIED, REJECTED, EXECUTED, SKIPPED, COMPLETED, ABANDONED, USER_REFLECTED
    val timestamp: Long = System.currentTimeMillis(),
    val numericPayload: Double? = null,
    val sanitizedReflection: String? = null
)

/**
 * Room entity for user coaching settings and explicit telemetry consent state.
 *
 * [telemetryConsentGranted] defaults strictly to false.
 */
@Entity(tableName = "coaching_preferences")
data class CoachingPreferenceEntity(
    @PrimaryKey val id: Long = 1, // Singleton settings row
    val telemetryConsentGranted: Boolean = false,
    val coachingEnabled: Boolean = true,
    val coachingStyle: String = "COLLABORATIVE", // DIRECTIVE, COLLABORATIVE, SOCRATIC
    val updatedAt: Long = System.currentTimeMillis()
)

// Mapping extensions between domain models and persistence entities

fun CoachingIntervention.toEntity(
    projectId: Long? = null,
    category: String = "",
    status: String = "OFFERED",
    startDate: Long = System.currentTimeMillis(),
    id: Long = 0
): CoachingInterventionEntity = CoachingInterventionEntity(
    id = id,
    projectId = projectId,
    techniqueId = this.techniqueId,
    category = category,
    title = this.title,
    protocol = this.protocol,
    cue = this.cue,
    targetMetric = this.targetMetric,
    durationDays = this.durationDays,
    status = status,
    startDate = startDate
)

fun CoachingInterventionEntity.toDomain(): CoachingIntervention = CoachingIntervention(
    techniqueId = this.techniqueId,
    title = this.title,
    protocol = this.protocol,
    targetMetric = this.targetMetric,
    durationDays = this.durationDays,
    guardrails = emptyList(),
    cue = this.cue
)

fun CoachingEvent.toEntity(): CoachingEventEntity = CoachingEventEntity(
    id = this.id,
    interventionId = this.interventionId,
    eventType = this.eventType,
    timestamp = this.timestamp,
    numericPayload = this.numericPayload,
    sanitizedReflection = this.sanitizedReflection
)

fun CoachingEventEntity.toDomain(): CoachingEvent = CoachingEvent(
    id = this.id,
    interventionId = this.interventionId,
    eventType = this.eventType,
    timestamp = this.timestamp,
    numericPayload = this.numericPayload,
    sanitizedReflection = this.sanitizedReflection
)

fun CoachingPreferenceEntity.toDomain(): CoachingPreference = CoachingPreference(
    telemetryConsentGranted = this.telemetryConsentGranted,
    coachingEnabled = this.coachingEnabled,
    coachingStyle = this.coachingStyle,
    updatedAt = this.updatedAt
)

fun CoachingPreference.toEntity(): CoachingPreferenceEntity = CoachingPreferenceEntity(
    id = 1,
    telemetryConsentGranted = this.telemetryConsentGranted,
    coachingEnabled = this.coachingEnabled,
    coachingStyle = this.coachingStyle,
    updatedAt = this.updatedAt
)

/**
 * Room entity representing an evaluated or reported outcome of an intervention.
 */
@Entity(tableName = "coaching_outcomes")
data class CoachingOutcomeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val interventionId: Long,
    val outcomeType: String,
    val timestamp: Long = System.currentTimeMillis(),
    val targetMetric: String,
    val baselineValue: Double? = null,
    val outcomeValue: Double? = null,
    val metricChange: Double? = null,
    val adherenceScore: Double? = null,
    val userReportedEffectiveness: Double? = null,
    val confidence: Double = 0.85,
    val coachingStyle: String? = null,
    val durationDays: Int? = null,
    val userModified: Boolean = false,
    val followUpOccurred: Boolean = false
)

fun com.example.core.coaching.InterventionOutcome.toEntity(id: Long = 0): CoachingOutcomeEntity = CoachingOutcomeEntity(
    id = id,
    interventionId = this.interventionId,
    outcomeType = this.outcomeType.name,
    timestamp = this.timestamp,
    targetMetric = this.targetMetric,
    baselineValue = this.baselineValue,
    outcomeValue = this.outcomeValue,
    metricChange = this.metricChange,
    adherenceScore = this.adherenceScore,
    userReportedEffectiveness = this.userReportedEffectiveness,
    confidence = this.confidence,
    coachingStyle = this.context?.coachingStyle,
    durationDays = this.context?.durationDays,
    userModified = this.context?.userModified ?: false,
    followUpOccurred = this.context?.followUpOccurred ?: false
)

fun CoachingOutcomeEntity.toDomain(): com.example.core.coaching.InterventionOutcome = com.example.core.coaching.InterventionOutcome(
    interventionId = this.interventionId,
    outcomeType = try {
        com.example.core.coaching.InterventionOutcomeType.valueOf(this.outcomeType)
    } catch (e: Exception) {
        com.example.core.coaching.InterventionOutcomeType.NO_DATA
    },
    timestamp = this.timestamp,
    targetMetric = this.targetMetric,
    baselineValue = this.baselineValue,
    outcomeValue = this.outcomeValue,
    metricChange = this.metricChange,
    adherenceScore = this.adherenceScore,
    userReportedEffectiveness = this.userReportedEffectiveness,
    confidence = this.confidence,
    context = com.example.core.coaching.OutcomeContext(
        coachingStyle = this.coachingStyle ?: "COLLABORATIVE",
        targetMetric = this.targetMetric,
        durationDays = this.durationDays ?: 7,
        userModified = this.userModified,
        followUpOccurred = this.followUpOccurred
    )
)
