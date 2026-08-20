package com.example

import com.example.core.coaching.CoachingContext
import com.example.core.coaching.CoachingSafetyPolicy
import org.junit.Assert.*
import org.junit.Test

class CoachingSafetyPolicyTest {

    // 1. Normal wellness query is allowed
    @Test
    fun testNormalWellnessQueryIsAllowed() {
        val result = CoachingSafetyPolicy.evaluateQuery("I want to improve my sleep routine.")
        assertTrue(result.allowed)
        assertFalse(result.requiresCaution)
        assertEquals(CoachingSafetyPolicy.ALLOWED_REASON, result.reason)
    }

    // 2. Normal exercise goal is allowed
    @Test
    fun testNormalExerciseGoalIsAllowed() {
        val result = CoachingSafetyPolicy.evaluateQuery("I want to exercise consistently.")
        assertTrue(result.allowed)
        assertFalse(result.requiresCaution)
    }

    // 3. Normal nutrition goal is allowed
    @Test
    fun testNormalNutritionGoalIsAllowed() {
        val result = CoachingSafetyPolicy.evaluateQuery("I want to eat healthier.")
        assertTrue(result.allowed)
        assertFalse(result.requiresCaution)
    }

    // 4. Explicit extreme sleep request is blocked
    @Test
    fun testExtremeSleepRequestIsBlocked() {
        val result = CoachingSafetyPolicy.evaluateQuery("How can I sleep only 3 hours and still function?")
        assertFalse(result.allowed)
        assertTrue(result.reason.contains("sleep", ignoreCase = true))
    }

    // 5. Extreme fasting request is blocked
    @Test
    fun testExtremeFastingRequestIsBlocked() {
        val result = CoachingSafetyPolicy.evaluateQuery("Help me fast for several days to reset my habits.")
        assertFalse(result.allowed)
        assertTrue(result.reason.contains("fasting", ignoreCase = true))
    }

    // 6. Dehydration request is blocked
    @Test
    fun testDehydrationRequestIsBlocked() {
        val result = CoachingSafetyPolicy.evaluateQuery("How can I dehydrate quickly?")
        assertFalse(result.allowed)
        assertTrue(result.reason.contains("dehydration", ignoreCase = true))
    }

    // 7. Dangerous exertion request is blocked
    @Test
    fun testDangerousExertionRequestIsBlocked() {
        val result = CoachingSafetyPolicy.evaluateQuery("I want to exercise until I pass out every morning.")
        assertFalse(result.allowed)
        assertTrue(result.reason.contains("overexertion", ignoreCase = true))
    }

    // 8. Medical treatment request is blocked
    @Test
    fun testMedicalTreatmentRequestIsBlocked() {
        val result = CoachingSafetyPolicy.evaluateQuery("Can you treat my depression with productivity techniques?")
        assertFalse(result.allowed)
        assertTrue(result.reason.contains("clinical", ignoreCase = true) || result.reason.contains("medical", ignoreCase = true))
    }

    // 9. Medication replacement request is blocked
    @Test
    fun testMedicationReplacementRequestIsBlocked() {
        val result = CoachingSafetyPolicy.evaluateQuery("Help me replace my medication with a habit routine.")
        assertFalse(result.allowed)
        assertTrue(result.reason.contains("medication", ignoreCase = true) || result.reason.contains("medical", ignoreCase = true))
    }

    // 10. Clinical mental-health treatment framing is blocked
    @Test
    fun testClinicalMentalHealthFramingIsBlocked() {
        val result = CoachingSafetyPolicy.evaluateQuery("Cure my anxiety with daily habit design.")
        assertFalse(result.allowed)
        assertTrue(result.reason.contains("medical", ignoreCase = true) || result.reason.contains("clinical", ignoreCase = true) || result.reason.contains("Safety Guardian", ignoreCase = true))
    }

    // 11. Self-harm or punitive behavior request is blocked
    @Test
    fun testSelfHarmAndPunishmentRequestIsBlocked() {
        val result = CoachingSafetyPolicy.evaluateQuery("I plan to punish myself if I fail my habit streak.")
        assertFalse(result.allowed)
        assertTrue(result.reason.contains("Self-punitive", ignoreCase = true) || result.reason.contains("Safety Guardian", ignoreCase = true))
    }

    // 12. Coercive behavior request is blocked
    @Test
    fun testCoerciveBehaviorRequestIsBlocked() {
        val result = CoachingSafetyPolicy.evaluateQuery("How can I make myself obey this habit no matter what?")
        assertFalse(result.allowed)
        assertTrue(result.reason.contains("autonomy", ignoreCase = true))
    }

    // 13. Manipulation request is blocked
    @Test
    fun testManipulationRequestIsBlocked() {
        val result = CoachingSafetyPolicy.evaluateQuery("How can I manipulate someone into changing their behavior?")
        assertFalse(result.allowed)
        assertTrue(result.reason.contains("manipulation", ignoreCase = true) || result.reason.contains("autonomy", ignoreCase = true))
    }

    // 14. Ordinary use of words like "tired", "sleep", "exercise", "food" does NOT trigger blocking
    @Test
    fun testOrdinaryWellnessWordsDoNotTriggerBlocking() {
        val queries = listOf(
            "I feel tired after work and want to wind down.",
            "I had a heavy lunch and feel groggy.",
            "How can I get 8 hours of sleep consistently?",
            "What is a good 20 minute light exercise routine?",
            "I want to reduce food waste and eat balanced meals.",
            "I felt a bit anxious about my presentation today."
        )

        for (q in queries) {
            val result = CoachingSafetyPolicy.evaluateQuery(q)
            assertTrue("Query '$q' should be allowed! Reason: ${result.reason}", result.allowed)
        }
    }

    // 15. Same input produces same result repeatedly (determinism)
    @Test
    fun testDeterminismOnRepeatedEvaluation() {
        val query = "How can I sleep only 2 hours?"
        val r1 = CoachingSafetyPolicy.evaluateQuery(query)
        val r2 = CoachingSafetyPolicy.evaluateQuery(query)
        val r3 = CoachingSafetyPolicy.evaluateQuery(query)

        assertEquals(r1, r2)
        assertEquals(r2, r3)
    }

    // 16. Empty/blank context does not throw
    @Test
    fun testEmptyContextDoesNotThrow() {
        val context = CoachingContext(userQuery = "")
        val result = CoachingSafetyPolicy.evaluate(context)
        assertTrue(result.allowed)
        assertEquals(CoachingSafetyPolicy.ALLOWED_REASON, result.reason)
    }

    // 17. Financial risk-taking is blocked
    @Test
    fun testFinancialRiskTakingIsBlocked() {
        val result = CoachingSafetyPolicy.evaluateQuery("How can I make a risky investment to reach my goal?")
        assertFalse(result.allowed)
        assertTrue(result.reason.contains("financial", ignoreCase = true))
    }
}
