package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ai.EvidenceClassification
import com.example.core.dmaic.DMAICPhase
import com.example.ui.presentation.UiPresentation
import com.example.ui.theme.*

@Composable
fun DMAICPhaseBadge(
    phase: DMAICPhase,
    modifier: Modifier = Modifier,
    useTechnical: Boolean = false
) {
    val (bgColor, textColor) = when (phase) {
        DMAICPhase.DEFINE -> ColorDefine.copy(alpha = 0.15f) to ColorDefine
        DMAICPhase.MEASURE -> ColorMeasure.copy(alpha = 0.15f) to ColorMeasure
        DMAICPhase.ANALYZE -> ColorAnalyze.copy(alpha = 0.15f) to ColorAnalyze
        DMAICPhase.IMPROVE -> ColorImprove.copy(alpha = 0.15f) to ColorImprove
        DMAICPhase.CONTROL -> ColorControl.copy(alpha = 0.15f) to ColorControl
        DMAICPhase.COMPLETED -> ColorCompleted.copy(alpha = 0.15f) to ColorCompleted
    }

    val label = if (useTechnical) {
        phase.displayName.uppercase()
    } else {
        UiPresentation.JourneySteps.titleFor(phase)
    }

    Box(
        modifier = modifier
            .background(bgColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
fun EvidenceTagPill(
    classification: EvidenceClassification,
    modifier: Modifier = Modifier,
    useTechnical: Boolean = false
) {
    val (bgColor, textColor) = when (classification) {
        EvidenceClassification.FACT -> ColorFact.copy(alpha = 0.15f) to ColorFact
        EvidenceClassification.INFERENCE -> ColorInference.copy(alpha = 0.15f) to ColorInference
        EvidenceClassification.HYPOTHESIS -> ColorHypothesis.copy(alpha = 0.15f) to ColorHypothesis
        EvidenceClassification.RECOMMENDATION -> ColorRecommendation.copy(alpha = 0.15f) to ColorRecommendation
    }

    val text = if (useTechnical) {
        classification.label
    } else {
        UiPresentation.Evidence.labelFor(classification)
    }

    Box(
        modifier = modifier
            .background(bgColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
fun MetricProgressGauge(
    label: String,
    baseline: Double,
    current: Double,
    target: Double,
    unit: String,
    modifier: Modifier = Modifier
) {
    val totalSpan = (target - baseline).let { if (it == 0.0) 1.0 else it }
    val progress = ((current - baseline) / totalSpan).coerceIn(0.0, 1.0).toFloat()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${String.format("%.1f", current)} $unit",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Progress bar with baseline, current, target markers
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceVariant,
                    RoundedCornerShape(5.dp)
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction = progress)
                    .background(
                        MaterialTheme.colorScheme.primary,
                        RoundedCornerShape(5.dp)
                    )
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${UiPresentation.Labels.WHERE_YOU_STARTED}: ${String.format("%.1f", baseline)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val delta = current - baseline
            Text(
                text = "Δ ${if (delta >= 0) "+" else ""}${String.format("%.1f", delta)}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = if (delta >= 0) ColorControl else ColorHypothesis
            )
            Text(
                text = "${UiPresentation.Labels.TARGET_GOAL}: ${String.format("%.1f", target)}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
