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
        InsightEntity::class
    ],
    version = 1,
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

    companion object {
        @Volatile
        private var INSTANCE: LifeSigmaDatabase? = null

        /**
         * Explicit migrations list. As the schema evolves, migrations are added here
         * sequentially rather than dropping user continuous improvement telemetry.
         */
        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            // Placeholder for future schema upgrades, e.g. Migration(1, 2)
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
