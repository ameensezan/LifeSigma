package com.example

import com.example.core.ai.BlackBeltIntent
import com.example.core.ai.BlackBeltOrchestrator
import com.example.core.ai.MinimalProjectContext
import org.junit.Assert.*
import org.junit.Test

class BlackBeltOrchestratorTest {

    private val baseContext = MinimalProjectContext(
        projectId = 1,
        projectTitle = "Daily Deep Work",
        domain = "Productivity",
        phase = "MEASURE",
        ctqRequirement = "Uninterrupted 60m blocks",
        ctqTarget = 85.0,
        baselineMean = 55.0,
        currentMean = 70.0,
        observationCount = 12,
        activeExperimentHypothesis = null,
        activeExperimentDecision = null,
        recentMetricAverages = mapOf("Focus" to 7.8),
        topRootCauses = listOf("Late Slack messages", "Afternoon fatigue"),
        controlLimits = "Target 85, Warning 70"
    )

    @Test
    fun testIntentClassificationKeywords() {
        assertEquals(
            BlackBeltIntent.WEEKLY_REVIEW,
            BlackBeltOrchestrator.classifyIntent("Can we do our weekly review summary?", baseContext)
        )

        assertEquals(
            BlackBeltIntent.ROOT_CAUSE,
            BlackBeltOrchestrator.classifyIntent("Run a 5 why root cause analysis on afternoon drop", baseContext)
        )

        assertEquals(
            BlackBeltIntent.FMEA,
            BlackBeltOrchestrator.classifyIntent("What failure modes and RPN risks should I watch out for?", baseContext)
        )

        assertEquals(
            BlackBeltIntent.DESIGN_EXPERIMENT,
            BlackBeltOrchestrator.classifyIntent("Help me design an experiment with a clear hypothesis", baseContext)
        )

        assertEquals(
            BlackBeltIntent.EVALUATE_EXPERIMENT,
            BlackBeltOrchestrator.classifyIntent("Evaluate experiment results and decide to keep or abandon", baseContext)
        )

        assertEquals(
            BlackBeltIntent.CONTROL,
            BlackBeltOrchestrator.classifyIntent("What reaction plan and control limits should we establish?", baseContext)
        )

        assertEquals(
            BlackBeltIntent.ANALYZE,
            BlackBeltOrchestrator.classifyIntent("Check my SPC capability and Pareto distribution", baseContext)
        )
    }

    @Test
    fun testDMAICPhaseFallbackClassification() {
        val defineContext = baseContext.copy(phase = "DEFINE")
        assertEquals(BlackBeltIntent.DEFINE_CTQ, BlackBeltOrchestrator.classifyIntent("Help me proceed", defineContext))

        val measureContext = baseContext.copy(phase = "MEASURE")
        assertEquals(BlackBeltIntent.MEASURE, BlackBeltOrchestrator.classifyIntent("How are we doing?", measureContext))

        val analyzeContext = baseContext.copy(phase = "ANALYZE")
        assertEquals(BlackBeltIntent.ANALYZE, BlackBeltOrchestrator.classifyIntent("What does the data say?", analyzeContext))

        val controlContext = baseContext.copy(phase = "CONTROL")
        assertEquals(BlackBeltIntent.CONTROL, BlackBeltOrchestrator.classifyIntent("Check process state", controlContext))
    }

    @Test
    fun testGeneralQueryIntentRouting() {
        val improveContextWithExperiment = baseContext.copy(
            phase = "IMPROVE",
            activeExperimentHypothesis = "Dock phone outside bedroom at 10:00 PM"
        )

        // General queries must route to GENERAL_COACHING even when active project is in IMPROVE phase
        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("What is 2 + 2?", improveContextWithExperiment)
        )

        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("What is the capital of France?", improveContextWithExperiment)
        )

        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("Explain photosynthesis.", improveContextWithExperiment)
        )

        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("Hello", improveContextWithExperiment)
        )

        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("Good morning", improveContextWithExperiment)
        )

        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("Tell me a joke.", improveContextWithExperiment)
        )
    }

    @Test
    fun testExplicitDMAICQueries() {
        val improveContextWithExperiment = baseContext.copy(
            phase = "IMPROVE",
            activeExperimentHypothesis = "Dock phone outside bedroom at 10:00 PM"
        )

        assertEquals(
            BlackBeltIntent.EVALUATE_EXPERIMENT,
            BlackBeltOrchestrator.classifyIntent("Analyze my experiment.", improveContextWithExperiment)
        )

        assertEquals(
            BlackBeltIntent.EVALUATE_EXPERIMENT,
            BlackBeltOrchestrator.classifyIntent("Evaluate whether the intervention worked.", improveContextWithExperiment)
        )

        assertEquals(
            BlackBeltIntent.DEFINE_CTQ,
            BlackBeltOrchestrator.classifyIntent("Generate a CTQ for morning energy.", improveContextWithExperiment)
        )

        assertEquals(
            BlackBeltIntent.ROOT_CAUSE,
            BlackBeltOrchestrator.classifyIntent("Perform root cause analysis.", improveContextWithExperiment)
        )

        assertEquals(
            BlackBeltIntent.FMEA,
            BlackBeltOrchestrator.classifyIntent("Create an FMEA.", improveContextWithExperiment)
        )

        assertEquals(
            BlackBeltIntent.DESIGN_EXPERIMENT,
            BlackBeltOrchestrator.classifyIntent("Design an experiment.", improveContextWithExperiment)
        )

        assertEquals(
            BlackBeltIntent.WEEKLY_REVIEW,
            BlackBeltOrchestrator.classifyIntent("Review my weekly results.", improveContextWithExperiment)
        )
    }

    @Test
    fun testGeneralCoachingPromptMinimization() {
        val prompt = BlackBeltOrchestrator.assembleIntentPrompt(
            BlackBeltIntent.GENERAL_COACHING,
            "What is 2 + 2?",
            baseContext
        )

        assertEquals("User Query: What is 2 + 2?", prompt)
        assertFalse(prompt.contains("Daily Deep Work"))
        assertFalse(prompt.contains("Identified Friction Drivers"))
        assertFalse(prompt.contains("Intent: GENERAL_COACHING"))
    }

    @Test
    fun testPromptAssemblyContainsIntentInformation() {
        val prompt = BlackBeltOrchestrator.assembleIntentPrompt(
            BlackBeltIntent.ROOT_CAUSE,
            "Why is evening session variance high?",
            baseContext
        )

        assertTrue(prompt.contains("Intent: ROOT_CAUSE"))
        assertTrue(prompt.contains("Daily Deep Work"))
        assertTrue(prompt.contains("Identified Friction Drivers"))
        assertTrue(prompt.contains("Late Slack messages"))
        assertTrue(prompt.contains("Why is evening session variance high?"))
    }
}
