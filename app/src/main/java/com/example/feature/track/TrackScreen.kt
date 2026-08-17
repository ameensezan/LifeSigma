package com.example.feature.track

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.ObservationEntity
import com.example.ui.presentation.UiPresentation
import com.example.ui.theme.ColorControl
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackScreen(
    viewModel: TrackViewModel,
    onOpenBlackBelt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var energy by remember { mutableFloatStateOf(7.0f) }
    var sleepHours by remember { mutableFloatStateOf(7.5f) }
    var exerciseDone by remember { mutableStateOf(true) }
    var focusRating by remember { mutableFloatStateOf(8.0f) }
    var nutritionStatus by remember { mutableStateOf("Clean / Whole") }
    var quickNotes by remember { mutableStateOf("") }

    val dateFormat = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = UiPresentation.Navigation.PROGRESS,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Quick, light daily progress check-in",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
            // Success Feedback Banner
            item {
                AnimatedVisibility(visible = state.isLoggingSuccess) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ColorControl.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = ColorControl
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Daily check-in saved! Progress updated.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ColorControl
                                )
                            }
                            IconButton(onClick = { viewModel.resetSuccess() }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss",
                                    tint = ColorControl,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Sub-60s Check-in Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "DAILY PROGRESS CHECK-IN",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 1.sp
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "< 60s to Log",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        // 1. Morning Energy 1-10
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Morning Energy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("${String.format("%.1f", energy)} / 10", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = energy,
                                onValueChange = { energy = it },
                                valueRange = 1f..10f,
                                steps = 17,
                                modifier = Modifier.testTag("track_energy_slider")
                            )
                        }

                        // 2. Sleep Hours
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Sleep Duration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("${String.format("%.1f", sleepHours)} Hours", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = sleepHours,
                                onValueChange = { sleepHours = it },
                                valueRange = 4f..12f,
                                steps = 15,
                                modifier = Modifier.testTag("track_sleep_slider")
                            )
                        }

                        // 3. Deep Focus Rating 1-10
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Focus & Clarity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("${String.format("%.1f", focusRating)} / 10", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = focusRating,
                                onValueChange = { focusRating = it },
                                valueRange = 1f..10f,
                                steps = 17,
                                modifier = Modifier.testTag("track_focus_slider")
                            )
                        }

                        // 4. Exercise Yes/No Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Physical Movement / Exercise", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("30+ min active movement", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = exerciseDone,
                                onCheckedChange = { exerciseDone = it },
                                modifier = Modifier.testTag("track_exercise_switch")
                            )
                        }

                        // 5. Nutrition Status Chips
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Nutrition Quality", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("Clean / Whole", "Moderate", "Late / Heavy").forEach { status ->
                                    FilterChip(
                                        selected = nutritionStatus == status,
                                        onClick = { nutritionStatus = status },
                                        label = { Text(status, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        // 6. Context Notes / Observations
                        OutlinedTextField(
                            value = quickNotes,
                            onValueChange = { quickNotes = it },
                            label = { Text("Quick Note (e.g., wind-down bedtime, interruptions)") },
                            placeholder = { Text("Optional observations or context") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Submit Button
                        Button(
                            onClick = {
                                val fullNotes = if (quickNotes.isNotBlank()) "[$nutritionStatus] $quickNotes" else "[$nutritionStatus]"
                                viewModel.submitDailyCheckIn(
                                    energy.toDouble(),
                                    sleepHours.toDouble(),
                                    exerciseDone,
                                    focusRating.toDouble(),
                                    fullNotes
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("track_submit_button")
                        ) {
                            Icon(imageVector = Icons.Default.Done, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Today's Check-In", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Recent Observations History Stream
            item {
                Text(
                    text = "Recent Check-In History (${state.observations.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (state.observations.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EditCalendar,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "No check-ins logged yet",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Use the sliders above to record your first daily check-in. It takes less than 60 seconds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(state.observations.take(10)) { obs ->
                    ObservationStreamCard(obs = obs, dateFormat = dateFormat)
                }
            }
        }
    }
}

@Composable
fun ObservationStreamCard(
    obs: ObservationEntity,
    dateFormat: SimpleDateFormat
) {
    val metricName = when (obs.metricId) {
        1L -> "Morning Energy"
        2L -> "Sleep Duration"
        3L -> "Exercise Completed"
        4L -> "Focus & Clarity"
        else -> "Custom Metric #${obs.metricId}"
    }

    val displayVal = when (obs.metricId) {
        2L -> "${obs.numericValue} hrs"
        3L -> if (obs.numericValue > 0.5) "Completed (Yes)" else "Skipped (No)"
        else -> "${obs.numericValue} / 10"
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = metricName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text = dateFormat.format(Date(obs.timestamp)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!obs.textNote.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = obs.textNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Text(
                text = displayVal,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
