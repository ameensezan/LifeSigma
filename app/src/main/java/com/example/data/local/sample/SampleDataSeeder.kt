package com.example.data.local.sample

import com.example.core.dmaic.DMAICPhase
import com.example.data.local.LifeSigmaDatabase
import com.example.data.local.entity.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SampleDataSeeder {

    suspend fun seedDatabase(database: LifeSigmaDatabase) = withContext(Dispatchers.IO) {
        val userDao = database.userDao()
        val domainDao = database.domainDao()
        val problemDao = database.problemDao()
        val projectDao = database.projectDao()
        val ctqDao = database.ctqDao()
        val metricDao = database.metricDao()
        val observationDao = database.observationDao()
        val driverDao = database.driverDao()
        val experimentDao = database.experimentDao()
        val fmeaDao = database.fmeaDao()
        val controlPlanDao = database.controlPlanDao()
        val insightDao = database.insightDao()

        // 1. User Profile
        userDao.insertOrUpdate(
            UserEntity(
                id = 1,
                name = "Ameen",
                email = "ameensopportunities@gmail.com",
                beltLevel = "GREEN", // Green Belt Continuous Improver
                completedProjectsCount = 1,
                totalCheckInsCount = 28
            )
        )

        // 2. Domains
        val domains = listOf(
            DomainEntity(id = 1, name = "Sleep & Recovery", description = "Circadian stability, restorative rest and morning alertness", iconName = "bedtime", colorHex = "#0D9488", sortOrder = 1),
            DomainEntity(id = 2, name = "Deep Work & Focus", description = "Uninterrupted cognitive flow, distraction control and milestone output", iconName = "psychology", colorHex = "#6366F1", sortOrder = 2),
            DomainEntity(id = 3, name = "Physical Energy", description = "Movement consistency, metabolic stamina and recovery", iconName = "fitness_center", colorHex = "#F59E0B", sortOrder = 3),
            DomainEntity(id = 4, name = "Learning & Craft", description = "Deliberate practice, technical mastery and skill acquisition", iconName = "school", colorHex = "#0284C7", sortOrder = 4)
        )
        domainDao.insertAll(domains)

        // 3. Problem Queue
        problemDao.insert(
            ProblemEntity(
                id = 1,
                title = "Afternoon Energy Crash at 3:00 PM",
                description = "Severe cognitive lethargy and loss of focus between 2:30 PM and 4:30 PM after heavy lunch.",
                domainId = 3,
                impact = 8,
                frequency = 8,
                urgency = 7,
                priorityScore = 44.8, // (8 * 8 * 7) / 10
                status = "QUEUED"
            )
        )
        problemDao.insert(
            ProblemEntity(
                id = 2,
                title = "Deep Work Fragmentation via Chat Apps",
                description = "Context switching every 14 minutes due to ambient Slack and email pings during primary coding block.",
                domainId = 2,
                impact = 9,
                frequency = 8,
                urgency = 8,
                priorityScore = 57.6, // (9 * 8 * 8) / 10
                status = "QUEUED"
            )
        )

        // 4. Primary Active DMAIC Project: Sleep Consistency
        val now = System.currentTimeMillis()
        val dayMillis = 86400000L

        val projectId = projectDao.insert(
            ProjectEntity(
                id = 1,
                title = "Sleep Consistency & Morning Energy",
                problemStatement = "High bedtime variance (±75 min) causing severe morning grogginess (mean score 5.8/10) and delayed startup.",
                domainId = 1,
                phase = DMAICPhase.IMPROVE,
                status = "ACTIVE",
                ctqId = 1,
                targetOutcome = "Achieve stable Morning Energy ≥ 7.0/10 with bedtime variance under ±25 minutes.",
                createdTimestamp = now - (14 * dayMillis),
                lastUpdatedTimestamp = now,
                phaseHistory = "DEFINE:${now - (14 * dayMillis)},MEASURE:${now - (11 * dayMillis)},ANALYZE:${now - (7 * dayMillis)},IMPROVE:${now - (3 * dayMillis)}"
            )
        )

        // 5. CTQ for Project
        ctqDao.insertOrUpdate(
            CTQEntity(
                id = 1,
                projectId = projectId,
                name = "Morning Energy Rating",
                requirement = "Morning subjective energy ≥ 7.0/10 upon 15 minutes of waking",
                operationalDefinition = "Self-reported scale (1 to 10) recorded in daily sub-60s check-in before coffee.",
                targetValue = 7.5,
                unit = "Score (1-10)",
                upperSpecLimit = 10.0,
                lowerSpecLimit = 7.0,
                baselineValue = 5.8,
                currentValue = 6.4
            )
        )

        // 6. Metrics
        val metrics = listOf(
            MetricEntity(id = 1, projectId = projectId, name = "Morning Energy", unit = "1-10", type = "RATING_1_10", targetValue = 7.5, isCoreDaily = true),
            MetricEntity(id = 2, projectId = projectId, name = "Sleep Duration", unit = "Hours", type = "CONTINUOUS", targetValue = 7.5, isCoreDaily = true),
            MetricEntity(id = 3, projectId = projectId, name = "Exercise Completed", unit = "Yes/No", type = "BOOLEAN", targetValue = 1.0, isCoreDaily = true),
            MetricEntity(id = 4, projectId = projectId, name = "Deep Focus Score", unit = "1-10", type = "RATING_1_10", targetValue = 8.0, isCoreDaily = true),
            MetricEntity(id = 5, projectId = projectId, name = "Bedtime Variance", unit = "Minutes", type = "CONTINUOUS", targetValue = 20.0, isCoreDaily = false)
        )
        metricDao.insertAll(metrics)

        // 7. 14 Days of Realistic Observations
        val observations = mutableListOf<ObservationEntity>()
        val energyValues = listOf(5.5, 6.0, 5.0, 6.5, 5.8, 6.2, 5.7, 6.0, 6.3, 6.8, 6.2, 7.0, 6.5, 7.2)
        val sleepHours = listOf(6.2, 6.8, 5.9, 7.2, 6.5, 7.0, 6.4, 7.1, 7.4, 7.8, 7.2, 8.0, 7.5, 7.9)
        val focusScores = listOf(6.0, 6.5, 5.0, 7.0, 6.0, 7.5, 6.5, 7.0, 7.5, 8.0, 7.0, 8.5, 8.0, 8.5)

        for (i in 0 until 14) {
            val obsTime = now - ((13 - i) * dayMillis)
            // Energy
            observations.add(
                ObservationEntity(
                    metricId = 1,
                    projectId = projectId,
                    timestamp = obsTime,
                    numericValue = energyValues[i],
                    textNote = if (i == 2) "Late emails until 11:45 PM" else if (i == 11) "Morning sunlight + wind-down ritual active" else null,
                    tags = if (i > 10) "Experiment:WindDown" else "Baseline"
                )
            )
            // Sleep
            observations.add(
                ObservationEntity(
                    metricId = 2,
                    projectId = projectId,
                    timestamp = obsTime,
                    numericValue = sleepHours[i]
                )
            )
            // Exercise
            observations.add(
                ObservationEntity(
                    metricId = 3,
                    projectId = projectId,
                    timestamp = obsTime,
                    numericValue = if (i % 2 == 0) 1.0 else 0.0,
                    booleanValue = (i % 2 == 0)
                )
            )
            // Focus
            observations.add(
                ObservationEntity(
                    metricId = 4,
                    projectId = projectId,
                    timestamp = obsTime,
                    numericValue = focusScores[i]
                )
            )
        }
        observationDao.insertAll(observations)

        // 8. RCA / Fishbone Drivers (Pareto)
        val drivers = listOf(
            DriverEntity(id = 1, projectId = projectId, category = "Environment", description = "Phone screen & blue light in bed after 10:15 PM", isRootCause = true, paretoCount = 9),
            DriverEntity(id = 2, projectId = projectId, category = "Method", description = "Late workday emails extending past 9:30 PM", isRootCause = true, paretoCount = 7),
            DriverEntity(id = 3, projectId = projectId, category = "State", description = "Late heavy dinner after 8:30 PM delaying digestion", isRootCause = false, paretoCount = 4),
            DriverEntity(id = 4, projectId = projectId, category = "Energy", description = "Caffeine intake after 3:00 PM delaying sleep onset", isRootCause = false, paretoCount = 3),
            DriverEntity(id = 5, projectId = projectId, category = "Environment", description = "Room temperature too warm (> 21°C)", isRootCause = false, paretoCount = 2)
        )
        driverDao.insertAll(drivers)

        // 9. Active Experiment
        experimentDao.insert(
            ExperimentEntity(
                id = 1,
                projectId = projectId,
                title = "10:00 PM Screen Curfew & 15m Book Wind-down",
                hypothesis = "If phone is docked outside the bedroom at 10:00 PM and replaced with 15 min book reading, then sleep latency will drop and Morning Energy will reach ≥ 7.0 on 5/7 days.",
                intervention = "Dock phone on hallway charger at 10:00 PM sharp. Read paper book until lights out at 10:30 PM.",
                baselineValue = 5.8,
                targetValue = 7.0,
                startDate = now - (4 * dayMillis),
                durationDays = 7,
                primaryMetricId = 1,
                successCriterion = "Morning Energy ≥ 7.0 for at least 5 of the 7 trial days without daytime caffeine crutch.",
                guardrails = "Do not force sleep if wide awake; maintain wind-down reading calmly. Stop experiment if subjective evening anxiety increases.",
                decision = "PENDING",
                decisionNotes = "Day 4 of 7: Energy currently averaging 6.7 in trial period."
            )
        )

        // 10. FMEA Items
        val fmeaItems = listOf(
            FMEAItemEntity(
                id = 1,
                projectId = projectId,
                processStep = "10:00 PM Phone Docking",
                potentialFailureMode = "Brought phone into bedroom 'just to set morning alarm'",
                potentialEffect = "Inadvertent doomscrolling delaying sleep by 45+ minutes",
                severity = 8,
                potentialCause = "No standalone alarm clock in bedroom",
                occurrence = 6,
                currentControl = "Relying on willpower",
                detection = 4,
                rpn = 192, // 8 * 6 * 4
                recommendedAction = "Purchase dedicated non-smart alarm clock and place charger outside room."
            ),
            FMEAItemEntity(
                id = 2,
                projectId = projectId,
                processStep = "Evening Shutdown",
                potentialFailureMode = "Late urgent client message received at 9:45 PM",
                potentialEffect = "Sympathetic nervous system arousal delaying melatonin release",
                severity = 7,
                potentialCause = "Work notifications enabled on personal phone after 6:00 PM",
                occurrence = 5,
                currentControl = "Manual glance at lock screen",
                detection = 4,
                rpn = 140, // 7 * 5 * 4
                recommendedAction = "Configure Android Work Profile or automated Do Not Disturb from 9:00 PM."
            )
        )
        fmeaDao.insert(fmeaItems[0])
        fmeaDao.insert(fmeaItems[1])

        // 11. Control Plan
        controlPlanDao.insert(
            ControlPlanEntity(
                id = 1,
                projectId = projectId,
                parameterName = "Morning Energy Score",
                targetValue = 7.5,
                warningThreshold = 6.2,
                controlThreshold = 5.5,
                reviewFrequencyDays = 7,
                reactionPlan = "If rolling 3-day energy drops below 6.2 (Warning Limit), trigger 5-Whys review on evening routines. If drops below 5.5 (Control Limit), initiate immediate screen curfew audit."
            )
        )

        // 12. Evidence-Backed Insights
        val insights = listOf(
            InsightEntity(
                id = 1,
                projectId = projectId,
                classification = "FACT",
                title = "Sleep-Energy Correlation Strength",
                body = "Sleep duration and morning energy exhibit a strong positive correlation (r = 0.74, n=14).",
                evidence = "14 logged daily telemetry points in Sleep Consistency project."
            ),
            InsightEntity(
                id = 2,
                projectId = projectId,
                classification = "INFERENCE",
                title = "Evening Screen Cutoff Association",
                body = "Nights with phone usage past 10:15 PM precede 82% of morning grogginess events.",
                evidence = "Pareto driver analysis and time-series observation tags."
            ),
            InsightEntity(
                id = 3,
                projectId = projectId,
                classification = "HYPOTHESIS",
                title = "Fixed Morning Rise Time Stabilizer",
                body = "Locking wake-up time to 6:45 AM even on weekends may reduce Monday morning circadian lag.",
                evidence = "Circadian rhythm stabilization literature and preliminary variance distribution."
            ),
            InsightEntity(
                id = 4,
                projectId = projectId,
                classification = "RECOMMENDATION",
                title = "Complete 7-Day Wind-Down Sprint",
                body = "Continue 10:00 PM screen docking experiment for 3 remaining days before evaluating Keep/Modify decision.",
                evidence = "Trial currently at Day 4/7 with positive trajectory (Current Δ = +0.6)."
            )
        )
        insightDao.insertAll(insights)
    }
}
