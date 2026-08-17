# ADR 002: Database Migration Strategy

## Context
Initial prototypes commonly use `fallbackToDestructiveMigration()`, which drops all tables and wipes user telemetry and project history upon any database schema change. For a personal improvement application with longitudinal data, data loss is unacceptable.

## Decision
We removed `fallbackToDestructiveMigration()` from `LifeSigmaDatabase.kt` and established an explicit migration pipeline:
1. Versioned Room migrations registered in `ALL_MIGRATIONS: Array<Migration>`.
2. Each schema change will include a concrete migration path with DDL statements and data backfills.
3. Automated Room migration unit tests to verify non-destructive updates.

## Consequences
- **Positive**: Complete data safety and zero accidental data wipes during application updates.
- **Trade-off**: Requires strict manual migration authoring and version incrementing whenever Room `@Entity` classes are modified.
