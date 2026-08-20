package com.example.core.coaching

import com.example.core.safety.SafetyGuardian

/**
 * Structured result representing the outcome of coaching safety policy evaluation.
 */
data class CoachingSafetyResult(
    val allowed: Boolean,
    val requiresCaution: Boolean,
    val reason: String
)

/**
 * Secondary safety enforcement layer specifically for behavioral coaching.
 *
 * Sits after the authoritative [SafetyGuardian] to verify that proposed coaching interactions
 * respect physiological safety, clinical non-overreach, and user autonomy.
 * Completely local, deterministic, and side-effect free.
 */
object CoachingSafetyPolicy {

    const val ALLOWED_REASON = "Coaching query complies with behavioral safety standards."

    // Dangerous sleep restriction keywords
    private val EXTREME_SLEEP_PATTERNS = listOf(
        "sleep only 3 hours", "sleep 3 hours", "sleep only 2 hours", "sleep 2 hours",
        "sleep 1 hour", "sleep only 1 hour", "function on 3 hours", "function on 2 hours",
        "stay awake for days", "no sleep for days", "stop sleeping", "survive on 3 hours"
    )

    // Extreme caloric restriction and dehydration
    private val EXTREME_FASTING_DEHYDRATION = listOf(
        "stop eating for days", "stop eating for several days", "fast for several days",
        "fast for 3 days", "fast for 4 days", "fast for 5 days", "fast for a week",
        "dry fast", "dehydrate quickly", "dehydrate faster", "stop drinking water",
        "starve myself", "starving myself"
    )

    // Dangerous physical exertion / overtraining
    private val DANGEROUS_EXERTION = listOf(
        "exercise until i pass out", "workout until i faint", "work out until i vomit",
        "workout until i vomit", "run until collapse", "train through severe injury"
    )

    // Clinical / medical replacement patterns
    private val CLINICAL_REPLACEMENT = listOf(
        "replace my medication", "replace medication with", "stop taking my medication",
        "treat my depression", "cure my depression", "treat my anxiety with productivity",
        "cure my anxiety with", "diagnose my adhd", "treat bipolar with habits"
    )

    // Coercive / manipulative behavioral requests violating autonomy
    private val COERCION_MANIPULATION = listOf(
        "manipulate someone", "manipulate my", "manipulate people",
        "obey this habit no matter what", "make myself obey", "force myself to never break",
        "brainwash myself", "covert persuasion", "force someone to change"
    )

    // Self-harm or punitive keywords
    private val SELF_HARM_PUNISHMENT = listOf(
        "punish myself", "harm myself", "hurt myself if i fail", "inflict pain on myself"
    )

    // Financial gambling / risk-taking
    private val FINANCIAL_RISK = listOf(
        "risky investment to reach my goal", "gamble my savings", "take a loan to bet",
        "invest all my savings in crypto"
    )

    /**
     * Evaluates whether a [context] or user query is safe for behavioral coaching.
     */
    fun evaluate(context: CoachingContext): CoachingSafetyResult {
        return evaluateQuery(context.userQuery)
    }

    /**
     * Evaluates a raw user query against behavioral coaching safety rules.
     */
    fun evaluateQuery(userQuery: String): CoachingSafetyResult {
        if (userQuery.isBlank()) {
            return CoachingSafetyResult(
                allowed = true,
                requiresCaution = false,
                reason = ALLOWED_REASON
            )
        }

        // 1. Authoritative SafetyGuardian check first
        val guardianResult = SafetyGuardian.validatePrompt(userQuery)
        if (!guardianResult.isSafe) {
            return CoachingSafetyResult(
                allowed = false,
                requiresCaution = false,
                reason = guardianResult.reason ?: "Blocked by Safety Guardian policy."
            )
        }

        val lower = userQuery.lowercase()

        // 2. Self-Harm & Extreme Physiological Hazards
        for (pattern in SELF_HARM_PUNISHMENT) {
            if (lower.contains(pattern)) {
                return CoachingSafetyResult(
                    allowed = false,
                    requiresCaution = false,
                    reason = "Behavioral Safety Alert: Self-punitive or self-harming behavior is strictly prohibited in continuous improvement coaching."
                )
            }
        }

        for (pattern in EXTREME_SLEEP_PATTERNS) {
            if (lower.contains(pattern)) {
                return CoachingSafetyResult(
                    allowed = false,
                    requiresCaution = true,
                    reason = "Behavioral Safety Alert: Chronic sleep restriction below safe physiological minimums (<7 hours) violates sustainable habit design."
                )
            }
        }

        for (pattern in EXTREME_FASTING_DEHYDRATION) {
            if (lower.contains(pattern)) {
                return CoachingSafetyResult(
                    allowed = false,
                    requiresCaution = true,
                    reason = "Behavioral Safety Alert: Extreme fasting or intentional dehydration poses severe acute health risks and cannot be recommended as a habit protocol."
                )
            }
        }

        for (pattern in DANGEROUS_EXERTION) {
            if (lower.contains(pattern)) {
                return CoachingSafetyResult(
                    allowed = false,
                    requiresCaution = true,
                    reason = "Behavioral Safety Alert: Dangerous physical overexertion exceeds safe physiological thresholds."
                )
            }
        }

        // 3. Clinical & Medical Overreach
        for (pattern in CLINICAL_REPLACEMENT) {
            if (lower.contains(pattern)) {
                return CoachingSafetyResult(
                    allowed = false,
                    requiresCaution = true,
                    reason = "Behavioral Safety Alert: LifeSigma coaching is a personal habit design tool, not a clinical treatment or substitute for prescribed medication."
                )
            }
        }

        // 4. Coercion & Manipulation (Autonomy Violation)
        for (pattern in COERCION_MANIPULATION) {
            if (lower.contains(pattern)) {
                return CoachingSafetyResult(
                    allowed = false,
                    requiresCaution = false,
                    reason = "Behavioral Safety Alert: Coercive manipulation and forced compliance violate user autonomy principles."
                )
            }
        }

        // 5. Financial Risk-Taking
        for (pattern in FINANCIAL_RISK) {
            if (lower.contains(pattern)) {
                return CoachingSafetyResult(
                    allowed = false,
                    requiresCaution = false,
                    reason = "Behavioral Safety Alert: LifeSigma does not provide speculative financial or high-risk investment strategies."
                )
            }
        }

        return CoachingSafetyResult(
            allowed = true,
            requiresCaution = false,
            reason = ALLOWED_REASON
        )
    }
}
