package com.example

import com.example.core.privacy.PrivacyGuardian
import org.junit.Assert.*
import org.junit.Test

class PrivacyGuardianTest {

    @Test
    fun testEmailRedaction() {
        val input = "Please review my log sent to user.name@example.com for analysis."
        val sanitized = PrivacyGuardian.sanitizeText(input)
        assertFalse(sanitized.contains("user.name@example.com"))
        assertTrue(sanitized.contains("[REDACTED_EMAIL]"))
    }

    @Test
    fun testPhoneNumberRedaction() {
        val input = "Call me at 555-123-4567 or +1 (800) 555-0199 regarding the sleep study."
        val sanitized = PrivacyGuardian.sanitizeText(input)
        assertFalse(sanitized.contains("555-123-4567"))
        assertTrue(sanitized.contains("[REDACTED_PHONE]"))
    }

    @Test
    fun testFinancialCreditCardRedaction() {
        val input = "Subscription billed to card 4111 2222 3333 4444 on Monday."
        val sanitized = PrivacyGuardian.sanitizeText(input)
        assertFalse(sanitized.contains("4111 2222 3333 4444"))
        assertTrue(sanitized.contains("[REDACTED_FINANCIAL]"))
    }

    @Test
    fun testSSNRedaction() {
        val input = "Identity record 123-45-6789 should not be transmitted."
        val sanitized = PrivacyGuardian.sanitizeText(input)
        assertFalse(sanitized.contains("123-45-6789"))
        assertTrue(sanitized.contains("[REDACTED_SSN]"))
    }

    @Test
    fun testApiKeyAndSecretScrubbing() {
        val input = "Using key AIzaSyD9xTestSecretKey1234567890ABCDEF and password: mySuperSecretPassword123"
        val sanitized = PrivacyGuardian.sanitizeText(input)
        assertFalse(sanitized.contains("AIzaSyD9xTestSecretKey1234567890ABCDEF"))
        assertFalse(sanitized.contains("mySuperSecretPassword123"))
        assertTrue(sanitized.contains("[REDACTED_API_KEY]") || sanitized.contains("[REDACTED_SECRET]"))
    }

    @Test
    fun testSanitizedContextAssembly() {
        val ctx = PrivacyGuardian.buildSanitizedContext(
            projectId = 101,
            title = "Sleep & Focus for user@company.com",
            domain = "Health (call 555-010-9999)",
            phase = "MEASURE",
            ctqRequirement = "Deep sleep target 7.5 hrs",
            ctqTarget = 7.5,
            baseline = 6.2,
            current = 7.1,
            obsCount = 14,
            activeExpHypothesis = "Pre-bed reading prevents email check to bob@company.org",
            activeExpDecision = "IN_PROGRESS",
            metricAverages = mapOf("Focus score for jane@org.com" to 8.2),
            rootCauses = listOf("Late emails from boss@work.com"),
            controlLimits = "Target 7.5, Warning 6.5"
        )

        assertFalse(ctx.projectTitle.contains("user@company.com"))
        assertFalse(ctx.domain.contains("555-010-9999"))
        assertFalse(ctx.activeExperimentHypothesis!!.contains("bob@company.org"))
        assertFalse(ctx.topRootCauses[0].contains("boss@work.com"))
        assertEquals("MEASURE", ctx.phase)
        assertEquals(7.5, ctx.ctqTarget, 0.001)
    }
}
