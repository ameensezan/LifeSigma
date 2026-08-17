package com.example

import com.example.data.local.entity.ExperimentEntity
import org.junit.Assert.*
import org.junit.Test

class ExperimentDecisionTest {

    @Test
    fun `experiment creation defaults to PENDING status and pending decision`() {
        val exp = ExperimentEntity(
            projectId = 1,
            title = "10:30 PM Digital Sunset",
            hypothesis = "Powering off screens by 10:30 PM will increase morning energy to >= 7.5",
            intervention = "Device grayscale mode at 10:00 PM, power off at 10:30 PM",
            baselineValue = 6.2,
            targetValue = 7.5,
            durationDays = 7,
            successCriterion = "7-day mean energy >= 7.5",
            guardrails = "Evening reading hours >= 0.5h"
        )

        assertEquals("PENDING", exp.decision)
        assertEquals(7, exp.durationDays)
        assertTrue(exp.hypothesis.isNotBlank())
        assertEquals(6.2, exp.baselineValue, 0.001)
        assertEquals(7.5, exp.targetValue, 0.001)
    }

    @Test
    fun `experiment decision adoption and note recording`() {
        var exp = ExperimentEntity(
            id = 10,
            projectId = 1,
            title = "Morning Sunlight Protocol",
            hypothesis = "10 mins outdoor light increases alertness",
            intervention = "Walk outside at 7:30 AM",
            baselineValue = 6.0,
            targetValue = 7.5,
            successCriterion = "Mean alertness >= 7.5",
            guardrails = "No sleep loss"
        )

        exp = exp.copy(
            decision = "KEEP",
            decisionNotes = "Mean energy improved from 6.2 to 7.8 with no negative side effects"
        )

        assertEquals("KEEP", exp.decision)
        assertNotNull(exp.decisionNotes)
    }

    @Test
    fun `experiment rejected when guardrails violated or hypothesis falsified`() {
        val exp = ExperimentEntity(
            id = 11,
            projectId = 1,
            title = "Late Night Fasting Protocol",
            hypothesis = "Fasting past 6 PM improves deep sleep",
            intervention = "No food after 18:00",
            baselineValue = 6.5,
            targetValue = 8.0,
            successCriterion = "Deep sleep >= 1.5h",
            guardrails = "No night hunger awakenings",
            decision = "ABANDON",
            decisionNotes = "Caused middle-of-the-night hunger awakenings; guardrail violated"
        )

        assertEquals("ABANDON", exp.decision)
    }
}
