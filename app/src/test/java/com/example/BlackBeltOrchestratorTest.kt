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
