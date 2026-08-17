# LifeSigma DMAIC Engine & Statistical Methodology

## 1. DMAIC Phase Progression Engine

LifeSigma implements a state machine (`DMAICStateMachine`) enforcing rigorous phase progression gates.

### Gate Transition Rules

| Transition | Required Prerequisites | Blocker Message |
|---|---|---|
| **Define → Measure** | `hasCTQ == true` | Critical to Quality (CTQ) target specification is required before entering Measure phase. |
| **Measure → Analyze** | `observationCount >= 3` | At least 3 observations are required to compute a baseline before entering Analyze phase. |
| **Analyze → Improve** | `hasRootCauses == true` | Root Cause Analysis (RCA) or key drivers must be documented before designing improvements. |
| **Improve → Control** | `hasExperiment == true` | At least one hypothesis-driven experiment with decision criteria must be created. |
| **Control → Completed** | `hasControlPlan == true` | A Control Plan with warning & control thresholds and reaction plan is required. |
| **Any Backward Transition** | Allowed anytime | Stepped back to previous phase. |
| **Skipping Phases** | Disallowed | Cannot skip DMAIC phases. Complete next phase in sequence. |

---

## 2. Statistical Process Control (SPC): Individuals & Moving Range (I-MR)

For individual personal telemetry points $(X_1, X_2, \dots, X_n)$ with moving range $MR_i = |X_i - X_{i-1}|$:

### A. Moving Range ($\bar{MR}$) and Dispersion ($\sigma$)
$$\bar{MR} = \frac{1}{n-1} \sum_{i=2}^{n} MR_i$$
$$\hat{\sigma} = \frac{\bar{MR}}{d_2}, \quad \text{where } d_2 = 1.128 \text{ for subgroup size } n=2$$

### B. Individuals Chart Control Limits
$$\text{Center Line (CL)} = \bar{X} = \frac{1}{n}\sum_{i=1}^n X_i$$
$$\text{Upper Control Limit (UCL)} = \bar{X} + 3 \cdot \frac{\bar{MR}}{d_2} = \bar{X} + 2.66 \cdot \bar{MR}$$
$$\text{Lower Control Limit (LCL)} = \bar{X} - 3 \cdot \frac{\bar{MR}}{d_2} = \bar{X} - 2.66 \cdot \bar{MR}$$

### C. Moving Range Chart Limits
$$\text{CL}_{MR} = \bar{MR}$$
$$\text{UCL}_{MR} = D_4 \cdot \bar{MR} = 3.267 \cdot \bar{MR}$$
$$\text{LCL}_{MR} = 0$$

---

## 3. Western Electric / Nelson Run Rules

LifeSigma evaluates 3 primary run rules on the Individuals chart:
1. **Rule 1 (Special Cause / Outlier)**: Any single observation outside $[LCL, UCL]$.
2. **Rule 2 (Process Shift)**: 8 consecutive points on the same side of the Center Line ($\bar{X}$).
3. **Rule 3 (Process Drift / Trend)**: 6 consecutive points monotonically increasing or decreasing.

---

## 4. Process Capability Metrics ($C_p, C_{pk}$)

When specification limits ($USL, LSL$) are defined on a CTQ:

$$C_p = \frac{USL - LSL}{6\hat{\sigma}}$$
$$C_{pk} = \min\left( \frac{USL - \bar{X}}{3\hat{\sigma}}, \frac{\bar{X} - LSL}{3\hat{\sigma}} \right)$$

### Capability Interpretation
- $C_{pk} \ge 1.33$: Capable and stable process (Six Sigma target).
- $1.00 \le C_{pk} < 1.33$: Marginally capable; requires tight control.
- $C_{pk} < 1.00$: Incapable process; produces out-of-spec defects.
