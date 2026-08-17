package com.example.core.ai

import com.example.core.privacy.PrivacyGuardian

object ContextEngine {

    fun assembleProjectContext(
        projectId: Long,
        title: String,
        domain: String,
        phase: String,
        ctqRequirement: String,
        ctqTarget: Double,
        baselineMean: Double?,
        currentMean: Double?,
        obsCount: Int,
        activeExpHypothesis: String?,
        activeExpDecision: String?,
        recentAverages: Map<String, Double>,
        topRootCauses: List<String>,
        controlLimits: String?
    ): MinimalProjectContext {
        return PrivacyGuardian.buildSanitizedContext(
            projectId = projectId,
            title = title,
            domain = domain,
            phase = phase,
            ctqRequirement = ctqRequirement,
            ctqTarget = ctqTarget,
            baseline = baselineMean,
            current = currentMean,
            obsCount = obsCount,
            activeExpHypothesis = activeExpHypothesis,
            activeExpDecision = activeExpDecision,
            metricAverages = recentAverages,
            rootCauses = topRootCauses,
            controlLimits = controlLimits
        )
    }

    fun formatPromptWithContext(request: AIRequest): String {
        val ctx = request.projectContext
        val sb = StringBuilder()
        sb.appendLine("=== LIFESIGMA CONTEXT ===")
        sb.appendLine("Project: ${ctx.projectTitle} [Domain: ${ctx.domain}]")
        sb.appendLine("DMAIC Phase: ${ctx.phase}")
        sb.appendLine("Critical to Quality (CTQ): ${ctx.ctqRequirement} (Target: ${ctx.ctqTarget})")
        if (ctx.baselineMean != null) {
            sb.appendLine("Baseline Mean: ${String.format("%.2f", ctx.baselineMean)} | Current Mean: ${ctx.currentMean?.let { String.format("%.2f", it) } ?: "N/A"}")
        }
        sb.appendLine("Sample Size (Observations): ${ctx.observationCount}")
        if (ctx.topRootCauses.isNotEmpty()) {
            sb.appendLine("Top Root Causes: ${ctx.topRootCauses.joinToString(", ")}")
        }
        if (ctx.activeExperimentHypothesis != null) {
            sb.appendLine("Active Experiment: ${ctx.activeExperimentHypothesis} [Decision: ${ctx.activeExperimentDecision ?: "IN_PROGRESS"}]")
        }
        if (ctx.controlLimits != null) {
            sb.appendLine("Control Limits: ${ctx.controlLimits}")
        }
        sb.appendLine("=========================")
        sb.appendLine()
        sb.appendLine("User Query: ${request.userPrompt}")
        return sb.toString()
    }
}
