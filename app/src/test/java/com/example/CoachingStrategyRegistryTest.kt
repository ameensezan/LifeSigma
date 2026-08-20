package com.example

import com.example.core.ai.MinimalProjectContext
import com.example.core.coaching.*
import org.junit.Assert.*
import org.junit.Test

class CoachingStrategyRegistryTest {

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

    // A. Registry contains exactly six built-in techniques.
    @Test
    fun testRegistryContainsExactlySixBuiltInTechniques() {
        val techniques = CoachingStrategyRegistry.allTechniques()
        assertEquals(6, techniques.size)
    }

    // B. IDs are unique.
    @Test
    fun testTechniqueIdsAreUnique() {
        val techniques = CoachingStrategyRegistry.allTechniques()
        val ids = techniques.map { it.id }
        assertEquals(ids.distinct().size, ids.size)
    }

    // C. IDs are stable.
    @Test
    fun testTechniqueIdsAreStableAndExpected() {
        val expectedIds = listOf(
            "IMPLEMENTATION_PLANNING",
            "BEHAVIORAL_ACTIVATION",
            "COGNITIVE_REFRAMING",
            "SOCRATIC_CLARIFICATION",
            "MOTIVATIONAL_REFLECTION",
            "BOUNDED_EXPERIMENT"
        )
        val actualIds = CoachingStrategyRegistry.allTechniques().map { it.id }
        assertEquals(expectedIds, actualIds)
    }

    // D. Each technique reports the correct category.
    @Test
    fun testEachTechniqueReportsCorrectCategory() {
        assertEquals(
            CoachingTechniqueCategory.IMPLEMENTATION_PLANNING,
            ImplementationPlanningTechnique.category
        )
        assertEquals(
            CoachingTechniqueCategory.MOMENTUM_ACTIVATION,
            BehavioralActivationTechnique.category
        )
        assertEquals(
            CoachingTechniqueCategory.FRICTION_RESOLUTION,
            CognitiveReframingTechnique.category
        )
        assertEquals(
            CoachingTechniqueCategory.GOAL_CLARIFICATION,
            SocraticClarificationTechnique.category
        )
        assertEquals(
            CoachingTechniqueCategory.REFLECTIVE_SYNTHESIS,
            MotivationalReflectionTechnique.category
        )
        assertEquals(
            CoachingTechniqueCategory.BOUNDED_EXPERIMENTATION,
            BoundedExperimentTechnique.category
        )
    }

    // E. General empty/minimal context does not incorrectly activate every technique.
    @Test
    fun testMinimalContextDoesNotActivateEveryTechnique() {
        val context = CoachingContext(userQuery = "")
        val applicable = CoachingStrategyRegistry.applicableTechniques(context)
        assertTrue(applicable.isEmpty())
    }

    // F. Implementation planning activates for an appropriate implementation-oriented context.
    @Test
    fun testImplementationPlanningActivation() {
        val contextWithCue = CoachingContext(
            userQuery = "How do I create an if-then plan for my evening routine?",
            projectContext = sampleProjectContext
        )
        val applicable = CoachingStrategyRegistry.applicableTechniques(contextWithCue)
        assertTrue(applicable.contains(ImplementationPlanningTechnique))

        val contextHabitStack = CoachingContext(
            userQuery = "I want to habit stack reading right after brushing my teeth."
        )
        assertTrue(ImplementationPlanningTechnique.isApplicable(contextHabitStack))
    }

    // G. Behavioral activation activates for an appropriate initiation/friction context.
    @Test
    fun testBehavioralActivationActivation() {
        val contextStuck = CoachingContext(
            userQuery = "I feel stuck and cannot start my morning workout.",
            projectContext = sampleProjectContext
        )
        val applicable = CoachingStrategyRegistry.applicableTechniques(contextStuck)
        assertTrue(applicable.contains(BehavioralActivationTechnique))

        val contextFriction = CoachingContext(
            userQuery = "What should I focus on?",
            detectedFriction = "Severe initiation inertia"
        )
        assertTrue(BehavioralActivationTechnique.isApplicable(contextFriction))
    }

    // H. Cognitive reframing activates for explicit setback/rigid failure framing.
    @Test
    fun testCognitiveReframingActivation() {
        val contextFailed = CoachingContext(
            userQuery = "I failed my diet again and ruined all my progress. I am a failure.",
            projectContext = sampleProjectContext
        )
        val applicable = CoachingStrategyRegistry.applicableTechniques(contextFailed)
        assertTrue(applicable.contains(CognitiveReframingTechnique))

        val contextStreakBroken = CoachingContext(
            userQuery = "My streak broken and I blew it. What's the point anymore?"
        )
        assertTrue(CognitiveReframingTechnique.isApplicable(contextStreakBroken))
    }

    // I. Socratic clarification activates for vague/underspecified goals.
    @Test
    fun testSocraticClarificationActivation() {
        val contextVague = CoachingContext(
            userQuery = "I want to improve my life."
        )
        val applicable = CoachingStrategyRegistry.applicableTechniques(contextVague)
        assertTrue(applicable.contains(SocraticClarificationTechnique))

        val contextDefine = CoachingContext(
            userQuery = "How do I clarify my goal and define what metric to track?",
            projectContext = sampleProjectContext.copy(phase = "DEFINE", ctqRequirement = "")
        )
        assertTrue(SocraticClarificationTechnique.isApplicable(contextDefine))
    }

    // J. Motivational reflection activates for appropriate reflection/ambivalence signals.
    @Test
    fun testMotivationalReflectionActivation() {
        val contextAmbivalent = CoachingContext(
            userQuery = "Part of me wants to wake up early, but part of me doesn't care. Why am I doing this?"
        )
        val applicable = CoachingStrategyRegistry.applicableTechniques(contextAmbivalent)
        assertTrue(applicable.contains(MotivationalReflectionTechnique))

        val contextLowAdherence = CoachingContext(
            userQuery = "Why can't I stay consistent with my routine?",
            recentAdherenceSummary = 0.35
        )
        assertTrue(MotivationalReflectionTechnique.isApplicable(contextLowAdherence))
    }

    // K. Bounded experimentation activates only when appropriate active-project/experiment context exists.
    @Test
    fun testBoundedExperimentationActivation() {
        val contextExperiment = CoachingContext(
            userQuery = "Let's run a 7-day test on docking my phone outside the room.",
            projectContext = sampleProjectContext
        )
        val applicable = CoachingStrategyRegistry.applicableTechniques(contextExperiment)
        assertTrue(applicable.contains(BoundedExperimentTechnique))

        // Must NOT activate without an active project
        val contextNoProject = CoachingContext(
            userQuery = "Let's run a 7-day test on docking my phone outside the room.",
            projectContext = null
        )
        assertFalse(BoundedExperimentTechnique.isApplicable(contextNoProject))
    }

    // L. Registry returns all applicable techniques deterministically.
    @Test
    fun testRegistryReturnsMultipleApplicableTechniquesDeterministically() {
        // Query combining stuck initiation with desire for an experiment in an active project
        val contextMulti = CoachingContext(
            userQuery = "I'm stuck and need a small 3-day test to get started with my routine.",
            projectContext = sampleProjectContext
        )
        val applicable = CoachingStrategyRegistry.applicableTechniques(contextMulti)
        assertTrue(applicable.contains(BehavioralActivationTechnique))
        assertTrue(applicable.contains(BoundedExperimentTechnique))
    }

    // M. Registry returns techniques in a stable order.
    @Test
    fun testRegistryReturnsTechniquesInStableOrder() {
        val all = CoachingStrategyRegistry.allTechniques()
        assertEquals("IMPLEMENTATION_PLANNING", all[0].id)
        assertEquals("BEHAVIORAL_ACTIVATION", all[1].id)
        assertEquals("COGNITIVE_REFRAMING", all[2].id)
        assertEquals("SOCRATIC_CLARIFICATION", all[3].id)
        assertEquals("MOTIVATIONAL_REFLECTION", all[4].id)
        assertEquals("BOUNDED_EXPERIMENT", all[5].id)
    }

    // N. findById() returns the correct technique.
    @Test
    fun testFindByIdReturnsCorrectTechnique() {
        val technique = CoachingStrategyRegistry.findById("COGNITIVE_REFRAMING")
        assertNotNull(technique)
        assertEquals("Cognitive Reframing", technique?.displayName)
        assertEquals(CoachingTechniqueCategory.FRICTION_RESOLUTION, technique?.category)

        // Case-insensitivity check
        val caseInsensitive = CoachingStrategyRegistry.findById("cognitive_reframing")
        assertEquals(technique, caseInsensitive)
    }

    // O. Unknown IDs return null rather than throwing.
    @Test
    fun testFindByIdReturnsNullForUnknownId() {
        val unknown = CoachingStrategyRegistry.findById("UNKNOWN_MAGIC_TECHNIQUE")
        assertNull(unknown)

        val empty = CoachingStrategyRegistry.findById("")
        assertNull(empty)
    }

    // P. Repeated evaluation of the same context produces identical results.
    @Test
    fun testRepeatedEvaluationProducesIdenticalResults() {
        val context = CoachingContext(
            userQuery = "I keep procrastinating on my morning energy habit.",
            projectContext = sampleProjectContext,
            recentAdherenceSummary = 0.4
        )

        val result1 = CoachingStrategyRegistry.applicableTechniques(context)
        val result2 = CoachingStrategyRegistry.applicableTechniques(context)
        val result3 = CoachingStrategyRegistry.applicableTechniques(context)

        assertEquals(result1, result2)
        assertEquals(result2, result3)
    }

    // Q. False-positive testing for general / unrelated queries (even with active project).
    @Test
    fun testFalsePositiveRejectionForGeneralAndUnrelatedQueries() {
        val generalQueries = listOf(
            "What is 2 + 2?",
            "What is 2+2?",
            "What is the capital of France?",
            "Tell me a joke.",
            "What's the weather today?",
            "Recommend a good movie.",
            "Who are you?",
            "What can you do?",
            "Hello Aashan",
            "How should I plan my vacation?",
            "I failed to book my hotel.",
            "What movie should I watch tonight?",
            "What is a good dinner recipe?"
        )

        for (query in generalQueries) {
            val contextWithActiveProject = CoachingContext(
                userQuery = query,
                projectContext = sampleProjectContext
            )

            val applicable = CoachingStrategyRegistry.applicableTechniques(contextWithActiveProject)
            assertTrue(
                "Query '$query' should NOT activate any behavioral coaching techniques! Activated: ${applicable.map { it.id }}",
                applicable.isEmpty()
            )
        }
    }
}
