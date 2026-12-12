# 2. Course content as JSON with a level field

Status: accepted

## Context
Content grows by level and by source, and is written partly by scripts and helper agents.

## Decision
Each pillar is one JSON file under `app/src/main/assets/content`, decoded with kotlinx.serialization into the models in `data/Content.kt`. Items carry a CEFR `level`. `ContentAssetsTest` checks ids, levels, cross-references and attribution on every build.

## Consequences
- Adding a level or a lesson needs no code change.
- A malformed file fails the unit tests in CI instead of crashing on the phone.
