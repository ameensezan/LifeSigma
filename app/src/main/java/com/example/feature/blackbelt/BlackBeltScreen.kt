package com.example.feature.blackbelt

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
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
import com.example.core.ai.AIConfig
import com.example.core.ai.AIProviderState
import com.example.core.ai.CloudDiagnosticResult
import com.example.core.ai.EvidenceItem
import com.example.ui.components.EvidenceTagPill
import com.example.ui.presentation.UiPresentation
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlackBeltScreen(
    viewModel: BlackBeltViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var inputText by remember { mutableStateOf("") }

    val quickPrompts = listOf(
        "Why is my bedtime drifting later this week?",
        "How steady is my morning energy routine lately?",
        "Help me design a simple 7-day habit test",
        "What obstacles could get in the way of my focus?"
    )

    if (state.showDiagnosticsDialog) {
        AIDiagnosticsDialog(
            state = state,
            onDismiss = { viewModel.toggleDiagnosticsDialog(false) },
            onRunDiagnostic = { viewModel.runCloudDiagnostics() }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = PrimaryPurpleContainer,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("✨", fontSize = 18.sp)
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = UiPresentation.Coach.NAME,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = UiPresentation.Coach.SUBTITLE,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.toggleDiagnosticsDialog(true) },
                        modifier = Modifier.testTag("ai_diagnostics_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Dns,
                            contentDescription = "Cloud Diagnostics",
                            tint = if (state.providerState == AIProviderState.CLOUD_READY) PrimaryPurple else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    // Quick Prompts
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(quickPrompts) { prompt ->
                            SuggestionChip(
                                onClick = {
                                    viewModel.sendMessage(prompt)
                                },
                                label = {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                shape = RoundedCornerShape(16.dp)
                            )
                        }
                    }

                    // Input Field & Send
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Ask ${UiPresentation.Coach.NAME} for advice or insights...") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("black_belt_input"),
                            shape = RoundedCornerShape(24.dp),
                            maxLines = 3
                        )

                        IconButton(
                            onClick = {
                                if (inputText.isNotBlank()) {
                                    viewModel.sendMessage(inputText)
                                    inputText = ""
                                }
                            },
                            enabled = inputText.isNotBlank() && !state.isLoading,
                            modifier = Modifier
                                .background(
                                    if (inputText.isNotBlank()) PrimaryPurple else MaterialTheme.colorScheme.surfaceVariant,
                                    CircleShape
                                )
                                .testTag("black_belt_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                tint = if (inputText.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            // Engine Provider Header Pill
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (state.providerState == AIProviderState.CLOUD_READY) PrimaryPurpleContainer else MinimalSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (state.providerState == AIProviderState.CLOUD_READY) Icons.Default.CloudQueue else Icons.Default.Memory,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (state.providerState == AIProviderState.CLOUD_READY) PrimaryPurple else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (state.providerState == AIProviderState.CLOUD_READY) "Connected: ${state.modelName}" else "Mode: On-Device Private Assistant",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (state.providerState == AIProviderState.CLOUD_READY) PrimaryPurple else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        TextButton(
                            onClick = { viewModel.toggleDiagnosticsDialog(true) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("Diagnostics", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            items(state.messages) { msg ->
                if (msg.sender == "USER") {
                    UserChatBubble(text = msg.text)
                } else {
                    BlackBeltResponseCard(
                        msg = msg,
                        onAcceptIntervention = { rec -> viewModel.acceptIntervention(msg.id, rec) },
                        onModifyIntervention = { rec -> viewModel.modifyIntervention(msg.id, rec) },
                        onDeclineIntervention = { rec -> viewModel.declineIntervention(msg.id, rec) }
                    )
                }
            }

            if (state.isLoading) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = PrimaryPurple
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${UiPresentation.Coach.NAME} is reviewing your notes & trends...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UserChatBubble(text: String) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterEnd
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
            color = PrimaryPurple,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Text(
                text = text,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
fun BlackBeltResponseCard(
    msg: ChatMessage,
    onAcceptIntervention: (com.example.core.coaching.InterventionRecommendation) -> Unit = {},
    onModifyIntervention: (com.example.core.coaching.InterventionRecommendation) -> Unit = {},
    onDeclineIntervention: (com.example.core.coaching.InterventionRecommendation) -> Unit = {}
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "✨ ${UiPresentation.Coach.NAME.uppercase()} (COACH)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryPurple,
                        letterSpacing = 0.8.sp
                    )
                }

                msg.aiResponse?.let { resp ->
                    val (badgeText, badgeBg, badgeTextColor) = when {
                        resp.provider == "safety_guardian" -> Triple(
                            "SAFETY BLOCKED",
                            MaterialTheme.colorScheme.errorContainer,
                            MaterialTheme.colorScheme.error
                        )
                        resp.fallbackUsed -> Triple(
                            "MOCK FALLBACK (${resp.fallbackReason ?: "OFFLINE"})",
                            MinimalSurfaceVariant,
                            MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        else -> Triple(
                            "LIVE GEMINI (${resp.model})",
                            PrimaryPurpleContainer,
                            PrimaryPurple
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeBg
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeTextColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Text(
                text = msg.text,
                style = MaterialTheme.typography.bodyMedium
            )

            // Structured Coaching Intervention Card (if offered)
            msg.candidateIntervention?.let { recommendation ->
                CoachingInterventionCard(
                    recommendation = recommendation,
                    decisionStatus = msg.interventionDecisionStatus ?: "OFFERED",
                    onAccept = { onAcceptIntervention(recommendation) },
                    onModify = { modified -> onModifyIntervention(modified) },
                    onDecline = { onDeclineIntervention(recommendation) }
                )
            }

            // Evidence items breakdown if available
            val items = msg.aiResponse?.evidenceItems
            if (!items.isNullOrEmpty()) {
                HorizontalDivider(color = MinimalBorderSubtle, modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "SUPPORTING DETAILS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.8.sp
                )

                items.forEach { item ->
                    EvidenceItemCard(item = item)
                }
            }
        }
    }
}


@Composable
fun EvidenceItemCard(item: EvidenceItem) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MinimalSurfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                EvidenceTagPill(classification = item.classification)
            }
            Text(
                text = item.text,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
            item.sourceMetricOrContext?.let { src ->
                Text(
                    text = "Based on: $src",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AIDiagnosticsDialog(
    state: BlackBeltUiState,
    onDismiss: () -> Unit,
    onRunDiagnostic: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Default.Dns, contentDescription = null, tint = PrimaryPurple)
                Spacer(modifier = Modifier.width(8.dp))
                Text("AI & Cloud Diagnostics", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DiagnosticRow(
                    label = "Firebase",
                    value = if (state.providerState == AIProviderState.CLOUD_READY) "Initialized" else "Not Initialized",
                    isSuccess = state.providerState == AIProviderState.CLOUD_READY
                )
                DiagnosticRow(
                    label = "Google Services",
                    value = if (state.providerState != AIProviderState.UNCONFIGURED) "Present" else "Missing",
                    isSuccess = state.providerState != AIProviderState.UNCONFIGURED
                )
                DiagnosticRow(
                    label = "App Check",
                    value = if (state.providerState == AIProviderState.CLOUD_READY) "Debug / Play Integrity" else "Not Initialized",
                    isSuccess = state.providerState == AIProviderState.CLOUD_READY
                )
                DiagnosticRow(
                    label = "Firebase AI Logic",
                    value = if (state.providerState == AIProviderState.CLOUD_READY) "Ready" else "Unconfigured / Fallback",
                    isSuccess = state.providerState == AIProviderState.CLOUD_READY
                )
                DiagnosticRow(
                    label = "Model",
                    value = state.modelName,
                    isSuccess = true
                )
                DiagnosticRow(
                    label = "Provider",
                    value = if (state.providerState == AIProviderState.CLOUD_READY) "Firebase Gemini" else "Mock Fallback",
                    isSuccess = true
                )

                state.diagnosticResult?.let { diag ->
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    DiagnosticRow(
                        label = "Last Cloud Test",
                        value = if (diag.success) "PASS" else "FAIL (${diag.errorCategory.name})",
                        isSuccess = diag.success
                    )
                    DiagnosticRow(
                        label = "Latency",
                        value = "${diag.latencyMs} ms",
                        isSuccess = diag.success
                    )
                    diag.errorMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                } ?: run {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    DiagnosticRow(
                        label = "Last Cloud Test",
                        value = "NOT RUN",
                        isSuccess = false
                    )
                }

                if (state.providerState == AIProviderState.UNCONFIGURED) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MinimalSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Text(
                            text = "Firebase is not configured: google-services.json is missing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onRunDiagnostic,
                enabled = !state.isDiagnosing,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple)
            ) {
                if (state.isDiagnosing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Testing Cloud...")
                } else {
                    Text("Run Cloud Test")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun DiagnosticRow(label: String, value: String, isSuccess: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = if (isSuccess) PrimaryPurple else MaterialTheme.colorScheme.onSurface
        )
    }
}
