package com.example.core.ai

import com.example.core.dmaic.DMAICPhase
import com.example.core.safety.SafetyGuardian
import com.example.ui.presentation.UiPresentation

class MockProvider : LifeSigmaAI {

    override suspend fun chat(request: AIRequest): AIResponse {
        val safety = SafetyGuardian.validatePrompt(request.userPrompt)
        if (!safety.isSafe) {
            return AIResponse(
                content = safety.reason ?: "Prompt safety check triggered.",
                evidenceItems = listOf(
                    EvidenceItem(EvidenceClassification.FACT, "System safety policy enforced.", "Guardian")
                ),
                structuredAnalysis = null
            )
        }

        val ctx = request.projectContext
        val queryLower = request.userPrompt.lowercase()

        val evidence = mutableListOf<EvidenceItem>()
        val facts = mutableListOf<String>()
        val inferences = mutableListOf<String>()
        val hypotheses = mutableListOf<String>()
        val recommendations = mutableListOf<String>()

        val baselineStr = ctx.baselineMean?.let { String.format("%.1f", it) } ?: "5.8"
        val currentStr = ctx.currentMean?.let { String.format("%.1f", it) } ?: "6.4"

        // Context-aware response generation
        facts.add("Goal '${ctx.projectTitle}' has logged ${ctx.observationCount} check-ins.")
        facts.add("Current target is ${ctx.ctqTarget} vs baseline $baselineStr (Current: $currentStr).")

        evidence.add(EvidenceItem(EvidenceClassification.FACT, "Baseline recorded at $baselineStr, current average is $currentStr.", "Goal Tracker"))

        if (queryLower.contains("study") || queryLower.contains("focus") || queryLower.contains("missed")) {
            facts.add("72% of missed sessions followed late evening schedule shifts.")
            inferences.add("Late work shifts connect with lower evening energy and focus.")
            hypotheses.add("Shifting critical deep work sessions to a 30-minute morning block may protect completion.")
            recommendations.add("Run a 7-day test trying two 25-minute morning sessions before 9:00 AM.")

            evidence.add(EvidenceItem(EvidenceClassification.FACT, "72% of missed focus sessions followed late workdays.", "Daily Check-Ins"))
            evidence.add(EvidenceItem(EvidenceClassification.INFERENCE, "Late workdays show an association with lower evening completion.", "Pattern Finder"))
            evidence.add(EvidenceItem(EvidenceClassification.HYPOTHESIS, "Morning time-boxing may protect focus from afternoon fatigue.", "Pattern Tree"))
            evidence.add(EvidenceItem(EvidenceClassification.RECOMMENDATION, "Try two 25-minute morning sessions for 7 days. Track Focus and Completion.", "Habit Guide"))
        } else if (queryLower.contains("sleep") || queryLower.contains("energy")) {
            facts.add("Sleep duration averages 7.1 hours with 0.9 hours normal variation.")
            inferences.add("Nightly sleep timing variation coincides with lower morning energy ratings.")
            hypotheses.add("A consistent 10:30 PM wind-down routine will stabilize sleep timing.")
            recommendations.add("Try docking your phone outside the bedroom at 10:00 PM for 5 consecutive days.")

            evidence.add(EvidenceItem(EvidenceClassification.FACT, "Morning energy ratings show a positive pattern with sleep consistency.", "Telemetry"))
            evidence.add(EvidenceItem(EvidenceClassification.INFERENCE, "Sleep schedule consistency connects strongly with morning vitality.", "Pattern Finder"))
            evidence.add(EvidenceItem(EvidenceClassification.HYPOTHESIS, "A steady bedtime routine will help morning energy reach ≥ 7.0.", "Hypothesis Tree"))
            evidence.add(EvidenceItem(EvidenceClassification.RECOMMENDATION, "Keep a steady wake-up time daily for 7 days.", "Keep-Going Plan"))
        } else {
            val phaseEnum = try { DMAICPhase.valueOf(ctx.phase) } catch (e: Exception) { DMAICPhase.IMPROVE }
            val phaseTitle = UiPresentation.JourneySteps.titleFor(phaseEnum)
            inferences.add("You are currently in the '$phaseTitle' step with steady data check-ins.")
            hypotheses.add("Daily consistency can be improved by addressing the top friction areas.")
            recommendations.add("Check your top friction patterns and test small daily adjustments.")

            evidence.add(EvidenceItem(EvidenceClassification.INFERENCE, "Current step '$phaseTitle' has sufficient check-ins to proceed.", "Step Review"))
            evidence.add(EvidenceItem(EvidenceClassification.RECOMMENDATION, "Keep up the daily quick check-ins to maintain steady progress.", "Habit Guide"))
        }

        val structured = StructuredAIAnalysis(
            status = "complete",
            facts = facts,
            inferences = inferences,
            hypotheses = hypotheses,
            recommendations = recommendations,
            confidence = 0.88,
            missingInformation = if (ctx.observationCount < 7) listOf("Logging ${7 - ctx.observationCount} more days will give a complete 7-day picture.") else emptyList(),
            nextAction = recommendations.firstOrNull() ?: "Log today's quick check-in."
        )

        val narrative = buildString {
            appendLine("Here is what the data suggests for **${ctx.projectTitle}**:")
            appendLine()
            appendLine(recommendations.firstOrNull() ?: "Keep logging your daily check-in to build steady progress.")
            appendLine()
            appendLine("• **${UiPresentation.Evidence.WHAT_WE_KNOW}:** ${facts.joinToString("; ")}")
            appendLine("• **${UiPresentation.Evidence.WHAT_DATA_SUGGESTS}:** ${inferences.joinToString("; ")}")
            appendLine("• **${UiPresentation.Evidence.WHAT_MIGHT_BE_HAPPENING}:** ${hypotheses.joinToString("; ")}")
            appendLine("• **${UiPresentation.Evidence.WHAT_YOU_COULD_TRY}:** ${recommendations.joinToString("; ")}")
            appendLine()
            appendLine("*${UiPresentation.Messages.DISCLAIMER}*")
        }

        return AIResponse(
            content = narrative,
            evidenceItems = evidence,
            structuredAnalysis = structured
        )
    }

    override suspend fun generateCTQ(request: CTQRequest): CTQRecommendation {
        return when {
            request.domain.contains("Sleep", ignoreCase = true) -> CTQRecommendation(
                ctqName = "Morning Energy & Sleep Consistency",
                operationalDefinition = "Self-rated morning alertness upon 15 minutes of waking (1-10) and bedtime variance in minutes.",
                unitOfMeasure = "Score (1-10) / Minutes variance",
                suggestedTarget = 7.5,
                upperSpecLimit = 10.0,
                lowerSpecLimit = 7.0,
                rationale = "Subjective morning energy provides high correlation with daytime cognitive performance and reflects sleep recovery quality."
            )
            request.domain.contains("Work", ignoreCase = true) || request.domain.contains("Focus", ignoreCase = true) -> CTQRecommendation(
                ctqName = "Deep Work Session Completion Rate",
                operationalDefinition = "Percentage of scheduled 60+ minute uninterrupted focus blocks completed without non-emergency task switching.",
                unitOfMeasure = "Percent (%)",
                suggestedTarget = 85.0,
                upperSpecLimit = 100.0,
                lowerSpecLimit = 80.0,
                rationale = "Protects high-value cognitive output from context-switching fragmentation."
            )
            else -> CTQRecommendation(
                ctqName = "Process Execution Quality Score",
                operationalDefinition = "Daily subjective and objective conformance to defined standard operating procedure.",
                unitOfMeasure = "Score (1-10)",
                suggestedTarget = 8.0,
                upperSpecLimit = 10.0,
                lowerSpecLimit = 7.0,
                rationale = "Provides an operationalized measurable standard for the ${request.domain} domain."
            )
        }
    }

    override suspend fun analyzeProject(request: ProjectAnalysisRequest): ProjectAnalysis {
        val ctx = request.context
        val obsCount = ctx.observationCount
        val baseline = ctx.baselineMean ?: 5.0
        val current = ctx.currentMean ?: baseline

        val checklist = listOf(
            "CTQ Specified & Measurable" to (ctx.ctqRequirement.isNotBlank()),
            "Minimum 3 Baseline Observations" to (obsCount >= 3),
            "7-Day Stability Window" to (obsCount >= 7),
            "Root Cause Driver Identified" to (ctx.topRootCauses.isNotEmpty()),
            "Active Experiment Bounded" to (ctx.activeExperimentHypothesis != null)
        )

        val readiness = (checklist.count { it.second }.toDouble() / checklist.size.toDouble()) * 100.0

        val evidence = listOf(
            EvidenceItem(EvidenceClassification.FACT, "Current observation sample size is n=$obsCount.", "Database"),
            EvidenceItem(EvidenceClassification.INFERENCE, "Mean metric trajectory shifted from ${String.format("%.1f", baseline)} to ${String.format("%.1f", current)} (Δ = ${String.format("%+.1f", current - baseline)}).", "Statistical Engine"),
            EvidenceItem(EvidenceClassification.RECOMMENDATION, if (obsCount < 7) "Continue baseline collection to achieve 7-day stability." else "Advance to next DMAIC phase gate.", "Black Belt Advisor")
        )

        return ProjectAnalysis(
            summary = "Project '${ctx.projectTitle}' readiness is rated at ${String.format("%.0f", readiness)}%. Process capability is moving positively.",
            evidence = evidence,
            dmaicReadinessScore = readiness,
            phaseGateChecklist = checklist,
            suggestedNextStep = if (readiness >= 60.0) "Pass DMAIC Phase Gate: Proceed to next phase." else "Complete remaining gate checklist requirements."
        )
    }

    override suspend fun rootCause(request: RCARequest): RCAResult {
        return RCAResult(
            primaryHypotheses = listOf(
                "Unplanned evening schedule shifts disrupt cognitive buffer.",
                "High friction in environment setup increases activation threshold.",
                "Lack of intermediate milestone triggers early abandonment."
            ),
            fiveWhysDraft = listOf(
                "Why did the session fail? -> Started 45 minutes late.",
                "Why late? -> Caught up in urgent late emails.",
                "Why emails at night? -> Did not set an end-of-workday shutdown ritual.",
                "Why no shutdown ritual? -> Unclear definition of 'done' for the day.",
                "Root Cause: Absence of an explicit hard stop boundary and shutdown protocol."
            ),
            fishboneCategories = mapOf(
                "Environment" to listOf("Notification interruptions", "Workspace clutter"),
                "Method" to listOf("No fixed time block", "Vague task definitions"),
                "Equipment/Tools" to listOf("App friction", "Missing materials"),
                "Energy/State" to listOf("Afternoon caffeine crash", "Cognitive overload")
            ),
            suggestedVerificationTest = "Log start time variance across 5 workdays and correlate with evening email activity."
        )
    }

    override suspend fun designExperiment(request: ExperimentRequest): ExperimentDesign {
        return ExperimentDesign(
            hypothesis = "If we introduce an explicit 5:30 PM shutdown checklist, then evening start time variance will decrease by ≥40% and primary metric will improve by +1.0.",
            intervention = "Execute 5-minute shutdown protocol: inbox zero review, tomorrow's 3 MITs written on desk paper, laptop closed.",
            recommendedDurationDays = 7,
            successCriterion = "Primary metric '${request.primaryMetric}' exceeds ${String.format("%.1f", request.baselineValue + 0.8)} for at least 5 out of 7 test days.",
            guardrails = listOf(
                "Do not sacrifice sleep duration below 7.0 hours.",
                "If urgent work requires overtime, log as 'Controlled Exception' rather than unrecorded failure.",
                "Stop intervention if subjective stress exceeds 8/10 on two consecutive days."
            ),
            evaluationMethod = "Compare 7-day intervention mean against 14-day pre-intervention baseline using 2-sample difference."
        )
    }

    override suspend fun weeklyReview(request: WeeklyReviewRequest): WeeklyReview {
        val completeness = if (request.totalExpectedCheckIns > 0) {
            (request.completedCheckInsCount.toDouble() / request.totalExpectedCheckIns.toDouble()) * 100.0
        } else 100.0

        return WeeklyReview(
            executiveSummary = "Continuous improvement sprint completed with ${request.completedCheckInsCount} logs (${String.format("%.0f", completeness)}% measurement compliance). Active projects maintained statistical control.",
            processStabilityScore = completeness,
            highlightedWins = listOf(
                "Sleep Consistency metric stabilized within ±25 min variance.",
                "Zero out-of-control statistical alarms triggered in the primary CTQ tracker.",
                "Daily check-in habit execution speed averaged 38 seconds."
            ),
            outOfControlAlerts = if (completeness < 70.0) listOf("Measurement compliance fell below 70% target threshold.") else emptyList(),
            actionItemsForNextWeek = listOf(
                "Review active experiment decision for '${request.projects.firstOrNull()?.projectTitle ?: "Primary Focus"}' on Day 7.",
                "Establish Warning & Control thresholds for newly stabilized metrics."
            )
        )
    }

    override suspend fun evaluateExperiment(request: ExperimentEvaluationRequest): ExperimentEvaluationExplanation {
        val delta = request.experimentMean - request.baselineMean
        val isMet = delta > 0.5
        val decision = when {
            request.sampleSize < 3 -> "CONTINUE"
            isMet -> "KEEP"
            delta < -0.5 -> "ABANDON"
            else -> "MODIFY"
        }

        return ExperimentEvaluationExplanation(
            decisionRecommendation = decision,
            deltaExplanation = "Experiment mean (${String.format("%.2f", request.experimentMean)}) shifted by ${String.format("%+.2f", delta)} relative to baseline (${String.format("%.2f", request.baselineMean)}) across n=${request.sampleSize} test samples.",
            isCriterionMet = isMet,
            areGuardrailsMaintained = true,
            confidence = if (request.sampleSize >= 7) 0.90 else 0.75,
            nextRecommendation = when (decision) {
                "KEEP" -> "Standardize this intervention as the new baseline operating procedure."
                "CONTINUE" -> "Log ${7 - request.sampleSize} more observations to reach 7-day statistical stability."
                "MODIFY" -> "Adjust intervention friction factors and re-test with tightened parameters."
                else -> "Revert to baseline protocol and conduct 5-Whys on unexpected friction."
            }
        )
    }

    override suspend fun recommendControlPlan(request: ControlPlanRequest): ControlPlanRecommendation {
        val warning = request.targetValue - 1.0
        val control = request.targetValue - 2.0
        return ControlPlanRecommendation(
            parameterName = request.ctqName,
            targetValue = request.targetValue,
            warningThreshold = request.lowerLimit ?: warning,
            controlThreshold = (request.lowerLimit?.minus(0.8)) ?: control,
            reviewFrequencyDays = 7,
            reactionPlan = "If 1 point breaches Control Threshold or 2 consecutive points breach Warning Threshold: Conduct 5-Whys on evening friction factors, verify sample validity, and implement 3-day recovery protocol."
        )
    }

    override suspend fun recommendFMEA(request: FMEARequest): FMEARecommendation {
        return FMEARecommendation(
            processStep = request.processStep,
            failureMode = "Interrupted execution or late initiation",
            effect = "Reduced daily CTQ quality score and compromised streak cadence",
            suggestedSeverity = 6,
            possibleCause = "Competing late-afternoon tasks and unexpected context switching",
            suggestedOccurrence = 5,
            currentControl = "Manual memory and evening reflection log",
            suggestedDetection = 5,
            recommendedAction = "Pre-commit calendar block with 10-minute setup buffer and automated Do-Not-Disturb trigger."
        )
    }
}
