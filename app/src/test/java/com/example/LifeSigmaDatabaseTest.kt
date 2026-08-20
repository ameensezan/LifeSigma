package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.dmaic.DMAICPhase
import com.example.data.local.LifeSigmaDatabase
import com.example.data.local.entity.*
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
class LifeSigmaDatabaseTest {

    private lateinit var db: LifeSigmaDatabase

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = LifeSigmaDatabase.createInMemory(context)
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun insertAndRetrieveUser() = runBlocking {
        val userDao = db.userDao()
        val user = UserEntity(
            id = 1,
            name = "Test Engineer",
            beltLevel = "GREEN",
            completedProjectsCount = 3,
            totalCheckInsCount = 42
        )
        userDao.insertOrUpdate(user)

        val retrieved = userDao.getUser().first()
        assertNotNull(retrieved)
        assertEquals("Test Engineer", retrieved?.name)
        assertEquals("GREEN", retrieved?.beltLevel)
        assertEquals(42, retrieved?.totalCheckInsCount)
    }

    @Test
    fun insertAndQueryProjectsAndCTQ() = runBlocking {
        val projectDao = db.projectDao()
        val ctqDao = db.ctqDao()

        val proj = ProjectEntity(
            id = 1,
            domainId = 1,
            title = "Sleep Regularity Improvement",
            problemStatement = "High bedtime variance causes morning fatigue",
            phase = DMAICPhase.MEASURE,
            status = "ACTIVE",
            targetOutcome = "Reach 8.0 energy score"
        )
        projectDao.insert(proj)

        val ctq = CTQEntity(
            id = 1,
            projectId = 1,
            name = "Morning Alertness",
            requirement = "Morning energy >= 8.0",
            operationalDefinition = "Self-reported energy (1-10) within 30 min of wake",
            unit = "score (1-10)",
            targetValue = 8.0,
            upperSpecLimit = 10.0,
            lowerSpecLimit = 6.0,
            baselineValue = 6.2,
            currentValue = 7.4
        )
        ctqDao.insertOrUpdate(ctq)

        val retrievedProj = projectDao.getProjectById(1)
        assertNotNull(retrievedProj)
        assertEquals(DMAICPhase.MEASURE, retrievedProj?.phase)

        val retrievedCtq = ctqDao.getCTQForProjectFlow(1).first()
        assertNotNull(retrievedCtq)
        assertEquals("Morning Alertness", retrievedCtq?.name)
        assertEquals(8.0, retrievedCtq?.targetValue ?: 0.0, 0.01)
    }

    @Test
    fun insertAndQueryObservations() = runBlocking {
        val obsDao = db.observationDao()
        val timestamp = System.currentTimeMillis()

        val obs1 = ObservationEntity(
            id = 1,
            projectId = 1,
            metricId = 1,
            timestamp = timestamp - 1000,
            numericValue = 7.0,
            textNote = "Felt rested"
        )
        val obs2 = ObservationEntity(
            id = 2,
            projectId = 1,
            metricId = 1,
            timestamp = timestamp,
            numericValue = 8.5,
            textNote = "Good morning focus"
        )

        obsDao.insert(obs1)
        obsDao.insert(obs2)

        val allObs = obsDao.getObservationsForProject(1).first()
        assertEquals(2, allObs.size)
        assertEquals(8.5, allObs[0].numericValue, 0.01) // Ordered by timestamp DESC
    }

    @Test
    fun insertAndQueryFMEAItems() = runBlocking {
        val fmeaDao = db.fmeaDao()
        val fmea = FMEAItemEntity(
            id = 1,
            projectId = 1,
            processStep = "Evening Shutdown",
            potentialFailureMode = "Late social media browsing",
            potentialEffect = "Delayed sleep onset",
            severity = 7,
            potentialCause = "Phone on nightstand",
            occurrence = 8,
            currentControl = "None",
            detection = 6,
            rpn = 7 * 8 * 6,
            recommendedAction = "Charge phone in living room"
        )
        fmeaDao.insert(fmea)

        val items = fmeaDao.getFMEAItemsForProject(1).first()
        assertEquals(1, items.size)
        assertEquals(336, items[0].rpn)
        assertEquals("Charge phone in living room", items[0].recommendedAction)
    }

    @Test
    fun insertAndQueryCoachingEntities() = runBlocking {
        val coachingDao = db.coachingDao()
        val intervention = CoachingInterventionEntity(
            id = 1,
            projectId = 1,
            techniqueId = "BEHAVIORAL_ACTIVATION",
            category = "MOMENTUM_ACTIVATION",
            title = "Morning Stretch",
            protocol = "Do 3 stretches after alarm",
            targetMetric = "Energy",
            durationDays = 7,
            status = "ACTIVE"
        )
        coachingDao.insertIntervention(intervention)

        val retrieved = coachingDao.getInterventionById(1)
        assertNotNull(retrieved)
        assertEquals("BEHAVIORAL_ACTIVATION", retrieved?.techniqueId)
        assertEquals("ACTIVE", retrieved?.status)

        val event = CoachingEventEntity(
            id = 1,
            interventionId = 1,
            eventType = "EXECUTED",
            numericPayload = 7.5,
            sanitizedReflection = "Good stretch"
        )
        coachingDao.insertEvent(event)

        val events = coachingDao.getEventsForIntervention(1)
        assertEquals(1, events.size)
        assertEquals("EXECUTED", events[0].eventType)
        assertEquals(7.5, events[0].numericPayload ?: 0.0, 0.01)

        val preferences = CoachingPreferenceEntity(
            id = 1,
            telemetryConsentGranted = true,
            coachingEnabled = true,
            coachingStyle = "SOCRATIC"
        )
        coachingDao.upsertPreferences(preferences)

        val retrievedPref = coachingDao.getPreferences()
        assertNotNull(retrievedPref)
        assertTrue(retrievedPref?.telemetryConsentGranted == true)
        assertEquals("SOCRATIC", retrievedPref?.coachingStyle)
    }

    @Test
    fun testMigration1To2Execution() {
        val dbHelper = db.openHelper.writableDatabase
        // Verify migration executes without error on writable database
        LifeSigmaDatabase.MIGRATION_1_2.migrate(dbHelper)

        // Verify tables exist and can be queried
        val cursorInterventions = dbHelper.query("SELECT count(*) FROM coaching_interventions")
        cursorInterventions.moveToFirst()
        assertEquals(0, cursorInterventions.getInt(0))
        cursorInterventions.close()

        val cursorEvents = dbHelper.query("SELECT count(*) FROM coaching_events")
        cursorEvents.moveToFirst()
        assertEquals(0, cursorEvents.getInt(0))
        cursorEvents.close()

        val cursorPreferences = dbHelper.query("SELECT count(*) FROM coaching_preferences")
        cursorPreferences.moveToFirst()
        assertTrue(cursorPreferences.getInt(0) >= 0)
        cursorPreferences.close()
    }
}
