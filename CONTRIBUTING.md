# Working on BiKid's English

## Branches and pull requests

- `main` is always releasable. Work happens on `feature/<topic>` or `fix/<topic>` branches.
- Open a pull request into `main`. CI (lint, unit tests, debug build, content check) must be green before merging.
- Commit messages: Conventional Commits (`feat:`, `fix:`, `docs:`, `test:`, `chore:`, `refactor:`).

## Before you push

```
./gradlew lintDebug testDebugUnitTest :shared:testAndroidHostTest :shared:compileKotlinIosArm64 assembleDebug
python tools/check_content.py
```

## Changing content

- Content lives in `app/src/main/assets/content/*.json`. Every item has a CEFR `level`.
- New content is written in `tools/content/*.json` and merged with `python tools/add_content.py` (idempotent; IPA comes from `python tools/fill_ipa.py app/src/main/assets/pron/cmudict.txt`).
- Learning tracks are not edited in the JSON: add or change a row in `tools/content_tracks.csv`, then run `python tools/tag_tracks.py`. Items not in the table are general.
- `ContentAssetsTest` must pass: unique ids, valid levels, role-plays referenced by lessons must exist, every phrase-bank pair keeps its Tatoeba ids and authors.
- Use ASCII punctuation in content (`-`, straight quotes, `...`). Vietnamese letters are fine.
- Only add material whose licence allows a private, non-commercial app, and credit it in `sources.json` and the README.

## Changing the database

- Never enable destructive migration. Raise the version in `AppDb`, add an `AutoMigration` or a `Migration`, and commit the new schema file in `shared/schemas`.
- Extend `MigrationTest` (and `DataLayerTest` for DAO or restore changes) and run them on an **emulator**:
  `./gradlew connectedDebugAndroidTest`
- Do not run instrumented tests on a phone whose app data matters: Gradle uninstalls the app under test afterwards. The debug build uses the `.debug` application id, so it never replaces the real app, but stay on an emulator anyway.

## Shared data layer (Kotlin Multiplatform)

- Progress, settings, profiles, the parent PIN and backups live in `shared/src/commonMain/.../data` and are used by
  the Android app now and the iOS app later. `commonMain` cannot call Android or Java APIs.
- `shared/src/androidMain` and `shared/src/iosMain` hold the platform pieces only (database builder, DataStore
  file, file system, random bytes, PBKDF2). Android lint does not analyse `shared` (measured with AGP 8.13.2), so
  any Android API added to `shared/src/androidMain` must be checked by hand for API level 26 in review.
- `sqlite-bundled` stays in `iosMain`: Android uses the framework SQLite, and CI fails if the APK carries
  `libsqliteJni.so`.

## Testing on a phone

`./gradlew installDebug` installs "BiKid's English (dev)" next to the real app. It has its own data.
