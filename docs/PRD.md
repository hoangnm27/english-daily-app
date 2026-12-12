# BiKid's English - product requirements

## Problem

A Vietnamese professional at roughly A2-B2 needs to speak English at work every day: stand-ups, bug discussions, demos, and calls with colleagues from the UK, Pakistan, India and other countries. Courses teach reading and grammar; what is missing is daily speaking practice, fast reactions, and ears that are used to many accents.

## Users

- Primary: a QA engineer at a software company who works with an overseas product owner. Learns on an Android phone, 30 minutes a day, mostly by voice.
- Secondary: any Vietnamese adult rebuilding English from the basics, following the free roadmap of the Handsome English reel "Lấy lại gốc rễ từ đầu".

## Goals

1. Speaking first: every day includes spoken answers with measured reaction time.
2. One clear path from A1 to C1, set by a placement test and adjusted as the learner improves.
3. Understand and be understood by speakers from many countries, not only US or UK natives.
4. Works fully offline and keeps all data on the phone.
5. Easy: one tap from opening the app to the next useful task.

## Non-goals

- Grading pronunciation at phoneme level (the phone's recogniser cannot do it reliably).
- Accounts, cloud sync, social features, ads, payments.
- Publishing on Google Play. The app is installed directly from a signed APK.

## Success measures (read from the app's own data)

- Days practised per week (streak, DayLog).
- Median spoken reaction time per week trends down (SpeechAttempt.latencyMs > 0).
- Share of spoken answers scoring 70 or more trends up.
- Weekly re-test level moves up or holds.

## Requirements

| Area | Requirement |
|---|---|
| Course | Grammar, vocabulary with spaced repetition (3d, 1w, 2w, 3w, 1m), listening by dictation, shadowing, role-plays, mini stories, quick questions, A1-C1 |
| Assessment | Placement test, daily 5-item check, weekly re-test, level-up offer at 80% of a level |
| Communication | Global communication lessons, many-accent listening, country personas, Vietnamese -> English reaction drill |
| AI | Offline tutor (on-device LLM), persona role-play, never required to use the rest of the app |
| Data | Progress survives app updates (Room migrations), export and import to a file |
| Home | One "continue" button, a home-screen widget |
| Quality | Unit tests, content validation, migration tests, lint, CI on every push, signed release builds |

## Constraints

- Offline first. Network only for: opening YouTube links, one-time downloads (AI model, speech pack, audio packs).
- Content licences must allow use in a private, non-commercial app; attribution is shown in the app and the README.
