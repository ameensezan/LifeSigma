package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.coaching.CoachingEvent
import com.example.core.coaching.CoachingIntervention
import com.example.core.coaching.CoachingPreference
import com.example.data.local.LifeSigmaDatabase
import com.example.data.local.entity.*
import com.example.data.repository.CoachingRepository
import kotlinx.coroutines.flow.first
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
class CoachingPersistenceTest {

    private lateinit var db: LifeSigmaDatabase
    private lateinit var repository: CoachingRepository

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

    // 1. Default preferences have consent = false
    @Test
    fun testDefaultPreferencesHaveConsentFalse() = runBlocking {
        val preferences = repository.getPreferences()
        assertFalse(preferences.telemetryConsentGranted)
        assertTrue(preferences.coachingEnabled)
        assertEquals("COLLABORATIVE", preferences.coachingStyle)
    }

    // 2. Updating preferences and consent state
    @Test
    fun testUpdatePreferencesAndConsent() = runBlocking {
        repository.setTelemetryConsent(true)
        assertTrue(repository.isTelemetryConsentGranted())

        val updated = repository.getPreferences()
        assertTrue(updated.telemetryConsentGranted)

        repository.updatePreferences(updated.copy(coachingStyle = "SOCRATIC", coachingEnabled = true))
        val socraticPref = repository.getPreferences()
        assertEquals("SOCRATIC", socraticPref.coachingStyle)
        assertTrue(socraticPref.telemetryConsentGranted)
    }

    // 3. Insert and query coaching intervention
    @Test
    fun testInsertAndQueryIntervention() = runBlocking {
        val intervention = CoachingIntervention(
            techniqueId = "IMPLEMENTATION_PLANNING",
            title = "Evening Wind-down Routine",
            protocol = "At 10:00 PM, place phone on living room charger.",
            targetMetric = "Sleep Onset Latency",
            durationDays = 7,
            cue = "10:00 PM chime"
        )

        val id = repository.recordIntervention(intervention, projectId = 101L, status = "ACTIVE")
        val retrieved = repository.getInterventionById(id)

        assertNotNull(retrieved)
        assertEquals(101L, retrieved?.projectId)
        assertEquals("IMPLEMENTATION_PLANNING", retrieved?.techniqueId)
        assertEquals("Evening Wind-down Routine", retrieved?.title)
        assertEquals("ACTIVE", retrieved?.status)
        assertEquals("10:00 PM chime", retrieved?.cue)
    }

    // 4. Query active interventions and count
    @Test
    fun testActiveInterventionsQueryAndCount() = runBlocking {
        val i1 = CoachingIntervention("BEHAVIORAL_ACTIVATION", "2-min Pushups", "Do 5 pushups", "Energy", 3)
        val i2 = CoachingIntervention("BOUNDED_EXPERIMENT", "Cold Shower Trial", "Cold rinse", "Alertness", 5)
        val i3 = CoachingIntervention("COGNITIVE_REFRAMING", "Setback Journal", "Reframe", "Variance", 7)

        val id1 = repository.recordIntervention(i1, status = "ACTIVE")
        val id2 = repository.recordIntervention(i2, status = "ACTIVE")
        val id3 = repository.recordIntervention(i3, status = "COMPLETED")

        assertEquals(2, repository.getActiveInterventionCount())
        val activeList = repository.getActiveInterventions()
        assertEquals(2, activeList.size)
        assertTrue(activeList.any { it.id == id1 })
        assertTrue(activeList.any { it.id == id2 })
        assertFalse(activeList.any { it.id == id3 })
    }

    // 5. Consent boundary: Telemetry rejected when consent is false
    @Test
    fun testRecordEventWhenConsentIsFalseIsRejected() = runBlocking {
        // Ensure consent is false
        repository.setTelemetryConsent(false)
        assertFalse(repository.isTelemetryConsentGranted())

        val eventId = repository.recordEvent(
            interventionId = 1L,
            eventType = "EXECUTED",
            numericPayload = 1.0,
            rawReflection = "Completed on time."
        )

        // Must fail safely and return null
        assertNull(eventId)

        // Confirm database contains zero events
        val events = repository.getEventsForIntervention(1L)
        assertTrue(events.isEmpty())

        // Adherence summary must return null
        assertNull(repository.getRecentAdherenceSummary())
        assertNull(repository.buildCoachingTelemetrySummary())
    }

    // 6. Consented event recording
    @Test
    fun testRecordEventWhenConsentIsTrueIsPersisted() = runBlocking {
        repository.setTelemetryConsent(true)
        assertTrue(repository.isTelemetryConsentGranted())

        val eventId = repository.recordEvent(
            interventionId = 1L,
            eventType = "EXECUTED",
            numericPayload = 8.5,
            rawReflection = "Felt energized after completing."
        )

        assertNotNull(eventId)
        val events = repository.getEventsForIntervention(1L)
        assertEquals(1, events.size)
        assertEquals("EXECUTED", events[0].eventType)
        assertEquals(8.5, events[0].numericPayload ?: 0.0, 0.01)
        assertEquals("Felt energized after completing.", events[0].sanitizedReflection)
    }

    // 7. Privacy sanitization for persisted reflections
    @Test
    fun testSanitizedReflectionScrubbingOnPersistence() = runBlocking {
        repository.setTelemetryConsent(true)

        val rawPrivateReflection = "Dear diary, email john.doe@example.com with key sk-1234567890abcdef1234567890abcdef and password: superSecret123"
        val eventId = repository.recordEvent(
            interventionId = 2L,
            eventType = "USER_REFLECTED",
            rawReflection = rawPrivateReflection
        )

        assertNotNull(eventId)
        val events = repository.getEventsForIntervention(2L)
        assertEquals(1, events.size)

        val persisted = events[0].sanitizedReflection
        assertNotNull(persisted)
        assertFalse("Raw email must not be persisted!", persisted!!.contains("john.doe@example.com"))
        assertFalse("Raw API key must not be persisted!", persisted.contains("sk-1234567890abcdef1234567890abcdef"))
        assertFalse("Raw password must not be persisted!", persisted.contains("superSecret123"))
        assertFalse("Raw diary marker must not be persisted!", persisted.contains("Dear diary", ignoreCase = true))
        assertTrue("Redaction tag must be present!", persisted.contains("[REDACTED_EMAIL]"))
        assertTrue("Journal note tag must be present!", persisted.contains("[REDACTED_JOURNAL_NOTE]"))
    }

    // 8. Deterministic adherence rate aggregation
    @Test
    fun testAdherenceAggregationDeterministic() = runBlocking {
        repository.setTelemetryConsent(true)

        // 3 EXECUTED, 1 SKIPPED -> 3/4 = 0.75
        repository.recordEvent(1L, "EXECUTED")
        repository.recordEvent(1L, "EXECUTED")
        repository.recordEvent(1L, "EXECUTED")
        repository.recordEvent(1L, "SKIPPED")

        val adherence = repository.getRecentAdherenceSummary()
        assertNotNull(adherence)
        assertEquals(0.75, adherence!!, 0.001)
    }

    // 9. Telemetry summary aggregation
    @Test
    fun testBuildCoachingTelemetrySummary() = runBlocking {
        repository.setTelemetryConsent(true)

        val i1 = CoachingIntervention("IMPLEMENTATION_PLANNING", "Plan A", "Protocol A", "Metric", 7)
        val i2 = CoachingIntervention("BEHAVIORAL_ACTIVATION", "Plan B", "Protocol B", "Metric", 7)

        val id1 = repository.recordIntervention(i1, status = "ACTIVE")
        val id2 = repository.recordIntervention(i2, status = "COMPLETED")

        repository.recordEvent(id1, "EXECUTED")
        repository.recordEvent(id1, "EXECUTED")
        repository.recordEvent(id1, "SKIPPED")

        val summary = repository.buildCoachingTelemetrySummary()
        assertNotNull(summary)
        assertEquals(1, summary?.activeInterventionCount)
        assertEquals(1, summary?.completedInterventionCount)
        assertEquals(1, summary?.skippedInterventionCount)
        assertEquals(2.0 / 3.0, summary?.recentAdherenceRate ?: 0.0, 0.001)
    }

    // 10. Update intervention lifecycle status
    @Test
    fun testUpdateInterventionLifecycleStatus() = runBlocking {
        val intervention = CoachingIntervention("SOCRATIC_CLARIFICATION", "Goal Framing", "Clarify target", "CTQ", 3)
        val id = repository.recordIntervention(intervention, status = "OFFERED")

        assertEquals("OFFERED", repository.getInterventionById(id)?.status)

        repository.updateInterventionStatus(id, newStatus = "ACTIVE")
        assertEquals("ACTIVE", repository.getInterventionById(id)?.status)

        val endTimestamp = System.currentTimeMillis()
        repository.updateInterventionStatus(id, newStatus = "COMPLETED", endDate = endTimestamp, adherence = 0.95)

        val completed = repository.getInterventionById(id)
        assertEquals("COMPLETED", completed?.status)
        assertEquals(endTimestamp, completed?.endDate)
        assertEquals(0.95, completed?.adherenceScore ?: 0.0, 0.001)
    }

    // 11. Domain to Entity and Entity to Domain mapping
    @Test
    fun testDomainEntityBidirectionalMapping() {
        val domainIntervention = CoachingIntervention(
            techniqueId = "MOMENTUM_ACTIVATION",
            title = "Micro Habit",
            protocol = "1 pushup",
            targetMetric = "Consistency",
            durationDays = 5,
            cue = "After brush"
        )

        val entity = domainIntervention.toEntity(projectId = 55L, category = "MOMENTUM", status = "ACTIVE", id = 12L)
        assertEquals(12L, entity.id)
        assertEquals(55L, entity.projectId)
        assertEquals("MOMENTUM_ACTIVATION", entity.techniqueId)
        assertEquals("MOMENTUM", entity.category)
        assertEquals("ACTIVE", entity.status)

        val mappedBack = entity.toDomain()
        assertEquals(domainIntervention.techniqueId, mappedBack.techniqueId)
        assertEquals(domainIntervention.title, mappedBack.title)
        assertEquals(domainIntervention.protocol, mappedBack.protocol)
        assertEquals(domainIntervention.targetMetric, mappedBack.targetMetric)
        assertEquals(domainIntervention.cue, mappedBack.cue)

        val domainEvent = CoachingEvent(
            id = 42L,
            interventionId = 12L,
            eventType = "EXECUTED",
            timestamp = 1000L,
            numericPayload = 5.0,
            sanitizedReflection = "Good"
        )
        val eventEntity = domainEvent.toEntity()
        assertEquals(42L, eventEntity.id)
        assertEquals(12L, eventEntity.interventionId)
        assertEquals("EXECUTED", eventEntity.eventType)
        assertEquals("Good", eventEntity.sanitizedReflection)

        val eventMappedBack = eventEntity.toDomain()
        assertEquals(domainEvent, eventMappedBack)
    }

    // 12. Multiple interventions remain isolated
    @Test
    fun testMultipleInterventionsEventsIsolation() = runBlocking {
        repository.setTelemetryConsent(true)

        val id1 = repository.recordIntervention(CoachingIntervention("T1", "I1", "P1", "M1", 5))
        val id2 = repository.recordIntervention(CoachingIntervention("T2", "I2", "P2", "M2", 5))

        repository.recordEvent(id1, "EXECUTED", numericPayload = 10.0)
        repository.recordEvent(id2, "SKIPPED", numericPayload = 0.0)

        val events1 = repository.getEventsForIntervention(id1)
        val events2 = repository.getEventsForIntervention(id2)

        assertEquals(1, events1.size)
        assertEquals("EXECUTED", events1[0].eventType)
        assertEquals(1, events2.size)
        assertEquals("SKIPPED", events2[0].eventType)
    }
}
