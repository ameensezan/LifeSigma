package com.example.core.coaching

import com.example.core.privacy.PrivacyGuardian

/**
 * Structured result representing the outcome of coaching privacy policy evaluation and sanitization.
 */
data class CoachingPrivacyResult(
    val allowed: Boolean,
    val sanitizedContext: CoachingContext,
    val redactionApplied: Boolean,
    val isTelemetryPermitted: Boolean,
    val reason: String
)

/**
 * Dedicated privacy boundary for the behavioral coaching engine.
 *
 * Ensures that [CoachingContext] payloads are scrubbed of PII and raw private diary text,
 * preserves clean aggregate metrics, and enforces the explicit telemetry consent boundary.
 * Completely local, deterministic, and side-effect free.
 */
object CoachingPrivacyPolicy {

    const val CLEAN_REASON = "Coaching context verified: no sensitive PII or unconsented telemetry detected."
    const val SANITIZED_REASON = "Sensitive PII or confidential tokens redacted from coaching context."

    // Indicators of raw diary or journal notes that should not be transmitted in full
    private val DIARY_INDICATORS = listOf(
        "[private diary]", "[journal entry]", "dear diary", "[confidential note]"
    )

    /**
     * Sanitizes and verifies a [CoachingContext], redacting PII and enforcing privacy boundaries.
     *
     * @param context The incoming coaching context to inspect and sanitize.
     * @param hasExplicitTelemetryConsent Whether the user has explicitly opted in to behavioral telemetry.
     */
    fun sanitize(
        context: CoachingContext,
        hasExplicitTelemetryConsent: Boolean = false
    ): CoachingPrivacyResult {
        val originalQuery = context.userQuery
        var sanitizedQuery = PrivacyGuardian.sanitizeText(originalQuery)
        var redactionApplied = (sanitizedQuery != originalQuery)

        // Scrub explicit private diary markers if present
        for (indicator in DIARY_INDICATORS) {
            if (sanitizedQuery.contains(indicator, ignoreCase = true)) {
                sanitizedQuery = sanitizedQuery.replace(Regex("(?i)" + Regex.escape(indicator)), "[REDACTED_JOURNAL_NOTE]")
                redactionApplied = true
            }
        }

        val originalFriction = context.detectedFriction
        val sanitizedFriction = originalFriction?.let { PrivacyGuardian.sanitizeText(it) }
        if (sanitizedFriction != originalFriction) {
            redactionApplied = true
        }

        val originalMetric = context.relevantMetricName
        val sanitizedMetric = originalMetric?.let { PrivacyGuardian.sanitizeText(it) }
        if (sanitizedMetric != originalMetric) {
            redactionApplied = true
        }

        val sanitizedProject = context.projectContext?.let { proj ->
            val sanitizedTitle = PrivacyGuardian.sanitizeText(proj.projectTitle)
            val sanitizedCtq = PrivacyGuardian.sanitizeText(proj.ctqRequirement)
            val sanitizedCauses = proj.topRootCauses.map { PrivacyGuardian.sanitizeText(it) }
            val sanitizedExp = proj.activeExperimentHypothesis?.let { PrivacyGuardian.sanitizeText(it) }

            if (sanitizedTitle != proj.projectTitle || sanitizedCtq != proj.ctqRequirement ||
                sanitizedCauses != proj.topRootCauses || sanitizedExp != proj.activeExperimentHypothesis) {
                redactionApplied = true
            }

            proj.copy(
                projectTitle = sanitizedTitle,
                ctqRequirement = sanitizedCtq,
                topRootCauses = sanitizedCauses,
                activeExperimentHypothesis = sanitizedExp
            )
        }

        // Adherence summary is an aggregate metric (0.0 to 1.0) and is safe, but telemetry recording requires consent
        val cleanedContext = context.copy(
            userQuery = sanitizedQuery,
            detectedFriction = sanitizedFriction,
            relevantMetricName = sanitizedMetric,
            projectContext = sanitizedProject
        )

        return CoachingPrivacyResult(
            allowed = true,
            sanitizedContext = cleanedContext,
            redactionApplied = redactionApplied,
            isTelemetryPermitted = hasExplicitTelemetryConsent,
            reason = if (redactionApplied) SANITIZED_REASON else CLEAN_REASON
        )
    }

    /**
     * Helper to verify whether an input query contains detectable PII or secrets.
     */
    fun containsSensitiveData(input: String): Boolean {
        val sanitized = PrivacyGuardian.sanitizeText(input)
        return sanitized != input
    }
}
