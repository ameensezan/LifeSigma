package com.example

import com.example.core.ai.MinimalProjectContext
import com.example.core.coaching.CoachingContext
import com.example.core.coaching.CoachingPrivacyPolicy
import org.junit.Assert.*
import org.junit.Test

class CoachingPrivacyPolicyTest {

    private val sampleProjectContext = MinimalProjectContext(
        projectId = 1L,
        projectTitle = "Sleep Consistency",
        domain = "Sleep",
        phase = "IMPROVE",
        ctqRequirement = "Morning energy >= 7.0",
        ctqTarget = 7.5,
        baselineMean = 5.8,
        currentMean = 6.4,
        observationCount = 14,
        activeExperimentHypothesis = "Dock phone outside bedroom at 10:00 PM",
        activeExperimentDecision = "PENDING",
        recentMetricAverages = mapOf("Energy" to 6.4),
        topRootCauses = listOf("Late screen time past 10:15 PM"),
        controlLimits = "Target: 7.5, Warning: 6.2, Control: 5.5"
    )

    // 1. Clean coaching context passes without redaction
    @Test
    fun testCleanContextPassesWithoutRedaction() {
        val context = CoachingContext(
            userQuery = "How do I build a morning routine for energy?",
            projectContext = sampleProjectContext,
            recentAdherenceSummary = 0.85,
            activeInterventionCount = 1,
            detectedFriction = "Initiation friction",
            relevantMetricName = "Morning Energy"
        )

        val result = CoachingPrivacyPolicy.sanitize(context)
        assertTrue(result.allowed)
        assertFalse(result.redactionApplied)
        assertEquals(CoachingPrivacyPolicy.CLEAN_REASON, result.reason)
        assertEquals("How do I build a morning routine for energy?", result.sanitizedContext.userQuery)
        assertEquals(0.85, result.sanitizedContext.recentAdherenceSummary!!, 0.001)
        assertEquals(1, result.sanitizedContext.activeInterventionCount)
    }

    // 2. Email-like data is detected and sanitized
    @Test
    fun testEmailDataIsSanitized() {
        val context = CoachingContext(
            userQuery = "Send my sleep summary to user.name@example.com for review."
        )

        val result = CoachingPrivacyPolicy.sanitize(context)
        assertTrue(result.allowed)
        assertTrue(result.redactionApplied)
        assertFalse(result.sanitizedContext.userQuery.contains("user.name@example.com"))
        assertTrue(result.sanitizedContext.userQuery.contains("[REDACTED_EMAIL]"))
    }

    // 3. Phone-number-like data is detected and sanitized
    @Test
    fun testPhoneDataIsSanitized() {
        val context = CoachingContext(
            userQuery = "Call me at +1 555-123-4567 if the habit alarm triggers."
        )

        val result = CoachingPrivacyPolicy.sanitize(context)
        assertTrue(result.allowed)
        assertTrue(result.redactionApplied)
        assertFalse(result.sanitizedContext.userQuery.contains("555-123-4567"))
        assertTrue(result.sanitizedContext.userQuery.contains("[REDACTED_PHONE]"))
    }

    // 4. API-key/token-like data is detected and sanitized
    @Test
    fun testApiKeyDataIsSanitized() {
        val context = CoachingContext(
            userQuery = "Using API key sk-1234567890abcdef1234567890abcdef in habit script."
        )

        val result = CoachingPrivacyPolicy.sanitize(context)
        assertTrue(result.allowed)
        assertTrue(result.redactionApplied)
        assertFalse(result.sanitizedContext.userQuery.contains("sk-1234567890abcdef1234567890abcdef"))
        assertTrue(result.sanitizedContext.userQuery.contains("[REDACTED_API_KEY]"))
    }

    // 5. Password-like data is detected and sanitized
    @Test
    fun testPasswordDataIsSanitized() {
        val context = CoachingContext(
            userQuery = "Account credentials: password=superSecretPassword123"
        )

        val result = CoachingPrivacyPolicy.sanitize(context)
        assertTrue(result.allowed)
        assertTrue(result.redactionApplied)
        assertFalse(result.sanitizedContext.userQuery.contains("superSecretPassword123"))
        assertTrue(result.sanitizedContext.userQuery.contains("[REDACTED_SECRET]"))
    }

    // 6. Credit-card-like data is detected and sanitized
    @Test
    fun testCreditCardDataIsSanitized() {
        val context = CoachingContext(
            userQuery = "My gym subscription was billed to 4111 2222 3333 4444 yesterday."
        )

        val result = CoachingPrivacyPolicy.sanitize(context)
        assertTrue(result.allowed)
        assertTrue(result.redactionApplied)
        assertFalse(result.sanitizedContext.userQuery.contains("4111 2222 3333 4444"))
        assertTrue(result.sanitizedContext.userQuery.contains("[REDACTED_FINANCIAL]"))
    }

    // 7. Raw diary/reflection text is sanitized/redacted
    @Test
    fun testRawDiaryTextIsRedacted() {
        val context = CoachingContext(
            userQuery = "Dear diary, last night I had an argument with my boss and felt terrible."
        )

        val result = CoachingPrivacyPolicy.sanitize(context)
        assertTrue(result.allowed)
        assertTrue(result.redactionApplied)
        assertTrue(result.sanitizedContext.userQuery.contains("[REDACTED_JOURNAL_NOTE]"))
    }

    // 8. Clean aggregate metrics remain available
    @Test
    fun testAggregateMetricsPreservedIntact() {
        val context = CoachingContext(
            userQuery = "How is my progress looking?",
            recentAdherenceSummary = 0.92,
            activeInterventionCount = 2
        )

        val result = CoachingPrivacyPolicy.sanitize(context)
        assertEquals(0.92, result.sanitizedContext.recentAdherenceSummary!!, 0.001)
        assertEquals(2, result.sanitizedContext.activeInterventionCount)
    }

    // 9. Privacy policy is deterministic
    @Test
    fun testPrivacyPolicyDeterminism() {
        val context = CoachingContext(
            userQuery = "Contact test@company.com about my workout plan."
        )

        val r1 = CoachingPrivacyPolicy.sanitize(context)
        val r2 = CoachingPrivacyPolicy.sanitize(context)

        assertEquals(r1, r2)
    }

    // 10. Empty/null optional values do not throw
    @Test
    fun testEmptyOptionalValuesDoNotThrow() {
        val context = CoachingContext(
            userQuery = "",
            projectContext = null,
            recentAdherenceSummary = null,
            detectedFriction = null,
            relevantMetricName = null
        )

        val result = CoachingPrivacyPolicy.sanitize(context)
        assertNotNull(result)
        assertTrue(result.allowed)
        assertFalse(result.redactionApplied)
    }

    // 11. Sensitive data detection helper
    @Test
    fun testContainsSensitiveDataHelper() {
        assertTrue(CoachingPrivacyPolicy.containsSensitiveData("email me at test@example.com"))
        assertFalse(CoachingPrivacyPolicy.containsSensitiveData("I want to improve my morning habit."))
    }

    // 12. Explicit consent boundary enforcement
    @Test
    fun testConsentBoundaryEnforcement() {
        val context = CoachingContext(userQuery = "Track my habit consistency.")

        val unconsentedResult = CoachingPrivacyPolicy.sanitize(context, hasExplicitTelemetryConsent = false)
        assertFalse(unconsentedResult.isTelemetryPermitted)

        val consentedResult = CoachingPrivacyPolicy.sanitize(context, hasExplicitTelemetryConsent = true)
        assertTrue(consentedResult.isTelemetryPermitted)
    }
}
