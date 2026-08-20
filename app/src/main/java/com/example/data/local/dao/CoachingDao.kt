package com.example.data.local.dao

import androidx.room.*
import com.example.data.local.entity.CoachingEventEntity
import com.example.data.local.entity.CoachingInterventionEntity
import com.example.data.local.entity.CoachingOutcomeEntity
import com.example.data.local.entity.CoachingPreferenceEntity
import kotlinx.coroutines.flow.Flow

/**
 * Room Data Access Object for local behavioral coaching persistence.
 *
 * Supports deterministic CRUD and local aggregation queries.
 */
@Dao
interface CoachingDao {

    // --- Interventions ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIntervention(intervention: CoachingInterventionEntity): Long

    @Update
    suspend fun updateIntervention(intervention: CoachingInterventionEntity)

    @Query("SELECT * FROM coaching_interventions WHERE id = :id")
    suspend fun getInterventionById(id: Long): CoachingInterventionEntity?

    @Query("SELECT * FROM coaching_interventions WHERE status = 'ACTIVE' ORDER BY startDate DESC")
    fun getActiveInterventionsFlow(): Flow<List<CoachingInterventionEntity>>

    @Query("SELECT * FROM coaching_interventions WHERE status = 'ACTIVE' ORDER BY startDate DESC")
    suspend fun getActiveInterventions(): List<CoachingInterventionEntity>

    @Query("SELECT * FROM coaching_interventions WHERE projectId = :projectId ORDER BY startDate DESC")
    fun getInterventionsForProjectFlow(projectId: Long): Flow<List<CoachingInterventionEntity>>

    @Query("SELECT * FROM coaching_interventions WHERE projectId = :projectId ORDER BY startDate DESC")
    suspend fun getInterventionsForProject(projectId: Long): List<CoachingInterventionEntity>

    @Query("SELECT * FROM coaching_interventions ORDER BY startDate DESC LIMIT :limit")
    suspend fun getRecentInterventions(limit: Int = 20): List<CoachingInterventionEntity>

    @Query("SELECT * FROM coaching_interventions")
    suspend fun getAllInterventions(): List<CoachingInterventionEntity>

    @Query("SELECT COUNT(*) FROM coaching_interventions WHERE status = 'ACTIVE'")
    suspend fun getActiveInterventionCount(): Int

    @Query("SELECT COUNT(*) FROM coaching_interventions WHERE status = 'COMPLETED'")
    suspend fun getCompletedInterventionCount(): Int

    @Query("SELECT COUNT(*) FROM coaching_interventions")
    suspend fun getTotalInterventionCount(): Int

    // --- Lifecycle Events ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: CoachingEventEntity): Long

    @Query("SELECT * FROM coaching_events WHERE interventionId = :interventionId ORDER BY timestamp ASC")
    suspend fun getEventsForIntervention(interventionId: Long): List<CoachingEventEntity>

    @Query("SELECT * FROM coaching_events ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentEvents(limit: Int = 50): List<CoachingEventEntity>

    @Query("SELECT * FROM coaching_events")
    suspend fun getAllEvents(): List<CoachingEventEntity>

    @Query("SELECT COUNT(*) FROM coaching_events WHERE eventType = :eventType")
    suspend fun countEventsByType(eventType: String): Int

    @Query("SELECT COUNT(*) FROM coaching_events WHERE interventionId = :interventionId AND eventType = :eventType")
    suspend fun countEventsForInterventionByType(interventionId: Long, eventType: String): Int

    // --- Outcomes ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOutcome(outcome: CoachingOutcomeEntity): Long

    @Query("SELECT * FROM coaching_outcomes WHERE interventionId = :interventionId ORDER BY timestamp DESC")
    suspend fun getOutcomesForIntervention(interventionId: Long): List<CoachingOutcomeEntity>

    @Query("SELECT * FROM coaching_outcomes ORDER BY timestamp DESC")
    suspend fun getAllOutcomes(): List<CoachingOutcomeEntity>

    // --- User Preferences & Consent ---

    @Query("SELECT * FROM coaching_preferences WHERE id = 1 LIMIT 1")
    suspend fun getPreferences(): CoachingPreferenceEntity?

    @Query("SELECT * FROM coaching_preferences WHERE id = 1 LIMIT 1")
    fun getPreferencesFlow(): Flow<CoachingPreferenceEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreferences(preferences: CoachingPreferenceEntity)
}
