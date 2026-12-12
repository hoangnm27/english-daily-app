# 4. Every database change ships with a migration

Status: accepted

## Context
Version 1 shipped without exported schemas. Any later schema change would have crashed the app or wiped progress.

## Decision
Room exports each schema to `shared/schemas` (`app/schemas` until 3.10.0; the files moved unchanged in 3.11.0). A schema change raises the database version and adds an auto-migration or a hand-written migration. `MigrationTest` (instrumented) checks that rows written by the old version survive. Destructive fallback is never enabled.

## Consequences
- Updates keep the learner's streak, cards and history.
- Migration tests need a device or emulator; they run before each release.
