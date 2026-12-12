# 7. Learner profiles and a kids mode

Status: accepted

## Context
Until 2.2 the app had one learner. A family shares one phone, and children need different content, a different look, a daily time limit, and a way to keep them out of the adult side. Every screen and repository was written against one Room database and one DataStore, and the adult learner's data had to survive the upgrade untouched.

## Decision
- **One database and one settings store per profile.** Profile 1 keeps the existing files (`english-daily.db`, DataStore `profile`), so upgrading runs no migration and an upgrade bug cannot lose the adult's history. Profile n uses `english-daily-p{n}.db` and `profile-p{n}`. Ids are never reused, so a deleted profile's files can never be picked up by a new one.
- **`profiles.json`** in app storage holds the list, the active id, the next id and the parent PIN. It is written atomically (temporary file, then rename).
- **Switching profile** rebuilds the `AppContainer` (database, settings, progress) and starts a fresh activity. Services that do not depend on the learner (content, TTS, AI tutor, phoneme scorer) are shared. A fresh activity rather than `recreate()`, because `recreate()` restores the old navigation back stack: a child could land in the parent area. Study time is saved to the profile being left before the switch; the old database closes a few seconds later.
- **Parent PIN:** 4 to 8 digits, stored as PBKDF2-HMAC-SHA256 (20,000 rounds, random salt). Setting it shows a one-time recovery code, stored the same way, that turns the PIN off. Five wrong PINs in a row lock the dialog for 30 s, doubling to 15 minutes. Without a PIN, a small sum stands in as a parent gate. The PIN guards the way from a child's profile to an adult profile, the parent area and extra time.
- **Kids mode** is a separate navigation graph and theme, chosen by the profile's age band (3-5, 6-8, 9-12). Content is JSON in `assets/kids/`, built by `tools/build_kids_content.py` and `tools/build_kids_stories.py`: picture words, public-domain nursery rhymes, Letters and Sounds phonics (OGL v3), Dolch sight words (public domain), everyday phrases, and 47 CC BY stories from the Global African Storybook Project with their credits.
- **Pictures are emoji**, stored as code points and drawn by the system font. They cost no space and need no licence; stories use their own illustrations.
- **Speaking for children:** ages 3-5 record and hear themselves, with no score, because speech recognizers are unreliable on young voices. Ages 6-12 get the phone's recognizer with a lenient pass mark. The Pronunciation Lab is offered to 9-12 only, and only when its model is installed.
- **Daily limit:** time already saved today plus the live time of the current session, checked every 15 s. A parent can add 15 minutes behind the PIN.

## Not done
- FSRS scheduling for vocabulary is deferred. The fixed review intervals stay as they are for now.
- Profiles are local to the phone; export/import still covers one profile at a time (the active one).

## Consequences
- The adult profile behaves exactly as before an upgrade.
- About 6.4 MB of story images in the APK.
- Each profile costs one small database and settings file. Deleting a profile deletes both.
