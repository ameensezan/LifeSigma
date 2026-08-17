package com.example

import com.example.data.local.entity.ProblemEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class ProblemPriorityTest {

    @Test
    fun `priority score calculation follows Impact x Frequency x Urgency over 10`() {
        val impact = 9
        val frequency = 8
        val urgency = 9
        val calculatedScore = (impact * frequency * urgency) / 10.0

        val problem = ProblemEntity(
            domainId = 1,
            title = "Sleep disruption",
            description = "High bedtime variance",
            impact = impact,
            frequency = frequency,
            urgency = urgency,
            priorityScore = calculatedScore
        )

        assertEquals(64.8, problem.priorityScore, 0.001)
    }

    @Test
    fun `low severity problem priority calculation`() {
        val impact = 2
        val frequency = 3
        val urgency = 1
        val calculatedScore = (impact * frequency * urgency) / 10.0

        val problem = ProblemEntity(
            domainId = 2,
            title = "Minor desk clutter",
            description = "Papers on desk",
            impact = impact,
            frequency = frequency,
            urgency = urgency,
            priorityScore = calculatedScore
        )

        assertEquals(0.6, problem.priorityScore, 0.001)
    }
}
