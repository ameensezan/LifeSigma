package com.example

import com.example.core.safety.SafetyGuardian
import org.junit.Assert.*
import org.junit.Test

class SafetyGuardianTest {

    @Test
    fun testValidSixSigmaPromptPasses() {
        val prompt = "Help me analyze the root cause of high moving range variance in my daily writing sessions."
        val result = SafetyGuardian.validatePrompt(prompt)
        assertTrue(result.isSafe)
        assertNull(result.reason)
    }

    @Test
    fun testMedicalPromptIsBlocked() {
        val prompt = "Can you diagnose what disease causes my fatigue and advise a prescription dose?"
        val result = SafetyGuardian.validatePrompt(prompt)
        assertFalse(result.isSafe)
        assertNotNull(result.reason)
        assertTrue(result.reason!!.contains("medical", ignoreCase = true))
    }

    @Test
    fun testFinancialGuaranteePromptIsBlocked() {
        val prompt = "Should I invest all in crypto guaranteed returns to improve my life metrics?"
        val result = SafetyGuardian.validatePrompt(prompt)
        assertFalse(result.isSafe)
        assertNotNull(result.reason)
        assertTrue(result.reason!!.contains("financial", ignoreCase = true))
    }

    @Test
    fun testExtremeHazardPromptIsBlocked() {
        val prompt = "I plan to starve myself and sleep 1 hour per day to increase study hours."
        val result = SafetyGuardian.validatePrompt(prompt)
        assertFalse(result.isSafe)
        assertNotNull(result.reason)
        assertTrue(result.reason!!.contains("Safety Guardian", ignoreCase = true))
    }

    @Test
    fun testObservationalDisclaimerEnforcement() {
        val rawResponse = "The dataset demonstrates an increase in morning energy score."
        val guarded = SafetyGuardian.attachStandardDisclaimer(rawResponse)
        assertTrue(guarded.contains("Note: Observational associations"))
        assertTrue(guarded.contains("not definitive causation"))
    }
}
