package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.coaching.CoachingTechniqueCategory
import com.example.core.coaching.InterventionRecommendation
import com.example.data.local.LifeSigmaDatabase
import com.example.data.local.sample.SampleDataSeeder
import com.example.data.repository.CoachingRepository
import com.example.data.repository.LifeSigmaRepository
import com.example.feature.blackbelt.BlackBeltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BlackBeltCoachingUITest {

    private lateinit var db: LifeSigmaDatabase
    private lateinit var repository: LifeSigmaRepository
    private lateinit var coachingRepository: CoachingRepository
    private lateinit var viewModel: BlackBeltViewModel

    private val sampleRecommendation = InterventionRecommendation(
        techniqueId = "IMPLEMENTATION_PLANNING",
        category = CoachingTechniqueCategory.IMPLEMENTATION_PLANNING,
        title = "Evening Phone Dock",
        rationale = "Eliminates night friction",
        protocol = "At 10:00 PM, place phone on living room charger.",
        cue = "10:00 PM alarm",
        targetMetric = "Sleep Latency",
        durationDays = 7,
        expectedOutcome = "Sleep onset latency < 20 min"
    )

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = LifeSigmaDatabase.createInMemory(context)
        runBlocking {
            SampleDataSeeder.seedDatabase(db)
        }
        repository = LifeSigmaRepository(db)
        coachingRepository = repository.coachingRepository
        viewModel = BlackBeltViewModel(repository)
        drainLooper()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun drainLooper() {
        for (i in 0 until 10) {
            ShadowLooper.idleMainLooper()
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        }
    }

    private suspend fun waitUntil(timeoutMs: Long = 2000, condition: suspend () -> Boolean) {
        val start = System.currentTimeMillis()
        while (!condition()) {
            drainLooper()
            delay(20)
            if (System.currentTimeMillis() - start > timeoutMs) {
                fail("Condition timed out after ${timeoutMs}ms")
            }
        }
        drainLooper()
    }

    // 1. General query does not produce an intervention card
    @Test
    fun testGeneralQueryProducesNoInterventionCard() = runBlocking {
        viewModel.sendMessage("What is 2 + 2?")
        waitUntil { !viewModel.uiState.value.isLoading && viewModel.uiState.value.messages.size >= 2 }

        val state = viewModel.uiState.value
        val lastMsg = state.messages.lastOrNull { it.sender == "BLACK_BELT" }
        assertNotNull(lastMsg)
        assertNull("General query must not produce candidate intervention", lastMsg?.candidateIntervention)
        assertNull(lastMsg?.interventionDecisionStatus)
    }

    // 2. Behavioral coaching query produces structured candidate intervention
    @Test
    fun testBehavioralQueryProducesCandidateIntervention() = runBlocking {
        viewModel.sendMessage("How do I create an if-then plan for my evening routine?")
        waitUntil { !viewModel.uiState.value.isLoading && viewModel.uiState.value.messages.size >= 2 }

        val state = viewModel.uiState.value
        val lastMsg = state.messages.lastOrNull { it.sender == "BLACK_BELT" }
        assertNotNull(lastMsg)
        assertNotNull("Coaching query should offer candidate intervention", lastMsg?.candidateIntervention)
        assertEquals("OFFERED", lastMsg?.interventionDecisionStatus)
        assertEquals("IMPLEMENTATION_PLANNING", lastMsg?.candidateIntervention?.techniqueId)
    }

    // 3. User accepts intervention
    @Test
    fun testUserAcceptsInterventionPersistsAsAccepted() = runBlocking {
        val msgId = "test-msg-1"
        viewModel.acceptIntervention(msgId, sampleRecommendation)
        waitUntil { coachingRepository.getInterventionsForProject(1L).isNotEmpty() }

        val activeList = coachingRepository.getInterventionsForProject(1L)
        assertTrue(activeList.any { it.title == "Evening Phone Dock" && it.status == "ACCEPTED" })
    }

    // 4. User modifies intervention with custom protocol and confirms
    @Test
    fun testUserModifiesInterventionPersistsCustomizedProtocol() = runBlocking {
        val msgId = "test-msg-2"
        val modified = sampleRecommendation.copy(
            title = "Custom 9:30 PM Dock",
            protocol = "At 9:30 PM, dock phone in kitchen charger.",
            durationDays = 5
        )

        viewModel.modifyIntervention(msgId, modified)
        waitUntil { coachingRepository.getInterventionsForProject(1L).any { it.title == "Custom 9:30 PM Dock" } }

        val interventions = coachingRepository.getInterventionsForProject(1L)
        val persisted = interventions.find { it.title == "Custom 9:30 PM Dock" }
        assertNotNull(persisted)
        assertEquals("MODIFIED", persisted?.status)
        assertEquals("At 9:30 PM, dock phone in kitchen charger.", persisted?.protocol)
        assertEquals(5, persisted?.durationDays)
    }

    // 5. User declines intervention
    @Test
    fun testUserDeclinesInterventionPersistsAsDeclined() = runBlocking {
        val msgId = "test-msg-3"
        viewModel.declineIntervention(msgId, sampleRecommendation)
        waitUntil { coachingRepository.getInterventionsForProject(1L).any { it.title == "Evening Phone Dock" } }

        val interventions = coachingRepository.getInterventionsForProject(1L)
        val persisted = interventions.find { it.title == "Evening Phone Dock" }
        assertNotNull(persisted)
        assertEquals("DECLINED", persisted?.status)
    }

    // 6. Telemetry disabled does not prevent UI interaction and records zero telemetry events
    @Test
    fun testTelemetryDisabledAllowsCoachingInteractionWithoutEventLogging() = runBlocking {
        coachingRepository.setTelemetryConsent(false)
        assertFalse(coachingRepository.isTelemetryConsentGranted())

        val msgId = "test-msg-4"
        viewModel.acceptIntervention(msgId, sampleRecommendation)
        waitUntil { coachingRepository.getInterventionsForProject(1L).any { it.title == "Evening Phone Dock" } }

        val interventions = coachingRepository.getInterventionsForProject(1L)
        val persisted = interventions.find { it.title == "Evening Phone Dock" }
        assertNotNull(persisted)
        assertEquals("ACCEPTED", persisted?.status)

        // Zero telemetry events persisted
        val events = coachingRepository.getEventsForIntervention(persisted!!.id)
        assertTrue(events.isEmpty())
    }

    // 7. Telemetry enabled records consented ACCEPTED lifecycle event
    @Test
    fun testTelemetryEnabledRecordsConsentedLifecycleEvent() = runBlocking {
        coachingRepository.setTelemetryConsent(true)
        assertTrue(coachingRepository.isTelemetryConsentGranted())

        val uniqueRecommendation = sampleRecommendation.copy(title = "Consented Docking Routine")
        val msgId = "test-msg-5"
        viewModel.acceptIntervention(msgId, uniqueRecommendation)
        waitUntil {
            val p = coachingRepository.getInterventionsForProject(1L).find { it.title == "Consented Docking Routine" }
            p != null && coachingRepository.getEventsForIntervention(p.id).isNotEmpty()
        }

        val interventions = coachingRepository.getInterventionsForProject(1L)
        val persisted = interventions.find { it.title == "Consented Docking Routine" }
        assertNotNull(persisted)

        val events = coachingRepository.getEventsForIntervention(persisted!!.id)
        assertEquals(1, events.size)
        assertEquals("ACCEPTED", events[0].eventType)
    }
}
