package com.example.data.local

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.dmaic.DMAICPhase
import com.example.data.local.dao.*
import com.example.data.local.entity.*

class Converters {
    @TypeConverter
    fun fromDMAICPhase(value: DMAICPhase): String = value.name

    @TypeConverter
    fun toDMAICPhase(value: String): DMAICPhase = try {
        DMAICPhase.valueOf(value)
    } catch (e: Exception) {
        DMAICPhase.DEFINE
    }
}

@Database(
    entities = [
        UserEntity::class,
        DomainEntity::class,
        ProblemEntity::class,
        ProjectEntity::class,
        CTQEntity::class,
        MetricEntity::class,
        ObservationEntity::class,
        DriverEntity::class,
        ExperimentEntity::class,
        FMEAItemEntity::class,
        ControlPlanEntity::class,
        InsightEntity::class,
        CoachingInterventionEntity::class,
        CoachingEventEntity::class,
        CoachingPreferenceEntity::class,
        CoachingOutcomeEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class LifeSigmaDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun domainDao(): DomainDao
    abstract fun problemDao(): ProblemDao
    abstract fun projectDao(): ProjectDao
    abstract fun ctqDao(): CTQDao
    abstract fun metricDao(): MetricDao
    abstract fun observationDao(): ObservationDao
    abstract fun driverDao(): DriverDao
    abstract fun experimentDao(): ExperimentDao
    abstract fun fmeaDao(): FMEADao
    abstract fun controlPlanDao(): ControlPlanDao
    abstract fun insightDao(): InsightDao
    abstract fun coachingDao(): CoachingDao

    companion object {
        @Volatile
        private var INSTANCE: LifeSigmaDatabase? = null

        /**
         * Migration 1 -> 2: Adds local behavioral coaching persistence tables.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `coaching_interventions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `projectId` INTEGER,
                        `techniqueId` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `protocol` TEXT NOT NULL,
                        `cue` TEXT,
                        `targetMetric` TEXT NOT NULL,
                        `durationDays` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `startDate` INTEGER NOT NULL,
                        `endDate` INTEGER,
                        `adherenceScore` REAL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `coaching_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `interventionId` INTEGER NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `numericPayload` REAL,
                        `sanitizedReflection` TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `coaching_preferences` (
                        `id` INTEGER PRIMARY KEY NOT NULL,
                        `telemetryConsentGranted` INTEGER NOT NULL,
                        `coachingEnabled` INTEGER NOT NULL,
                        `coachingStyle` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `coaching_preferences` (`id`, `telemetryConsentGranted`, `coachingEnabled`, `coachingStyle`, `updatedAt`)
                    VALUES (1, 0, 1, 'COLLABORATIVE', ${System.currentTimeMillis()})
                    """.trimIndent()
                )
            }
        }

        /**
         * Migration 2 -> 3: Adds coaching_outcomes persistence table for evidence aggregation.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `coaching_outcomes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `interventionId` INTEGER NOT NULL,
                        `outcomeType` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `targetMetric` TEXT NOT NULL,
                        `baselineValue` REAL,
                        `outcomeValue` REAL,
                        `metricChange` REAL,
                        `adherenceScore` REAL,
                        `userReportedEffectiveness` REAL,
                        `confidence` REAL NOT NULL,
                        `coachingStyle` TEXT,
                        `durationDays` INTEGER,
                        `userModified` INTEGER NOT NULL,
                        `followUpOccurred` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Explicit migrations list. As the schema evolves, migrations are added here
         * sequentially rather than dropping user continuous improvement telemetry.
         */
        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3
        )

        fun getInstance(context: Context): LifeSigmaDatabase {
            return INSTANCE ?: synchronized(this) {
                val builder = Room.databaseBuilder(
                    context.applicationContext,
                    LifeSigmaDatabase::class.java,
                    "lifesigma.db"
                )
                if (ALL_MIGRATIONS.isNotEmpty()) {
                    builder.addMigrations(*ALL_MIGRATIONS)
                }
                val instance = builder.build()
                INSTANCE = instance
                instance
            }
        }

        fun createInMemory(context: Context): LifeSigmaDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                LifeSigmaDatabase::class.java
            ).allowMainThreadQueries().build()
        }
    }
}
