package com.example.core.analytics

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Descriptive statistics summary for a numeric data series.
 */
data class DescriptiveStats(
    val count: Int,
    val mean: Double,
    val median: Double,
    val min: Double,
    val max: Double,
    val standardDeviation: Double,
    val rollingAverage7Day: Double?,
    val baselineDelta: Double?,
    val trendSlope: Double
)

/**
 * Pareto analysis item representing defect/friction counts and cumulative distribution.
 */
data class ParetoItem(
    val category: String,
    val count: Int,
    val percentage: Double,
    val cumulativePercentage: Double
)

/**
 * Pearson correlation between two telemetry streams with observational safety note.
 */
data class CorrelationPair(
    val metricA: String,
    val metricB: String,
    val coefficient: Double, // Pearson r: -1.0 to +1.0
    val sampleSize: Int,
    val associationStrength: String,
    val note: String = "Observational correlation only; not proof of causal relationship."
)

/**
 * Individual data point for an Individuals (X) Chart.
 */
data class IMRDataPoint(
    val index: Int,
    val timestamp: Long,
    val value: Double,
    val movingRange: Double?, // null for first point
    val isOutOfControlX: Boolean = false,
    val isOutOfControlMR: Boolean = false,
    val ruleViolations: List<SPCRuleType> = emptyList()
)

/**
 * Classical Western Electric / Nelson SPC Run Rule Types.
 */
enum class SPCRuleType(val ruleNumber: Int, val description: String) {
    POINT_BEYOND_LIMITS(1, "Point beyond 3-sigma control limits (Special Cause Variation)"),
    RUN_OF_EIGHT(2, "8 consecutive points on the same side of the Center Line (Process Shift)"),
    TREND_OF_SIX(3, "6 consecutive points strictly increasing or decreasing (Process Drift/Trend)")
}

/**
 * Structured finding from Statistical Process Control analysis.
 */
data class SPCFinding(
    val rule: SPCRuleType,
    val startIndex: Int,
    val endIndex: Int,
    val description: String,
    val isSpecialCause: Boolean = true
)

/**
 * Result of an Individuals and Moving Range (I-MR) control chart calculation.
 *
 * Formulas & Constants:
 * - Subgroup size for consecutive individuals: n = 2
 * - Unbiasing factor: d2 = 1.128
 * - 3-sigma factor for X chart: E2 = 3 / d2 = 2.660
 * - Upper limit factor for MR chart: D4 = 3.267
 * - Lower limit factor for MR chart: D3 = 0.000
 *
 * Control Limits:
 * - X-Chart: Center Line = X_bar, UCL = X_bar + 2.660 * MR_bar, LCL = X_bar - 2.660 * MR_bar
 * - MR-Chart: Center Line = MR_bar, UCL = 3.267 * MR_bar, LCL = 0.0
 * - Within-subgroup standard deviation estimate (sigma_hat) = MR_bar / 1.128
 */
data class IMRChartResult(
    val points: List<IMRDataPoint>,
    val meanX: Double,
    val uclX: Double,
    val lclX: Double,
    val meanMR: Double,
    val uclMR: Double,
    val lclMR: Double,
    val estimatedSigma: Double, // MR_bar / d2 (within-subgroup sigma)
    val overallStdDev: Double,  // Sample standard deviation (s)
    val sampleSize: Int,
    val findings: List<SPCFinding>,
    val isProcessInControl: Boolean,
    val reliability: ChartReliability
)

enum class ChartReliability {
    INSUFFICIENT_DATA, // < 2 points
    PRELIMINARY,       // 2 to 14 points (indicative limits)
    STABLE             // >= 15 points (statistically defensible limits)
}

/**
 * Process Capability (Cp / Cpk) evaluation result.
 */
enum class CapabilityValidity {
    VALID,
    APPROXIMATION,
    UNAVAILABLE
}

data class ProcessCapabilityResult(
    val cp: Double?,
    val cpk: Double?,
    val cpu: Double?,
    val cpl: Double?,
    val sigmaLevel: Double?,
    val validity: CapabilityValidity,
    val explanation: String,
    val usl: Double?,
    val lsl: Double?
)

object StatisticsEngine {

    // Statistical constants for n = 2 moving range
    private const val D2_SUBGROUP_2 = 1.128
    private const val E2_SUBGROUP_2 = 2.660
    private const val D4_SUBGROUP_2 = 3.267
    private const val D3_SUBGROUP_2 = 0.000

    /**
     * Calculates descriptive summary statistics for a raw numeric series.
     */
    fun calculateDescriptiveStats(
        values: List<Double>,
        baseline: Double? = null
    ): DescriptiveStats {
        val cleanValues = values.filter { !it.isNaN() && !it.isInfinite() }
        if (cleanValues.isEmpty()) {
            return DescriptiveStats(
                count = 0,
                mean = 0.0,
                median = 0.0,
                min = 0.0,
                max = 0.0,
                standardDeviation = 0.0,
                rollingAverage7Day = null,
                baselineDelta = null,
                trendSlope = 0.0
            )
        }

        val count = cleanValues.size
        val mean = cleanValues.average()
        val sorted = cleanValues.sorted()
        val median = if (count % 2 == 0) {
            (sorted[count / 2 - 1] + sorted[count / 2]) / 2.0
        } else {
            sorted[count / 2]
        }
        val min = sorted.first()
        val max = sorted.last()

        val variance = if (count > 1) {
            cleanValues.sumOf { (it - mean).pow(2.0) } / (count - 1)
        } else {
            0.0
        }
        val stdDev = sqrt(variance)

        val rolling7 = if (count >= 7) {
            cleanValues.takeLast(7).average()
        } else {
            cleanValues.average()
        }

        val baselineDelta = baseline?.let { mean - it }
        val trendSlope = calculateTrendSlope(cleanValues)

        return DescriptiveStats(
            count = count,
            mean = mean,
            median = median,
            min = min,
            max = max,
            standardDeviation = stdDev,
            rollingAverage7Day = rolling7,
            baselineDelta = baselineDelta,
            trendSlope = trendSlope
        )
    }

    /**
     * Calculates linear regression slope (trend per observation index).
     */
    fun calculateTrendSlope(values: List<Double>): Double {
        val clean = values.filter { !it.isNaN() && !it.isInfinite() }
        val n = clean.size
        if (n < 2) return 0.0

        val xMean = (n - 1) / 2.0
        val yMean = clean.average()

        var numerator = 0.0
        var denominator = 0.0

        for (i in 0 until n) {
            val xDiff = i - xMean
            val yDiff = clean[i] - yMean
            numerator += xDiff * yDiff
            denominator += xDiff * xDiff
        }

        return if (denominator != 0.0) numerator / denominator else 0.0
    }

    /**
     * Calculates an Individuals and Moving Range (I-MR) control chart.
     *
     * Uses moving range of successive differences (|X_i - X_{i-1}|) with d2 = 1.128 to
     * estimate short-term common-cause variation without confounding process shifts into sigma.
     */
    fun calculateIMRChart(
        timestampedValues: List<Pair<Long, Double>>
    ): IMRChartResult {
        val cleanPairs = timestampedValues.filter { !it.second.isNaN() && !it.second.isInfinite() }
        val n = cleanPairs.size

        if (n < 2) {
            val singleValue = cleanPairs.firstOrNull()?.second ?: 0.0
            return IMRChartResult(
                points = cleanPairs.mapIndexed { idx, pair ->
                    IMRDataPoint(index = idx + 1, timestamp = pair.first, value = pair.second, movingRange = null)
                },
                meanX = singleValue,
                uclX = singleValue,
                lclX = singleValue,
                meanMR = 0.0,
                uclMR = 0.0,
                lclMR = 0.0,
                estimatedSigma = 0.0,
                overallStdDev = 0.0,
                sampleSize = n,
                findings = emptyList(),
                isProcessInControl = true,
                reliability = ChartReliability.INSUFFICIENT_DATA
            )
        }

        val values = cleanPairs.map { it.second }
        val meanX = values.average()

        // Calculate moving ranges: MR_i = |X_i - X_{i-1}| for i >= 2
        val movingRanges = mutableListOf<Double>()
        for (i in 1 until n) {
            movingRanges.add(abs(values[i] - values[i - 1]))
        }
        val meanMR = movingRanges.average()

        // Within-subgroup standard deviation estimator: sigma_hat = MR_bar / d2
        val estimatedSigma = meanMR / D2_SUBGROUP_2

        // Overall sample standard deviation (s) for comparison
        val variance = values.sumOf { (it - meanX).pow(2.0) } / (n - 1)
        val overallStdDev = sqrt(variance)

        // Control Limits for X Chart: X_bar +/- E2 * MR_bar
        val uclX = meanX + (E2_SUBGROUP_2 * meanMR)
        val lclX = meanX - (E2_SUBGROUP_2 * meanMR)

        // Control Limits for MR Chart: UCL = D4 * MR_bar, LCL = D3 * MR_bar (0)
        val uclMR = D4_SUBGROUP_2 * meanMR
        val lclMR = D3_SUBGROUP_2 * meanMR

        // Evaluate Run Rules
        val findings = mutableListOf<SPCFinding>()
        val pointViolations = Array(n) { mutableListOf<SPCRuleType>() }

        // Rule 1: Point beyond control limits
        for (i in 0 until n) {
            val v = values[i]
            if (v > uclX || v < lclX) {
                pointViolations[i].add(SPCRuleType.POINT_BEYOND_LIMITS)
                findings.add(
                    SPCFinding(
                        rule = SPCRuleType.POINT_BEYOND_LIMITS,
                        startIndex = i + 1,
                        endIndex = i + 1,
                        description = "Point #${i + 1} (${String.format("%.2f", v)}) is outside 3σ control limits [${String.format("%.2f", lclX)} - ${String.format("%.2f", uclX)}]"
                    )
                )
            }
        }

        // Rule 2: 8 consecutive points on the same side of the center line
        var consecutiveAbove = 0
        var consecutiveBelow = 0
        for (i in 0 until n) {
            val v = values[i]
            if (v > meanX) {
                consecutiveAbove++
                consecutiveBelow = 0
            } else if (v < meanX) {
                consecutiveBelow++
                consecutiveAbove = 0
            } else {
                consecutiveAbove = 0
                consecutiveBelow = 0
            }

            if (consecutiveAbove >= 8) {
                for (k in (i - 7)..i) pointViolations[k].add(SPCRuleType.RUN_OF_EIGHT)
                if (consecutiveAbove == 8) {
                    findings.add(
                        SPCFinding(
                            rule = SPCRuleType.RUN_OF_EIGHT,
                            startIndex = i - 6,
                            endIndex = i + 1,
                            description = "Process Shift: 8 consecutive points above center line (${String.format("%.2f", meanX)}) from #${i - 6} to #${i + 1}"
                        )
                    )
                }
            }
            if (consecutiveBelow >= 8) {
                for (k in (i - 7)..i) pointViolations[k].add(SPCRuleType.RUN_OF_EIGHT)
                if (consecutiveBelow == 8) {
                    findings.add(
                        SPCFinding(
                            rule = SPCRuleType.RUN_OF_EIGHT,
                            startIndex = i - 6,
                            endIndex = i + 1,
                            description = "Process Shift: 8 consecutive points below center line (${String.format("%.2f", meanX)}) from #${i - 6} to #${i + 1}"
                        )
                    )
                }
            }
        }

        // Rule 3: 6 consecutive points strictly increasing or strictly decreasing
        var consecutiveIncreasing = 1
        var consecutiveDecreasing = 1
        for (i in 1 until n) {
            if (values[i] > values[i - 1]) {
                consecutiveIncreasing++
                consecutiveDecreasing = 1
            } else if (values[i] < values[i - 1]) {
                consecutiveDecreasing++
                consecutiveIncreasing = 1
            } else {
                consecutiveIncreasing = 1
                consecutiveDecreasing = 1
            }

            if (consecutiveIncreasing >= 6) {
                for (k in (i - 5)..i) pointViolations[k].add(SPCRuleType.TREND_OF_SIX)
                if (consecutiveIncreasing == 6) {
                    findings.add(
                        SPCFinding(
                            rule = SPCRuleType.TREND_OF_SIX,
                            startIndex = i - 4,
                            endIndex = i + 1,
                            description = "Process Drift: 6 consecutive increasing points from #${i - 4} to #${i + 1}"
                        )
                    )
                }
            }
            if (consecutiveDecreasing >= 6) {
                for (k in (i - 5)..i) pointViolations[k].add(SPCRuleType.TREND_OF_SIX)
                if (consecutiveDecreasing == 6) {
                    findings.add(
                        SPCFinding(
                            rule = SPCRuleType.TREND_OF_SIX,
                            startIndex = i - 4,
                            endIndex = i + 1,
                            description = "Process Drift: 6 consecutive decreasing points from #${i - 4} to #${i + 1}"
                        )
                    )
                }
            }
        }

        val points = cleanPairs.mapIndexed { idx, pair ->
            val mr = if (idx > 0) abs(values[idx] - values[idx - 1]) else null
            val isOutOfX = values[idx] > uclX || values[idx] < lclX
            val isOutOfMR = mr != null && mr > uclMR
            IMRDataPoint(
                index = idx + 1,
                timestamp = pair.first,
                value = values[idx],
                movingRange = mr,
                isOutOfControlX = isOutOfX,
                isOutOfControlMR = isOutOfMR,
                ruleViolations = pointViolations[idx].distinct()
            )
        }

        val reliability = when {
            n < 5 -> ChartReliability.PRELIMINARY
            n < 15 -> ChartReliability.PRELIMINARY
            else -> ChartReliability.STABLE
        }

        return IMRChartResult(
            points = points,
            meanX = meanX,
            uclX = uclX,
            lclX = lclX,
            meanMR = meanMR,
            uclMR = uclMR,
            lclMR = lclMR,
            estimatedSigma = estimatedSigma,
            overallStdDev = overallStdDev,
            sampleSize = n,
            findings = findings,
            isProcessInControl = findings.isEmpty(),
            reliability = reliability
        )
    }

    /**
     * Calculates Process Capability (Cp, Cpk, Sigma Level).
     *
     * Validates prerequisite assumptions:
     * 1. Requires specification limits (USL and/or LSL).
     * 2. Requires minimum sample size (n >= 5 for approximation, n >= 15 for valid).
     * 3. Requires within-subgroup variation estimate > 0.
     * 4. Flags out-of-control states where Cpk is only an approximation.
     */
    fun calculateProcessCapability(
        imrResult: IMRChartResult,
        usl: Double?,
        lsl: Double?
    ): ProcessCapabilityResult {
        if (usl == null && lsl == null) {
            return ProcessCapabilityResult(
                cp = null,
                cpk = null,
                cpu = null,
                cpl = null,
                sigmaLevel = null,
                validity = CapabilityValidity.UNAVAILABLE,
                explanation = "Specification limits (USL/LSL) have not been established for this CTQ.",
                usl = null,
                lsl = null
            )
        }

        if (imrResult.sampleSize < 5) {
            return ProcessCapabilityResult(
                cp = null,
                cpk = null,
                cpu = null,
                cpl = null,
                sigmaLevel = null,
                validity = CapabilityValidity.UNAVAILABLE,
                explanation = "Insufficient sample size (n = ${imrResult.sampleSize}, minimum 5 required for preliminary capability).",
                usl = usl,
                lsl = lsl
            )
        }

        val sigma = imrResult.estimatedSigma
        if (sigma <= 0.00001) {
            return ProcessCapabilityResult(
                cp = null,
                cpk = null,
                cpu = null,
                cpl = null,
                sigmaLevel = null,
                validity = CapabilityValidity.UNAVAILABLE,
                explanation = "Estimated process variation is zero or non-calculable.",
                usl = usl,
                lsl = lsl
            )
        }

        val mean = imrResult.meanX
        val cpu = usl?.let { (it - mean) / (3.0 * sigma) }
        val cpl = lsl?.let { (mean - it) / (3.0 * sigma) }

        val cp = if (usl != null && lsl != null && usl > lsl) {
            (usl - lsl) / (6.0 * sigma)
        } else null

        val cpk = when {
            cpu != null && cpl != null -> minOf(cpu, cpl)
            cpu != null -> cpu
            cpl != null -> cpl
            else -> null
        }

        val sigmaLevel = cpk?.let { (it * 3.0).coerceIn(0.0, 6.0) }

        val validity = when {
            !imrResult.isProcessInControl -> CapabilityValidity.APPROXIMATION
            imrResult.reliability == ChartReliability.PRELIMINARY -> CapabilityValidity.APPROXIMATION
            else -> CapabilityValidity.VALID
        }

        val explanation = when {
            !imrResult.isProcessInControl -> "Approximation: Process exhibits special cause variation (out of statistical control)."
            imrResult.reliability == ChartReliability.PRELIMINARY -> "Preliminary estimate (sample size n = ${imrResult.sampleSize} < 15)."
            else -> "Statistically valid capability index under stable process control."
        }

        return ProcessCapabilityResult(
            cp = cp,
            cpk = cpk,
            cpu = cpu,
            cpl = cpl,
            sigmaLevel = sigmaLevel,
            validity = validity,
            explanation = explanation,
            usl = usl,
            lsl = lsl
        )
    }

    /**
     * Calculates Pareto defect frequency, percentages, and cumulative distributions.
     */
    fun calculatePareto(categoryFrequencies: Map<String, Int>): List<ParetoItem> {
        if (categoryFrequencies.isEmpty()) return emptyList()

        val total = categoryFrequencies.values.sum().toDouble()
        if (total == 0.0) return emptyList()

        val sorted = categoryFrequencies.entries.sortedByDescending { it.value }
        var cumulative = 0.0

        return sorted.map { entry ->
            val count = entry.value
            val pct = (count / total) * 100.0
            cumulative += pct
            ParetoItem(
                category = entry.key,
                count = count,
                percentage = pct,
                cumulativePercentage = cumulative.coerceAtMost(100.0)
            )
        }
    }

    /**
     * Calculates Pearson correlation coefficient (r) between two aligned series.
     */
    fun calculatePearsonCorrelation(
        xValues: List<Double>,
        yValues: List<Double>,
        nameA: String = "Metric A",
        nameB: String = "Metric B"
    ): CorrelationPair? {
        val n = minOf(xValues.size, yValues.size)
        if (n < 3) return null

        val xs = xValues.take(n)
        val ys = yValues.take(n)

        val xMean = xs.average()
        val yMean = ys.average()

        var num = 0.0
        var denX = 0.0
        var denY = 0.0

        for (i in 0 until n) {
            val xDiff = xs[i] - xMean
            val yDiff = ys[i] - yMean
            num += xDiff * yDiff
            denX += xDiff * xDiff
            denY += yDiff * yDiff
        }

        val denom = sqrt(denX * denY)
        if (denom == 0.0) return null

        val r = (num / denom).coerceIn(-1.0, 1.0)

        val strength = when {
            abs(r) >= 0.7 -> "Strong ${if (r > 0) "Positive" else "Negative"}"
            abs(r) >= 0.4 -> "Moderate ${if (r > 0) "Positive" else "Negative"}"
            abs(r) >= 0.2 -> "Weak ${if (r > 0) "Positive" else "Negative"}"
            else -> "Negligible"
        }

        return CorrelationPair(
            metricA = nameA,
            metricB = nameB,
            coefficient = r,
            sampleSize = n,
            associationStrength = strength
        )
    }

    /**
     * Calculates tracking completeness percentage.
     */
    fun calculateDataMissingness(expectedDays: Int, loggedObservations: Int): Double {
        if (expectedDays <= 0) return 0.0
        val missing = (expectedDays - loggedObservations).coerceAtLeast(0)
        return (missing.toDouble() / expectedDays.toDouble()) * 100.0
    }
}
