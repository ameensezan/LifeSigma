package com.example

import com.example.core.dmaic.DMAICPhase
import com.example.core.dmaic.DMAICStateMachine
import com.example.core.dmaic.PhaseTransitionResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DMAICStateMachineTest {

    @Test
    fun `step backward is always allowed`() {
        val result = DMAICStateMachine.canTransition(
            currentPhase = DMAICPhase.ANALYZE,
            targetPhase = DMAICPhase.MEASURE,
            hasCTQ = false,
            observationCount = 0,
            hasRootCauses = false,
            hasExperiment = false,
            hasControlPlan = false
        )
        assertTrue(result is PhaseTransitionResult.Success)
    }

    @Test
    fun `cannot skip phases`() {
        val result = DMAICStateMachine.canTransition(
            currentPhase = DMAICPhase.DEFINE,
            targetPhase = DMAICPhase.ANALYZE,
            hasCTQ = true,
            observationCount = 10,
            hasRootCauses = true,
            hasExperiment = true,
            hasControlPlan = true
        )
        assertTrue(result is PhaseTransitionResult.Blocked)
        val blocked = result as PhaseTransitionResult.Blocked
        assertTrue(blocked.reasons.first().contains("Cannot skip DMAIC phases"))
    }

    @Test
    fun `define to measure requires CTQ`() {
        val blockedResult = DMAICStateMachine.canTransition(
            currentPhase = DMAICPhase.DEFINE,
            targetPhase = DMAICPhase.MEASURE,
            hasCTQ = false,
            observationCount = 0,
            hasRootCauses = false,
            hasExperiment = false,
            hasControlPlan = false
        )
        assertTrue(blockedResult is PhaseTransitionResult.Blocked)

        val allowedResult = DMAICStateMachine.canTransition(
            currentPhase = DMAICPhase.DEFINE,
            targetPhase = DMAICPhase.MEASURE,
            hasCTQ = true,
            observationCount = 0,
            hasRootCauses = false,
            hasExperiment = false,
            hasControlPlan = false
        )
        assertTrue(allowedResult is PhaseTransitionResult.Success)
    }

    @Test
    fun `measure to analyze requires at least 3 baseline observations`() {
        val blockedResult = DMAICStateMachine.canTransition(
            currentPhase = DMAICPhase.MEASURE,
            targetPhase = DMAICPhase.ANALYZE,
            hasCTQ = true,
            observationCount = 2,
            hasRootCauses = false,
            hasExperiment = false,
            hasControlPlan = false
        )
        assertTrue(blockedResult is PhaseTransitionResult.Blocked)

        val allowedResult = DMAICStateMachine.canTransition(
            currentPhase = DMAICPhase.MEASURE,
            targetPhase = DMAICPhase.ANALYZE,
            hasCTQ = true,
            observationCount = 5,
            hasRootCauses = false,
            hasExperiment = false,
            hasControlPlan = false
        )
        assertTrue(allowedResult is PhaseTransitionResult.Success)
    }

    @Test
    fun `analyze to improve requires root cause drivers`() {
        val blockedResult = DMAICStateMachine.canTransition(
            currentPhase = DMAICPhase.ANALYZE,
            targetPhase = DMAICPhase.IMPROVE,
            hasCTQ = true,
            observationCount = 5,
            hasRootCauses = false,
            hasExperiment = false,
            hasControlPlan = false
        )
        assertTrue(blockedResult is PhaseTransitionResult.Blocked)

        val allowedResult = DMAICStateMachine.canTransition(
            currentPhase = DMAICPhase.ANALYZE,
            targetPhase = DMAICPhase.IMPROVE,
            hasCTQ = true,
            observationCount = 5,
            hasRootCauses = true,
            hasExperiment = false,
            hasControlPlan = false
        )
        assertTrue(allowedResult is PhaseTransitionResult.Success)
    }

    @Test
    fun `improve to control requires experiment`() {
        val blockedResult = DMAICStateMachine.canTransition(
            currentPhase = DMAICPhase.IMPROVE,
            targetPhase = DMAICPhase.CONTROL,
            hasCTQ = true,
            observationCount = 5,
            hasRootCauses = true,
            hasExperiment = false,
            hasControlPlan = false
        )
        assertTrue(blockedResult is PhaseTransitionResult.Blocked)

        val allowedResult = DMAICStateMachine.canTransition(
            currentPhase = DMAICPhase.IMPROVE,
            targetPhase = DMAICPhase.CONTROL,
            hasCTQ = true,
            observationCount = 5,
            hasRootCauses = true,
            hasExperiment = true,
            hasControlPlan = false
        )
        assertTrue(allowedResult is PhaseTransitionResult.Success)
    }

    @Test
    fun `control to completed requires control plan with thresholds`() {
        val blockedResult = DMAICStateMachine.canTransition(
            currentPhase = DMAICPhase.CONTROL,
            targetPhase = DMAICPhase.COMPLETED,
            hasCTQ = true,
            observationCount = 5,
            hasRootCauses = true,
            hasExperiment = true,
            hasControlPlan = false
        )
        assertTrue(blockedResult is PhaseTransitionResult.Blocked)

        val allowedResult = DMAICStateMachine.canTransition(
            currentPhase = DMAICPhase.CONTROL,
            targetPhase = DMAICPhase.COMPLETED,
            hasCTQ = true,
            observationCount = 5,
            hasRootCauses = true,
            hasExperiment = true,
            hasControlPlan = true
        )
        assertTrue(allowedResult is PhaseTransitionResult.Success)
    }
}
