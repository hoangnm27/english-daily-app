# 10. Data layer in shared code

Status: accepted (3.11.0)

## Context
The iOS app (phase 4) needs the learner's progress, settings, profiles, parent PIN and backups with the same
rules as Android. Until 3.10.0 they lived in the Android app module, on Room, DataStore, `java.time`, `java.io`
and `javax.crypto`. ADR 0008 moved the platform-free core to `shared`; this moves the data layer. Learners must
not notice: no data migration, no visible change.

## Decision
- **Room KMP (2.8.5) in `shared`.** `AppDb` has `@ConstructedBy(AppDbConstructor::class)`; the schema JSON moved
  to `shared/schemas` byte-identical, so the identity hash and existing database files are unchanged. Android
  builds the database with `Room.databaseBuilder<AppDb>(context, name)` and no driver, i.e. the framework SQLite
  as before. iOS uses `BundledSQLiteDriver`; `sqlite-bundled` is an `iosMain` dependency only, and CI fails if
  the APK carries `libsqliteJni.so`.
- **KSP wiring.** The processor runs on `kspAndroid`, `kspIosArm64`, `kspIosSimulatorArm64`. With AGP 8.13.2 and
  KSP 2.3.15 the Android output is not added to `compileAndroidMain` of the KMP library plugin, so the build adds
  `build/generated/ksp/android/androidMain/kotlin` to `androidMain` and makes `compileAndroidMain` depend on
  `kspAndroidMain`. Without it: "Expected AppDbConstructor has no actual declaration ... for JVM".
- **DataStore** stays per profile file. `Prefs` takes a `DataStore<Preferences>`; `PrefsStores` (platform code)
  creates one per file per process: `preferencesDataStoreFile(name)` on Android (same file as before),
  `<documents>/datastore/<name>.preferences_pb` on iOS.
- **Files** go through okio: `ProfileStore` writes `profiles.json.tmp` and moves it into place, with the old
  delete-and-move fallback.
- **PIN hashing** is `expect fun pbkdf2HmacSha256`: `javax.crypto` on Android (the same bytes as before, pinned
  by a test vector), CommonCrypto on iOS. Random bytes: `SecureRandom` / `SecRandomCopyBytes`.
- **Dates** use kotlinx-datetime: `epochDayOf(millis, zone)` and `today(zone, now)`, tested at day edges and on
  daylight saving days, and against `java.time` every half hour of a year.
- **Lint gap.** Android lint does not analyse `shared` (no lint task for main code, and `checkDependencies`
  does not reach it; measured with a probe). `commonMain` cannot use Android APIs, and `shared/src/androidMain`
  is kept to platform actuals whose API level is checked by hand in review (CONTRIBUTING.md).

## Consequences
- Phase 4 can open the same database and settings on iOS with the same code and tests.
- Database tests that must run on Android's framework SQLite (`MigrationTest`, `DataLayerTest`) stay in
  `app/src/androidTest` and run on the emulator only.
- Rollback is a newer versionCode built from the revert; the files and formats are unchanged, so it reads
  everything 3.11.0 wrote.
