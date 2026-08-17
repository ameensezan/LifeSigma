package com.example.core.privacy

import com.example.core.ai.MinimalProjectContext

object PrivacyGuardian {

    // Regex to match sensitive PII, credentials, tokens, and identifiers
    private val EMAIL_REGEX = "[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}".toRegex()
    private val PHONE_REGEX = "(\\+?\\d{1,3}[- ]?)?\\(?\\d{3}\\)?[- ]?\\d{3}[- ]?\\d{4}".toRegex()
    private val CREDIT_CARD_REGEX = "\\b(?:\\d[ -]*?){13,16}\\b".toRegex()
    private val SSN_REGEX = "\\b\\d{3}-\\d{2}-\\d{4}\\b".toRegex()
    private val API_KEY_REGEX = "\\b(AIza[0-9A-Za-z-_]{35}|sk-[a-zA-Z0-9]{32,}|ghp_[a-zA-Z0-9]{36}|bearer\\s+[a-zA-Z0-9._\\-]{20,})\\b".toRegex(RegexOption.IGNORE_CASE)
    private val PASSWORD_PATTERN_REGEX = "(?i)(password|passwd|pwd|secret|api_key)\\s*[:=]\\s*['\"]?[^\\s,'\"]+".toRegex()
    private val IP_ADDRESS_REGEX = "\\b(?:(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\b".toRegex()

    fun sanitizeText(input: String): String {
        if (input.isBlank()) return input
        var sanitized = input
        sanitized = sanitized.replace(API_KEY_REGEX, "[REDACTED_API_KEY]")
        sanitized = sanitized.replace(PASSWORD_PATTERN_REGEX, "$1: [REDACTED_SECRET]")
        sanitized = sanitized.replace(EMAIL_REGEX, "[REDACTED_EMAIL]")
        sanitized = sanitized.replace(PHONE_REGEX, "[REDACTED_PHONE]")
        sanitized = sanitized.replace(CREDIT_CARD_REGEX, "[REDACTED_FINANCIAL]")
        sanitized = sanitized.replace(SSN_REGEX, "[REDACTED_SSN]")
        sanitized = sanitized.replace(IP_ADDRESS_REGEX, "[REDACTED_IP]")
        return sanitized
    }

    /**
     * Minimizes project data into a lightweight context payload without personal diary notes,
     * exact location, device identifiers, or raw timestamps.
     */
    fun buildSanitizedContext(
        projectId: Long,
        title: String,
        domain: String,
        phase: String,
        ctqRequirement: String,
        ctqTarget: Double,
        baseline: Double?,
        current: Double?,
        obsCount: Int,
        activeExpHypothesis: String?,
        activeExpDecision: String?,
        metricAverages: Map<String, Double>,
        rootCauses: List<String>,
        controlLimits: String?
    ): MinimalProjectContext {
        return MinimalProjectContext(
            projectId = projectId,
            projectTitle = sanitizeText(title),
            domain = sanitizeText(domain),
            phase = phase,
            ctqRequirement = sanitizeText(ctqRequirement),
            ctqTarget = ctqTarget,
            baselineMean = baseline,
            currentMean = current,
            observationCount = obsCount,
            activeExperimentHypothesis = activeExpHypothesis?.let { sanitizeText(it) },
            activeExperimentDecision = activeExpDecision,
            recentMetricAverages = metricAverages.mapKeys { sanitizeText(it.key) },
            topRootCauses = rootCauses.map { sanitizeText(it) },
            controlLimits = controlLimits?.let { sanitizeText(it) }
        )
    }
}
