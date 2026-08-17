package com.example.data.local.dao

import androidx.room.*
import com.example.core.dmaic.DMAICPhase
import com.example.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users LIMIT 1")
    fun getUser(): Flow<UserEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(user: UserEntity): Long

    @Query("UPDATE users SET completedProjectsCount = completedProjectsCount + 1 WHERE id = :userId")
    suspend fun incrementCompletedProjects(userId: Long)

    @Query("UPDATE users SET totalCheckInsCount = totalCheckInsCount + 1 WHERE id = :userId")
    suspend fun incrementCheckIns(userId: Long)
}

@Dao
interface DomainDao {
    @Query("SELECT * FROM domains ORDER BY sortOrder ASC")
    fun getAllDomains(): Flow<List<DomainEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(domains: List<DomainEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(domain: DomainEntity): Long

    @Query("SELECT * FROM domains WHERE id = :id")
    suspend fun getDomainById(id: Long): DomainEntity?
}

@Dao
interface ProblemDao {
    @Query("SELECT * FROM problems ORDER BY priorityScore DESC")
    fun getAllProblems(): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE status = 'QUEUED' ORDER BY priorityScore DESC")
    fun getQueuedProblems(): Flow<List<ProblemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(problem: ProblemEntity): Long

    @Update
    suspend fun update(problem: ProblemEntity)

    @Query("DELETE FROM problems WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY lastUpdatedTimestamp DESC")
    fun getAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE status = 'ACTIVE' ORDER BY lastUpdatedTimestamp DESC")
    fun getActiveProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun getProjectByIdFlow(id: Long): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getProjectById(id: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(project: ProjectEntity): Long

    @Update
    suspend fun update(project: ProjectEntity)

    @Query("UPDATE projects SET phase = :newPhase, phaseHistory = :newHistory, lastUpdatedTimestamp = :now WHERE id = :projectId")
    suspend fun updatePhase(projectId: Long, newPhase: DMAICPhase, newHistory: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CTQDao {
    @Query("SELECT * FROM ctqs WHERE projectId = :projectId LIMIT 1")
    fun getCTQForProjectFlow(projectId: Long): Flow<CTQEntity?>

    @Query("SELECT * FROM ctqs WHERE projectId = :projectId LIMIT 1")
    suspend fun getCTQForProject(projectId: Long): CTQEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(ctq: CTQEntity): Long

    @Query("UPDATE ctqs SET baselineValue = :baseline, currentValue = :current WHERE id = :id")
    suspend fun updateValues(id: Long, baseline: Double?, current: Double?)
}

@Dao
interface MetricDao {
    @Query("SELECT * FROM metrics ORDER BY isCoreDaily DESC, name ASC")
    fun getAllMetrics(): Flow<List<MetricEntity>>

    @Query("SELECT * FROM metrics WHERE isCoreDaily = 1")
    fun getCoreDailyMetrics(): Flow<List<MetricEntity>>

    @Query("SELECT * FROM metrics WHERE projectId = :projectId OR isCoreDaily = 1")
    fun getMetricsForProject(projectId: Long): Flow<List<MetricEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(metric: MetricEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(metrics: List<MetricEntity>)
}

@Dao
interface ObservationDao {
    @Query("SELECT * FROM observations ORDER BY timestamp DESC")
    fun getAllObservations(): Flow<List<ObservationEntity>>

    @Query("SELECT * FROM observations WHERE metricId = :metricId ORDER BY timestamp ASC")
    fun getObservationsForMetric(metricId: Long): Flow<List<ObservationEntity>>

    @Query("SELECT * FROM observations WHERE metricId = :metricId ORDER BY timestamp ASC")
    suspend fun getObservationsForMetricList(metricId: Long): List<ObservationEntity>

    @Query("SELECT * FROM observations WHERE projectId = :projectId ORDER BY timestamp DESC")
    fun getObservationsForProject(projectId: Long): Flow<List<ObservationEntity>>

    @Query("SELECT * FROM observations WHERE projectId = :projectId ORDER BY timestamp DESC")
    suspend fun getObservationsForProjectList(projectId: Long): List<ObservationEntity>

    @Query("SELECT COUNT(*) FROM observations WHERE projectId = :projectId")
    suspend fun getObservationCountForProject(projectId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(observation: ObservationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(observations: List<ObservationEntity>)

    @Query("DELETE FROM observations WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface DriverDao {
    @Query("SELECT * FROM drivers WHERE projectId = :projectId ORDER BY paretoCount DESC")
    fun getDriversForProject(projectId: Long): Flow<List<DriverEntity>>

    @Query("SELECT * FROM drivers WHERE projectId = :projectId ORDER BY paretoCount DESC")
    suspend fun getDriversForProjectList(projectId: Long): List<DriverEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(driver: DriverEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(drivers: List<DriverEntity>)

    @Query("UPDATE drivers SET paretoCount = paretoCount + 1 WHERE id = :id")
    suspend fun incrementCount(id: Long)

    @Query("DELETE FROM drivers WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ExperimentDao {
    @Query("SELECT * FROM experiments WHERE projectId = :projectId ORDER BY startDate DESC")
    fun getExperimentsForProject(projectId: Long): Flow<List<ExperimentEntity>>

    @Query("SELECT * FROM experiments WHERE projectId = :projectId AND decision = 'PENDING' LIMIT 1")
    fun getActiveExperimentFlow(projectId: Long): Flow<ExperimentEntity?>

    @Query("SELECT * FROM experiments WHERE projectId = :projectId AND decision = 'PENDING' LIMIT 1")
    suspend fun getActiveExperiment(projectId: Long): ExperimentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(experiment: ExperimentEntity): Long

    @Update
    suspend fun update(experiment: ExperimentEntity)
}

@Dao
interface FMEADao {
    @Query("SELECT * FROM fmea_items WHERE projectId = :projectId ORDER BY rpn DESC")
    fun getFMEAItemsForProject(projectId: Long): Flow<List<FMEAItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(fmeaItem: FMEAItemEntity): Long

    @Update
    suspend fun update(fmeaItem: FMEAItemEntity)

    @Query("DELETE FROM fmea_items WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ControlPlanDao {
    @Query("SELECT * FROM control_plans WHERE projectId = :projectId")
    fun getControlPlansForProject(projectId: Long): Flow<List<ControlPlanEntity>>

    @Query("SELECT * FROM control_plans WHERE projectId = :projectId LIMIT 1")
    suspend fun getControlPlanForProject(projectId: Long): ControlPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(controlPlan: ControlPlanEntity): Long

    @Update
    suspend fun update(controlPlan: ControlPlanEntity)
}

@Dao
interface InsightDao {
    @Query("SELECT * FROM insights ORDER BY createdAt DESC")
    fun getAllInsights(): Flow<List<InsightEntity>>

    @Query("SELECT * FROM insights WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun getInsightsForProject(projectId: Long): Flow<List<InsightEntity>>

    @Query("SELECT * FROM insights ORDER BY createdAt DESC LIMIT 1")
    fun getLatestInsight(): Flow<InsightEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(insight: InsightEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(insights: List<InsightEntity>)

    @Query("DELETE FROM insights WHERE id = :id")
    suspend fun deleteById(id: Long)
}
