package com.example

import com.example.core.ai.MinimalProjectContext
import com.example.core.coaching.*
import org.junit.Assert.*
import org.junit.Test

class CoachingDomainTest {

    private val sampleProjectContext = MinimalProjectContext(
        projectId = 1L,
        projectTitle = "Sleep Consistency & Morning Energy",
        domain = "Sleep & Recovery",
        phase = "IMPROVE",
        ctqRequirement = "Morning energy >= 7.0/10",
        ctqTarget = 7.5,
        baselineMean = 5.8,
        currentMean = 6.4,
        observationCount = 14,
        activeExperimentHypothesis = "Dock phone outside bedroom at 10:00 PM",
        activeExperimentDecision = "PENDING",
        recentMetricAverages = mapOf("Morning Energy" to 6.4, "Sleep Hours" to 7.2),
        topRootCauses = listOf("Late screen time past 10:15 PM"),
        controlLimits = "Target: 7.5, Warning: 6.2, Control: 5.5"
    )

    // A. CoachingTechniqueCategory contains exactly the intended initial categories.
    @Test
    fun testCoachingTechniqueCategoryExactInitialEntries() {
        val expectedCategories = setOf(
            CoachingTechniqueCategory.GOAL_CLARIFICATION,
            CoachingTechniqueCategory.IMPLEMENTATION_PLANNING,
            CoachingTechniqueCategory.FRICTION_RESOLUTION,
            CoachingTechniqueCategory.MOMENTUM_ACTIVATION,
            CoachingTechniqueCategory.BOUNDED_EXPERIMENTATION,
            CoachingTechniqueCategory.REFLECTIVE_SYNTHESIS
        )

        val actualCategories = CoachingTechniqueCategory.values().toSet()
        assertEquals(expectedCategories, actualCategories)
        assertEquals(6, actualCategories.size)
    }

    // B. CoachingContext representation tests
    @Test
    fun testCoachingContextGeneralQueryWithoutProject() {
        val context = CoachingContext(
            userQuery = "How can I build better daily habits in general?"
        )

        assertEquals("How can I build better daily habits in general?", context.userQuery)
        assertNull(context.projectContext)
        assertNull(context.recentAdherenceSummary)
        assertEquals(0, context.activeInterventionCount)
        assertNull(context.coachingStylePreference)
        assertNull(context.detectedFriction)
        assertNull(context.relevantMetricName)
        assertFalse(context.hasActiveProject)
    }

    @Test
    fun testCoachingContextWithActiveLifeSigmaProject() {
        val context = CoachingContext(
            userQuery = "I keep delaying my bedtime when I get late emails.",
            projectContext = sampleProjectContext,
            recentAdherenceSummary = 0.85,
            activeInterventionCount = 1,
            coachingStylePreference = "COLLABORATIVE",
            detectedFriction = "Evening notification interruptions",
            relevantMetricName = "Bedtime Variance"
        )

        assertEquals("I keep delaying my bedtime when I get late emails.", context.userQuery)
        assertNotNull(context.projectContext)
        assertEquals(1L, context.projectContext?.projectId)
        assertEquals("Sleep Consistency & Morning Energy", context.projectContext?.projectTitle)
        assertEquals(0.85, context.recentAdherenceSummary!!, 0.001)
        assertEquals(1, context.activeInterventionCount)
        assertEquals("COLLABORATIVE", context.coachingStylePreference)
        assertEquals("Evening notification interruptions", context.detectedFriction)
        assertEquals("Bedtime Variance", context.relevantMetricName)
        assertTrue(context.hasActiveProject)
    }

    @Test
    fun testCoachingContextWithInactiveProjectContext() {
        val inactiveProject = sampleProjectContext.copy(projectId = 0L)
        val context = CoachingContext(
            userQuery = "What should I focus on?",
            projectContext = inactiveProject
        )

        assertFalse(context.hasActiveProject)
    }

    // C. CoachingIntervention representation tests
    @Test
    fun testCoachingInterventionSimpleImplementationIntention() {
        val intervention = CoachingIntervention(
            techniqueId = "IMPLEMENTATION_INTENTION_01",
            title = "10:00 PM Phone Docking Cue",
            protocol = "When 10:00 PM alarm sounds, dock phone on hallway charger and open reading book.",
            targetMetric = "Bedtime Consistency",
            durationDays = 7,
            cue = "10:00 PM Alarm Notification"
        )

        assertEquals("IMPLEMENTATION_INTENTION_01", intervention.techniqueId)
        assertEquals("10:00 PM Phone Docking Cue", intervention.title)
        assertEquals("When 10:00 PM alarm sounds, dock phone on hallway charger and open reading book.", intervention.protocol)
        assertEquals("Bedtime Consistency", intervention.targetMetric)
        assertEquals(7, intervention.durationDays)
        assertEquals("10:00 PM Alarm Notification", intervention.cue)
        assertTrue(intervention.guardrails.isEmpty())
    }

    @Test
    fun testCoachingInterventionWithExplicitGuardrails() {
        val guardrails = listOf(
            "Do not sacrifice sleep below 7 hours.",
            "Abort protocol if evening anxiety increases."
        )

        val intervention = CoachingIntervention(
            techniqueId = "BEHAVIORAL_ACTIVATION_01",
            title = "Morning Sunlight Protocol",
            protocol = "Step outside within 15 minutes of waking for 5 minutes of ambient light.",
            targetMetric = "Morning Energy",
            durationDays = 5,
            guardrails = guardrails
        )

        assertEquals(2, intervention.guardrails.size)
        assertEquals("Do not sacrifice sleep below 7 hours.", intervention.guardrails[0])
        assertNull(intervention.cue)
    }

    @Test
    fun testCoachingInterventionWithoutOptionalFields() {
        val intervention = CoachingIntervention(
            techniqueId = "SOCRATIC_CLARIFICATION",
            title = "Define Done Criteria",
            protocol = "Write 3 bullet points defining 'Workday Complete' before 6:00 PM.",
            targetMetric = "Shutdown Time",
            durationDays = 3
        )

        assertNull(intervention.cue)
        assertTrue(intervention.guardrails.isEmpty())
        assertEquals(3, intervention.durationDays)
    }

    // D. CoachingOutcome representation tests
    @Test
    fun testCoachingOutcomeWithBaselineAndPostMeasurement() {
        val outcome = CoachingOutcome(
            baselineValue = 5.8,
            postValue = 6.9,
            measurementPeriodDays = 7,
            confidence = 0.90
        )

        assertEquals(5.8, outcome.baselineValue, 0.001)
        assertEquals(6.9, outcome.postValue!!, 0.001)
        assertEquals(1.1, outcome.delta!!, 0.001)
        assertEquals(7, outcome.measurementPeriodDays)
        assertEquals(0.90, outcome.confidence!!, 0.001)
    }

    @Test
    fun testCoachingOutcomeMissingPostMeasurement() {
        val outcome = CoachingOutcome(
            baselineValue = 5.8,
            postValue = null,
            measurementPeriodDays = 7
        )

        assertEquals(5.8, outcome.baselineValue, 0.001)
        assertNull(outcome.postValue)
        assertNull(outcome.delta)
        assertEquals(7, outcome.measurementPeriodDays)
        assertNull(outcome.confidence)
    }

    // E. Fake/Test CoachingTechnique evaluating applicability without Gemini/Android dependencies
    @Test
    fun testCoachingTechniqueApplicabilityEvaluation() {
        val fakeTechnique = object : CoachingTechnique {
            override val id: String = "TECHNIQUE_IMPLEMENTATION_PLANNING"
            override val displayName: String = "Implementation Intentions"
            override val category: CoachingTechniqueCategory = CoachingTechniqueCategory.IMPLEMENTATION_PLANNING

            override fun isApplicable(context: CoachingContext): Boolean {
                // Applicable when user has an active project and mentions routine, habit, or friction
                val queryLower = context.userQuery.lowercase()
                return context.hasActiveProject && (
                    queryLower.contains("habit") ||
                    queryLower.contains("routine") ||
                    queryLower.contains("bedtime") ||
                    context.detectedFriction != null
                )
            }
        }

        assertEquals("TECHNIQUE_IMPLEMENTATION_PLANNING", fakeTechnique.id)
        assertEquals("Implementation Intentions", fakeTechnique.displayName)
        assertEquals(CoachingTechniqueCategory.IMPLEMENTATION_PLANNING, fakeTechnique.category)

        // Applicable context: active project + query with "bedtime"
        val applicableContext = CoachingContext(
            userQuery = "Help me fix my bedtime routine.",
            projectContext = sampleProjectContext
        )
        assertTrue(fakeTechnique.isApplicable(applicableContext))

        // Inapplicable context: general query without active project
        val generalContext = CoachingContext(
            userQuery = "What is 2 + 2?"
        )
        assertFalse(fakeTechnique.isApplicable(generalContext))

        // Inapplicable context: active project but unrelated query with no friction
        val unrelatedProjectContext = CoachingContext(
            userQuery = "What is the capital of France?",
            projectContext = sampleProjectContext,
            detectedFriction = null
        )
        assertFalse(fakeTechnique.isApplicable(unrelatedProjectContext))
    }
}
