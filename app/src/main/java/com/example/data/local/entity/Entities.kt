package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.core.dmaic.DMAICPhase

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val email: String? = null,
    val beltLevel: String = "WHITE", // WHITE, YELLOW, GREEN, BLACK
    val completedProjectsCount: Int = 0,
    val totalCheckInsCount: Int = 0,
    val createdTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "domains")
data class DomainEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val iconName: String = "category",
    val colorHex: String = "#0D9488",
    val sortOrder: Int = 0
)

@Entity(tableName = "problems")
data class ProblemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val domainId: Long,
    val impact: Int, // 1 - 10
    val frequency: Int, // 1 - 10
    val urgency: Int, // 1 - 10
    val priorityScore: Double, // Calculated: (impact * frequency * urgency) / 10.0
    val status: String = "QUEUED", // QUEUED, ACTIVE_IN_PROJECT, RESOLVED, DISMISSED
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val problemStatement: String,
    val domainId: Long,
    val phase: DMAICPhase = DMAICPhase.DEFINE,
    val status: String = "ACTIVE", // ACTIVE, ON_HOLD, COMPLETED, ARCHIVED
    val ctqId: Long? = null,
    val targetOutcome: String = "",
    val createdTimestamp: Long = System.currentTimeMillis(),
    val lastUpdatedTimestamp: Long = System.currentTimeMillis(),
    val phaseHistory: String = "DEFINE:${System.currentTimeMillis()}"
)

@Entity(tableName = "ctqs")
data class CTQEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val name: String,
    val requirement: String,
    val operationalDefinition: String,
    val targetValue: Double,
    val unit: String,
    val upperSpecLimit: Double? = null,
    val lowerSpecLimit: Double? = null,
    val baselineValue: Double? = null,
    val currentValue: Double? = null
)

@Entity(tableName = "metrics")
data class MetricEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long? = null,
    val name: String,
    val unit: String,
    val type: String = "RATING_1_10", // RATING_1_10, CONTINUOUS, BOOLEAN, COUNT
    val targetValue: Double? = null,
    val isCoreDaily: Boolean = false
)

@Entity(tableName = "observations")
data class ObservationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val metricId: Long,
    val projectId: Long? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val numericValue: Double,
    val booleanValue: Boolean? = null,
    val textNote: String? = null,
    val tags: String? = null
)

@Entity(tableName = "drivers")
data class DriverEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val category: String = "Method", // Method, Environment, Tools, Energy, State, Other
    val description: String,
    val isRootCause: Boolean = false,
    val paretoCount: Int = 1
)

@Entity(tableName = "experiments")
data class ExperimentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val title: String,
    val hypothesis: String,
    val intervention: String,
    val baselineValue: Double,
    val targetValue: Double,
    val startDate: Long = System.currentTimeMillis(),
    val durationDays: Int = 7,
    val primaryMetricId: Long? = null,
    val successCriterion: String,
    val guardrails: String,
    val decision: String = "PENDING", // PENDING, KEEP, MODIFY, ABANDON, CONTINUE, INCONCLUSIVE
    val decisionNotes: String? = null
)

@Entity(tableName = "fmea_items")
data class FMEAItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val processStep: String,
    val potentialFailureMode: String,
    val potentialEffect: String,
    val severity: Int = 5, // 1 - 10
    val potentialCause: String,
    val occurrence: Int = 5, // 1 - 10
    val currentControl: String,
    val detection: Int = 5, // 1 - 10
    val rpn: Int = 125, // severity * occurrence * detection
    val recommendedAction: String = ""
)

@Entity(tableName = "control_plans")
data class ControlPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val parameterName: String,
    val targetValue: Double,
    val warningThreshold: Double,
    val controlThreshold: Double,
    val reviewFrequencyDays: Int = 7,
    val reactionPlan: String,
    val lastReviewTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "insights")
data class InsightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long? = null,
    val classification: String = "FACT", // FACT, INFERENCE, HYPOTHESIS, RECOMMENDATION
    val title: String,
    val body: String,
    val evidence: String? = null,
    val confidence: Double = 0.85,
    val createdAt: Long = System.currentTimeMillis()
)
