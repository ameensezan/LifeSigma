# LifeSigma Master Architecture

## 1. System Philosophy
LifeSigma is a privacy-first, local-first Android application that applies Six Sigma and DMAIC (Define, Measure, Analyze, Improve, Control) principles to personal continuous improvement.

It treats personal habits, focus, sleep, and performance not as subjective feelings, but as measurable, statistically controllable processes.

## 2. Core Architectural Principles
1. **Local-First & Privacy-Preserving**: All telemetry, problem statements, root cause drivers, experiments, and control plans are stored locally on-device in SQLite/Room. Zero telemetry is sent to remote servers without explicit user invocation.
2. **Methodological Rigor (DMAIC)**: State transitions between phases are gated by verifiable data milestones (e.g. baseline observations, documented root causes, hypothesis criteria, reaction plans).
3. **Statistical Process Control (SPC)**: Anomaly and stability detection relies on mathematically defensible Individuals and Moving Range (I-MR) charts and Nelson/Western Electric rules, rather than arbitrary heuristic thresholds.
4. **Clean MVVM Architecture**: Strict separation of concerns between Presentation (Compose/ViewModels), Domain (State Machine, Statistics Engine, AI Contracts), and Data (Room DAOs, Entities, Repositories).

## 3. Layer Breakdown

```
                    ┌──────────────────────────────────────────────┐
                    │               PRESENTATION                   │
                    │   Compose UI, Navigation, ViewModels, M3     │
                    └──────────────────────┬───────────────────────┘
                                           │
                                           ▼
                    ┌──────────────────────────────────────────────┐
                    │                  DOMAIN                      │
                    │  DMAICStateMachine, StatisticsEngine, Model  │
                    │         LifeSigmaAI (Abstraction)            │
                    └──────────────────────┬───────────────────────┘
                                           │
                                           ▼
                    ┌──────────────────────────────────────────────┐
                    │                   DATA                       │
                    │  LifeSigmaDatabase, Room DAOs, Entities,     │
                    │        LifeSigmaRepository, Migrations       │
                    └──────────────────────────────────────────────┘
```

### Presentation Layer (`com.example.feature.*`, `com.example.ui.*`)
- **HomeScreen**: Current DMAIC project overview, CTQ gauge, daily status, and active experiment.
- **TrackScreen**: Sub-60 second rapid check-in telemetry logging with low friction.
- **ImproveScreen**: Complete DMAIC phase navigation, Fishbone RCA, FMEA calculator, and Experiment builder.
- **InsightsScreen**: I-MR Control Chart visualization, Western Electric rule detection, Pareto analysis, and correlation insights.
- **BlackBeltScreen**: Master Black Belt advisory interface (gated AI interaction).

### Domain Layer (`com.example.core.*`)
- `DMAICStateMachine`: Enforces phase progression and rollback gates.
- `StatisticsEngine`: I-MR control chart calculation (CL, UCL, LCL, MR-bar), Western Electric rules (Rule 1: outlier beyond 3σ, Rule 2: 8 consecutive on one side, Rule 3: 6 consecutive trending), process capability ($C_p, C_{pk}$), and Pearson correlation.
- `LifeSigmaAI`: Deterministic AI provider with evidence classifications (`FACT`, `INFERENCE`, `HYPOTHESIS`, `RECOMMENDATION`).

### Data Layer (`com.example.data.*`)
- `LifeSigmaDatabase`: SQLite database using Room with strict schema versioning and migration paths.
- `LifeSigmaRepository`: Repository managing unified Data flows and operations.
