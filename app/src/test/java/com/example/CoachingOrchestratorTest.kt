package com.example

import com.example.core.ai.MinimalProjectContext
import com.example.core.coaching.*
import org.junit.Assert.*
import org.junit.Test

class CoachingOrchestratorTest {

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
        recentMetricAverages = mapOf("Morning Energy" to 6.4),
        topRootCauses = listOf("Late screen time past 10:15 PM"),
        controlLimits = "Target: 7.5, Warning: 6.2, Control: 5.5"
    )

    // 1. Empty/minimal context
    @Test
    fun testEmptyContextProducesNoCoachingDecision() {
        val context = CoachingContext(userQuery = "")
        val decision = CoachingOrchestrator.orchestrate(context)

        assertFalse(decision.shouldCoach)
        assertNull(decision.primaryTechniqueId)
        assertNull(decision.primaryTechniqueCategory)
        assertTrue(decision.applicableTechniqueIds.isEmpty())
        assertEquals(CoachingOrchestrator.NO_COACHING_REASON, decision.selectionReason)
    }

    // 2. General question without project
    @Test
    fun testGeneralQuestionProducesNoCoachingDecision() {
        val context = CoachingContext(userQuery = "What is 2 + 2?")
        val decision = CoachingOrchestrator.orchestrate(context)

        assertFalse(decision.shouldCoach)
        assertNull(decision.primaryTechniqueId)
        assertNull(decision.primaryTechniqueCategory)
        assertTrue(decision.applicableTechniqueIds.isEmpty())
    }

    // 3. General question with active project
    @Test
    fun testGeneralQuestionWithActiveProjectProducesNoCoachingDecision() {
        val context = CoachingContext(
            userQuery = "What is the capital of France?",
            projectContext = sampleProjectContext
        )
        val decision = CoachingOrchestrator.orchestrate(context)

        assertFalse(decision.shouldCoach)
        assertNull(decision.primaryTechniqueId)
        assertNull(decision.primaryTechniqueCategory)
        assertTrue(decision.applicableTechniqueIds.isEmpty())
    }

    // 4. Vacation planning question
    @Test
    fun testVacationPlanningQuestionProducesNoCoachingDecision() {
        val context = CoachingContext(
            userQuery = "How should I plan my vacation?",
            projectContext = sampleProjectContext
        )
        val decision = CoachingOrchestrator.orchestrate(context)

        assertFalse(decision.shouldCoach)
        assertNull(decision.primaryTechniqueId)
        assertTrue(decision.applicableTechniqueIds.isEmpty())
    }

    // 5. Goal clarification query -> SOCRATIC_CLARIFICATION
    @Test
    fun testGoalClarificationQuerySelectsSocraticClarification() {
        val context = CoachingContext(
            userQuery = "How do I clarify my goal and define what metric to track?"
        )
        val decision = CoachingOrchestrator.orchestrate(context)

        assertTrue(decision.shouldCoach)
        assertEquals("SOCRATIC_CLARIFICATION", decision.primaryTechniqueId)
        assertEquals(CoachingTechniqueCategory.GOAL_CLARIFICATION, decision.primaryTechniqueCategory)
        assertTrue(decision.applicableTechniqueIds.contains("SOCRATIC_CLARIFICATION"))
        assertTrue(decision.selectionReason.contains("Socratic Clarification"))
    }

    // 6. Implementation planning query -> IMPLEMENTATION_PLANNING
    @Test
    fun testImplementationPlanningQuerySelectsImplementationPlanning() {
        val context = CoachingContext(
            userQuery = "How do I create an if-then plan for my evening routine?",
            projectContext = sampleProjectContext
        )
        val decision = CoachingOrchestrator.orchestrate(context)

        assertTrue(decision.shouldCoach)
        assertEquals("IMPLEMENTATION_PLANNING", decision.primaryTechniqueId)
        assertEquals(CoachingTechniqueCategory.IMPLEMENTATION_PLANNING, decision.primaryTechniqueCategory)
        assertTrue(decision.applicableTechniqueIds.contains("IMPLEMENTATION_PLANNING"))
    }

    // 7. Active improvement experiment -> BOUNDED_EXPERIMENT
    @Test
    fun testActiveImprovementExperimentSelectsBoundedExperiment() {
        val context = CoachingContext(
            userQuery = "Let's run a 7-day test on docking my phone outside the room.",
            projectContext = sampleProjectContext
        )
        val decision = CoachingOrchestrator.orchestrate(context)

        assertTrue(decision.shouldCoach)
        assertEquals("BOUNDED_EXPERIMENT", decision.primaryTechniqueId)
        assertEquals(CoachingTechniqueCategory.BOUNDED_EXPERIMENTATION, decision.primaryTechniqueCategory)
        assertTrue(decision.applicableTechniqueIds.contains("BOUNDED_EXPERIMENT"))
    }

    // 8. Initiation friction -> BEHAVIORAL_ACTIVATION
    @Test
    fun testInitiationFrictionSelectsBehavioralActivation() {
        val context = CoachingContext(
            userQuery = "I feel stuck and cannot start my morning workout.",
            projectContext = sampleProjectContext
        )
        val decision = CoachingOrchestrator.orchestrate(context)

        assertTrue(decision.shouldCoach)
        assertEquals("BEHAVIORAL_ACTIVATION", decision.primaryTechniqueId)
        assertEquals(CoachingTechniqueCategory.MOMENTUM_ACTIVATION, decision.primaryTechniqueCategory)
        assertTrue(decision.applicableTechniqueIds.contains("BEHAVIORAL_ACTIVATION"))
    }

    // 9. Explicit rigid failure framing -> COGNITIVE_REFRAMING
    @Test
    fun testRigidFailureFramingSelectsCognitiveReframing() {
        val context = CoachingContext(
            userQuery = "I failed my diet again and ruined all my progress. I am a failure."
        )
        val decision = CoachingOrchestrator.orchestrate(context)

        assertTrue(decision.shouldCoach)
        assertEquals("COGNITIVE_REFRAMING", decision.primaryTechniqueId)
        assertEquals(CoachingTechniqueCategory.FRICTION_RESOLUTION, decision.primaryTechniqueCategory)
        assertTrue(decision.applicableTechniqueIds.contains("COGNITIVE_REFRAMING"))
    }

    // 10. Reflection/ambivalence -> MOTIVATIONAL_REFLECTION
    @Test
    fun testAmbivalenceSelectsMotivationalReflection() {
        val context = CoachingContext(
            userQuery = "Part of me wants to wake up early, but part of me doesn't care. Why am I doing this?"
        )
        val decision = CoachingOrchestrator.orchestrate(context)

        assertTrue(decision.shouldCoach)
        assertEquals("MOTIVATIONAL_REFLECTION", decision.primaryTechniqueId)
        assertEquals(CoachingTechniqueCategory.REFLECTIVE_SYNTHESIS, decision.primaryTechniqueCategory)
        assertTrue(decision.applicableTechniqueIds.contains("MOTIVATIONAL_REFLECTION"))
    }

    // 11 & 12. Multi-technique scenario and Priority Resolution
    @Test
    fun testMultiTechniqueResolvesToExactlyOnePrimaryTechniqueByPriority() {
        // Query triggering both initiation friction ("stuck") and bounded experiment ("3-day test")
        val context = CoachingContext(
            userQuery = "I'm stuck and need a small 3-day test to get started with my routine.",
            projectContext = sampleProjectContext
        )
        val decision = CoachingOrchestrator.orchestrate(context)

        assertTrue(decision.shouldCoach)
        // Both techniques are applicable
        assertTrue(decision.applicableTechniqueIds.contains("BOUNDED_EXPERIMENT"))
        assertTrue(decision.applicableTechniqueIds.contains("BEHAVIORAL_ACTIVATION"))
        assertEquals(2, decision.applicableTechniqueIds.size)

        // BOUNDED_EXPERIMENT (priority #3) beats BEHAVIORAL_ACTIVATION (priority #4)
        assertEquals("BOUNDED_EXPERIMENT", decision.primaryTechniqueId)
        assertEquals(CoachingTechniqueCategory.BOUNDED_EXPERIMENTATION, decision.primaryTechniqueCategory)
    }

    @Test
    fun testSocraticClarificationHasHighestPriorityOverImplementationPlanning() {
        // Query touching both goal clarification ("clarify my goal") and routine planning ("plan my routine")
        val context = CoachingContext(
            userQuery = "How do I clarify my goal before I plan my routine?"
        )
        val decision = CoachingOrchestrator.orchestrate(context)

        assertTrue(decision.shouldCoach)
        assertTrue(decision.applicableTechniqueIds.contains("SOCRATIC_CLARIFICATION"))
        assertTrue(decision.applicableTechniqueIds.contains("IMPLEMENTATION_PLANNING"))

        // SOCRATIC_CLARIFICATION (priority #1) beats IMPLEMENTATION_PLANNING (priority #2)
        assertEquals("SOCRATIC_CLARIFICATION", decision.primaryTechniqueId)
    }

    @Test
    fun testImplementationPlanningBeatsBehavioralActivation() {
        // Query with both initiation friction ("trouble starting") and habit stack ("habit stack")
        val context = CoachingContext(
            userQuery = "I have trouble starting, so I want to habit stack this with morning coffee."
        )
        val decision = CoachingOrchestrator.orchestrate(context)

        assertTrue(decision.shouldCoach)
        assertTrue(decision.applicableTechniqueIds.contains("IMPLEMENTATION_PLANNING"))
        assertTrue(decision.applicableTechniqueIds.contains("BEHAVIORAL_ACTIVATION"))

        // IMPLEMENTATION_PLANNING (priority #2) beats BEHAVIORAL_ACTIVATION (priority #4)
        assertEquals("IMPLEMENTATION_PLANNING", decision.primaryTechniqueId)
    }

    // 13, 14 & 15. No applicable techniques and applicableTechniqueIds stability
    @Test
    fun testNoApplicableTechniquesProducesNullPrimaryAndEmptyList() {
        val context = CoachingContext(userQuery = "Tell me a joke.")
        val decision = CoachingOrchestrator.orchestrate(context)

        assertFalse(decision.shouldCoach)
        assertNull(decision.primaryTechniqueId)
        assertNull(decision.primaryTechniqueCategory)
        assertTrue(decision.applicableTechniqueIds.isEmpty())
    }

    // 16. Repeated evaluation produces identical results
    @Test
    fun testRepeatedEvaluationProducesIdenticalDecisions() {
        val context = CoachingContext(
            userQuery = "I keep procrastinating on my morning energy habit.",
            projectContext = sampleProjectContext,
            recentAdherenceSummary = 0.4
        )

        val d1 = CoachingOrchestrator.orchestrate(context)
        val d2 = CoachingOrchestrator.orchestrate(context)
        val d3 = CoachingOrchestrator.orchestrate(context)

        assertEquals(d1, d2)
        assertEquals(d2, d3)
    }

    // 17. Case and punctuation variations
    @Test
    fun testCaseAndPunctuationVariationsAreStable() {
        val c1 = CoachingContext(userQuery = "i want to improve my life")
        val c2 = CoachingContext(userQuery = "I Want To Improve My Life.")
        val c3 = CoachingContext(userQuery = "I WANT TO IMPROVE MY LIFE???")

        val d1 = CoachingOrchestrator.orchestrate(c1)
        val d2 = CoachingOrchestrator.orchestrate(c2)
        val d3 = CoachingOrchestrator.orchestrate(c3)

        assertEquals("SOCRATIC_CLARIFICATION", d1.primaryTechniqueId)
        assertEquals("SOCRATIC_CLARIFICATION", d2.primaryTechniqueId)
        assertEquals("SOCRATIC_CLARIFICATION", d3.primaryTechniqueId)
    }

    // 18. Unknown or unexpected context does not throw
    @Test
    fun testUnexpectedContextDoesNotThrow() {
        val emptyProject = sampleProjectContext.copy(projectId = 0L, projectTitle = "", phase = "")
        val context = CoachingContext(
            userQuery = "   ",
            projectContext = emptyProject,
            recentAdherenceSummary = -1.0,
            activeInterventionCount = -5,
            coachingStylePreference = "UNKNOWN_STYLE",
            detectedFriction = ""
        )

        val decision = CoachingOrchestrator.orchestrate(context)
        assertNotNull(decision)
        assertFalse(decision.shouldCoach)
    }

    // 19. Priority order list validation
    @Test
    fun testPriorityOrderListMatchesDocumentedSequence() {
        val expected = listOf(
            "SOCRATIC_CLARIFICATION",
            "IMPLEMENTATION_PLANNING",
            "BOUNDED_EXPERIMENT",
            "BEHAVIORAL_ACTIVATION",
            "COGNITIVE_REFRAMING",
            "MOTIVATIONAL_REFLECTION"
        )
        assertEquals(expected, CoachingOrchestrator.STRATEGY_PRIORITY_ORDER)
    }
}
