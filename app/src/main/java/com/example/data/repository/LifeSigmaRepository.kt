package com.example.data.repository

import com.example.core.ai.*
import com.example.core.analytics.*
import com.example.core.dmaic.DMAICPhase
import com.example.core.dmaic.DMAICStateMachine
import com.example.core.dmaic.PhaseTransitionResult
import com.example.data.local.LifeSigmaDatabase
import com.example.data.local.entity.*
import com.example.data.local.sample.SampleDataSeeder
import kotlinx.coroutines.flow.*

class LifeSigmaRepository(
    private val database: LifeSigmaDatabase,
    private val aiClient: LifeSigmaAI = GeminiProvider(MockProvider())
) {
    // DAOs
    private val userDao = database.userDao()
    private val domainDao = database.domainDao()
    private val problemDao = database.problemDao()
    private val projectDao = database.projectDao()
    private val ctqDao = database.ctqDao()
    private val metricDao = database.metricDao()
    private val observationDao = database.observationDao()
    private val driverDao = database.driverDao()
    private val experimentDao = database.experimentDao()
    private val fmeaDao = database.fmeaDao()
    private val controlPlanDao = database.controlPlanDao()
    private val insightDao = database.insightDao()
    private val coachingDao = database.coachingDao()

    val coachingRepository: CoachingRepository = CoachingRepository(coachingDao)

    // Reactive Streams
    val userFlow: Flow<UserEntity?> = userDao.getUser()
    val domainsFlow: Flow<List<DomainEntity>> = domainDao.getAllDomains()
    val queuedProblemsFlow: Flow<List<ProblemEntity>> = problemDao.getQueuedProblems()
    val allProblemsFlow: Flow<List<ProblemEntity>> = problemDao.getAllProblems()
    val activeProjectsFlow: Flow<List<ProjectEntity>> = projectDao.getActiveProjects()
    val allProjectsFlow: Flow<List<ProjectEntity>> = projectDao.getAllProjects()
    val allMetricsFlow: Flow<List<MetricEntity>> = metricDao.getAllMetrics()
    val coreDailyMetricsFlow: Flow<List<MetricEntity>> = metricDao.getCoreDailyMetrics()
    val allObservationsFlow: Flow<List<ObservationEntity>> = observationDao.getAllObservations()
    val allInsightsFlow: Flow<List<InsightEntity>> = insightDao.getAllInsights()
    val latestInsightFlow: Flow<InsightEntity?> = insightDao.getLatestInsight()

    fun getAllProjects(): Flow<List<ProjectEntity>> = allProjectsFlow
    fun getAllObservations(): Flow<List<ObservationEntity>> = allObservationsFlow
    fun getAllInsights(): Flow<List<InsightEntity>> = allInsightsFlow

    // Project Details
    fun getProjectFlow(id: Long): Flow<ProjectEntity?> = projectDao.getProjectByIdFlow(id)
    suspend fun getProject(id: Long): ProjectEntity? = projectDao.getProjectById(id)
    fun getCTQForProject(projectId: Long): Flow<CTQEntity?> = ctqDao.getCTQForProjectFlow(projectId)
    suspend fun getCTQ(projectId: Long): CTQEntity? = ctqDao.getCTQForProject(projectId)
    fun getObservationsForProject(projectId: Long): Flow<List<ObservationEntity>> = observationDao.getObservationsForProject(projectId)
    fun getDriversForProject(projectId: Long): Flow<List<DriverEntity>> = driverDao.getDriversForProject(projectId)
    fun getExperimentsForProject(projectId: Long): Flow<List<ExperimentEntity>> = experimentDao.getExperimentsForProject(projectId)
    fun getActiveExperimentFlow(projectId: Long): Flow<ExperimentEntity?> = experimentDao.getActiveExperimentFlow(projectId)
    fun getFMEAForProject(projectId: Long): Flow<List<FMEAItemEntity>> = fmeaDao.getFMEAItemsForProject(projectId)
    fun getControlPlansForProject(projectId: Long): Flow<List<ControlPlanEntity>> = controlPlanDao.getControlPlansForProject(projectId)

    // DMAIC Transitions
    suspend fun transitionProjectPhase(projectId: Long, targetPhase: DMAICPhase): PhaseTransitionResult {
        val project = projectDao.getProjectById(projectId) ?: return PhaseTransitionResult.Blocked(
            DMAICPhase.DEFINE, targetPhase, listOf("Project not found.")
        )
        val hasCTQ = ctqDao.getCTQForProject(projectId) != null
        val obsCount = observationDao.getObservationCountForProject(projectId)
        val drivers = driverDao.getDriversForProjectList(projectId)
        val hasDrivers = drivers.isNotEmpty()
        val hasExperiment = experimentDao.getActiveExperiment(projectId) != null
        val hasControlPlan = controlPlanDao.getControlPlanForProject(projectId) != null

        val check = DMAICStateMachine.canTransition(
            currentPhase = project.phase,
            targetPhase = targetPhase,
            hasCTQ = hasCTQ,
            observationCount = obsCount,
            hasRootCauses = hasDrivers,
            hasExperiment = hasExperiment,
            hasControlPlan = hasControlPlan
        )

        if (check is PhaseTransitionResult.Success) {
            val now = System.currentTimeMillis()
            val updatedHistory = "${project.phaseHistory},${targetPhase.name}:$now"
            projectDao.updatePhase(projectId, targetPhase, updatedHistory, now)

            if (targetPhase == DMAICPhase.COMPLETED) {
                userDao.incrementCompletedProjects(1)
            }
        }
        return check
    }

    // Daily Sub-60s Check-in
    suspend fun logDailyCheckIn(
        energy: Double,
        sleepHours: Double,
        exerciseDone: Boolean,
        focusRating: Double,
        notes: String? = null
    ) {
        val now = System.currentTimeMillis()
        val activeProject = projectDao.getActiveProjects().firstOrNull()?.firstOrNull()
        val projectId = activeProject?.id

        observationDao.insert(
            ObservationEntity(
                metricId = 1,
                projectId = projectId,
                timestamp = now,
                numericValue = energy,
                textNote = notes,
                tags = "DailyCheckIn"
            )
        )
        observationDao.insert(
            ObservationEntity(
                metricId = 2,
                projectId = projectId,
                timestamp = now,
                numericValue = sleepHours,
                tags = "DailyCheckIn"
            )
        )
        observationDao.insert(
            ObservationEntity(
                metricId = 3,
                projectId = projectId,
                timestamp = now,
                numericValue = if (exerciseDone) 1.0 else 0.0,
                booleanValue = exerciseDone,
                tags = "DailyCheckIn"
            )
        )
        observationDao.insert(
            ObservationEntity(
                metricId = 4,
                projectId = projectId,
                timestamp = now,
                numericValue = focusRating,
                tags = "DailyCheckIn"
            )
        )

        userDao.incrementCheckIns(1)

        // Update active project CTQ current value if applicable
        if (projectId != null) {
            val ctq = ctqDao.getCTQForProject(projectId)
            if (ctq != null) {
                val obs = observationDao.getObservationsForMetricList(1)
                val newAvg = if (obs.isNotEmpty()) obs.map { it.numericValue }.average() else energy
                ctqDao.updateValues(ctq.id, ctq.baselineValue, newAvg)
            }
        }
    }

    // Problem Queue Operations
    suspend fun addProblem(title: String, description: String, domainId: Long, impact: Int, frequency: Int, urgency: Int): Long {
        val priority = (impact * frequency * urgency) / 10.0
        return problemDao.insert(
            ProblemEntity(
                title = title,
                description = description,
                domainId = domainId,
                impact = impact,
                frequency = frequency,
                urgency = urgency,
                priorityScore = priority,
                status = "QUEUED"
            )
        )
    }

    suspend fun promoteProblemToProject(problem: ProblemEntity, ctqTarget: Double, ctqUnit: String): Long {
        val now = System.currentTimeMillis()
        val projectId = projectDao.insert(
            ProjectEntity(
                title = problem.title,
                problemStatement = problem.description,
                domainId = problem.domainId,
                phase = DMAICPhase.DEFINE,
                status = "ACTIVE",
                targetOutcome = "Resolve ${problem.title} via Six Sigma continuous improvement.",
                createdTimestamp = now,
                lastUpdatedTimestamp = now,
                phaseHistory = "DEFINE:$now"
            )
        )

        ctqDao.insertOrUpdate(
            CTQEntity(
                projectId = projectId,
                name = "${problem.title} CTQ",
                requirement = "Improve execution and eliminate variance for ${problem.title}",
                operationalDefinition = "Daily measured performance against target standard.",
                targetValue = ctqTarget,
                unit = ctqUnit
            )
        )

        problemDao.update(problem.copy(status = "ACTIVE_IN_PROJECT"))
        return projectId
    }

    // Experiment Operations
    suspend fun createExperiment(experiment: ExperimentEntity): Long = experimentDao.insert(experiment)
    suspend fun updateExperiment(experiment: ExperimentEntity) = experimentDao.update(experiment)

    // FMEA Operations
    suspend fun addFMEAItem(item: FMEAItemEntity): Long = fmeaDao.insert(item)
    suspend fun deleteFMEAItem(id: Long) = fmeaDao.deleteById(id)

    // Driver Operations
    suspend fun addDriver(driver: DriverEntity): Long = driverDao.insert(driver)
    suspend fun deleteDriver(id: Long) = driverDao.deleteById(id)
    suspend fun incrementDriverCount(id: Long) = driverDao.incrementCount(id)

    // Control Plan Operations
    suspend fun setControlPlan(plan: ControlPlanEntity): Long = controlPlanDao.insert(plan)

    // CTQ Operations
    suspend fun saveCTQ(ctq: CTQEntity): Long = ctqDao.insertOrUpdate(ctq)

    // AI & Context Engine
    suspend fun askBlackBelt(userQuery: String, projectId: Long? = null): AIResponse {
        val project = if (projectId != null) {
            projectDao.getProjectById(projectId)
        } else {
            projectDao.getActiveProjects().firstOrNull()?.firstOrNull()
        }

        val ctq = project?.let { ctqDao.getCTQForProject(it.id) }
        val obsCount = project?.let { observationDao.getObservationCountForProject(it.id) } ?: 0
        val obsList = if (project != null) observationDao.getObservationsForProjectList(project.id) else emptyList()
        val numericVals = obsList.map { it.numericValue }
        val stats = StatisticsEngine.calculateDescriptiveStats(numericVals, ctq?.baselineValue)
        val activeExp = project?.let { experimentDao.getActiveExperiment(it.id) }
        val drivers = project?.let { driverDao.getDriversForProjectList(it.id) } ?: emptyList()
        val controlPlan = project?.let { controlPlanDao.getControlPlanForProject(it.id) }

        val context = ContextEngine.assembleProjectContext(
            projectId = project?.id ?: 0,
            title = project?.title ?: "Personal Continuous Improvement Console",
            domain = "Personal Systems",
            phase = project?.phase?.displayName ?: "GENERAL",
            ctqRequirement = ctq?.requirement ?: "Daily Consistency & Capability",
            ctqTarget = ctq?.targetValue ?: 7.5,
            baselineMean = ctq?.baselineValue ?: stats.mean,
            currentMean = ctq?.currentValue ?: stats.rollingAverage7Day ?: stats.mean,
            obsCount = obsCount,
            activeExpHypothesis = activeExp?.hypothesis,
            activeExpDecision = activeExp?.decision,
            recentAverages = mapOf("Daily Mean" to stats.mean),
            topRootCauses = drivers.map { it.description },
            controlLimits = controlPlan?.let { "Target: ${it.targetValue}, Warning: ${it.warningThreshold}, Control: ${it.controlThreshold}" }
        )

        val request = AIRequest(
            userPrompt = userQuery,
            projectContext = context,
            phase = project?.phase?.name ?: "GENERAL"
        )

        val response = aiClient.chat(request)

        // Save generated insights for history if present
        response.evidenceItems.forEach { item ->
            insightDao.insert(
                InsightEntity(
                    projectId = project?.id,
                    classification = item.classification.name,
                    title = "${item.classification.name}: Continuous Improvement Signal",
                    body = item.text,
                    evidence = item.sourceMetricOrContext ?: "Black Belt Analysis",
                    confidence = 0.88
                )
            )
        }

        return response
    }

    suspend fun generateDMAICGuidance(projectId: Long? = null, userQuery: String): AIResponse {
        return askBlackBelt(userQuery = userQuery, projectId = projectId)
    }

    suspend fun generateCTQRecommendation(domain: String, problemStatement: String, desiredOutcome: String): CTQRecommendation {
        val request = CTQRequest(domain = domain, problemStatement = problemStatement, desiredOutcome = desiredOutcome)
        return aiClient.generateCTQ(request)
    }

    suspend fun performRootCauseAnalysis(projectId: Long, problemStatement: String): RCAResult {
        val project = projectDao.getProjectById(projectId)
        val drivers = driverDao.getDriversForProjectList(projectId).map { it.description }
        val request = RCARequest(
            projectTitle = project?.title ?: "Current Project",
            problemStatement = problemStatement,
            observedSymptoms = drivers.ifEmpty { listOf("Process variance observed in daily logging.") }
        )
        return aiClient.rootCause(request)
    }

    suspend fun designExperimentForProject(projectId: Long, rootCauseToTarget: String): ExperimentDesign {
        val project = projectDao.getProjectById(projectId)
        val ctq = ctqDao.getCTQForProject(projectId)
        val obs = observationDao.getObservationsForProjectList(projectId).map { it.numericValue }
        val stats = StatisticsEngine.calculateDescriptiveStats(obs, ctq?.baselineValue)

        val request = ExperimentRequest(
            projectTitle = project?.title ?: "Current Project",
            rootCauseToTarget = rootCauseToTarget,
            primaryMetric = ctq?.requirement ?: "Daily Consistency Score",
            baselineValue = stats.mean
        )
        return aiClient.designExperiment(request)
    }

    suspend fun evaluateProjectExperiment(projectId: Long, experimentId: Long): ExperimentEvaluationExplanation {
        val project = projectDao.getProjectById(projectId)
        val exp = experimentDao.getExperimentsForProject(projectId).firstOrNull()?.firstOrNull { it.id == experimentId }
        val ctq = ctqDao.getCTQForProject(projectId)
        val obs = observationDao.getObservationsForProjectList(projectId).map { it.numericValue }
        val stats = StatisticsEngine.calculateDescriptiveStats(obs, ctq?.baselineValue)

        val request = ExperimentEvaluationRequest(
            projectTitle = project?.title ?: "Current Project",
            hypothesis = exp?.hypothesis ?: "Intervention improves target metric",
            intervention = exp?.intervention ?: "Standard intervention protocol",
            baselineMean = ctq?.baselineValue ?: stats.mean,
            experimentMean = stats.mean,
            sampleSize = obs.size,
            successCriterion = exp?.successCriterion ?: "Improvement observed",
            guardrailStatus = "Within normal parameters"
        )
        return aiClient.evaluateExperiment(request)
    }

    suspend fun generateWeeklyReview(): WeeklyReview {
        val projects = projectDao.getAllProjects().firstOrNull() ?: emptyList()
        val contexts = projects.map { p ->
            val ctq = ctqDao.getCTQForProject(p.id)
            val obsCount = observationDao.getObservationCountForProject(p.id)
            val obs = observationDao.getObservationsForProjectList(p.id).map { it.numericValue }
            val stats = StatisticsEngine.calculateDescriptiveStats(obs, ctq?.baselineValue)
            ContextEngine.assembleProjectContext(
                projectId = p.id,
                title = p.title,
                domain = "Personal",
                phase = p.phase.displayName,
                ctqRequirement = ctq?.requirement ?: "Consistency",
                ctqTarget = ctq?.targetValue ?: 8.0,
                baselineMean = ctq?.baselineValue ?: stats.mean,
                currentMean = stats.mean,
                obsCount = obsCount,
                activeExpHypothesis = null,
                activeExpDecision = null,
                recentAverages = mapOf("Daily Mean" to stats.mean),
                topRootCauses = emptyList(),
                controlLimits = null
            )
        }
        val totalObs = observationDao.getAllObservations().firstOrNull()?.size ?: 0
        val request = WeeklyReviewRequest(
            projects = contexts,
            completedCheckInsCount = totalObs,
            totalExpectedCheckIns = maxOf(totalObs, 7)
        )
        return aiClient.weeklyReview(request)
    }

    suspend fun recommendControlPlan(projectId: Long): ControlPlanRecommendation {
        val project = projectDao.getProjectById(projectId)
        val ctq = ctqDao.getCTQForProject(projectId)
        val request = ControlPlanRequest(
            projectTitle = project?.title ?: "Current Project",
            ctqName = ctq?.requirement ?: "Process Conformance",
            targetValue = ctq?.targetValue ?: 8.0,
            upperLimit = ctq?.upperSpecLimit,
            lowerLimit = ctq?.lowerSpecLimit
        )
        return aiClient.recommendControlPlan(request)
    }

    suspend fun recommendFMEA(projectId: Long, processStep: String, potentialFailure: String): FMEARecommendation {
        val project = projectDao.getProjectById(projectId)
        val request = FMEARequest(
            projectTitle = project?.title ?: "Current Project",
            processStep = processStep,
            potentialFailure = potentialFailure
        )
        return aiClient.recommendFMEA(request)
    }

    fun getAIProviderState(context: android.content.Context? = null): AIProviderState {
        return FirebaseConfigDetector.getProviderState(context)
    }

    suspend fun runCloudDiagnostic(context: android.content.Context? = null): CloudDiagnosticResult {
        return if (aiClient is GeminiProvider) {
            aiClient.verifyGeminiCloudConnection(context)
        } else {
            CloudDiagnosticResult(
                provider = "custom_provider",
                model = AIConfig.DEFAULT_MODEL_NAME,
                success = false,
                latencyMs = 0L,
                errorCategory = CloudErrorCategory.FIREBASE_UNCONFIGURED,
                errorMessage = "AI Client is not configured with GeminiProvider."
            )
        }
    }

    // Analytics Helper
    suspend fun getProjectAnalytics(projectId: Long): ProjectAnalyticsSummary {
        val project = projectDao.getProjectById(projectId)
        val ctq = ctqDao.getCTQForProject(projectId)
        val obs = observationDao.getObservationsForProjectList(projectId)
        val values = obs.map { it.numericValue }
        val stats = StatisticsEngine.calculateDescriptiveStats(values, ctq?.baselineValue)

        val drivers = driverDao.getDriversForProjectList(projectId)
        val driverMap = drivers.associate { it.description to it.paretoCount }
        val pareto = StatisticsEngine.calculatePareto(driverMap)

        // Sleep vs Energy correlation calculation if metrics exist
        val energyObs = observationDao.getObservationsForMetricList(1).map { it.numericValue }
        val sleepObs = observationDao.getObservationsForMetricList(2).map { it.numericValue }
        val correlation = StatisticsEngine.calculatePearsonCorrelation(
            sleepObs, energyObs, "Sleep Duration (hrs)", "Morning Energy (1-10)"
        )

        val timeSeries = obs.map { it.timestamp to it.numericValue }
        val imrResult = StatisticsEngine.calculateIMRChart(timeSeries)
        val capability = StatisticsEngine.calculateProcessCapability(
            imrResult = imrResult,
            usl = ctq?.upperSpecLimit,
            lsl = ctq?.lowerSpecLimit
        )

        return ProjectAnalyticsSummary(
            project = project,
            ctq = ctq,
            stats = stats,
            pareto = pareto,
            primaryCorrelation = correlation,
            imrResult = imrResult,
            capability = capability,
            spcFindings = imrResult.findings
        )
    }

    // Data Management
    suspend fun seedSampleData() {
        SampleDataSeeder.seedDatabase(database)
    }

    suspend fun wipeAllData() {
        database.clearAllTables()
    }
}

data class ProjectAnalyticsSummary(
    val project: ProjectEntity?,
    val ctq: CTQEntity?,
    val stats: DescriptiveStats,
    val pareto: List<ParetoItem>,
    val primaryCorrelation: CorrelationPair?,
    val imrResult: IMRChartResult,
    val capability: ProcessCapabilityResult,
    val spcFindings: List<SPCFinding>
)
