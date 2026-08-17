package com.example.core.dmaic

enum class DMAICPhase(val displayName: String, val order: Int, val description: String) {
    DEFINE("Define", 1, "Formulate the problem, business impact, boundary scope, and Critical to Quality (CTQ) targets."),
    MEASURE("Measure", 2, "Establish measurement system, log daily observations, and quantify baseline performance."),
    ANALYZE("Analyze", 3, "Perform Root Cause Analysis (5-Whys, Fishbone), Pareto distribution, and correlation identification."),
    IMPROVE("Improve", 4, "Conduct Failure Mode and Effects Analysis (FMEA) and run disciplined hypothesis experiments."),
    CONTROL("Control", 5, "Establish statistical control thresholds, review cadence, and proactive reaction plans."),
    COMPLETED("Completed", 6, "Process stabilized with documented capability gain and sustained operational control.");

    fun nextPhase(): DMAICPhase? {
        return when (this) {
            DEFINE -> MEASURE
            MEASURE -> ANALYZE
            ANALYZE -> IMPROVE
            IMPROVE -> CONTROL
            CONTROL -> COMPLETED
            COMPLETED -> null
        }
    }

    fun previousPhase(): DMAICPhase? {
        return when (this) {
            DEFINE -> null
            MEASURE -> DEFINE
            ANALYZE -> MEASURE
            IMPROVE -> ANALYZE
            CONTROL -> IMPROVE
            COMPLETED -> CONTROL
        }
    }
}

sealed class PhaseTransitionResult {
    data class Success(val newPhase: DMAICPhase, val message: String) : PhaseTransitionResult()
    data class Blocked(val currentPhase: DMAICPhase, val targetPhase: DMAICPhase, val reasons: List<String>) : PhaseTransitionResult()
}

object DMAICStateMachine {

    fun canTransition(
        currentPhase: DMAICPhase,
        targetPhase: DMAICPhase,
        hasCTQ: Boolean,
        observationCount: Int,
        hasRootCauses: Boolean,
        hasExperiment: Boolean,
        hasControlPlan: Boolean
    ): PhaseTransitionResult {
        // Only allow stepping forward one step at a time or stepping back
        if (targetPhase.order < currentPhase.order) {
            return PhaseTransitionResult.Success(targetPhase, "Stepped back to ${targetPhase.displayName} phase.")
        }

        if (targetPhase.order > currentPhase.order + 1) {
            return PhaseTransitionResult.Blocked(
                currentPhase,
                targetPhase,
                listOf("Cannot skip DMAIC phases. Complete ${currentPhase.nextPhase()?.displayName} before proceeding.")
            )
        }

        val blockers = mutableListOf<String>()

        when (currentPhase) {
            DMAICPhase.DEFINE -> {
                if (!hasCTQ) {
                    blockers.add("Critical to Quality (CTQ) target specification is required before entering Measure phase.")
                }
            }
            DMAICPhase.MEASURE -> {
                if (observationCount < 3) {
                    blockers.add("At least 3 observations are required to compute a baseline before entering Analyze phase (Current: $observationCount).")
                }
            }
            DMAICPhase.ANALYZE -> {
                if (!hasRootCauses) {
                    blockers.add("Root Cause Analysis (RCA) or key drivers must be documented before designing improvements.")
                }
            }
            DMAICPhase.IMPROVE -> {
                if (!hasExperiment) {
                    blockers.add("At least one hypothesis-driven experiment with decision criteria must be created before setting up Control plans.")
                }
            }
            DMAICPhase.CONTROL -> {
                if (!hasControlPlan) {
                    blockers.add("A Control Plan with warning & control thresholds and a reaction plan is required to complete the project.")
                }
            }
            DMAICPhase.COMPLETED -> {
                return PhaseTransitionResult.Blocked(currentPhase, targetPhase, listOf("Project is already completed."))
            }
        }

        return if (blockers.isEmpty()) {
            PhaseTransitionResult.Success(targetPhase, "Phase gate passed. Promoted to ${targetPhase.displayName}.")
        } else {
            PhaseTransitionResult.Blocked(currentPhase, targetPhase, blockers)
        }
    }
}
