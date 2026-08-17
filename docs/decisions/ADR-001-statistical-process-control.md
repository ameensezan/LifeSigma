# ADR 001: Statistical Process Control (I-MR) Methodology

## Context
Personal continuous improvement applications typically rely on arbitrary daily streaks, naive sample averages, or hardcoded threshold rules that misidentify normal variation (common cause) as anomalies or improvements.

## Decision
We implemented a mathematically rigorous **Individuals & Moving Range (I-MR)** control chart with constant unbiasing factor $d_2 = 1.128$ and Western Electric run rules:
- $CL = \bar{X}$
- $UCL/LCL = \bar{X} \pm 3 \cdot \frac{\bar{MR}}{d_2} = \bar{X} \pm 2.66 \cdot \bar{MR}$
- Western Electric Rule 1: Point outside control limits (3-sigma special cause).
- Western Electric Rule 2: 8 consecutive observations on one side of center line (mean shift).
- Western Electric Rule 3: 6 consecutive observations strictly increasing or decreasing (systematic drift).
- Process Capability indices ($C_p, C_{pk}$) calculated using short-term dispersion $\hat{\sigma} = \bar{MR} / d_2$.

## Consequences
- **Positive**: Prevents tampering with stable processes; accurately identifies real statistical shifts and anomalies; gives genuine Six Sigma capability feedback.
- **Trade-off**: Requires minimum 2 observations to calculate moving ranges and at least 3-5 observations for meaningful control limits. Handled gracefully in UI with informative empty/insufficient-data states.
