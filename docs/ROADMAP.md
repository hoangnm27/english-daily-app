# Roadmap

Versions follow semantic versioning. `versionCode = major * 10000 + minor * 100 + patch`.

| Version | Theme | Content |
|---|---|---|
| 1.0 | First release | A1-A2 course from the roadmap video, AI tutor, placement test |
| 1.1-1.3 | Growth | A1-C1, retro rebrand, global communication module, mixed-country voices, Vietnamese -> English drill |
| 1.4 | Foundation | Schema history and migrations, unit and content tests, lint, CI, release pipeline, docs, local crash log, UK voice by default |
| 1.5 | Data safety | Export and import progress, auto backup, reviewed phrase bank, "report a wrong sentence" |
| 1.6 | Real voices | Human recordings for phrase-bank sentences, many-accents listening from the Speech Accent Archive |
| 1.7 | Personas | Country personas (UK, Pakistan, India, Australia, Nigeria, US) with role-plays, expressions and AI chat |
| 1.8 | Widget | Manga-style home-screen widget: streak, phrase of the day, continue |
| 2.0 | Release | R8, baseline profile, staging build, signed release APK, move the phone from the debug build to the release build |
| 2.1 | UX polish | UI/UX audit fixes, grouped speaking hub, distinct icon for the development build |
| 2.2 | Pronunciation Lab | Phoneme-level scoring on the phone, minimal pairs, intonation (ADR 0006) |
| 2.2.1 | Privacy fix | Remove the telemetry that ONNX Runtime starts at app start |
| 3.0 | Profiles and kids | Several learner profiles, parent PIN, kids mode for ages 3-5, 6-8 and 9-12 with picture books, phonics, rhymes, sight words and a daily time limit (ADR 0007) |

| 3.1 | Feedback | Streak after the first lesson, back button in lessons, tap a word to hear it, voice picker, kids games |
| 3.2 | Dialogue voices | One voice per speaker in listening dialogues |

## Later ideas

- Speaking score for the placement test graded by the AI tutor, after measuring how well it agrees with a human.
- More human audio with accent labels if an openly licensed, downloadable source appears (Mozilla Common Voice now needs an account on Mozilla Data Collective).
- Weekly progress report screen with reaction-time trend.
- FSRS spaced repetition for vocabulary, replacing the fixed review intervals.
- Word stress grading in the Pronunciation Lab.
- Export and import of all profiles at once.
- Recorded human voices for the kids' stories and rhymes.
