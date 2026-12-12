# Phase 4a - The first iPhone build: shared Compose UI and an iOS app

Status: approved for implementation - audit round 3: 96/100 (round 1: 72, round 2: 88). Implement only after the audit is above 95/100.

## Goal

An iOS build of BiKid's English, installed first on the test iPhone 11 and later on the learner's iPhone, that runs the adult learning loop from the same Kotlin code as Android.

Decisions from the user:

- 2026-12-09: Kotlin Multiplatform + Compose Multiplatform.
- 2026-12-09: free Apple ID, sideloaded with Impactor from this laptop.
- 2026-12-09: full parity in the end.
- 2026-12-12: phase 4 now, before the remaining UI batches.

Phases 1-3 are done: shared core (3.3.0), tracks and content (3.4.0-3.5.0), data layer in `shared` (3.11.0). This phase moves the UI.

## Releases

The phase is split so that each change can be checked, and reverted, on its own.

| Release | What changes | Checked by |
|---|---|---|
| **R1, Android 3.13.0** | Compose library upgrade only, inside `:app`: Compose BOM 2024.12.01 -> 2026.05.01 (Compose 1.7 -> 1.11.2, Material 3 1.3.1 -> 1.4.0), navigation-compose 2.8.5 -> 2.9.4, lifecycle-*-compose 2.8.7 -> 2.10.0. These are the Jetpack versions that Compose Multiplatform 1.11.1 resolves to on Android (measured in step 0). No code moves. | full Android before/after regression check |
| **R2, Android 3.14.0** | The adult UI moves to a new KMP module `:ui`, behind platform interfaces. No behaviour change, and versions stay as in R1. | the same regression check, against 3.13.0 |
| **I1, iOS build 1** | Xcode app, iOS storage, content, text-to-speech, bundled and downloaded audio. Speech recognition and recording are **off**: mic drills show a "Sắp có trên iPhone" note. | CI simulator smoke; installed on the iPhone 11 |
| **I2, iOS build 2** | iOS speech recognition, the recorder for the learner's own voice, mic drills on. | iPhone 11 device check |

The remaining UI batch B releases are renumbered 3.15.0 (Lộ trình, Luyện tập), 3.16.0 (Tiến bộ) and 3.17.0 (motion). They then change the shared UI once for both platforms.

## Scope on iOS (end of I2)

On iOS:

- Onboarding, placement and weekly tests.
- The four tabs: Hôm nay, Lộ trình, Luyện tập, Tiến bộ.
- Grammar, vocab (SRS), dictation, shadowing.
- IPA list and sounds (listen, speak, compare).
- Mini story, role-play, quick questions, Việt -> Anh.
- Accents, global English, personas.
- Email templates, without AI feedback.
- Error review, daily check.
- Settings (adult parts), adult profiles and switching.
- Light and dark themes, crash log.

Phase 4b, a later plan:

- AI tutor and AI feedback (LiteRT-LM on iOS; the spike proved it feasible).
- Phòng phát âm (ONNX Runtime; the spike proved it feasible).
- Kids mode.
- Home-screen widget, self-contained because free signing has no App Group.
- Study reminders.
- Backup export and import through the iOS file picker.

In 4a these features have no entry point on iOS. They are hidden, never shown broken (see "Features").

## Facts checked

Sources: 3.12.0 (afe39b0), branch `spike/ios`, and the step-0 experiment.

### UI code

`app/src/main/java/.../ui` has 29 files. Most screens reach the platform through the container, not through Android imports: Speaking.kt has 650 lines and 0 Android imports.

Platform call sites in `ui/`, by count (grep, 2026-12-12):

| Call | Count |
|---|---|
| `app.tts.speak` | 73 |
| `app.tts.stop` | 27 |
| `rememberListener` | 20 |
| `LocalContext.current` | 19 |
| `appScope` | 11 |
| `app.audio.stop` | 11 |
| `Toast.` | 10 |
| `EnglishDailyApp` | 10 |
| `hasMic` | 9 |
| `app.tts.speakLine` | 7 |
| `app.tutor.status` | 5 |
| `app.tutor.refresh` | 5 |
| `app.profiles.state` | 5 |
| `openUrl` | 4 |
| `app.tts.playAll` | 4 |
| `VoiceRecorder` | 4 |
| `Intent(` | 4 |
| `app.tutor.reload` | 3 |
| `app.tts.voicesFor` | 3 |
| `findActivity` | 3 |
| `app.tutor.feedback` | 2 |
| `app.audio.playAsset` | 2 |
| `openAppSettings` | 2 |
| `BuildConfig.VERSION_NAME` | 2 |
| `app.pron.*` | 1-3 each |

Calls that appear once:

- Tutor: `download`, `modelFile`, `emailFeedback`, `deleteModel`, `chat`, `backend`.
- TTS: `synthesizeToFile`, `preview`, `englishVoiceCountries`.
- Profiles: `update`, `setPin`, `clearPin`, `deleteProfile`.
- Backup: `restore`, `export`.
- Other: `playTatoeba`, `CrashLog.read`, `CrashLog.clear`, `BuildConfig.DEBUG`.

Other facts about the UI code:

- `AiStatus` (`ai/Tutor.kt:23`) is a sealed type in pure Kotlin. It is used by Speaking.kt:169, 299 and 527 (role-play, story, `TutorScreen`), Email.kt:125, and Settings.kt:165 and 391.
- `PronStatus` (`pron/PhonemeEngine.kt:27`) is used by Settings only (Pronunciation.kt has no reference).
- `Tts.playAll` and `Tts.speakLine` are extension functions on the Android class (Listening.kt:69, 82).

### MainActivity

`MainActivity.kt` holds logic that iOS also needs:

- It copies profile settings into the TTS: accent, rate, voice, pitch.
- It chooses the theme and decides `startOnboarding`.
- It provides `LocalApp` and `LocalProfileSwitcher`.
- It counts study time: `onResume`, a 60 s ticker and `onPause` call `progress.addSeconds`, and Home's goal ring reads that time.
- `switchProfile` saves the time, rebuilds the container and starts a new activity.

It also holds logic that stays Android-only: the kids branch (`KidsApp`, not a route), reminders, `WindowTheme`, edge-to-edge bar styles, `BikidWidget.refresh`.

### Content and storage

`ContentRepository(readText)` is already in `shared`. Content folders under `app/src/main/assets`:

| Folder | Size | Needed by |
|---|---|---|
| `content` | 1.8 MB | 4a |
| `accent` (human audio) | 5.1 MB | 4a |
| `kids` | 6.5 MB | 4b |
| `pron` | 3.5 MB | 4b |

`EnglishDailyApp.kt:63-65` parses all content at start-up.

`shared/iosMain` already has `createAppDb(path)` (bundled SQLite) and DataStore through okio paths. The directory must exist before the first call.

### Fonts and JVM-only code

The font is `res/font/bitter.ttf`, a variable font loaded with `FontVariation` weights 600 and 700.

JVM-only code in `ui/`:

- `java.time`: greeting, Progress chart, Settings dates.
- `String.format` with `%.1f`, `%.2f` and `%02d`: Settings, Onboarding, TabParts, Study, Common, ProgressTab.
- `toSortedMap`: ProgressTab.kt:106.
- `NavBackStackEntry.arguments?.getString`: AppNav.kt:128-168.

### Android Compose today

BOM 2024.12.01, navigation-compose 2.8.5, lifecycle-*-compose 2.8.7, activity-compose 1.9.3, material-icons-extended.

### The spike

`ios-spike/` used Compose Multiplatform 1.11.1 and Kotlin 2.3.20.

- It used only runtime, foundation and ui. It had no Material 3, navigation, resources, Room or SQLite.
- It built on `macos-15` with Xcode 26, with the project generated by XcodeGen.
- Its simulator step ran with `continue-on-error`, so it never gated the build.
- Its unsigned device IPA was installed on the iPhone 11 with Impactor on 2026-12-10.
- Its speech test was written in Swift: en-US, on-device only, with `contextualStrings`. With Dictation enabled it heard "scope creep" after 5194 ms.
- App Groups did not work under free signing.

### Compose Multiplatform version (measured in step 0)

| Compose Multiplatform | Its iOS klibs built with | On Android it needs | Result here |
|---|---|---|---|
| 1.13.0 (01 Dec 2026; Jetpack Compose 1.13.0, Material 3 1.5.0, navigation 2.10.0, lifecycle 2.11.0) | Kotlin 2.4.20, klib ABI 2.4.0 | compileSdk 37 and AGP 9.1 or later | Kotlin 2.3.21 cannot read the klibs ("KLIB resolver: Could not find"); with Kotlin 2.4.21 the Android build fails `checkDebugAarMetadata` (compileSdk 37, AGP 9.1) |
| 1.12.2 | Kotlin 2.3.20, ABI 2.3.0 | compileSdk 37 and AGP 9.1 (Jetpack Compose 1.12.1) | fails `checkDebugAarMetadata` |
| **1.11.1** | Kotlin 2.3.20, ABI 2.3.0 | compileSdk 36, AGP 8.13 (Jetpack Compose 1.11.2) | **builds**: `:ui:compileKotlinIosArm64`, `:ui:compileAndroidMain`, `:app:compileDebugKotlin` |

Decision: Compose Multiplatform **1.11.1** with Material 3 **1.9.0** (the latest stable Compose Multiplatform Material 3; Jetpack Material 3 1.4.0 on Android), navigation **2.9.1** (Jetpack navigation-compose 2.9.4 on Android), lifecycle **2.10.0-alpha06** (the version paired with 1.11; Jetpack 2.10.0 on Android), components-resources 1.11.1, material-icons-extended 1.7.3 (it publishes `uikitArm64`/`uikitSimArm64` variants; `Icons.Filled.Home` and `Icons.AutoMirrored.Filled.ArrowBack` compile for iOS).

Moving to Compose 1.13 needs the toolchain upgrade to Kotlin 2.4, AGP 9.1 and compileSdk 37. That is its own later release, after 4a, so this phase does not mix a toolchain migration with the UI move.

### Step-0 experiment (scratch branch `spike/p4-step0`, 2026-12-12)

- `:ui` with the versions above, the Bitter font in `composeResources/font`, `Theme.kt` moved with the font loaded through `org.jetbrains.compose.resources.Font` inside the theme composables. The generated accessor `Res.font.bitter` is an extension property and needs `import ...ui.res.bitter`.
- The navigation argument read `e.arguments?.read { getStringOrNull("id") }` compiles for Android and iOS.
- Windows builds pass (table above).
- macOS job `ios-step0.yml`: XcodeGen project linking the static `BikidUi` framework, simulator launch of a themed Material 3 card with a Bitter heading, an icon and a Room write and read (expects `BIKID ready room: cards=1`), plus an unsigned device build. Result, run 48886814968 (the first run 48885943866 failed on a missing `@OptIn(ExperimentalForeignApi)`; since then every iOS source is compiled on Windows with `:ui:compileKotlinIosSimulatorArm64` before a push):
  - framework links for the simulator and for the device (`Release-iphoneos/BiKid.app` built);
  - simulator log `BIKID ready room: cards=1` (Room 2.8.5 with bundled SQLite in `Application Support/BiKid`);
  - screenshot: the Material 3 card in the light theme, the Home icon, the Bitter heading with Vietnamese diacritics ("tiêu đề") rendered from `composeResources`, body text in the system font.
- Android: `:app:assembleDebug` and `:app:assembleRelease` (R8) build with `:ui` providing the theme (release APK 81.1 MB). On the emulator (fresh install, onboarding screen) both builds render pixel-identical to 3.12.0 below the status bar (`ImageChops.difference` bounding box only in the status bar row for release, `None` for debug after first-launch load); the Bitter headings come from `composeResources`. 0 crashes. Evidence: `docs/plans/evidence/p4s0/android-312-vs-step0-release.png` and `ios-simulator-step0.png`.
- macOS runner image: Xcode 26.3 (17C529); `$ANDROID_HOME=/Users/runner/Library/Android/sdk` already holds platforms android-34 to android-37.2, including android-36, so no `sdkmanager` step is needed. `ios.yml` asserts `test -d "$ANDROID_HOME/platforms/android-36"` instead (the step-0 workflow's `|| true` is not carried over).
- Settings the step-0 build needed, carried into the design: `androidLibrary { androidResources { enable = true } }` in `:ui` (Compose resources on Android), `compose.resources { packageOfResClass = "com.hoangnm27.englishdaily.ui.res" }`, `import ...ui.res.bitter` for the font accessor, `@OptIn(ExperimentalForeignApi::class)` on iOS interop, and `OTHER_LDFLAGS = -framework BikidUi -lsqlite3` in `project.yml`.

**Go / no-go: GO** with Compose Multiplatform 1.11.1 (decided 2026-12-12 on the measurements above).

## Design

### Modules

| Module | Contents | Targets |
|---|---|---|
| `:shared` (exists) | data, content, progress, profiles, backup, core logic | android, iosArm64, iosSimulatorArm64 |
| `:ui` (new, R2) | Compose Multiplatform: theme, components, adult screens, `App()`, `AppNav`, platform interfaces | android, iosArm64, iosSimulatorArm64 |
| `:app` (exists) | Android application: MainActivity and Android services; Android-only UI (kids, `TutorScreen`, `AiStatusCard`, Phòng phát âm, widget, reminders, backup pickers, WindowTheme, Settings Android sections) | android |
| `iosApp/` (new, I1) | XcodeGen project, Swift entry point, Info.plist, icon; links the static `:ui` framework `BikidUi` | iOS |

Swift calls only `MainViewController()`, so `:shared` is not exported to Swift.

### Versions

R1 uses Jetpack artifacts in `:app`: Compose BOM 2026.05.01 (ui 1.11.2, Material 3 1.4.0, material-icons-extended 1.7.x), `navigation-compose` 2.9.4, `lifecycle-runtime-compose` and `lifecycle-viewmodel-compose` 2.10.0, `activity-compose` 1.9.3 (unchanged). These equal what `:app` resolves once it depends on the step-0 `:ui` (`./gradlew :app:dependencies`, measured).

R2 switches `:ui` to the JetBrains coordinates of Compose Multiplatform 1.11.1 (versions above). On Android they resolve to the same Jetpack versions as R1, so R2 changes no library version; the R2 check compares `:app:dependencies --configuration releaseRuntimeClasspath` before and after.

Icons: `org.jetbrains.compose.material:material-icons-extended:1.7.3` (resolves and compiles for iOS in step 0).

### Platform interfaces

These live in `:ui/commonMain`. `LocalApp` will provide an interface instead of the Android `AppContainer`.

Step 1 builds the full member list by grepping `ui/` for `LocalContext|EnglishDailyApp|BuildConfig|android\.|app\.[a-z]+\.`. The list below covers every call in the table above.

```kotlin
interface AppServices {
    val profile: LearnerProfile
    val content: ContentRepository
    val prefs: Prefs
    val progress: ProgressRepository
    val backup: BackupRepository          // export/restore stay Android UI in 4a; the type is common
    val profiles: ProfileStore            // state, update, setPin, clearPin
    val speaker: Speaker
    val audio: AudioClips
    val ai: AiPort?                       // null on iOS in 4a
    val platform: Platform
    val scope: CoroutineScope             // outlives a screen: OnceSaver and settings writes (today appScope)
}
interface Speaker {                       // the part of today's Tts the common screens call
    val speaking: StateFlow<Boolean>
    var accent: String; var rate: Float; var voiceName: String; var pitch: Float
    val lastVoiceCountry: String          // read-only for screens (private set in Tts today)
    fun speak(text: String, slow: Boolean = false, voiceTag: String? = null, speaker: Int? = null, onDone: (() -> Unit)? = null)
    fun stop()
    fun voicesFor(country: String): List<VoiceOption>
    fun preview(name: String, text: String)
    fun englishVoiceCountries(): List<String>
}
// playAll and speakLine become extensions on Speaker (moved from Listening.kt unchanged).
interface AudioClips {
    fun playAsset(path: String, onDone: () -> Unit = {})
    suspend fun playTatoeba(enId: Long, onDone: () -> Unit = {}): Boolean
    fun stop()
}
interface AiPort {                        // what common screens call; download and model management stay in :app
    val status: StateFlow<AiStatus>       // AiStatus and AiSource move to :ui/commonMain unchanged
    suspend fun refresh()
    suspend fun feedback(question: String, answer: String, sample: String, level: String): String
    suspend fun emailFeedback(situation: String, email: String, level: String): String
}
interface Platform {
    val features: Features
    val versionName: String; val isDebug: Boolean
    fun listener(): SpeechListener        // start(onResult, onFail, expected), stop, cancel, destroy,
                                          // state, partial, level, onlineOnly, available(), lastError
    fun recorder(): VoiceRecorder         // start, stop, play, stopPlay, release, recording, playing, hasRecording()
    @Composable fun rememberMicPermission(onGranted: () -> Unit): MicPermission  // granted (synchronous), request()
    @Composable fun rememberStartupPermissions(onDone: () -> Unit): () -> Unit  // returns the launcher; Android
                                          // registers mic + notifications during composition, iOS asks mic + speech
    fun openAppSettings(); fun openUrl(url: String); fun shareText(text: String); fun toast(text: String)
    fun openSpeechSetup()                 // Android: TTS/voice settings intent; iOS: app settings
    fun crashLog(): String; fun clearCrashLog()
    suspend fun deleteProfile(id: Int)
}
data class Features(val tutor: Boolean, val pronLab: Boolean, val kids: Boolean, val widget: Boolean,
                    val reminders: Boolean, val backupFiles: Boolean, val speech: Boolean,
                    val offlineModelDownload: Boolean)
```

On Android:

- `AppContainer` implements `AppServices`.
- Today's `Tts`, `Listener`, `VoiceRecorder` and `AudioPlayer` implement the interfaces. Their bodies do not change, and they stay in `:app`.
- `Platform.toast` keeps Android's `Toast`, so R2 changes no behaviour.

On iOS, `IosContainer` and `IosPlatform` live in `:ui/iosMain`.

Settings.kt is split in two:

- Common sections: Học tập, Giọng đọc, Giao diện, Hồ sơ, Nhật ký lỗi, Giới thiệu.
- An Android slot, passed from `:app` as a `SettingsExtras` value. It holds the AI, pronunciation model, widget, reminder, backup and offline speech pack (`downloadOfflineModel`) sections, with their own sheets and confirm dialogs (today's `AI`/`PRON` sheet enum values and `DELETE_AI`/`DELETE_PRON` dialogs, Settings.kt:457-461, move with them):

  ```kotlin
  class SettingsExtras(
      val groups: @Composable ColumnScope.(openSheet: (key: String) -> Unit) -> Unit, // rows placed in Settings
      val sheet: @Composable (key: String, close: () -> Unit) -> Unit,              // sheet body for a key it owns
  )
  ```
  Common Settings keeps its own sheet enum for its own rows and forwards any other key to `extras.sheet`. iOS passes `SettingsExtras.None` (no rows).

The sheet primitives (`SettingsGroup`, `SettingsRow`, `SettingsSheet`) are common, so the Android sections look the same as today.

`TutorScreen` and `AiStatusCard` move from Speaking.kt to `:app`. In role-play and story, the AI feedback buttons show only when `app.ai != null`.

### Features

On Android, every feature is true. On iOS:

| Feature | I1 | I2 |
|---|---|---|
| `speech` | false | true |
| every other feature | false | false |

How screens use the flags:

- **Luyện tập:** `practiceSections(features)` leaves out the AI tutor and Phòng phát âm tiles.
- **Personas** (Personas.kt:99, `go("tutor?persona=")`): the "talk with" button is hidden when `!features.tutor`. The persona cards stay.
- **Email:** "AI góp ý" is hidden when `ai == null`.
- **Settings:** the Android slot is empty on iOS.
- **Profiles:** the "Bé ..." age choices are hidden when `!features.kids`.
- **Onboarding:** the reminder-hour row and the notification wording are hidden when `!features.reminders`. The Google speech wording shows only on Android.
- **No speech** (`!features.speech`, I1 only). Today a denied mic shows `MicBlockedNotice` plus the typed fallback (Common.kt:348, 359); "Bỏ qua" exists only in the placement test (LevelTest.kt:157). So in I1:
  - `MicButton` draws no mic. Where typing is allowed (the default) it opens the existing "Gõ câu trả lời tiếng Anh" field at once, with the note "Trên iPhone bản này chưa nhận giọng nói, hãy gõ câu trả lời." Typed answers go through `onResult` exactly as today's typed fallback.
  - `MicButton` gets `onUnavailable: (() -> Unit)? = null`. The three common mic-only drill sites (`allowTyping = false`) pass it and show a "Bỏ qua" button that moves on without logging a score: vocab speak step (Study.kt:544), IPA sound speak (Pronunciation.kt:205), shadowing (Pronunciation.kt:392). The daily check (Misc.kt:247) leaves its pronunciation item out of the check when `!features.speech`.
  - Placement in I1: speaking items use the typed field, scored as today's typed fallback, so the CEFR is not lowered by skipped items. Typed answers have `latencyMs = 0` and so miss the 15-point speed bonus (`latencyMs in 1..2500`, LevelTest.kt:73): an I1 placement can come out slightly lower than a spoken one. After I2 the learner is offered a placement retake by voice (the existing "Làm lại bài kiểm tra" entry).
  - Listening, reading and tap-based steps work normally.

Routes: Android alone registers `tutor`, `pronlab` and their related routes, through `AppNav(extraRoutes: NavGraphBuilder.(go, back) -> Unit)`. The kids app is not a route; it stays in MainActivity's branch.

### Common app root

A new `@Composable fun App(services: AppServices)` in `:ui` takes over from MainActivity:

- the TTS settings effect;
- the theme choice, through `EnglishDailyTheme(darkMode)`;
- `startOnboarding`;
- the `LocalApp` provider;
- `AppNav(startOnboarding, extraRoutes)`.

`MainActivity.setContent` keeps the kids branch, reminders, `WindowTheme` and bar styles, and calls `App()` for adults.

On iOS:

- `MainViewController()` returns `ComposeUIViewController { IosRoot() }`.
- `IosRoot` holds the current `IosContainer` in state and wraps `App` in `key(container.profile.id)`.
- Profile switching stays a root concern: `LocalProfileSwitcher` is provided by the root (MainActivity on Android, which keeps today's `resumedAt`, `startActivity`, `finish()` code; `IosRoot` on iOS). On iOS the switcher saves the time through `IosSessionClock`, builds the next container and sets it. That gives a new composition and a new back stack, as the new activity does on Android.

### Study time on iOS

`IosSessionClock` in `iosMain` applies MainActivity's rules, so Home's ring and the streak count iOS time:

- It observes `UIApplicationDidBecomeActiveNotification` and `UIApplicationWillResignActiveNotification`.
- It runs a 60 s ticker while the app is active.
- It caps a session at 3 h.
- It saves the time to the container that was active when the session started.

The constants and the "save before switch" rule live in a common `SessionClock` class in `:ui/commonMain`. The class takes a `now` parameter, so a host test covers it. Android keeps its MainActivity code in R2 and may adopt the class later.

### Replacing JVM-only code in common

| Today | Common replacement |
|---|---|
| `LocalTime.now().hour` (greeting) | `greetingFor(hour)` + the current hour from `kotlinx.datetime` |
| `java.time.LocalDate` | `kotlinx.datetime.LocalDate` (`fromEpochDays`, `plus`) |
| `"%.1f"`, `"%.2f"` | `fmtDecimal(x, digits, sep = decimalSeparator())`. `expect fun decimalSeparator(): Char` reads `DecimalFormatSymbols.getInstance()` on Android and `NSLocale.currentLocale.decimalSeparator` on iOS, so the output still follows the phone's locale. |
| `"%02d"` | `toString().padStart(2, '0')` |
| `toSortedMap()` | `entries.sortedBy { it.key }` |
| `e.arguments?.getString(k)` | the navigation 2.9 `SavedState` read, `e.arguments?.read { getStringOrNull(k) }` (compiles for Android and iOS in step 0) |
| `System.currentTimeMillis()` | `nowMillis()` (in `shared`) |
| `Toast` | `platform.toast` |
| `ClipboardManager` | Compose `LocalClipboardManager` (1.11; if it reports deprecated, `LocalClipboard`) |
| `HapticFeedbackConstants` | Compose `LocalHapticFeedback` |
| `R.font.bitter` | `Res.font.bitter` (Compose resources), loaded inside the theme composables |
| `LocalContext` + intents | `platform.openUrl`, `openAppSettings`, `shareText`, `openSpeechSetup` |

### iOS app

**Project.** `iosApp/project.yml` (XcodeGen) defines the app target "BiKid":

- bundle id `com.hoangnm27.bikid`;
- deployment target iOS 17, the version the spike ran on;
- iPhone only, portrait.

`Info.plist`:

- `NSMicrophoneUsageDescription` and `NSSpeechRecognitionUsageDescription`, in Vietnamese;
- `CFBundleDisplayName`: "BiKid's English";
- `CFBundleShortVersionString` = `MARKETING_VERSION`, which CI passes from `versionName` in `app/build.gradle.kts`. `IosPlatform.versionName` reads `CFBundleShortVersionString`.

The icon comes from the Android launcher artwork.

**Content.** A build phase copies `app/src/main/assets/content` and `accent` into the bundle as folder references, so git holds no second copy. `ContentRepository` reads from `NSBundle.mainBundle.pathForResource`.

**Storage.** `Application Support/BiKid/` is created at start and excluded from iCloud backup. It holds the profile databases (`createAppDb(path)`), the DataStore files and `profiles.json`.

**Start-up.** The app parses every content file, as Android does, then logs `BIKID ready content=<files> home=<0|1>`.

**Text-to-speech (I1).**

- `AVSpeechSynthesizer`. Its delegate is weak, so the delegate object is held in a property.
- Voices: en-GB by default, en-US, and the other English voices for "Nhiều nước".
- Rate: Android's 0.5-1.5 factor times `AVSpeechUtteranceDefaultSpeechRate`, clamped to the minimum and maximum constants.
- `onDone` is called on the main queue.

**Audio (I1).**

- Bundled mp3 plays through `AVAudioPlayer`, with a strongly held delegate.
- Tatoeba audio downloads through `NSURLSession` into Caches. If the download fails, the app falls back to TTS, as on Android.

**Audio session.**

- When a drill screen with a mic opens, the app sets one `.playAndRecord` session with `.defaultToSpeaker` and `.allowBluetoothA2DP`. Elsewhere it uses `.playback`.
- On an interruption (`AVAudioSessionInterruptionNotification`), listening and speech are cancelled. They restart only on the next tap.

**Speech recognition (I2).**

- `SFSpeechRecognizer(locale = en-US)`. Android also recognises en-US whatever the accent (Voice.kt:409).
- `requiresOnDeviceRecognition = true` when `supportsOnDeviceRecognition` is true. Otherwise the network recognizer is used and `onlineOnly` is true.
- Partial results are requested. When none arrive, only the final text is used.
- `contextualStrings` come from the drill's `expected` text.
- An `AVAudioEngine` input tap feeds the recognizer. The RMS of each buffer drives `level`.
- Latency is the time from start to the first buffer whose RMS is above a threshold, calibrated in step I2. This replaces Android's `onBeginningOfSpeech` and measures the same thing.
- Recognition stops after 2 s of silence, or after 15 s.
- Authorisation callbacks hop to the main queue.
- `MicPermission.request()` asks for the microphone, then for speech recognition. It counts as granted only when both are granted.

**Recorder (I2).** `AVAudioRecorder` records m4a into Caches; `AVAudioPlayer` plays it back.

**Crash log.**

- `setUnhandledExceptionHook` writes the throwable and its stack to `Application Support/BiKid/crash.txt`.
- The common Settings row "Nhật ký lỗi" shows the log and offers Copy and Share.
- CI keeps the framework dSYM as an artifact for symbolication.
- The hook catches Kotlin exceptions only; a native or Objective-C crash (an AVFoundation fault, for example) bypasses it. For those the fallback is the phone's own crash report (Settings -> Privacy & Security -> Analytics Data -> `BiKid-*.ips`), symbolicated with the CI dSYM.

**Interop.** All iOS calls go through Kotlin/Native platform interop: `platform.AVFAudio`, `platform.Speech`, `platform.Foundation`, `platform.UIKit`. Swift holds only the entry point. If an interop call proves impractical in I1 or I2, the fallback is a small Swift class behind a Kotlin interface, set at start from Swift. The spike used that pattern for its device tests.

### Build and install

**Workflow.** `.github/workflows/ios.yml`.

It runs on `workflow_dispatch`, and on pull requests and pushes that touch any of:

- `shared/`, `ui/`, `iosApp/`;
- `app/src/main/assets/content/`, `app/src/main/assets/accent/`;
- `*.gradle.kts`, `gradle/`;
- the workflow itself.

Runner setup:

- `macos-15`, with the newest `Xcode_26*` selected, as in the spike.
- JDK 17 and XcodeGen.
- The image's Android SDK (platform 36 present, measured in step 0), checked with `test -d "$ANDROID_HOME/platforms/android-36"`; the KMP Android targets need it at configuration time.

Steps:

1. Run `./gradlew :shared:iosSimulatorArm64Test :ui:iosSimulatorArm64Test`.
2. Build for the simulator, install and launch. Wait up to 90 s for `BIKID ready content=<n>`, where the workflow computes `n` as `find app/src/main/assets/content -name '*.json' | wc -l`; fail without it or on a different `n`.
3. Launch a second time with the argument `-seedOnboarded YES`, a debug-only hook that marks the profile as onboarded. Wait for `home=1` and take a screenshot. Upload both screenshots.
4. Build the unsigned device app and pack it as `BiKids-English-<version>-ios.ipa`. Upload the IPA and the dSYM as artifacts, kept for 14 days.

**Installing on the iPhone 11.**

1. Download the IPA with `gh run download`.
2. Remove the spike app from the phone first. A free account allows 3 sideloaded apps and 10 app ids per 7 days.
3. Install with Impactor portable (a local folder), using the secondary Apple ID over USB.
4. The phone needs Developer Mode on and the developer profile trusted. The spike already set both on this phone; the device check confirms them.

The installed app expires after 7 days. Re-signing the same IPA, or a newer one, keeps the data.

**Android CI.** `ci.yml` adds the `:ui` host tests and `:ui:compileKotlinIosArm64`. The compile runs on Linux and does not link.

## Steps

### 0. Experiment

Runs in a scratch worktree, with a scratch branch for the macOS job.

Android:

1. Add `:ui` with Compose Multiplatform 1.11.1.
2. Move `theme/` (except `WindowTheme`), with the font in `composeResources`.
3. Build `:app:assembleDebug` and `:app:assembleRelease` (R8).
4. Install both on the emulator. Check that the Bitter headings render, by screenshot against 3.12.0.

iOS: a scratch workflow links the static framework (`:ui` + `:shared` + bundled SQLite + Material 3 + navigation + resources). It then launches a minimal `ComposeUIViewController` in the simulator showing a themed Material 3 card with a Bitter heading, a Material icon, and a Room write and read. The job fails if `BIKID ready` is missing.

Record in this plan:

- the Jetpack versions for R1;
- whether the icons resolve;
- the navigation argument API;
- the deprecations the code hits under Compose 1.11 / Material 3 1.4 (listed during R1 from the compiler warnings);
- the Android SDK setup that works on the macOS runner.

Go or no-go before R1, recorded in Facts.

### R1 (3.13.0)

Bump the Jetpack versions in `:app` and fix the deprecations. Then version, CHANGELOG, regression check, PR, release.

Result (2026-12-12, emulator Pixel 7 API 34, 3.12.0 and 3.13.0 on the same data, `install -r`):

- Compiler deprecations under Compose 1.11 / Material 3 1.4: three filled icons (`MenuBook`, `OpenInNew`, `LibraryBooks`) now use their `AutoMirrored` versions. `TabRow` (Accents.kt) and MediaPipe `LlmInference` stay deprecated, unchanged from 3.12.0.
- Material 3 1.4 draws outlined button labels in onSurfaceVariant instead of primary. That turned every outlined button grey (answer options, "Câu trước", "Đặt PIN", ...). All 30 calls now pass `appOutlinedColors()` (label in primary), and `OutlinedButtonColorTest` keeps new calls from missing it. With the fix, the placement test screens match 3.12.0 to the pixel.
- Remaining pixel shifts: the onboarding name field is 2-3 px taller, so the rows below it move down by that much. No other screen differs beyond random content (questions, sentences, minutes studied) and scroll offset.
- Checked: about 55 screens (tabs, Settings and its sheets, lessons, practice screens, profiles, kids home and the card game), onboarding on a fresh install, dark theme with font scale 1.3 on Home, Settings and a lesson, process death in a lesson (comes back to the lesson start in both builds), the exit dialog, 0 FATAL. Evidence: `evidence/p4r1/`.

### R2 (3.14.0)

1. Add the `:ui` module and the interfaces. `AppContainer` implements them and `LocalApp` is typed as `AppServices`. Android builds; no screen has moved yet.
2. Move `theme/` (except `WindowTheme`), `components/` and the font to `:ui`. Replace JVM-only code as in the table.
3. Move the adult screens in three groups: tabs and onboarding; lessons; practice, profiles and settings. Build and test after each group.
   - `TutorScreen`, `AiStatusCard` and the Settings Android slot go to `:app`.
   - `kids/`, `PronLab` and `WindowTheme` stay in `:app`. `Pronunciation.kt` moves whole: it has no `app.pron` reference (grep); `app.pron.*` is used only by PronLab.kt and the Settings pronunciation section, both Android-side.
4. Add `App()` and `AppNav(extraRoutes)`, and slim MainActivity. Then version, CHANGELOG, regression check, PR, release.

Result (2026-12-12, emulator Pixel 7 API 34, 3.13.0 and 3.14.0 on the same data, `install -r`):

- 71 screens compared pixel by pixel (status bar cropped): 57 are identical. The 14 that differ are the same screens shifted by a few pixels of scroll, a sheet or dialog caught at a slightly different point of its open animation, or random content (quick question, Việt -> Anh sentence, the practice grid scrolled to another row). Side-by-sides for the largest: `evidence/p4r2/`, full list `evidence/p4r2/diff-3.13-vs-3.14.txt`.
- Checked as in R1: onboarding on a fresh install, the four tabs, Settings with every sheet and dialog, lessons, practice screens, profiles and the PIN gate, kids home and the card game, dark theme with font scale 1.3, process death in a lesson, the exit dialog. 0 FATAL in both runs.
- Tests: 87 app unit tests and 7 `:ui` tests (shared logic on JVM, source scans) pass; `:ui` compiles for iOS; lint 0 errors. The release classpath keeps every androidx version of 3.13.0; only the JetBrains Compose Multiplatform wrappers are new.
- Differences from this plan, all deliberate:
  - The voice still goes through `app.tts` (the `Speaker` interface keeps that name), so screens did not need renaming.
  - `SettingsExtras` has more slots than planned (rows inside the voice and look groups, extra groups after them, sheets, dialogs and an overlay), because the Android-only rows sit inside existing groups, not only below them.
  - On iOS, vocab cards get no "Bỏ qua" under the typed field: the card's own buttons already move on.
  - `routeFor(route, features)` sends "tutor" to quick questions and "pronlab" to the IPA sounds when the feature is off, for every `go` and `goNext`; a source-scan test keeps new calls gated.
  - Local builds ran on JDK 21 (JetBrains Runtime) because JDK 17 was removed from the build laptop; CI stays on Temurin 17.

### I1

1. In `iosMain`: `IosContainer`, `IosPlatform`, `IosSessionClock`, TTS, audio, the crash hook, storage and content.
2. Add `iosApp/` and `ios.yml`. CI must be green, including the smoke.
3. Install on the iPhone 11 and run device-check items 1-5 without speech.

Result (2026-12-12, iPhone 11, iOS 27.2.1, sideloaded with Impactor and a free Apple ID; driven over go-ios and WebDriverAgent):

- CI run 48914275305: shared UI tests on the simulator, simulator launch logs `BIKID ready content=13 home=0`, unsigned device IPA (27.6 MB).
- Item 1: the app installs and opens on onboarding with the Bitter heading.
- Item 2: name typed, track "Mua hàng, nhà cung cấp" chosen, all 50 placement questions answered or skipped, the speaking questions show the typed field with the iPhone note, result A1.
- Item 3: grammar lesson with feedback and the exit dialog; vocab session of 5 words (review date 15/12); the "Nghe" button speaks through the built-in speaker (syslog: BiKid TextToSpeech audio queue started); a bundled accent clip plays (button turns into "Dừng", audio session active).
- Item 4: Settings opens; the UK voice list shows male and female voices; theme Sáng applies and is kept; the rate shows "0,90x" with the phone's decimal comma; "Nhật ký lỗi" stays hidden while there is no crash, as on Android.
- Item 5: after a kill and relaunch, Home keeps 11 minutes, streak 1, 40 XP and the finished vocab task.
- AI tutor and Phòng phát âm are not shown in Luyện tập.
- Found and fixed in the next build (`fix(ios)` commit): black bars under the status bar and home indicator (the SwiftUI host ignored only the keyboard safe area), the left-edge back swipe did not leave Settings in an automated swipe (PlatformBackHandler now uses the common BackHandler; to confirm by hand), and eight genderless "Giọng 1-8" UK voices (Eloquence and novelty voices are now filtered; inferred from the missing gender, to confirm on the phone).
- The audio session is activated on the main thread (an AVAudioSession performance fault in the syslog); harmless, to move off the main thread later.
- Evidence: `evidence/p4i1/`.

### I2

1. Add the speech listener, recorder, audio session and permissions. Set `Features.speech = true`.
   - Done in code (2026-12-12): `IosListener` (SFSpeechRecognizer en-US, on-device when supported, partial results, `contextualStrings`, AVAudioEngine tap with RMS level, latency to the first loud buffer, 2 s silence / 8 s no speech / 15 s cap), `IosRecorder` (m4a in Caches, AVAudioPlayer playback), `IosMic` (microphone then speech authorisation), a play-and-record session while listening, cancellation on audio interruptions and when the app resigns active. The mic-blocked and online-only notes moved behind `Platform` so iOS shows its own wording. The silence threshold (RMS 0.02) is a first guess to calibrate on the phone.
2. CI, install, then the full device check. Record the results in this plan.

**I2 Result (2026-12-12, iPhone 11, iOS 27.2.1, build 3.14.0 (3) from CI run 48930986165).** Evidence in
`docs/plans/evidence/p4i2/`.

- CI: the first device Release build ran out of Java heap in `linkReleaseFrameworkIosArm64` at 4 GB. The iOS workflow
  now stops the earlier Gradle daemon and gives the device step 5 GB; simulator tests, the simulator smoke test
  ("BIKID ready content=13 home=0") and the unsigned IPA then passed.
- Install over the I1 build kept the profile, streak, XP and finished vocab.
- Permissions: the first mic tap asks for the microphone, then for speech recognition, each with the Vietnamese
  usage text. Listening starts after both are allowed.
- Recognition with a real voice: "Was Nam a tester?" came back as "What's the name a tester", reaction 1.4 s; the
  answer was scored and the sample sentence shown. The engine stopped about 2 s after the speech ended, as designed.
  The same check in airplane mode also returned text, so on-device recognition works on this phone.
- A synthetic voice from the laptop speaker was not heard: no buffer passed RMS 0.02 and the recognizer returned
  nothing, so the 8 s no-speech message appeared. A real voice at normal distance passed it, so 0.02 stays.
- Recorder: "Thu âm" records, "Dừng" stops, "Giọng mình" plays the recording back (an output audio queue starts).
- Voices: the English list shows "Mặc định", Nam 1, Nam 2, Nữ 1; the eight genderless voices are gone.
- The left-edge back swipe from Settings returns to Home (checked by hand).
- No crash in the syslog for the whole session (one process from launch to the end).
- Seen, not changed: Home showed "239 trên 30 phút" today. The app had stayed open in front on the test phone since
  the morning check, and the study clock counts time in front as Android does. The 3-hour cap applies to one
  unsaved stretch only; the minute ticker saves every minute, so a long stay in front keeps counting.
  Whether to stop counting after a long idle stretch is a product question for both platforms, not an iOS defect.

## Tests

### Moved tests

- Tests that read source files stay JVM tests: `HomeLayoutTest`, `SettingsLayoutTest`, `TypeScaleTest`, `ThemeContrastTest`, `LessonLoopTest`, and the other `app/src/test` files that read sources. Their file paths change to `ui/src/commonMain/...` where the code moved.
- Tests that import `:ui` internals (`rateSummary`, `reminderTime`, `practiceSections`, `appTypography`, `pillarColor`) move to `ui/src/androidHostTest`, which can see `:ui` internals and read files.
- Tests of `WindowTheme` and MainActivity stay in `app/src/test`.
- Source scans cannot pass vacuously after the move: a helper `uiSources()` (one copy in each test source set, `app/src/test` and `ui/src/androidHostTest`, 10 lines) returns the files of both trees (`app/src/main/java/.../ui` and `ui/src/commonMain/kotlin/.../ui`) and each test asserts its tree is non-empty and that the file it inspects exists. `HomeLayoutTest` (today scans `app/.../ui` at lines 13 and 31) scans both trees. `SettingsLayoutTest` builds the route set from the union of `AppNav.kt` and the Android `extraRoutes` file (today AppNav alone, line 27), and each Settings string check (lines 47, 73) names the file that holds that string after the split (common Settings.kt or the `:app` extras file).
- `AppTypography` becomes `appTypography(display: FontFamily)`. `TypeScaleTest` calls it with `FontFamily.Default`.

### New common tests

These go in `:ui/commonTest` and run on the JVM host and, in CI, on the iOS simulator.

`fmtDecimal`:

| Input (value, digits, separator) | Expected |
|---|---|
| (2.5, 1, '.') | "2.5" |
| (2.5, 1, ',') | "2,5" |
| (3.14159, 2, '.') | "3.14" |
| (12.0, 1, '.') | "12.0" |
| (0.0, 1, '.') | "0.0" |
| (-1.25, 1, '.') | "-1.3" |

The last row uses `String.format`'s HALF_UP rounding. An androidHostTest checks it against `String.format(Locale.US)`.

`greetingFor(h)` at hours 4, 5, 10, 11, 17, 18 and 23, with the expected strings copied from HomeTab.

`SessionClock`:

- resume, tick and pause add up;
- a session is capped at 3 h;
- a profile switch saves the time to the old container;
- a pause after a switch does not save the time twice.

`practiceSections`:

- with every feature false, the list has no `tutor` or `pronlab` route;
- with every feature true, the list equals today's.

### New source-scan tests

In `ui/src/androidHostTest`:

- Common code names the routes `tutor` and `pronlab` only inside `extraRoutes`, or behind `features.tutor` or `features.pronLab`.
- No file in `ui/src/commonMain` imports `android.`, `java.` or `androidx.activity`.

### Instrumented tests

On the emulator with `am instrument`, as in 3.11.0: `DataLayerTest`, `MigrationTest`.

## Android regression check (R1 and R2)

On the emulator, coordinated with the Fitness App session. R1 compares 3.12.0 with 3.13.0; R2 compares 3.13.0 with 3.14.0. Each pair runs on the same data, upgraded with `install -r`.

Before and after screenshots:

- The four tabs.
- Settings and each of its sheets.
- A grammar lesson with feedback, a vocab session, a dictation.
- Shadowing with the mic, mini story, role-play with the AI button.
- Quick questions, Việt -> Anh, an IPA sound.
- The entries to Phòng phát âm and the AI tutor.
- The kids home and one kid activity.
- Profiles and the PIN gate.
- Onboarding on a fresh install.

Also checked:

- Font scale 1.3 and the dark theme on Home, a lesson and Settings.
- Process death: open a lesson, send the app to the background, run `am kill`, reopen. The lesson and its step come back as in the "before" build.
- The back gesture and dialogs.
- 0 FATAL.

Pass means the same content, layout and behaviour. Pixel shifts from Material 3 1.4 / Compose 1.11 are listed with screenshots and do not fail the check; any change in behaviour does.

## iPhone 11 device check

The learner holds the phone, takes screenshots on it and sends them over. Items 1-5 run on I1; all items run on I2.

1. **Install:** Developer Mode is on, the profile is trusted, and the app opens. On I2, the permission prompts are in Vietnamese.
2. **Onboarding and placement:**
   - I1: tap answers and typed speaking answers.
   - I2: two spoken answers, one with Dictation on and the phone offline, one online.
3. **Lessons:** a grammar lesson and a vocab session, with TTS in en-GB; a dictation with the bundled human audio. On I2 also one shadowing sentence, quick questions with the mic, and Việt -> Anh.
4. **Settings:** the voice list (UK and US voices on the phone), the rate, theme Sáng / Tối / Theo máy, and the Nhật ký lỗi row.
5. **Study time and data:** study for 2 minutes and Home's ring shows at least 2. Kill the app and reopen it: progress, streak and settings are kept.
6. **Profiles:** create a second adult profile, switch to it and back. The data stays separate.
7. **Navigation:** the tabs and the edge-swipe back work. No 4b entry point is visible: AI tutor, Phòng phát âm, kids, widget, reminders, backup.
8. **Crashes:** the app runs through the whole list. If it crashes, the learner opens Settings -> Nhật ký lỗi, taps Copy and sends the text.

## Risks

| Risk | Handling |
|---|---|
| Compose 1.11 or Material 3 1.4 changes Android behaviour | R1 ships alone with the full regression check. Rollback is a 3.13.1 built from the revert; there is no data or schema change. |
| The move breaks something | R2 changes no versions and no behaviour, and gets the same regression check against R1. |
| A library does not link for iOS | Step 0 links and launches in the simulator on macOS. Fallback: icon sources copied as `ImageVector`. |
| Lifecycle 2.10.0-alpha06 on iOS is a pre-release (the version paired with Compose Multiplatform 1.11; Jetpack 2.10.0 stable on Android) | The only lifecycle call in `ui/` is `LifecycleResumeEffect` (Common.kt:409) inside `rememberMicPermission`, which becomes Android `Platform` code. So `:ui` commonMain does not declare lifecycle; it reaches iOS only transitively through navigation. Any iOS problem shows in I1's device check. |
| Compose Multiplatform 1.11 is two minor versions behind 1.13 | Measured blocker for 1.12/1.13 is the toolchain (Kotlin 2.4, AGP 9.1, compileSdk 37); a later toolchain release moves to 1.13 for both platforms at once. |
| Kotlin/Native interop with AVFoundation or Speech is awkward (delegates, blocks, threading) | Strongly held delegates and main-queue hops are in the design. Fallback: a Swift class behind a Kotlin interface. Speech comes in I2, separate from I1. |
| iOS speech behaves differently: offline needs Dictation, partial results vary, time limits | en-US recognition, `contextualStrings`, a 15 s cap, and the network fallback with `onlineOnly`. Settings on iOS states that offline recognition needs Dictation. |
| Free signing expires every 7 days | The user is told. Re-signing with Impactor keeps the data. A paid account stays the fallback. |
| IPA size | Measured in I1. 4a leaves out the kids and pron assets. |
| macOS CI minutes | Path filters, and concurrency that cancels older runs on the iOS workflow. The personal repo's free minutes are watched from step I1. |

## Rollback

Android: a release is reverted by the next patch release, built from the revert. No data or schema change happens in this phase.

iOS: delete the app. Nothing else depends on it.
