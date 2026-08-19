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
        assertEquals(BlackBeltIntent.DEFINE_CTQ, BlackBeltOrchestrator.classifyIntent("How should I proceed?", defineContext))

        val measureContext = baseContext.copy(phase = "MEASURE")
        assertEquals(BlackBeltIntent.MEASURE, BlackBeltOrchestrator.classifyIntent("How are we doing with the project?", measureContext))

        val analyzeContext = baseContext.copy(phase = "ANALYZE")
        assertEquals(BlackBeltIntent.ANALYZE, BlackBeltOrchestrator.classifyIntent("What does my data say?", analyzeContext))

        val controlContext = baseContext.copy(phase = "CONTROL")
        assertEquals(BlackBeltIntent.CONTROL, BlackBeltOrchestrator.classifyIntent("Check process state", controlContext))
    }

    @Test
    fun testCategoryAGeneralQueriesAndOverrides() {
        val improveContextWithExperiment = baseContext.copy(
            phase = "IMPROVE",
            activeExperimentHypothesis = "Dock phone outside bedroom at 10:00 PM"
        )

        // General questions must route to GENERAL_COACHING even when active project is in IMPROVE phase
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
            BlackBeltOrchestrator.classifyIntent("What should I do next in general?", improveContextWithExperiment)
        )

        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("Tell me a joke.", improveContextWithExperiment)
        )

        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("Explain photosynthesis.", improveContextWithExperiment)
        )

        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("Hello Aashan", improveContextWithExperiment)
        )
    }

    @Test
    fun testCategoryBAmbiguousQueriesWithActiveProject() {
        val improveWithExperiment = baseContext.copy(
            phase = "IMPROVE",
            activeExperimentHypothesis = "Dock phone outside bedroom at 10:00 PM"
        )
        val improveWithoutExperiment = baseContext.copy(
            phase = "IMPROVE",
            activeExperimentHypothesis = null
        )
        val measureContext = baseContext.copy(phase = "MEASURE")
        val analyzeContext = baseContext.copy(phase = "ANALYZE")
        val defineContext = baseContext.copy(phase = "DEFINE")
        val controlContext = baseContext.copy(phase = "CONTROL")

        // Ambiguous next action in IMPROVE with active experiment -> EVALUATE_EXPERIMENT
        assertEquals(
            BlackBeltIntent.EVALUATE_EXPERIMENT,
            BlackBeltOrchestrator.classifyIntent("What should I do next?", improveWithExperiment)
        )
        assertEquals(
            BlackBeltIntent.EVALUATE_EXPERIMENT,
            BlackBeltOrchestrator.classifyIntent("Is this working?", improveWithExperiment)
        )

        // Ambiguous next action in IMPROVE without experiment -> DESIGN_EXPERIMENT
        assertEquals(
            BlackBeltIntent.DESIGN_EXPERIMENT,
            BlackBeltOrchestrator.classifyIntent("What should I do next?", improveWithoutExperiment)
        )

        // Ambiguous focus in MEASURE -> MEASURE
        assertEquals(
            BlackBeltIntent.MEASURE,
            BlackBeltOrchestrator.classifyIntent("What should I focus on?", measureContext)
        )

        // Ambiguous recommendation in ANALYZE -> ANALYZE
        assertEquals(
            BlackBeltIntent.ANALYZE,
            BlackBeltOrchestrator.classifyIntent("What do you recommend?", analyzeContext)
        )

        // Ambiguous proceed in DEFINE -> DEFINE_CTQ
        assertEquals(
            BlackBeltIntent.DEFINE_CTQ,
            BlackBeltOrchestrator.classifyIntent("How should I proceed?", defineContext)
        )

        // Ambiguous proceed in CONTROL -> CONTROL
        assertEquals(
            BlackBeltIntent.CONTROL,
            BlackBeltOrchestrator.classifyIntent("How should I proceed?", controlContext)
        )
    }

    @Test
    fun testCategoryCAmbiguousQueriesWithoutActiveProject() {
        val inactiveContext = baseContext.copy(
            projectId = 0,
            projectTitle = "Personal Continuous Improvement Console",
            phase = "GENERAL"
        )

        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("What should I do next?", inactiveContext)
        )

        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("What should I focus on?", inactiveContext)
        )

        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("How should I proceed?", inactiveContext)
        )
    }

    @Test
    fun testCategoryDExplicitDMAICQueries() {
        val improveContextWithExperiment = baseContext.copy(
            phase = "IMPROVE",
            activeExperimentHypothesis = "Dock phone outside bedroom at 10:00 PM"
        )

        assertEquals(
            BlackBeltIntent.ROOT_CAUSE,
            BlackBeltOrchestrator.classifyIntent("Find the root cause.", improveContextWithExperiment)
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

        assertEquals(
            BlackBeltIntent.EVALUATE_EXPERIMENT,
            BlackBeltOrchestrator.classifyIntent("Analyze my experiment.", improveContextWithExperiment)
        )

        assertEquals(
            BlackBeltIntent.DEFINE_CTQ,
            BlackBeltOrchestrator.classifyIntent("Generate a CTQ for morning energy.", improveContextWithExperiment)
        )
    }

    @Test
    fun testCategoryERegressionPhase4A() {
        val improveContextWithExperiment = baseContext.copy(
            phase = "IMPROVE",
            activeExperimentHypothesis = "Dock phone outside bedroom at 10:00 PM"
        )

        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("What is 2 + 2?", improveContextWithExperiment)
        )

        val prompt = BlackBeltOrchestrator.assembleIntentPrompt(
            BlackBeltIntent.GENERAL_COACHING,
            "What is 2 + 2?",
            improveContextWithExperiment
        )

        assertEquals("User Query: What is 2 + 2?", prompt)
        assertFalse(prompt.contains("Daily Deep Work"))
        assertFalse(prompt.contains("Identified Friction Drivers"))
        assertFalse(prompt.contains("Intent: GENERAL_COACHING"))
    }

    @Test
    fun testCategoryFFalsePositivePrevention() {
        val improveContextWithExperiment = baseContext.copy(
            projectTitle = "Morning Routine Energy Optimization",
            phase = "IMPROVE",
            activeExperimentHypothesis = "Dock phone outside bedroom at 10:00 PM and read for 15 min"
        )

        // Ambiguous questions that mention project/experiment remain project-scoped
        assertEquals(
            BlackBeltIntent.EVALUATE_EXPERIMENT,
            BlackBeltOrchestrator.classifyIntent("What should I do next in my project?", improveContextWithExperiment)
        )
        assertEquals(
            BlackBeltIntent.EVALUATE_EXPERIMENT,
            BlackBeltOrchestrator.classifyIntent("What should I do next to improve my morning energy?", improveContextWithExperiment)
        )
        assertEquals(
            BlackBeltIntent.EVALUATE_EXPERIMENT,
            BlackBeltOrchestrator.classifyIntent("How should I proceed with my experiment?", improveContextWithExperiment)
        )
        assertEquals(
            BlackBeltIntent.EVALUATE_EXPERIMENT,
            BlackBeltOrchestrator.classifyIntent("How are we doing with the project?", improveContextWithExperiment)
        )
        assertEquals(
            BlackBeltIntent.EVALUATE_EXPERIMENT,
            BlackBeltOrchestrator.classifyIntent("What does the data say about my experiment?", improveContextWithExperiment)
        )
        assertEquals(
            BlackBeltIntent.EVALUATE_EXPERIMENT,
            BlackBeltOrchestrator.classifyIntent("What's next in my project?", improveContextWithExperiment)
        )

        // Unrelated objects or overly broad phrases must NOT assume project context
        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("How should I proceed with my vacation?", improveContextWithExperiment)
        )
        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("How are we doing?", improveContextWithExperiment)
        )
        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("What does the data say about this news?", improveContextWithExperiment)
        )
        assertEquals(
            BlackBeltIntent.GENERAL_COACHING,
            BlackBeltOrchestrator.classifyIntent("What's next for my vacation?", improveContextWithExperiment)
        )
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
