package com.example.feature.improve

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.dmaic.DMAICPhase
import com.example.core.dmaic.PhaseTransitionResult
import com.example.data.local.entity.*
import com.example.ui.components.DMAICPhaseBadge
import com.example.ui.components.MetricProgressGauge
import com.example.ui.presentation.UiPresentation
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailView(
    project: ProjectEntity,
    viewModel: ImproveViewModel,
    onBack: () -> Unit,
    onOpenBlackBelt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ctq by viewModel.getProjectCTQ(project.id).collectAsStateWithLifecycle(initialValue = null)
    val drivers by viewModel.getProjectDrivers(project.id).collectAsStateWithLifecycle(initialValue = emptyList())
    val experiments by viewModel.getProjectExperiments(project.id).collectAsStateWithLifecycle(initialValue = emptyList())
    val fmeaItems by viewModel.getProjectFMEA(project.id).collectAsStateWithLifecycle(initialValue = emptyList())
    val controlPlans by viewModel.getProjectControlPlans(project.id).collectAsStateWithLifecycle(initialValue = emptyList())

    var activeTab by remember { mutableStateOf(project.phase) }
    var transitionFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    var showAddDriverDialog by remember { mutableStateOf(false) }
    var showAddExperimentDialog by remember { mutableStateOf(false) }
    var showAddFMEADialog by remember { mutableStateOf(false) }
    var showControlPlanDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = project.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "Step: ${UiPresentation.JourneySteps.titleFor(project.phase)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenBlackBelt) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = UiPresentation.Messages.ASK_AASHAN,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // Phase Stepper & Transition Control
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "JOURNEY PROGRESSION",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 1.sp
                            )
                            DMAICPhaseBadge(phase = project.phase)
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Phase Selector Tabs
                        ScrollableTabRow(
                            selectedTabIndex = activeTab.order - 1,
                            edgePadding = 0.dp,
                            containerColor = Color.Transparent,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            DMAICPhase.values().take(5).forEach { phase ->
                                Tab(
                                    selected = activeTab == phase,
                                    onClick = { activeTab = phase },
                                    text = {
                                        Text(
                                            UiPresentation.JourneySteps.shortTitleFor(phase),
                                            fontWeight = if (activeTab == phase) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        val nextPhase = project.phase.nextPhase()
                        if (nextPhase != null) {
                            Button(
                                onClick = {
                                    viewModel.advancePhase(project.id, nextPhase) { result ->
                                        when (result) {
                                            is PhaseTransitionResult.Success -> {
                                                transitionFeedback = true to result.message
                                                activeTab = result.newPhase
                                            }
                                            is PhaseTransitionResult.Blocked -> {
                                                transitionFeedback = false to result.reasons.joinToString("\n• ")
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(imageVector = Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ready for Next Step: ${UiPresentation.JourneySteps.titleFor(nextPhase)}")
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ColorControl.copy(alpha = 0.15f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = ColorControl)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Goal achieved! Routine successfully maintained.", style = MaterialTheme.typography.bodyMedium, color = ColorControl)
                                }
                            }
                        }

                        // Feedback message
                        val feedback = transitionFeedback
                        if (feedback != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (feedback.first) ColorControl.copy(alpha = 0.15f) else ColorHypothesis.copy(alpha = 0.15f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = feedback.second,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (feedback.first) ColorControl else ColorHypothesis,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Phase Specific Content
            when (activeTab) {
                DMAICPhase.DEFINE -> {
                    item {
                        DefinePhaseCard(project = project, ctq = ctq)
                    }
                }
                DMAICPhase.MEASURE -> {
                    item {
                        MeasurePhaseCard(ctq = ctq)
                    }
                }
                DMAICPhase.ANALYZE -> {
                    item {
                        AnalyzePhaseCard(
                            drivers = drivers,
                            onAddDriver = { showAddDriverDialog = true },
                            onIncrement = { viewModel.incrementDriver(it) }
                        )
                    }
                }
                DMAICPhase.IMPROVE -> {
                    item {
                        ImprovePhaseCard(
                            experiments = experiments,
                            fmeaItems = fmeaItems,
                            onAddExperiment = { showAddExperimentDialog = true },
                            onAddFMEA = { showAddFMEADialog = true },
                            onUpdateDecision = { exp, dec, notes ->
                                viewModel.updateExperimentDecision(exp, dec, notes)
                            }
                        )
                    }
                }
                DMAICPhase.CONTROL, DMAICPhase.COMPLETED -> {
                    item {
                        ControlPhaseCard(
                            controlPlans = controlPlans,
                            onAddControlPlan = { showControlPlanDialog = true }
                        )
                    }
                }
            }
        }
    }

    // Dialogs
    if (showAddDriverDialog) {
        AddDriverDialog(
            onDismiss = { showAddDriverDialog = false },
            onConfirm = { category, description, isRootCause ->
                viewModel.addDriver(project.id, category, description, isRootCause)
                showAddDriverDialog = false
            }
        )
    }

    if (showAddExperimentDialog) {
        AddExperimentDialog(
            projectId = project.id,
            ctqBaseline = ctq?.baselineValue ?: 5.8,
            onDismiss = { showAddExperimentDialog = false },
            onConfirm = { experiment ->
                viewModel.addExperiment(experiment)
                showAddExperimentDialog = false
            }
        )
    }

    if (showAddFMEADialog) {
        AddFMEADialog(
            projectId = project.id,
            onDismiss = { showAddFMEADialog = false },
            onConfirm = { item ->
                viewModel.addFMEAItem(item)
                showAddFMEADialog = false
            }
        )
    }

    if (showControlPlanDialog) {
        AddControlPlanDialog(
            projectId = project.id,
            onDismiss = { showControlPlanDialog = false },
            onConfirm = { plan ->
                viewModel.saveControlPlan(plan)
                showControlPlanDialog = false
            }
        )
    }
}

@Composable
fun DefinePhaseCard(project: ProjectEntity, ctq: CTQEntity?) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("STEP 1: Set Your Goal & Target", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ColorDefine)
            Text("What's Happening:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text(project.problemStatement, style = MaterialTheme.typography.bodyMedium)

            Text("What We Want to Achieve:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text(project.targetOutcome.ifEmpty { "Achieve steady and sustainable improvement." }, style = MaterialTheme.typography.bodyMedium)

            if (ctq != null) {
                HorizontalDivider()
                Text("Key Goal Details:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text("Focus Area: ${ctq.requirement}", style = MaterialTheme.typography.bodySmall)
                Text("How It's Measured: ${ctq.operationalDefinition}", style = MaterialTheme.typography.bodySmall)
                Text("${UiPresentation.Labels.TARGET_GOAL}: ${ctq.targetValue} ${ctq.unit}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun MeasurePhaseCard(ctq: CTQEntity?) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("STEP 2: Understand Your Starting Point", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ColorMeasure)
            Text("Tracking Method:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text("Daily quick check-ins track your starting point, stability, and progress over time.", style = MaterialTheme.typography.bodyMedium)

            MetricProgressGauge(
                label = ctq?.name ?: "Key Metric",
                baseline = ctq?.baselineValue ?: 5.8,
                current = ctq?.currentValue ?: 6.4,
                target = ctq?.targetValue ?: 7.5,
                unit = ctq?.unit ?: "pts"
            )
        }
    }
}

@Composable
fun AnalyzePhaseCard(
    drivers: List<DriverEntity>,
    onAddDriver: () -> Unit,
    onIncrement: (Long) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("STEP 3: Find Patterns & Possible Reasons", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ColorAnalyze)
                IconButton(onClick = onAddDriver) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Add Factor")
                }
            }

            Text("Keep track of factors causing friction. Tap the counter whenever a pattern repeats.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            drivers.forEach { driver ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = ColorAnalyze.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = driver.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ColorAnalyze,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (driver.isRootCause) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("KEY REASON", style = MaterialTheme.typography.labelSmall, color = ColorHypothesis, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = driver.description, style = MaterialTheme.typography.bodyMedium)
                        }

                        FilledTonalButton(
                            onClick = { onIncrement(driver.id) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Count: ${driver.paretoCount}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImprovePhaseCard(
    experiments: List<ExperimentEntity>,
    fmeaItems: List<FMEAItemEntity>,
    onAddExperiment: () -> Unit,
    onAddFMEA: () -> Unit,
    onUpdateDecision: (ExperimentEntity, String, String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Experiments Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("STEP 4: Try Something New", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ColorImprove)
                    IconButton(onClick = onAddExperiment) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add Experiment")
                    }
                }

                experiments.forEach { exp ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(exp.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = when (exp.decision) {
                                        "KEEP" -> ColorControl.copy(alpha = 0.15f)
                                        "ABANDON" -> ColorHypothesis.copy(alpha = 0.15f)
                                        else -> ColorImprove.copy(alpha = 0.15f)
                                    }
                                ) {
                                    Text(
                                        text = when (exp.decision) {
                                            "KEEP" -> "KEPT AS HABIT"
                                            "ABANDON" -> "RETIRED"
                                            "MODIFY" -> "ADJUSTING"
                                            else -> "IN PROGRESS"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text("What might work: ${exp.hypothesis}", style = MaterialTheme.typography.bodySmall)
                            Text("What you're trying: ${exp.intervention}", style = MaterialTheme.typography.bodySmall)
                            Text("How you know it worked: ${exp.successCriterion}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            if (exp.guardrails.isNotBlank()) {
                                Text("Boundaries: ${exp.guardrails}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            if (exp.decision == "PENDING") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(onClick = { onUpdateDecision(exp, "KEEP", "Standardized into daily habit.") }) {
                                        Text("Keep Habit", style = MaterialTheme.typography.labelSmall)
                                    }
                                    FilledTonalButton(onClick = { onUpdateDecision(exp, "MODIFY", "Adjusting parameters.") }) {
                                        Text("Adjust", style = MaterialTheme.typography.labelSmall)
                                    }
                                    FilledTonalButton(onClick = { onUpdateDecision(exp, "ABANDON", "Did not achieve desired outcome.") }) {
                                        Text("Try Other", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // What could get in the way Card (FMEA)
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(UiPresentation.Labels.FMEA_PLAN, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ColorImprove)
                    IconButton(onClick = onAddFMEA) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add Obstacle")
                    }
                }

                Text("Spot potential roadblocks in advance and plan how to handle them smoothly.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                fmeaItems.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(item.processStep, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = if (item.rpn > 150) ColorHypothesis.copy(alpha = 0.15f) else MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = if (item.rpn > 150) "HIGH ATTENTION" else "MODERATE",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text("Potential Obstacle: ${item.potentialFailureMode}", style = MaterialTheme.typography.bodySmall)
                            Text("Action Plan: ${item.recommendedAction}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ControlPhaseCard(
    controlPlans: List<ControlPlanEntity>,
    onAddControlPlan: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("STEP 5: Keep Your Progress (Keep-Going Plan)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ColorControl)
                IconButton(onClick = onAddControlPlan) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Add Keep-Going Plan")
                }
            }

            if (controlPlans.isEmpty()) {
                Text("No keep-going plan established yet. Set a simple routine and recovery steps to protect your gains.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                controlPlans.forEach { plan ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(plan.parameterName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Target Standard: ${plan.targetValue}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text("Warning: ${plan.warningThreshold}", style = MaterialTheme.typography.labelSmall, color = ColorImprove)
                            }
                            Text("Review Cadence: Every ${plan.reviewFrequencyDays} days", style = MaterialTheme.typography.bodySmall)
                            Text("Reset Plan: ${plan.reactionPlan}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddDriverDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, Boolean) -> Unit
) {
    var category by remember { mutableStateOf("Habits") }
    var description by remember { mutableStateOf("") }
    var isRootCause by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.padding(8.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Add Contributing Factor", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category (Habits, Environment, Tools, Energy)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description of Friction or Cause") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isRootCause, onCheckedChange = { isRootCause = it })
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Designate as Primary Factor", style = MaterialTheme.typography.bodyMedium)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { if (description.isNotBlank()) onConfirm(category, description, isRootCause) },
                        enabled = description.isNotBlank()
                    ) { Text("Save Factor") }
                }
            }
        }
    }
}

@Composable
fun AddExperimentDialog(
    projectId: Long,
    ctqBaseline: Double,
    onDismiss: () -> Unit,
    onConfirm: (ExperimentEntity) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var hypothesis by remember { mutableStateOf("") }
    var intervention by remember { mutableStateOf("") }
    var successCriterion by remember { mutableStateOf("") }
    var guardrails by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.padding(8.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Try Something New (New Action)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Action / Experiment Title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = hypothesis, onValueChange = { hypothesis = it }, label = { Text("Why this might help (If I do X, then Y)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = intervention, onValueChange = { intervention = it }, label = { Text("Specific Action to Take") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = successCriterion, onValueChange = { successCriterion = it }, label = { Text("How you know it worked") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = guardrails, onValueChange = { guardrails = it }, label = { Text("Boundaries (Optional)") }, modifier = Modifier.fillMaxWidth())

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (title.isNotBlank() && hypothesis.isNotBlank()) {
                                onConfirm(
                                    ExperimentEntity(
                                        projectId = projectId,
                                        title = title,
                                        hypothesis = hypothesis,
                                        intervention = intervention,
                                        baselineValue = ctqBaseline,
                                        targetValue = ctqBaseline + 1.0,
                                        successCriterion = successCriterion,
                                        guardrails = guardrails
                                    )
                                )
                            }
                        },
                        enabled = title.isNotBlank() && hypothesis.isNotBlank()
                    ) { Text("Start Action") }
                }
            }
        }
    }
}

@Composable
fun AddFMEADialog(
    projectId: Long,
    onDismiss: () -> Unit,
    onConfirm: (FMEAItemEntity) -> Unit
) {
    var processStep by remember { mutableStateOf("") }
    var failureMode by remember { mutableStateOf("") }
    var potentialEffect by remember { mutableStateOf("") }
    var potentialCause by remember { mutableStateOf("") }
    var currentControl by remember { mutableStateOf("") }
    var recommendedAction by remember { mutableStateOf("") }
    var severity by remember { mutableFloatStateOf(7f) }
    var occurrence by remember { mutableFloatStateOf(5f) }
    var detection by remember { mutableFloatStateOf(4f) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.padding(8.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Plan for Roadblocks", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = processStep, onValueChange = { processStep = it }, label = { Text("Routine / Habit Step") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = failureMode, onValueChange = { failureMode = it }, label = { Text("What could get in the way?") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = potentialCause, onValueChange = { potentialCause = it }, label = { Text("Why might this happen?") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = recommendedAction, onValueChange = { recommendedAction = it }, label = { Text("Plan to prevent or handle it") }, modifier = Modifier.fillMaxWidth())

                val calculatedRPN = severity.toInt() * occurrence.toInt() * detection.toInt()

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (processStep.isNotBlank() && failureMode.isNotBlank()) {
                                onConfirm(
                                    FMEAItemEntity(
                                        projectId = projectId,
                                        processStep = processStep,
                                        potentialFailureMode = failureMode,
                                        potentialEffect = potentialEffect,
                                        severity = severity.toInt(),
                                        potentialCause = potentialCause,
                                        occurrence = occurrence.toInt(),
                                        currentControl = currentControl,
                                        detection = detection.toInt(),
                                        rpn = calculatedRPN,
                                        recommendedAction = recommendedAction
                                    )
                                )
                            }
                        },
                        enabled = processStep.isNotBlank() && failureMode.isNotBlank()
                    ) { Text("Save Plan") }
                }
            }
        }
    }
}

@Composable
fun AddControlPlanDialog(
    projectId: Long,
    onDismiss: () -> Unit,
    onConfirm: (ControlPlanEntity) -> Unit
) {
    var parameterName by remember { mutableStateOf("Daily Consistency") }
    var targetValue by remember { mutableStateOf("7.5") }
    var warningThreshold by remember { mutableStateOf("6.2") }
    var controlThreshold by remember { mutableStateOf("5.5") }
    var reactionPlan by remember { mutableStateOf("If score drops below warning level, do a quick 5-minute review of recent routine changes.") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.padding(8.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Create Keep-Going Plan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = parameterName, onValueChange = { parameterName = it }, label = { Text("Habit / Routine Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = targetValue, onValueChange = { targetValue = it }, label = { Text("Target Goal") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = warningThreshold, onValueChange = { warningThreshold = it }, label = { Text("Warning Threshold") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = reactionPlan, onValueChange = { reactionPlan = it }, label = { Text("Reset Routine (When things slip)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirm(
                                ControlPlanEntity(
                                    projectId = projectId,
                                    parameterName = parameterName,
                                    targetValue = targetValue.toDoubleOrNull() ?: 7.5,
                                    warningThreshold = warningThreshold.toDoubleOrNull() ?: 6.2,
                                    controlThreshold = controlThreshold.toDoubleOrNull() ?: 5.5,
                                    reactionPlan = reactionPlan
                                )
                            )
                        }
                    ) { Text("Activate Plan") }
                }
            }
        }
    }
}
