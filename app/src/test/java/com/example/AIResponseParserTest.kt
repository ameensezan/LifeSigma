package com.example

import com.example.core.ai.AIResponseParser
import com.example.core.ai.EvidenceClassification
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AIResponseParserTest {

    @Test
    fun testParseStructuredChatResponseWithMarkdownFences() {
        val rawJson = """
            ```json
            {
              "status": "complete",
              "facts": ["14 observation points recorded", "Baseline mean was 5.8"],
              "inferences": ["Moving range indicates stable common cause variance"],
              "hypotheses": ["Morning buffer will reduce afternoon schedule drift"],
              "recommendations": ["Initiate 7-day morning test block"],
              "confidence": 0.92,
              "missingInformation": [],
              "nextAction": "Set calendar reminder for 8:00 AM"
            }
            ```
        """.trimIndent()

        val response = AIResponseParser.parseChatResponse(
            rawJson,
            "Assess project status",
            "ANALYZE",
            com.example.core.ai.BlackBeltIntent.ANALYZE
        )
        assertNotNull(response.structuredAnalysis)
        assertEquals("complete", response.structuredAnalysis!!.status)
        assertEquals(2, response.structuredAnalysis!!.facts.size)
        assertEquals(1, response.structuredAnalysis!!.inferences.size)
        assertEquals(1, response.structuredAnalysis!!.hypotheses.size)
        assertEquals(1, response.structuredAnalysis!!.recommendations.size)
        assertEquals(0.92, response.structuredAnalysis!!.confidence, 0.001)

        val factItems = response.evidenceItems.filter { it.classification == EvidenceClassification.FACT }
        assertEquals(2, factItems.size)
        assertEquals("14 observation points recorded", factItems[0].text)

        val recItems = response.evidenceItems.filter { it.classification == EvidenceClassification.RECOMMENDATION }
        assertEquals(1, recItems.size)
        assertEquals("Initiate 7-day morning test block", recItems[0].text)

        assertTrue(response.content.contains("### Six Sigma Black Belt Assessment"))
        assertTrue(response.content.contains("**Phase Gate:** ANALYZE"))
    }

    @Test
    fun testParseGeneralCoachingResponseNaturalFormatting() {
        val generalJson = """
            {
              "status": "complete",
              "answer": "4",
              "facts": ["2 + 2 = 4"],
              "recommendations": [],
              "confidence": 1.0
            }
        """.trimIndent()

        val response = AIResponseParser.parseChatResponse(
            generalJson,
            "What is 2 + 2?",
            "GENERAL",
            com.example.core.ai.BlackBeltIntent.GENERAL_COACHING
        )

        assertTrue(response.content.contains("4"))
        assertFalse(response.content.contains("### Six Sigma Black Belt Assessment"))
        assertFalse(response.content.contains("**Phase Gate:**"))
    }

    @Test
    fun testParseUnstructuredFallbackSafely() {
        val rawText = """
            FACT: Logged 10 sessions over 2 weeks.
            INFERENCE: Variance is lower on Tuesdays.
            HYPOTHESIS: Evening notifications disrupt sleep midpoint.
            RECOMMENDATION: Establish a 10 PM phone curfew.
        """.trimIndent()

        val response = AIResponseParser.parseChatResponse(
            rawText,
            "How to improve?",
            "IMPROVE",
            com.example.core.ai.BlackBeltIntent.EVALUATE_EXPERIMENT
        )
        assertNotNull(response.structuredAnalysis)
        assertEquals(1, response.structuredAnalysis!!.facts.size)
        assertEquals(1, response.structuredAnalysis!!.inferences.size)
        assertEquals(1, response.structuredAnalysis!!.hypotheses.size)
        assertEquals(1, response.structuredAnalysis!!.recommendations.size)
    }

    @Test
    fun testParseCTQRecommendation() {
        val json = """
            {
              "ctqName": "Deep Focus Duration",
              "operationalDefinition": "Minutes of continuous single-tasking without browser tab switching",
              "unitOfMeasure": "Minutes",
              "suggestedTarget": 45.0,
              "upperSpecLimit": 60.0,
              "lowerSpecLimit": 30.0,
              "rationale": "High-yield cognitive work"
            }
        """.trimIndent()

        val ctq = AIResponseParser.parseCTQ(json, "Productivity")
        assertEquals("Deep Focus Duration", ctq.ctqName)
        assertEquals(45.0, ctq.suggestedTarget, 0.001)
        assertEquals(60.0, ctq.upperSpecLimit!!, 0.001)
        assertEquals(30.0, ctq.lowerSpecLimit!!, 0.001)
    }

    @Test
    fun testParseRCAResult() {
        val json = """
            {
              "primaryHypotheses": ["Late dinner causes sleep fragmentation"],
              "fiveWhysDraft": ["Tired in morning -> Late bedtime -> Late dinner -> Late meeting -> No calendar buffer"],
              "fishboneCategories": {
                "Environment": ["Kitchen noise"],
                "Schedule": ["Overlapping evening calls"]
              },
              "suggestedVerificationTest": "Finish dinner before 7:30 PM for 5 days"
            }
        """.trimIndent()

        val rca = AIResponseParser.parseRCA(json)
        assertEquals(1, rca.primaryHypotheses.size)
        assertTrue(rca.fishboneCategories.containsKey("Environment"))
        assertEquals("Finish dinner before 7:30 PM for 5 days", rca.suggestedVerificationTest)
    }

    @Test
    fun testParseExperimentDesign() {
        val json = """
            {
              "hypothesis": "Morning workout increases afternoon alertness by +1.5",
              "intervention": "20-minute brisk walk at 7:30 AM",
              "recommendedDurationDays": 7,
              "successCriterion": "Afternoon energy >= 7.5 on 5/7 days",
              "guardrails": ["Do not reduce sleep below 7 hours"],
              "evaluationMethod": "Compare 7-day test mean to baseline"
            }
        """.trimIndent()

        val exp = AIResponseParser.parseExperiment(json, "Energy Project")
        assertEquals("Morning workout increases afternoon alertness by +1.5", exp.hypothesis)
        assertEquals(7, exp.recommendedDurationDays)
        assertEquals(1, exp.guardrails.size)
    }

    @Test
    fun testParseWeeklyReview() {
        val json = """
            {
              "executiveSummary": "Process shows positive shift with 95% compliance.",
              "processStabilityScore": 95.0,
              "highlightedWins": ["Stabilized morning wake time", "Zero missed logs"],
              "outOfControlAlerts": [],
              "actionItemsForNextWeek": ["Formulate control plan"]
            }
        """.trimIndent()

        val review = AIResponseParser.parseWeeklyReview(json)
        assertEquals(95.0, review.processStabilityScore, 0.001)
        assertEquals(2, review.highlightedWins.size)
        assertEquals("Formulate control plan", review.actionItemsForNextWeek[0])
    }
}
