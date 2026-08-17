package com.example

import com.example.core.ai.AIRequest
import com.example.core.ai.ContextEngine
import com.example.core.ai.MinimalProjectContext
import org.junit.Assert.*
import org.junit.Test

class ContextEngineTest {

    @Test
    fun testAssembleProjectContextSanitizesText() {
        val ctx = ContextEngine.assembleProjectContext(
            projectId = 42,
            title = "Sleep Tracker for test.user@gmail.com",
            domain = "Health (contact 555-123-9999)",
            phase = "MEASURE",
            ctqRequirement = "Sleep duration 8.0 hrs",
            ctqTarget = 8.0,
            baselineMean = 6.5,
            currentMean = 7.2,
            obsCount = 15,
            activeExpHypothesis = "Reading book with token sk-abcdef1234567890abcdef1234567890",
            activeExpDecision = "IN_PROGRESS",
            recentAverages = mapOf("Sleep hrs" to 7.2),
            topRootCauses = listOf("Late emails to supervisor@work.com"),
            controlLimits = "Target: 8.0, Warning: 6.5"
        )

        assertFalse(ctx.projectTitle.contains("test.user@gmail.com"))
        assertFalse(ctx.domain.contains("555-123-9999"))
        assertFalse(ctx.activeExperimentHypothesis!!.contains("sk-abcdef"))
        assertFalse(ctx.topRootCauses[0].contains("supervisor@work.com"))
    }

    @Test
    fun testFormatPromptWithContext() {
        val ctx = MinimalProjectContext(
            projectId = 1,
            projectTitle = "Morning Routine",
            domain = "Habits",
            phase = "IMPROVE",
            ctqRequirement = "Early rise 6:30 AM",
            ctqTarget = 6.5,
            baselineMean = 7.5,
            currentMean = 6.8,
            observationCount = 14,
            activeExperimentHypothesis = "Alarm in bathroom",
            activeExperimentDecision = "IN_PROGRESS",
            recentMetricAverages = mapOf("Rise time" to 6.8),
            topRootCauses = listOf("Snooze button friction"),
            controlLimits = null
        )

        val request = AIRequest(
            userPrompt = "How should I finalize the experiment?",
            projectContext = ctx,
            phase = "IMPROVE"
        )

        val formatted = ContextEngine.formatPromptWithContext(request)
        assertTrue(formatted.contains("=== LIFESIGMA CONTEXT ==="))
        assertTrue(formatted.contains("Morning Routine"))
        assertTrue(formatted.contains("Alarm in bathroom"))
        assertTrue(formatted.contains("How should I finalize the experiment?"))
    }
}
