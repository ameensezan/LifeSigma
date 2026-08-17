package com.example.ui.presentation

import com.example.core.ai.EvidenceClassification
import com.example.core.dmaic.DMAICPhase

/**
 * Centralized Presentation & Language Layer for LifeSigma (Phase 4A).
 * Provides clear, friendly, human-centric terminology while preserving
 * underlying DMAIC and Six Sigma statistical engineering architectures.
 */
object UiPresentation {

    const val APP_NAME = "LifeSigma"
    const val AI_COACH_NAME = "Aashan"
    const val AI_COACH_TITLE = "Aashan — Your Improvement Guide"

    object Navigation {
        const val HOME = "Home"
        const val GOALS = "My Goals"
        const val PROGRESS = "Progress"
        const val INSIGHTS = "Insights"
        const val AASHAN = "Aashan"
        const val SETTINGS = "Settings"
    }

    object Coach {
        const val NAME = "Aashan"
        const val TITLE = "Aashan — Your AI Coach"
        const val SUBTITLE = "Your Personal Continuous Improvement Coach"
    }

    object Labels {
        const val IMPROVEMENT_JOURNEY = "Improvement Journey"
        const val KEY_GOAL = "Key Goal"
        const val WHERE_YOU_STARTED = "Where You Started"
        const val CURRENT = "Current"
        const val TARGET_GOAL = "Target Goal"
        const val HOW_MUCH_THINGS_CHANGE = "How Much Things Change"
        const val POSSIBLE_REASONS = "Possible Reasons"
        const val TRY_SOMETHING_NEW = "Try Something New"
        const val KEEP_GOING_PLAN = "Keep-Going Plan"
        const val WHAT_COULD_GET_IN_WAY = "What Could Get in the Way"
        const val FMEA_PLAN = "What Could Get in the Way (Roadblock Plan)"
        const val PROGRESS_STABILITY = "Progress Stability"
        const val SPC_STABILITY = "Progress Stability & Trend"
        const val CONSISTENCY_SCORE = "Consistency Score"
        const val DAILY_CHECK_IN = "Daily Check-In"
        const val QUICK_LOG = "Log (30s)"
        const val PROBLEM_QUEUE = "Ideas & Challenges"
        const val ACTIVE_PROJECTS = "Active Goals"
        const val PROMOTE_TO_JOURNEY = "Start Improvement Journey"
    }

    object Evidence {
        const val WHAT_WE_KNOW = "What We Know"
        const val WHAT_DATA_SUGGESTS = "What the Data Suggests"
        const val WHAT_MIGHT_BE_HAPPENING = "What Might Be Happening"
        const val WHAT_YOU_COULD_TRY = "What You Could Try"

        fun labelFor(classification: EvidenceClassification): String = when (classification) {
            EvidenceClassification.FACT -> WHAT_WE_KNOW
            EvidenceClassification.INFERENCE -> WHAT_DATA_SUGGESTS
            EvidenceClassification.HYPOTHESIS -> WHAT_MIGHT_BE_HAPPENING
            EvidenceClassification.RECOMMENDATION -> WHAT_YOU_COULD_TRY
        }
    }

    object JourneySteps {
        const val DEFINE = "Set Your Goal"
        const val MEASURE = "Understand Your Starting Point"
        const val ANALYZE = "Find Patterns"
        const val IMPROVE = "Try Something New"
        const val CONTROL = "Keep Your Progress"
        const val COMPLETED = "Goal Sustained"

        fun titleFor(phase: DMAICPhase): String = when (phase) {
            DMAICPhase.DEFINE -> DEFINE
            DMAICPhase.MEASURE -> MEASURE
            DMAICPhase.ANALYZE -> ANALYZE
            DMAICPhase.IMPROVE -> IMPROVE
            DMAICPhase.CONTROL -> CONTROL
            DMAICPhase.COMPLETED -> COMPLETED
        }

        fun shortTitleFor(phase: DMAICPhase): String = when (phase) {
            DMAICPhase.DEFINE -> "Goal"
            DMAICPhase.MEASURE -> "Starting Point"
            DMAICPhase.ANALYZE -> "Patterns"
            DMAICPhase.IMPROVE -> "Try"
            DMAICPhase.CONTROL -> "Keep"
            DMAICPhase.COMPLETED -> "Done"
        }

        fun descriptionFor(phase: DMAICPhase): String = when (phase) {
            DMAICPhase.DEFINE -> "Define clearly what you want to improve and set a realistic target."
            DMAICPhase.MEASURE -> "Track your daily rhythm without judging to see where you truly start."
            DMAICPhase.ANALYZE -> "Look for patterns and identify what might be holding you back."
            DMAICPhase.IMPROVE -> "Run a focused 7-day experiment to test one positive change."
            DMAICPhase.CONTROL -> "Put lightweight habits in place so your wins stay consistent."
            DMAICPhase.COMPLETED -> "Your improvement is steady and locked in."
        }
    }

    object Messages {
        const val ASK_AASHAN = "Ask Aashan"
        const val TALK_TO_AASHAN = "Talk to Aashan"
        const val AASHAN_INSIGHT = "Aashan's Insight"
        const val AASHAN_SUGGESTS = "Aashan suggests..."
        const val AASHAN_REVIEWING = "Aashan is reviewing your progress..."
        const val AASHAN_PROMPT_HINT = "Ask Aashan about your progress, patterns, or next experiment..."
        const val AASHAN_GREETING = "Hi, I'm Aashan. I'm here to help you spot patterns, test small daily adjustments, and build steady progress."

        const val HOW_ARE_YOU_DOING = "How are you doing today?"
        const val QUICK_CHECKIN_HEADER = "Today's Quick Check-In"
        const val QUICK_CHECKIN_SUBHEADER = "Under 60 seconds to keep your progress clear and steady."
        const val WHAT_WERE_TRYING = "What We're Trying Right Now"
        const val WHATS_CHANGING = "What's Changing?"
        const val WHAT_MIGHT_BE_HELPING = "What Might Be Helping?"
        const val WHAT_COULD_YOU_TRY_NEXT = "What Could You Try Next?"

        const val DISCLAIMER = "Observations indicate patterns and associations, not definitive medical or clinical proof."
    }

    object AdvancedDiagnostics {
        const val TITLE = "Advanced Diagnostics"
        const val SUBTITLE = "Technical Six Sigma & AI telemetry"
        const val SIX_SIGMA_ENGINEERING = "Six Sigma Engineering Details"
        const val AI_ENGINE_STATUS = "AI Engine Status"
        const val DMAIC_STATE_MACHINE = "DMAIC State Machine"
        const val STATISTICAL_TELEMETRY = "Statistical Telemetry"
    }
}
