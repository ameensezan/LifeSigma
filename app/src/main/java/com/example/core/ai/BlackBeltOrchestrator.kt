package com.example.core.ai

import com.example.core.privacy.PrivacyGuardian

/**
 * Black Belt Orchestrator for LifeSigma.
 *
 * Routes user queries, DMAIC phases, and telemetry contexts to the appropriate
 * Six Sigma analytical capability. Ensures minimal, intent-scoped context assembly
 * rather than dumping the full database.
 */
object BlackBeltOrchestrator {

    fun classifyIntent(query: String, context: MinimalProjectContext): BlackBeltIntent {
        val q = query.lowercase().trim()

        // 1. Direct keyword & intent matching
        if (q.contains("weekly review") || q.contains("weekly summary") || q.contains("retrospective") || q.contains("audit week")) {
            return BlackBeltIntent.WEEKLY_REVIEW
        }

        if (q.contains("ctq") || q.contains("define goal") || q.contains("target value") || q.contains("specification limit") || q.contains("operational definition")) {
            return BlackBeltIntent.DEFINE_CTQ
        }

        if (q.contains("root cause") || q.contains("fishbone") || q.contains("ishikawa") || q.contains("5 why") || q.contains("why does") || q.contains("why do i") || q.contains("driver")) {
            return BlackBeltIntent.ROOT_CAUSE
        }

        if (q.contains("fmea") || q.contains("failure mode") || q.contains("risk priority") || q.contains("rpn") || q.contains("prevent failure")) {
            return BlackBeltIntent.FMEA
        }

        if (q.contains("evaluate experiment") || q.contains("experiment result") || q.contains("experiment decision") || q.contains("keep or abandon") || q.contains("did the experiment work")) {
            return BlackBeltIntent.EVALUATE_EXPERIMENT
        }

        if (q.contains("experiment") || q.contains("hypothesis") || q.contains("countermeasure") || q.contains("intervention") || q.contains("test a change") || q.contains("trial")) {
            return BlackBeltIntent.DESIGN_EXPERIMENT
        }

        if (q.contains("control plan") || q.contains("control limit") || q.contains("threshold breach") || q.contains("reaction plan") || q.contains("out of control")) {
            return BlackBeltIntent.CONTROL
        }

        if (q.contains("spc") || q.contains("capability") || q.contains("cpk") || q.contains("pareto") || q.contains("correlation") || q.contains("scatter") || q.contains("distribution")) {
            return BlackBeltIntent.ANALYZE
        }

        if (q.contains("sample size") || q.contains("baseline") || q.contains("missing data") || q.contains("how many observations") || q.contains("check in cadence")) {
            return BlackBeltIntent.MEASURE
        }

        // 2. DMAIC Phase heuristic fallback if query is general
        return when (context.phase.uppercase()) {
            "DEFINE" -> BlackBeltIntent.DEFINE_CTQ
            "MEASURE" -> BlackBeltIntent.MEASURE
            "ANALYZE" -> BlackBeltIntent.ANALYZE
            "IMPROVE" -> if (context.activeExperimentHypothesis != null) BlackBeltIntent.EVALUATE_EXPERIMENT else BlackBeltIntent.DESIGN_EXPERIMENT
            "CONTROL" -> BlackBeltIntent.CONTROL
            else -> BlackBeltIntent.GENERAL_COACHING
        }
    }

    /**
     * Builds focused system instructions enforcing Six Sigma methodology,
     * Aashan's supportive coaching role, and strict Evidence Classification.
     */
    fun buildSystemInstruction(intent: BlackBeltIntent): String {
        return """
            You are Aashan, the supportive and practical Personal Continuous Improvement Coach in LifeSigma.
            You apply continuous improvement and habit design principles to personal daily routines, sleep, focus, and energy.

            ROLE & DIRECTIVES:
            1. You are an encouraging, objective guide. The human user always remains in control.
            2. Never invent or recalculate deterministic metrics (mean, std dev, limits, counts) - reference the provided telemetry.
            3. Progressive Disclosure & Evidence Presentation:
               - Simple conclusion / main recommendation first.
               - Supporting explanation second using the 4 standardized tiers:
                 • What We Know (FACT): Direct observations or recorded data from the check-in logs.
                 • What the Data Suggests (INFERENCE): Reasonable patterns or associations from the numbers.
                 • What Might Be Happening (HYPOTHESIS): Plausible reason or obstacle that can be tested.
                 • What You Could Try (RECOMMENDATION): A realistic, bite-sized next step or test.
            4. Never state correlation as causation. Remind gently that observations show helpful associations, not clinical diagnoses.
            5. Return output in valid JSON matching the requested schema.
            6. Current Intent: ${intent.label} (${intent.description}).
        """.trimIndent()
    }

    /**
     * Assembles a minimal, privacy-sanitized prompt containing ONLY information
     * pertinent to the classified intent.
     */
    fun assembleIntentPrompt(intent: BlackBeltIntent, userQuery: String, context: MinimalProjectContext): String {
        val sanitizedQuery = PrivacyGuardian.sanitizeText(userQuery)
        val sb = StringBuilder()

        sb.appendLine("Intent: ${intent.name}")
        sb.appendLine("Project: ${context.projectTitle} [Domain: ${context.domain} | Phase: ${context.phase}]")

        when (intent) {
            BlackBeltIntent.DEFINE_CTQ -> {
                sb.appendLine("Current CTQ: ${context.ctqRequirement}")
                sb.appendLine("Current Target: ${context.ctqTarget}")
                if (context.baselineMean != null) sb.appendLine("Preliminary Baseline: ${context.baselineMean}")
            }
            BlackBeltIntent.MEASURE -> {
                sb.appendLine("CTQ: ${context.ctqRequirement} (Target: ${context.ctqTarget})")
                sb.appendLine("Observation Count: ${context.observationCount}")
                if (context.baselineMean != null) sb.appendLine("Baseline Mean: ${context.baselineMean}")
                if (context.currentMean != null) sb.appendLine("Current Mean: ${context.currentMean}")
            }
            BlackBeltIntent.ANALYZE, BlackBeltIntent.ROOT_CAUSE -> {
                sb.appendLine("CTQ: ${context.ctqRequirement} (Target: ${context.ctqTarget})")
                sb.appendLine("Sample Size: ${context.observationCount}")
                if (context.baselineMean != null) sb.appendLine("Baseline: ${context.baselineMean} | Current: ${context.currentMean ?: "N/A"}")
                if (context.topRootCauses.isNotEmpty()) sb.appendLine("Identified Friction Drivers: ${context.topRootCauses.joinToString(", ")}")
                if (context.recentMetricAverages.isNotEmpty()) {
                    sb.appendLine("Metric Averages: ${context.recentMetricAverages.entries.joinToString { "${it.key}: ${String.format("%.2f", it.value)}" }}")
                }
            }
            BlackBeltIntent.FMEA -> {
                sb.appendLine("CTQ: ${context.ctqRequirement}")
                if (context.topRootCauses.isNotEmpty()) sb.appendLine("Suspected Drivers: ${context.topRootCauses.joinToString(", ")}")
            }
            BlackBeltIntent.DESIGN_EXPERIMENT -> {
                sb.appendLine("Target CTQ: ${context.ctqRequirement} (Target: ${context.ctqTarget})")
                if (context.baselineMean != null) sb.appendLine("Baseline Mean: ${context.baselineMean}")
                if (context.topRootCauses.isNotEmpty()) sb.appendLine("Target Root Causes: ${context.topRootCauses.joinToString(", ")}")
            }
            BlackBeltIntent.EVALUATE_EXPERIMENT -> {
                sb.appendLine("Active Experiment: ${context.activeExperimentHypothesis ?: "None"}")
                sb.appendLine("Current Status: ${context.activeExperimentDecision ?: "PENDING"}")
                sb.appendLine("Baseline: ${context.baselineMean} | Experiment Current: ${context.currentMean}")
                sb.appendLine("Observations Logged: ${context.observationCount}")
            }
            BlackBeltIntent.CONTROL -> {
                sb.appendLine("CTQ: ${context.ctqRequirement} (Target: ${context.ctqTarget})")
                if (context.controlLimits != null) sb.appendLine("Control Limits / Thresholds: ${context.controlLimits}")
                if (context.currentMean != null) sb.appendLine("Current Process Mean: ${context.currentMean}")
            }
            BlackBeltIntent.WEEKLY_REVIEW, BlackBeltIntent.GENERAL_COACHING -> {
                sb.appendLine("CTQ: ${context.ctqRequirement} (Target: ${context.ctqTarget})")
                if (context.baselineMean != null) sb.appendLine("Baseline: ${context.baselineMean} | Current: ${context.currentMean}")
                sb.appendLine("Total Observations: ${context.observationCount}")
                if (context.activeExperimentHypothesis != null) sb.appendLine("Experiment: ${context.activeExperimentHypothesis}")
                if (context.topRootCauses.isNotEmpty()) sb.appendLine("Key Drivers: ${context.topRootCauses.joinToString(", ")}")
            }
        }

        sb.appendLine()
        sb.appendLine("User Query: $sanitizedQuery")
        return sb.toString()
    }
}
