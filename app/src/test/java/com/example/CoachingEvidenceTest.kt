package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.coaching.*
import com.example.data.local.LifeSigmaDatabase
import com.example.data.repository.CoachingRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CoachingEvidenceTest {

    private lateinit var db: LifeSigmaDatabase
    private lateinit var repository: CoachingRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = LifeSigmaDatabase.createInMemory(context)
        repository = CoachingRepository(db.coachingDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    // --- 1. Metric Direction Tests ---

    @Test
    fun testMetricDirectionHigherIsBetter() {
        assertEquals(
            InterventionOutcomeType.IMPROVED,
            CoachingEvidenceEvaluator.classifyMetricOutcome(5.0, 7.5, MetricDirection.HIGHER_IS_BETTER)
        )
        assertEquals(
            InterventionOutcomeType.WORSENED,
            CoachingEvidenceEvaluator.classifyMetricOutcome(7.5, 5.0, MetricDirection.HIGHER_IS_BETTER)
        )
        assertEquals(
            InterventionOutcomeType.UNCHANGED,
            CoachingEvidenceEvaluator.classifyMetricOutcome(6.0, 6.0, MetricDirection.HIGHER_IS_BETTER)
        )
    }

    @Test
    fun testMetricDirectionLowerIsBetter() {
        // e.g. Sleep onset latency in minutes (lower is better)
        assertEquals(
            InterventionOutcomeType.IMPROVED,
            CoachingEvidenceEvaluator.classifyMetricOutcome(45.0, 15.0, MetricDirection.LOWER_IS_BETTER)
        )
        assertEquals(
            InterventionOutcomeType.WORSENED,
            CoachingEvidenceEvaluator.classifyMetricOutcome(15.0, 45.0, MetricDirection.LOWER_IS_BETTER)
        )
        assertEquals(
            InterventionOutcomeType.UNCHANGED,
            CoachingEvidenceEvaluator.classifyMetricOutcome(20.0, 20.0, MetricDirection.LOWER_IS_BETTER)
        )
    }

    @Test
    fun testMetricDirectionTargetRange() {
        // Target: 8.0 hours
        // Baseline 6.0 (dist 2.0) -> Outcome 7.5 (dist 0.5) -> IMPROVED
        assertEquals(
            InterventionOutcomeType.IMPROVED,
            CoachingEvidenceEvaluator.classifyMetricOutcome(6.0, 7.5, MetricDirection.TARGET_RANGE, targetValue = 8.0)
        )
        // Baseline 7.5 (dist 0.5) -> Outcome 5.0 (dist 3.0) -> WORSENED
        assertEquals(
            InterventionOutcomeType.WORSENED,
            CoachingEvidenceEvaluator.classifyMetricOutcome(7.5, 5.0, MetricDirection.TARGET_RANGE, targetValue = 8.0)
        )
    }

    // --- 2. Adherence Separated from Effectiveness ---

    @Test
    fun testHighAdherenceWithNoImprovementDoesNotEqualSuccess() {
        // User perfectly followed intervention (adherence = 1.0), but metric stayed 6.0 -> 6.0
        val outcome = InterventionOutcome(
            interventionId = 1L,
            outcomeType = InterventionOutcomeType.UNCHANGED,
            targetMetric = "Energy",
            baselineValue = 6.0,
            outcomeValue = 6.0,
            adherenceScore = 1.0,
            userReportedEffectiveness = 0.3
        )

        val signal = CoachingEvidenceEvaluator.computeEffectivenessSignal(
            outcome,
            direction = MetricDirection.HIGHER_IS_BETTER
        )

        assertEquals(1.0, signal.adherenceScore ?: 0.0, 0.001)
        assertEquals(0.0, signal.metricChange ?: 0.0, 0.001)
        assertEquals(InterventionOutcomeType.UNCHANGED, signal.outcomeClassification)
        assertEquals(0.3, signal.userReportedEffectiveness ?: 0.0, 0.001)
    }

    @Test
    fun testModerateAdherenceWithStrongImprovementProducesPositiveSignal() {
        // User partially followed (adherence = 0.5), but metric moved 5.0 -> 8.5
        val outcome = InterventionOutcome(
            interventionId = 2L,
            outcomeType = InterventionOutcomeType.IMPROVED,
            targetMetric = "Energy",
            baselineValue = 5.0,
            outcomeValue = 8.5,
            adherenceScore = 0.5,
            userReportedEffectiveness = 0.9
        )

        val signal = CoachingEvidenceEvaluator.computeEffectivenessSignal(
            outcome,
            direction = MetricDirection.HIGHER_IS_BETTER
        )

        assertEquals(0.5, signal.adherenceScore ?: 0.0, 0.001)
        assertEquals(3.5, signal.metricChange ?: 0.0, 0.001)
        assertEquals(InterventionOutcomeType.IMPROVED, signal.outcomeClassification)
        assertEquals(0.9, signal.userReportedEffectiveness ?: 0.0, 0.001)
    }

    // --- 3. Evidence Strength Scaffolding Thresholds ---

    @Test
    fun testEvidenceStrengthThresholds() {
        assertEquals(EvidenceStrength.INSUFFICIENT, CoachingEvidenceEvaluator.computeEvidenceStrength(0))
        assertEquals(EvidenceStrength.INSUFFICIENT, CoachingEvidenceEvaluator.computeEvidenceStrength(1))
        assertEquals(EvidenceStrength.LOW, CoachingEvidenceEvaluator.computeEvidenceStrength(2))
        assertEquals(EvidenceStrength.LOW, CoachingEvidenceEvaluator.computeEvidenceStrength(3))
        assertEquals(EvidenceStrength.MODERATE, CoachingEvidenceEvaluator.computeEvidenceStrength(4))
        assertEquals(EvidenceStrength.MODERATE, CoachingEvidenceEvaluator.computeEvidenceStrength(6))
        assertEquals(EvidenceStrength.STRONG, CoachingEvidenceEvaluator.computeEvidenceStrength(7))
        assertEquals(EvidenceStrength.STRONG, CoachingEvidenceEvaluator.computeEvidenceStrength(20))
    }

    // --- 4. Evidence Aggregation Determinism ---

    @Test
    fun testDeterministicInterventionEvidenceAggregation() = runBlocking {
        repository.setTelemetryConsent(true)

        val intervention = CoachingIntervention(
            techniqueId = "IMPLEMENTATION_PLANNING",
            title = "Night Habit",
            protocol = "Dock phone",
            targetMetric = "Latency",
            durationDays = 7
        )

        val id = repository.recordIntervention(intervention, status = "COMPLETED")
        repository.recordEvent(id, "EXECUTED")
        repository.recordEvent(id, "EXECUTED")
        repository.recordEvent(id, "EXECUTED")
        repository.recordEvent(id, "SKIPPED") // 3 executed, 1 skipped -> adherence = 0.75

        val outcome = InterventionOutcome(
            interventionId = id,
            outcomeType = InterventionOutcomeType.IMPROVED,
            targetMetric = "Latency",
            baselineValue = 45.0,
            outcomeValue = 15.0,
            adherenceScore = 0.75,
            userReportedEffectiveness = 0.9
        )
        repository.recordOutcome(outcome)

        val evidence = repository.getTechniqueEvidence(
            techniqueId = "IMPLEMENTATION_PLANNING",
            category = CoachingTechniqueCategory.IMPLEMENTATION_PLANNING
        )

        assertEquals("IMPLEMENTATION_PLANNING", evidence.techniqueId)
        assertEquals(1, evidence.timesCompleted)
        assertEquals(3, evidence.timesExecuted)
        assertEquals(1, evidence.timesSkipped)
        assertEquals(0.75, evidence.averageAdherence ?: 0.0, 0.001)
        assertEquals(1, evidence.positiveOutcomes)
        assertEquals(0, evidence.negativeOutcomes)
        assertEquals(0.9, evidence.averageEffectiveness ?: 0.0, 0.001)
    }

    // --- 5. User-Specific Technique Evidence ---

    @Test
    fun testUserTechniqueEvidenceAggregation() = runBlocking {
        repository.setTelemetryConsent(true)

        val id1 = repository.recordIntervention(
            CoachingIntervention("BEHAVIORAL_ACTIVATION", "I1", "P1", "M1", 5),
            status = "COMPLETED"
        )
        val id2 = repository.recordIntervention(
            CoachingIntervention("BEHAVIORAL_ACTIVATION", "I2", "P2", "M2", 5),
            status = "ABANDONED"
        )

        repository.recordEvent(id1, "EXECUTED")
        repository.recordEvent(id2, "SKIPPED")

        repository.recordOutcome(
            InterventionOutcome(id1, InterventionOutcomeType.IMPROVED, targetMetric = "M1", userReportedEffectiveness = 0.8)
        )
        repository.recordOutcome(
            InterventionOutcome(id2, InterventionOutcomeType.WORSENED, targetMetric = "M2", userReportedEffectiveness = 0.2)
        )

        val userEvidence = repository.getUserTechniqueEvidence("BEHAVIORAL_ACTIVATION")
        assertEquals("BEHAVIORAL_ACTIVATION", userEvidence.techniqueId)
        assertEquals(2, userEvidence.observations)
        assertEquals(1, userEvidence.successfulOutcomes)
        assertEquals(1, userEvidence.unsuccessfulOutcomes)
        assertEquals(0.5, userEvidence.averageAdherence ?: 0.0, 0.001)
        assertEquals(0.5, userEvidence.averageEffectiveness ?: 0.0, 0.001) // (0.8 + 0.2) / 2
        assertEquals(EvidenceStrength.LOW, userEvidence.evidenceStrength) // 2 observations -> LOW
    }

    // --- 6. Consent Enforcement on Outcome Persistence ---

    @Test
    fun testOutcomePersistenceBlockedWhenConsentIsFalse() = runBlocking {
        repository.setTelemetryConsent(false)
        assertFalse(repository.isTelemetryConsentGranted())

        val outcome = InterventionOutcome(
            interventionId = 99L,
            outcomeType = InterventionOutcomeType.IMPROVED,
            targetMetric = "Focus"
        )

        val outcomeId = repository.recordOutcome(outcome)
        assertNull(outcomeId)

        val retrieved = repository.getOutcomesForIntervention(99L)
        assertTrue(retrieved.isEmpty())
    }

    @Test
    fun testOutcomePersistenceSucceedsWhenConsentIsTrue() = runBlocking {
        repository.setTelemetryConsent(true)
        assertTrue(repository.isTelemetryConsentGranted())

        val outcome = InterventionOutcome(
            interventionId = 99L,
            outcomeType = InterventionOutcomeType.IMPROVED,
            targetMetric = "Focus",
            baselineValue = 5.0,
            outcomeValue = 8.0,
            adherenceScore = 0.85,
            userReportedEffectiveness = 0.95
        )

        val outcomeId = repository.recordOutcome(outcome)
        assertNotNull(outcomeId)

        val retrieved = repository.getOutcomesForIntervention(99L)
        assertEquals(1, retrieved.size)
        assertEquals(InterventionOutcomeType.IMPROVED, retrieved[0].outcomeType)
        assertEquals(3.0, retrieved[0].metricChange ?: 0.0, 0.001)
        assertEquals(0.95, retrieved[0].userReportedEffectiveness ?: 0.0, 0.001)
    }

    // --- 7. Database Migration 2 -> 3 Execution ---

    @Test
    fun testMigration2To3Execution() {
        val dbHelper = db.openHelper.writableDatabase
        LifeSigmaDatabase.MIGRATION_2_3.migrate(dbHelper)

        val cursor = dbHelper.query("SELECT count(*) FROM coaching_outcomes")
        cursor.moveToFirst()
        assertEquals(0, cursor.getInt(0))
        cursor.close()
    }
}
