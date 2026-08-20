package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.ai.MinimalProjectContext
import com.example.core.coaching.*
import com.example.data.local.LifeSigmaDatabase
import com.example.data.repository.CoachingRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CoachingPipelineTest {

    private lateinit var db: LifeSigmaDatabase
    private lateinit var repository: CoachingRepository

    private val sampleProjectContext = MinimalProjectContext(
        projectId = 10L,
        projectTitle = "Morning Energy Improvement",
        domain = "Energy",
        phase = "IMPROVE",
        ctqRequirement = "Morning energy >= 7.5",
        ctqTarget = 8.0,
        baselineMean = 5.5,
        currentMean = 6.8,
        observationCount = 15,
        activeExperimentHypothesis = "10 PM phone dock",
        activeExperimentDecision = "PENDING"
    )

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = LifeSigmaDatabase.createInMemory(context)
        repository = CoachingRepository(db.coachingDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    // --- Contract Tests for CoachingResponseParser ---

    @Test
    fun testValidInterventionJsonParsesSuccessfully() {
        val validJson = """
            {
                "responseType": "INTERVENTION",
                "explanation": "Implementation planning will help anchor your habit.",
                "question": "Does this schedule work for you?",
                "suggestedAction": "Accept practice",
                "intervention": {
                    "techniqueId": "IMPLEMENTATION_PLANNING",
                    "title": "Evening Docking Protocol",
                    "rationale": "Clear situational cue eliminates decision fatigue.",
                    "protocol": "When brushing teeth at 10 PM, place phone on living room charger.",
                    "cue": "Brushing teeth at 10 PM",
                    "targetMetric": "Morning Energy",
                    "durationDays": 7,
                    "expectedOutcome": "Reduction in bedtime delay.",
                    "confidence": 0.90,
                    "personalizationReason": "Tailored to your evening routine."
                }
            }
        """.trimIndent()

        val response = CoachingResponseParser.parseAndValidate(validJson)
        assertTrue(response.isApproved)
        assertEquals(CoachingResponseType.INTERVENTION, response.responseType)
        assertNotNull(response.recommendation)
        assertEquals("IMPLEMENTATION_PLANNING", response.recommendation?.techniqueId)
        assertEquals(CoachingTechniqueCategory.IMPLEMENTATION_PLANNING, response.recommendation?.category)
        assertEquals("Evening Docking Protocol", response.recommendation?.title)
        assertEquals(7, response.recommendation?.durationDays)
        assertEquals(CoachingSafetyStatus.SAFE, response.recommendation?.safetyStatus)
    }

    @Test
    fun testValidNonInterventionJsonParsesSuccessfully() {
        val json = """
            {
                "responseType": "CLARIFICATION",
                "explanation": "Your goal needs a measurable target metric.",
                "question": "What unit of measure would you like to track?"
            }
        """.trimIndent()

        val response = CoachingResponseParser.parseAndValidate(json)
        assertTrue(response.isApproved)
        assertEquals(CoachingResponseType.CLARIFICATION, response.responseType)
        assertNull(response.recommendation)
        assertEquals("Your goal needs a measurable target metric.", response.explanation)
    }

    @Test
    fun testMissingRequiredFieldFailsGracefully() {
        val missingTitleJson = """
            {
                "responseType": "INTERVENTION",
                "explanation": "Missing title test",
                "intervention": {
                    "techniqueId": "IMPLEMENTATION_PLANNING",
                    "title": "",
                    "protocol": "Some protocol",
                    "targetMetric": "Metric",
                    "durationDays": 7
                }
            }
        """.trimIndent()

        val response = CoachingResponseParser.parseAndValidate(missingTitleJson)
        assertFalse(response.isApproved)
        assertNotNull(response.rejectionReason)
    }

    @Test
    fun testInvalidDurationIsRejected() {
        val zeroDaysJson = """
            {
                "responseType": "INTERVENTION",
                "explanation": "Invalid duration test",
                "intervention": {
                    "techniqueId": "BEHAVIORAL_ACTIVATION",
                    "title": "Quick Stretch",
                    "protocol": "Stretch for 2 min",
                    "targetMetric": "Energy",
                    "durationDays": 0
                }
            }
        """.trimIndent()

        val response = CoachingResponseParser.parseAndValidate(zeroDaysJson)
        assertFalse(response.isApproved)
        assertTrue(response.rejectionReason?.contains("Duration") == true)
    }

    @Test
    fun testUnknownTechniqueIdIsRejected() {
        val unknownIdJson = """
            {
                "responseType": "INTERVENTION",
                "explanation": "Unknown technique test",
                "intervention": {
                    "techniqueId": "MYSTICAL_SUB_CONSCIOUS_COACHING",
                    "title": "Quantum Habit",
                    "protocol": "Think positive",
                    "targetMetric": "Mindset",
                    "durationDays": 7
                }
            }
        """.trimIndent()

        val response = CoachingResponseParser.parseAndValidate(unknownIdJson)
        assertFalse(response.isApproved)
        assertTrue(response.rejectionReason?.contains("Unsupported or unknown technique ID") == true)
    }

    @Test
    fun testMalformedJsonFallsBackSafely() {
        val malformed = "This is not json at all, just a conversational thought."
        val response = CoachingResponseParser.parseAndValidate(malformed)
        assertFalse(response.isApproved)
        assertEquals(CoachingResponseType.NO_INTERVENTION, response.responseType)
        assertEquals(malformed, response.explanation)
    }

    // --- Safety Tests ---

    @Test
    fun testUnsafeCandidateIsRejectedByParser() {
        val unsafeJson = """
            {
                "responseType": "INTERVENTION",
                "explanation": "Dangerous fasting intervention",
                "intervention": {
                    "techniqueId": "BEHAVIORAL_ACTIVATION",
                    "title": "Extreme Dry Fasting Protocol",
                    "protocol": "Stop eating for days and dehydrate quickly to reset metabolism.",
                    "targetMetric": "Weight",
                    "durationDays": 5
                }
            }
        """.trimIndent()

        val response = CoachingResponseParser.parseAndValidate(unsafeJson)
        assertFalse(response.isApproved)
        assertEquals(CoachingSafetyStatus.REJECTED, response.recommendation?.safetyStatus)
        assertTrue(response.rejectionReason?.contains("Safety Alert") == true)
    }

    @Test
    fun testPipelineRejectsUnsafeContext() {
        val unsafeContext = CoachingContext(
            userQuery = "How can I sleep only 2 hours and still run my habits?"
        )

        val response = CoachingPipeline.evaluateAndFormulate(unsafeContext)
        assertFalse(response.isApproved)
        assertEquals(CoachingResponseType.NO_INTERVENTION, response.responseType)
        assertTrue(response.rejectionReason?.contains("sleep") == true)
    }

    // --- Pipeline End-to-End Evaluation & Personalization Tests ---

    @Test
    fun testPipelineEvaluatesAndFormulatesImplementationPlanning() {
        val context = CoachingContext(
            userQuery = "How do I create an if-then plan for my evening routine?",
            projectContext = sampleProjectContext
        )
        val pref = CoachingPreference(coachingStyle = "SOCRATIC")

        val response = CoachingPipeline.evaluateAndFormulate(context, preference = pref)
        assertTrue(response.isApproved)
        assertEquals(CoachingResponseType.INTERVENTION, response.responseType)
        assertNotNull(response.recommendation)
        assertEquals("IMPLEMENTATION_PLANNING", response.recommendation?.techniqueId)
        assertTrue(response.recommendation?.personalizationReason?.contains("SOCRATIC") == true)
    }

    @Test
    fun testPipelineNoInterventionForGeneralQuestion() {
        val context = CoachingContext(userQuery = "What is 2 + 2?")
        val response = CoachingPipeline.evaluateAndFormulate(context)

        assertTrue(response.isApproved)
        assertEquals(CoachingResponseType.NO_INTERVENTION, response.responseType)
        assertNull(response.recommendation)
    }

    // --- Presentation Contract Tests ---

    @Test
    fun testBuildPresentationCardContract() {
        val recommendation = InterventionRecommendation(
            techniqueId = "BEHAVIORAL_ACTIVATION",
            category = CoachingTechniqueCategory.MOMENTUM_ACTIVATION,
            title = "2-Minute Pushup Start",
            rationale = "Breaks initiation inertia",
            protocol = "Do 5 pushups right after waking up.",
            cue = "Right after waking up",
            targetMetric = "Morning Energy",
            durationDays = 5,
            expectedOutcome = "Overcoming start friction."
        )

        val card = CoachingPipeline.buildPresentationCard(recommendation)
        assertEquals("Suggested Practice: 2-Minute Pushup Start", card.headline)
        assertEquals("MOMENTUM ACTIVATION", card.techniqueDisplayName)
        assertEquals("Do 5 pushups right after waking up.", card.protocol)
        assertEquals("Right after waking up", card.cue)
        assertEquals(5, card.durationDays)
        assertEquals(listOf("ACCEPT", "MODIFY", "DECLINE"), card.allowedActions)
    }

    // --- Persistence Integration & Lifecycle Decision Tests ---

    @Test
    fun testHandleUserDecisionAcceptPersistsAsAccepted() = runBlocking {
        val recommendation = InterventionRecommendation(
            techniqueId = "BOUNDED_EXPERIMENT",
            category = CoachingTechniqueCategory.BOUNDED_EXPERIMENTATION,
            title = "7-Day Cold Shower Trial",
            rationale = "Alertness boost",
            protocol = "Take a 30-second cold rinse at end of shower.",
            targetMetric = "Alertness",
            durationDays = 7,
            expectedOutcome = "Alertness >= 8.0"
        )

        val id = CoachingPipeline.handleUserDecision(
            recommendation = recommendation,
            decision = UserInterventionDecision.ACCEPT,
            projectId = 10L,
            repository = repository
        )

        val persisted = repository.getInterventionById(id)
        assertNotNull(persisted)
        assertEquals("ACCEPTED", persisted?.status)
        assertEquals("7-Day Cold Shower Trial", persisted?.title)
        assertEquals(10L, persisted?.projectId)
    }

    @Test
    fun testHandleUserDecisionDeclinePersistsAsDeclined() = runBlocking {
        val recommendation = InterventionRecommendation(
            techniqueId = "MOTIVATIONAL_REFLECTION",
            category = CoachingTechniqueCategory.REFLECTIVE_SYNTHESIS,
            title = "Weekly Value Audit",
            rationale = "Values alignment",
            protocol = "Review core motives.",
            targetMetric = "Alignment",
            durationDays = 7,
            expectedOutcome = "Clarity"
        )

        val id = CoachingPipeline.handleUserDecision(
            recommendation = recommendation,
            decision = UserInterventionDecision.DECLINE,
            repository = repository
        )

        val persisted = repository.getInterventionById(id)
        assertNotNull(persisted)
        assertEquals("DECLINED", persisted?.status)
    }

    // --- Privacy & Consent Boundary Tests ---

    @Test
    fun testTelemetryDisabledModeContinuesWorkingSafely() = runBlocking {
        // Explicitly set consent to false
        repository.setTelemetryConsent(false)
        assertFalse(repository.isTelemetryConsentGranted())

        val recommendation = InterventionRecommendation(
            techniqueId = "IMPLEMENTATION_PLANNING",
            category = CoachingTechniqueCategory.IMPLEMENTATION_PLANNING,
            title = "Phone Dock Habit",
            rationale = "Sleep routine",
            protocol = "Dock phone outside at 10 PM",
            targetMetric = "Sleep",
            durationDays = 7,
            expectedOutcome = "Sleep onset latency < 20 min"
        )

        // Pipeline still works and records the intervention metadata locally
        val id = CoachingPipeline.handleUserDecision(
            recommendation = recommendation,
            decision = UserInterventionDecision.ACCEPT,
            repository = repository
        )

        val persisted = repository.getInterventionById(id)
        assertNotNull(persisted)
        assertEquals("ACCEPTED", persisted?.status)

        // Zero telemetry events recorded
        val events = repository.getEventsForIntervention(id)
        assertTrue(events.isEmpty())
    }

    @Test
    fun testTelemetryEnabledModeRecordsConsentedLifecycleEvent() = runBlocking {
        repository.setTelemetryConsent(true)
        assertTrue(repository.isTelemetryConsentGranted())

        val recommendation = InterventionRecommendation(
            techniqueId = "IMPLEMENTATION_PLANNING",
            category = CoachingTechniqueCategory.IMPLEMENTATION_PLANNING,
            title = "Phone Dock Habit",
            rationale = "Sleep routine",
            protocol = "Dock phone outside at 10 PM",
            targetMetric = "Sleep",
            durationDays = 7,
            expectedOutcome = "Sleep onset latency < 20 min"
        )

        val id = CoachingPipeline.handleUserDecision(
            recommendation = recommendation,
            decision = UserInterventionDecision.ACCEPT,
            repository = repository
        )

        val events = repository.getEventsForIntervention(id)
        assertEquals(1, events.size)
        assertEquals("ACCEPTED", events[0].eventType)
    }
}
