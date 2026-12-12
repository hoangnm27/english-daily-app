# Release process

1. Make sure `main` is green in CI.
2. Run the migration test on an emulator if the database changed: `./gradlew connectedDebugAndroidTest`. Never on a phone with real progress: when the run ends, Gradle uninstalls the app under test and its data goes with it.
3. Raise `versionName` and `versionCode` in `app/build.gradle.kts` (`versionCode = major * 10000 + minor * 100 + patch`).
4. Move the "Unreleased" notes in `CHANGELOG.md` under the new version heading.
5. Test the release candidate on a phone with the staging build: `./gradlew assembleStaging`, then `adb install app/build/outputs/apk/staging/app-staging.apk`. It is the release build with R8, installed as "BiKid's English (staging)" next to the real app. Import an exported progress file to test with real data, and copy the AI model into `Android/data/com.hoangnm27.englishdaily.staging/files/models/` with `adb push` (a file copied with `adb shell cp` is not readable by the app).
6. Merge to `main`, then tag: `git tag v1.4.0 && git push origin v1.4.0`.
7. The Release workflow runs lint and tests, builds the APK signed with the release key, checks the signature, and attaches `BiKids-English-v1.4.0.apk` to a GitHub release with the changelog section as notes.
8. Install on the phone: download the APK from the release, or `adb install -r BiKids-English-v1.4.0.apk`.

## Baseline profile

`app/src/main/baseline-prof.txt` is written by hand with wildcards over the app's startup packages. A generated profile (Macrobenchmark) would be more precise, but generating it installs and uninstalls the app on the connected device, so only do that on an emulator.

## Signing key

- The key is `bikid-release.jks`, kept outside the repository with its passwords in `keystore.properties` (ignored by git). The same values are stored as GitHub Actions secrets `BIKID_KEYSTORE_BASE64`, `BIKID_KEYSTORE_PASSWORD`, `BIKID_KEY_ALIAS`, `BIKID_KEY_PASSWORD`.
- Back the key file and its passwords up somewhere safe. Without them, a new version cannot be installed over the old one; the app would have to be uninstalled, which deletes progress unless it was exported first.

## Moving from a debug install to the release build

A debug-signed install cannot be updated to a release-signed APK. Export progress in Settings, uninstall, install the release APK, then import the file.
