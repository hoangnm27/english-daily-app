# 1. Offline first, data on the phone

Status: accepted

## Context
The learner practises on a phone during commutes and breaks. Work content (bug names, colleagues) may come up in free speaking. There is no need for an account.

## Decision
All learning content ships in the APK as JSON. Progress lives in Room and DataStore on the device. Network is used only for links and optional one-time downloads. No analytics, no crash upload.

## Consequences
- No server to run or secure. Nothing leaves the phone unless the learner exports it.
- Progress must be protected locally: schema migrations and an export file replace cloud sync.
