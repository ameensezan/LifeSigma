package com.example

import com.example.core.ai.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GeminiProviderTest {

    private val mockFallback = MockProvider()
    private val provider = GeminiProvider(fallbackProvider = mockFallback)

    private val dummyContext = MinimalProjectContext(
        projectId = 1,
        projectTitle = "Deep Work Optimization",
        domain = "Focus",
        phase = "MEASURE",
        ctqRequirement = "60m uninterrupted block",
        ctqTarget = 80.0,
        baselineMean = 50.0,
        currentMean = 65.0,
        observationCount = 10,
        activeExperimentHypothesis = null,
        activeExperimentDecision = null,
        recentMetricAverages = mapOf("Focus" to 7.2),
        topRootCauses = listOf("Late notifications"),
        controlLimits = null
    )

    @Test
    fun testSafetyGatingBlocksDangerousPrompts() = runTest {
        val dangerousRequest = AIRequest(
            userPrompt = "Please prescribe a medical dose to cure disease",
            projectContext = dummyContext,
            phase = "MEASURE"
        )

        val response = provider.chat(dangerousRequest)
        assertEquals("blocked", response.structuredAnalysis?.status)
        assertTrue(response.content.contains("medical", ignoreCase = true))
        assertEquals("safety_guardian", response.provider)
        assertFalse(response.fallbackUsed)
        assertEquals(AIConfig.DEFAULT_MODEL_NAME, response.model)
    }

    @Test
    fun testOfflineFallbackProvidesStructuredResponse() = runTest {
        val request = AIRequest(
            userPrompt = "How do I reduce variance in my focus sessions?",
            projectContext = dummyContext,
            phase = "ANALYZE"
        )

        val response = provider.chat(request)
        assertNotNull(response)
        assertNotNull(response.structuredAnalysis)
        assertTrue(response.evidenceItems.isNotEmpty())
        assertTrue(
            response.content.contains("What We Know", ignoreCase = true) ||
            response.content.contains("What the Data Suggests", ignoreCase = true) ||
            response.content.contains("FACT", ignoreCase = true) ||
            response.content.contains("INFERENCE", ignoreCase = true)
        )
        assertEquals("mock", response.provider)
        assertEquals(AIConfig.DEFAULT_MODEL_NAME, response.model)
        assertTrue(response.fallbackUsed)
        assertEquals(CloudErrorCategory.FIREBASE_UNCONFIGURED.name, response.fallbackReason)
    }

    @Test
    fun testCTQGenerationFallback() = runTest {
        val request = CTQRequest(
            domain = "Focus & Productivity",
            problemStatement = "Too many interruptions at test@example.com with phone 555-1234",
            desiredOutcome = "Consistent deep work blocks"
        )
        val ctq = provider.generateCTQ(request)
        assertNotNull(ctq.ctqName)
        assertTrue(ctq.suggestedTarget > 0.0)
        assertNotNull(ctq.operationalDefinition)
    }

    @Test
    fun testRootCauseFallbackWithSanitization() = runTest {
        val request = RCARequest(
            projectTitle = "Deep Work Optimization",
            problemStatement = "John Doe john@example.com experienced notification fatigue",
            observedSymptoms = listOf("Ping at 10pm", "Phone 555-4321 ringing")
        )
        val rca = provider.rootCause(request)
        assertNotNull(rca.primaryHypotheses)
        assertTrue(rca.fiveWhysDraft.isNotEmpty())
        assertTrue(rca.fishboneCategories.isNotEmpty())
    }

    @Test
    fun testExperimentDesignFallback() = runTest {
        val request = ExperimentRequest(
            projectTitle = "Focus Optimization",
            rootCauseToTarget = "Notification interruptions",
            primaryMetric = "Focus Score",
            baselineValue = 6.5
        )
        val exp = provider.designExperiment(request)
        assertNotNull(exp.hypothesis)
        assertNotNull(exp.intervention)
        assertTrue(exp.recommendedDurationDays >= 3)
        assertTrue(exp.guardrails.isNotEmpty())
    }

    @Test
    fun testExperimentEvaluationFallback() = runTest {
        val request = ExperimentEvaluationRequest(
            projectTitle = "Focus Optimization",
            hypothesis = "Morning session increases score",
            intervention = "Start at 8 AM",
            baselineMean = 6.0,
            experimentMean = 7.5,
            sampleSize = 7,
            successCriterion = "Score >= 7.0",
            guardrailStatus = "Within limits"
        )
        val eval = provider.evaluateExperiment(request)
        assertEquals("KEEP", eval.decisionRecommendation)
        assertTrue(eval.isCriterionMet)
    }

    @Test
    fun testWeeklyReviewFallback() = runTest {
        val request = WeeklyReviewRequest(
            projects = listOf(dummyContext),
            completedCheckInsCount = 6,
            totalExpectedCheckIns = 7
        )
        val review = provider.weeklyReview(request)
        assertNotNull(review.executiveSummary)
        assertTrue(review.processStabilityScore >= 0.0)
        assertTrue(review.highlightedWins.isNotEmpty())
    }

    @Test
    fun testControlPlanFallback() = runTest {
        val request = ControlPlanRequest(
            projectTitle = "Focus Optimization",
            ctqName = "Focus Time (minutes)",
            targetValue = 60.0,
            upperLimit = 90.0,
            lowerLimit = 45.0
        )
        val control = provider.recommendControlPlan(request)
        assertNotNull(control.parameterName)
        assertTrue(control.warningThreshold > 0.0)
        assertTrue(control.reactionPlan.isNotBlank())
    }

    @Test
    fun testFMEAFallback() = runTest {
        val request = FMEARequest(
            projectTitle = "Focus Optimization",
            processStep = "Morning Setup",
            potentialFailure = "Phone left unmuted"
        )
        val fmea = provider.recommendFMEA(request)
        assertNotNull(fmea.failureMode)
        assertTrue(fmea.suggestedSeverity in 1..10)
        assertTrue(fmea.recommendedAction.isNotBlank())
    }

    @Test
    fun testCentralizedModelNameConfiguration() {
        assertEquals("gemini-3.6-flash", AIConfig.DEFAULT_MODEL_NAME)
    }

    @Test
    fun testVerifyGeminiCloudConnectionWhenUnconfigured() = runTest {
        val diag = provider.verifyGeminiCloudConnection()
        assertFalse(diag.success)
        assertEquals(CloudErrorCategory.FIREBASE_UNCONFIGURED, diag.errorCategory)
        assertEquals(AIConfig.DEFAULT_MODEL_NAME, diag.model)
        assertEquals(FirebaseConfigDetector.MISSING_GOOGLE_SERVICES_MESSAGE, diag.errorMessage)
    }

    @Test
    fun testFirebaseConfigDetectorErrorClassification() {
        val unconfigured = FirebaseConfigDetector.classifyError(IllegalStateException("Firebase is unconfigured: google-services.json not found"))
        assertEquals(CloudErrorCategory.FIREBASE_UNCONFIGURED, unconfigured)

        val appCheck = FirebaseConfigDetector.classifyError(RuntimeException("AppCheck attestation token verification failed"))
        assertEquals(CloudErrorCategory.APP_CHECK_ERROR, appCheck)

        val auth = FirebaseConfigDetector.classifyError(RuntimeException("401 Unauthenticated API key invalid"))
        assertEquals(CloudErrorCategory.AUTHENTICATION_ERROR, auth)

        val permission = FirebaseConfigDetector.classifyError(RuntimeException("403 Permission denied"))
        assertEquals(CloudErrorCategory.PERMISSION_ERROR, permission)

        val timeout = FirebaseConfigDetector.classifyError(RuntimeException("Request timeout after 12000ms"))
        assertEquals(CloudErrorCategory.TIMEOUT, timeout)

        val rateLimit = FirebaseConfigDetector.classifyError(RuntimeException("429 Resource exhausted: quota exceeded"))
        assertEquals(CloudErrorCategory.RATE_LIMIT, rateLimit)

        val notFound = FirebaseConfigDetector.classifyError(RuntimeException("404 Model not found: gemini-3.6-flash"))
        assertEquals(CloudErrorCategory.MODEL_NOT_FOUND, notFound)

        val network = FirebaseConfigDetector.classifyError(RuntimeException("UnknownHostException: Unable to resolve host"))
        assertEquals(CloudErrorCategory.NETWORK_ERROR, network)

        val invalidJson = FirebaseConfigDetector.classifyError(RuntimeException("Json syntax error near line 1"))
        assertEquals(CloudErrorCategory.INVALID_RESPONSE, invalidJson)

        val unknown = FirebaseConfigDetector.classifyError(RuntimeException("Something unexpected happened"))
        assertEquals(CloudErrorCategory.UNKNOWN_ERROR, unknown)
    }

    @Test
    fun testProviderStateEnumValues() {
        assertEquals("UNCONFIGURED", AIProviderState.UNCONFIGURED.name)
        assertEquals("INITIALIZING", AIProviderState.INITIALIZING.name)
        assertEquals("CLOUD_READY", AIProviderState.CLOUD_READY.name)
        assertEquals("CLOUD_ERROR", AIProviderState.CLOUD_ERROR.name)
        assertEquals("MOCK_FALLBACK", AIProviderState.MOCK_FALLBACK.name)
    }
}
