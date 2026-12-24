# BiKid's English

An offline Android app for improving English a little every day, with the main weight on speaking and reaction speed. The learning path follows the free self-study roadmap from the Handsome English reel "Lấy lại gốc rễ từ đầu": pronunciation and IPA first, then intonation through shadowing, grammar, vocabulary with spaced repetition, listening through dictation, and speaking through stories and role-plays.

The course runs from A1 to C1. The UI is in Vietnamese and the learning content is in English. Everything runs on the phone. The only network use is opening YouTube videos, downloading the optional AI model, and the optional offline speech model. One exception depends on the phone: speech recognition uses the phone's recognizer, and when the phone has no offline English speech pack, that recognizer (Google's) sends the audio to its online service. The app then shows a notice under the microphone; installing the offline pack in Settings -> Micro và nói keeps speech on the phone.

## The roadmap and how the app follows it

| Stage in the video | Source named in the video | In the app (A1-A2) |
|---|---|---|
| 1. Pronunciation (IPA) | Rachel's English (US), English with Lucy (UK) | 44 IPA sounds with example words, record-and-compare, links to the matching videos |
| 2. Intonation | English Singsing (shadowing) | 36 shadowing sets: listen to one sentence, pause, repeat, compare with your recording |
| 3. Grammar | Essential Grammar in Use (book) | 40 lessons with explanations and 320 exercises (multiple choice, fill in, word order) |
| 4. Vocabulary | English Vocabulary in Use Elementary (book) | 30 topics x 15 words with IPA, examples and spaced repetition at 3 days, 1 week, 2 weeks, 3 weeks, 1 month |
| 5. Listening | Tactics for Listening (Basic) (book), dictation | 24 units in the 5-step method from the video: read the script, listen, write sentence by sentence, compare, rewrite what was wrong |
| 6. Speaking | A.J. Hoge, Effortless English (book) | 10 mini stories with fast question chains, 20 work and life role-plays, 80 quick-reaction questions |

The video targets learners rebuilding their basics, so its sources stop at elementary level. B1 to C1 follow the next books in the same series and two free channels:

| Pillar | B1 | B2 | C1 |
|---|---|---|---|
| Grammar (20 lessons per level) | English Grammar in Use (Intermediate) | English Grammar in Use (Intermediate) | Advanced Grammar in Use |
| Vocabulary (15 topics x 15 words per level) | Vocabulary in Use Pre-intermediate & Intermediate | Vocabulary in Use Upper-intermediate | Vocabulary in Use Advanced |
| Listening (12 units per level) | Tactics for Listening (Developing) | Tactics for Listening (Expanding) | meetings, talks and podcasts; BBC Learning English |
| Speaking (10 role-plays, 5 mini stories, 30 quick questions per level) | Effortless English method | Effortless English method | Effortless English method |
| Intonation (10 shadowing sets per level) | Rachel's English | Rachel's English | Rachel's English |

From B2 the role-plays add meetings, negotiation, feedback, incident calls and interviews.

## Talking with people from many countries

Most people who speak English today are not native speakers, so the app has a section for international communication on top of the roadmap. The choices come from published research, and the evidence for each is stated as it is:

- **Global communication lessons (14, A2 to C1).** Checking understanding, asking someone to repeat or slow down, paraphrasing, avoiding idioms and slang, numbers and dates that are easy to mishear, time zones, polite disagreement across cultures, and video calls with unstable audio. Each lesson has a short reason, tips, phrases with audio and a matching role-play. They follow the English as a Lingua Franca communication strategies; the narrower Lingua Franca Core pronunciation list (Jenkins 2000) is used only as background, because the evidence behind it is thin.
- **Many voices.** Settings -> Giọng đọc has a "Nhiều nước" accent option that rotates the English voices installed on the phone (US, UK, Australia, India and others where available). Training with many speakers has strong support: a 2025 meta-analysis of 79 studies found a large effect (g = 0.92). The app can only use voices the phone already has.
- **Real voices from many countries.** "Nghe nhiều giọng" plays 40 people from the UK, Pakistan, India, Nigeria, Australia, the US, the Philippines, Singapore, Ireland and Vietnam reading the same paragraph (Speech Accent Archive), with a guess-the-country quiz. In the Vietnamese -> English drill, 1,033 sentences also have a human recording (Tatoeba user CK).
- **Colleagues from other countries.** Six personas (UK, Pakistan, India, Australia, Nigeria, USA) with culture tips, phrases in that country's voice, two role-plays each, and a free AI chat that corrects your last line and answers in character.
- **Pronunciation Lab.** Say a sentence and see which sounds were right or wrong, phone by phone, with the three to fix first and a tip in Vietnamese. An open phoneme model trained on learners' speech runs on the phone (357 MB, downloaded once on request). It also has minimal pairs (think/sink, ship/sheep, light/right...) and an intonation line against the model voice. See docs/adr/0006-phoneme-scoring.md for how it scores and how well it separates native and Vietnamese speakers.
- **Home-screen widget.** A manga-style panel with the BiKid mascot: day streak, phrase of the day and a "Học tiếp" button. Add it from Settings -> Thêm widget ra màn hình chính or from the launcher's widget list.
- **Shadowing** stays central: a 2024 review of 44 studies found gains in fluency and prosody.
- **Vietnamese -> English reaction drill.** 1,594 short sentence pairs (A1 to B1) from Tatoeba. The app shows the Vietnamese, you say the English, and it compares your answer with the reference sentence and keeps misses in the error notebook. Pairs were kept only when the Vietnamese translator declares native Vietnamese on Tatoeba, nobody rated either sentence negatively, and a meaning check found them equivalent (206 of 1,800 removed). A hand check of 100 kept pairs found no wrong meanings and about 3 odd but correct sentences.
- **Free sources for real listening**, linked from the Sources screen: ELLLO (speakers from many countries), VOA Learning English, British Council LearnEnglish, Cambridge, EngVid, Easy English, Speak English with Vanessa, Culips and TED. These are links only; TED and BBC content cannot be bundled.

The books are copyrighted, so they are not included. The lessons are original content written to the same syllabus, and the Sources screen in the app links to every source.

## Features

- Placement test (45 questions + speaking prompts, A1 to C1) that gives a CEFR estimate per skill, and a weekly re-test.
- Work email templates with key phrases, read aloud, and a box to write your own that the AI tutor comments on.
- Learning tracks: pick the fields you use English for (16 jobs, from IT and QA to healthcare, sales or hotels, or "daily life only"). The daily plan and the course lists then favour that content, and the AI tutor knows your field. Daily-life and general workplace lessons stay in every track.
- A daily plan of about 30 minutes at your level: it starts at the level from the test, moves up when that level runs out, and only then goes back to lower levels. A lesson finished today stays ticked on today's plan.
- Level-up: when 80% of your level's lessons are done, Home offers a test to move up. You can also set the level by hand in Settings -> Cấp độ đang học, and every course list has level filters so lower levels stay one tap away.
- A daily check of 5 mixed items (vocabulary, grammar, dictation, speaking, pronunciation) with a score history chart.
- Reaction time on every spoken answer, from tapping the mic to the first sound of your voice. Answers over the threshold (5 s by default) count as hesitation.
- An error notebook: wrong answers come back in an error review session until you get them right.
- Export and import of all progress as one JSON file (Settings -> Xuất ra file / Nhập từ file), plus Android backup of progress and settings.
- An offline AI tutor (Qwen2.5-1.5B-Instruct) for free conversation on work and life topics. It corrects each sentence ("Better: ...") and keeps the conversation going. It can also comment on role-play and story answers.
- Text-to-speech in UK (default), US or mixed-country accents at an adjustable speed.
- Every lesson, from grammar to role-play and shadowing, shares one frame: progress on top, the main action at the bottom, right/wrong feedback that slides up with a short vibration, a question before leaving a lesson half way, and a completion screen with the XP, the streak and the next lesson of the plan.
- XP, a streak, progress charts, a daily reminder notification, light and dark themes.
- Several learner profiles on one phone, each with its own progress and settings, and a parent PIN with a one-time recovery code.
- Kids mode for ages 3-5, 6-8 and 9-12: picture words and a listening game, 47 illustrated stories read aloud, nursery rhymes, Letters and Sounds phonics with a blending game, Dolch sight words, everyday phrases with a speaking check, stickers, and a daily time limit a parent can extend.
- Every speaking screen has a "type instead" fallback for when you cannot speak aloud. Pronunciation screens keep voice only.

## On-device AI

On start the app asks ML Kit whether Gemini Nano is available to third-party apps on the device. On the test phone (a recent flagship) it tested as unavailable. When it is unavailable, the app offers a one-time download of Qwen2.5-1.5B-Instruct (about 1.6 GB, Apache-2.0) from Hugging Face (`litert-community/Qwen2.5-1.5B-Instruct`). The model runs with MediaPipe LLM Inference on CPU or GPU, chosen in Settings -> AI tutor offline. On the Android phone Ultra the CPU backend loads in about 3.6 s and answers in about 2.4 s.

On iPhone and iPad (iOS 26 or later, with Apple Intelligence turned on) the tutor uses Apple's Foundation Models on the device, so there is no model to download. It is marked "Thử nghiệm" (experimental): on 56 unseen sentences with one mistake each it corrected about 8 in 10. The Pronunciation Lab runs the same phoneme model on both platforms.

## Limits

- Outside the Pronunciation Lab, pronunciation is checked through speech recognition: did the recognizer hear the right words. The Lab scores individual phones and intonation, but word stress is not graded yet, and its thresholds were tuned on a small set of recordings (10 native and 3 Vietnamese speakers).
- The speaking score in the placement test and the daily check measures length, variety and reaction time, not whether the answer fits the question. Use the AI tutor or the AI comment in role-plays for content feedback.
- Speech recognition uses the phone's recognizer. Without the offline English pack it falls back to Google's online recognizer, which is slower and fails more often on a weak mobile signal. Settings shows the pack's state in "Gói nhận giọng offline (en-US)" (Android 13 and later): tap it to download, preferably on Wi-Fi. When a single word is missed by the online recognizer, the mic shows a hint with a button to Settings.
- Typed answers have no reaction time and are left out of reaction-time averages.

## Development

- Product: [PRD](docs/PRD.md), [roadmap](docs/ROADMAP.md), [decisions](docs/adr), [changelog](CHANGELOG.md), [privacy](PRIVACY.md).
- Process: [contributing](CONTRIBUTING.md) (branches, tests, content and database rules), [release](docs/RELEASE.md).
- CI runs lint, unit tests, a debug build and a content check on every push; a `v*` tag publishes a signed APK as a GitHub release.
- The debug build installs as "BiKid's English (dev)" next to the real app and keeps its own data. The staging build is the R8-optimized release build, installed as "BiKid's English (staging)", for testing a release candidate.

## Build

Requirements: JDK 17, Android SDK 36, a phone with arm64 and Android 8.0 or later.

```
./gradlew lintDebug testDebugUnitTest :shared:testAndroidHostTest :shared:compileKotlinIosArm64 assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The debug APK is about 49 MB and the release APK about 37 MB (arm64-v8a only). The AI model is not in the APK. The app downloads it, or you can push it for testing (use the package id of the build you installed, for example `com.hoangnm27.englishdaily.debug`):

```
adb push qwen.task /sdcard/Android/data/com.hoangnm27.englishdaily/files/models/qwen2.5-1.5b-instruct-q8.task
```

## Project layout

Two Gradle modules:

- `shared/` - Kotlin Multiplatform core, built for Android and iOS: content models and loading, CEFR levels, answer scoring, the tutor's reply parsing, the phrase of the day, the pronunciation maths (CMUdict lexicon, goodness of pronunciation, pitch), and since 3.11.0 the data layer: the Room database, settings (DataStore), progress, streak and daily plan, profiles with the parent PIN, and backups (ADR 0010). Its tests are in `shared/src/commonTest`; database tests that need Android run on the emulator from `app/src/androidTest`.
- `app/` - the Android app.

Inside `app/`:

- `app/src/main/assets/content/` - all learning content as JSON (grammar, vocab, listening, shadowing, speaking, placement, ipa, global, phrasebank, accents, personas, sources)
- `data/` - Room database, DataStore profile, learner profiles, progress, SRS and the daily plan
- `core/` - text-to-speech, speech recognition, audio playback
- `ai/` - on-device tutor (Gemini Nano check, MediaPipe Qwen)
- `ui/` - Jetpack Compose screens
- `tools/` - `add_content.py` merges hand-written content from `tools/content/` into the content JSON; `tag_tracks.py` writes the learning tracks from `content_tracks.csv` into the content JSON; scripts that generate `ipa.json`, fill vocabulary IPA from CMUdict, and build the kids content (`build_kids_content.py`, `build_kids_stories.py`)

## Design

Retro colour art in matte titanium tones: titanium red for actions, titanium bronze-gold for highlights, titanium grey for structure, with a muted retro teal for reading-heavy and "correct" states. Colours are kept low in saturation and the light theme uses a warm paper background, both to reduce eye strain in long sessions. Headings use the Bitter slab serif; reading text uses the phone's own font. Home has one "continue" button that opens the next unfinished task of the day.

## Licences and credits

- Video content belongs to its creators (Rachel's English, English with Lucy, English Singsing, A.J. Hoge, Handsome English). The app only links to it.
- Vocabulary IPA comes from the CMU Pronouncing Dictionary (BSD-style licence), converted from ARPAbet.
- Qwen2.5-1.5B-Instruct is licensed under Apache-2.0.
- The Bitter font is licensed under the SIL Open Font License 1.1 (`licenses/OFL-Bitter.txt`).
- The sentence pairs in `phrasebank.json` come from Tatoeba (https://tatoeba.org), export of 2026-12-05, under CC BY 2.0 FR. Each pair keeps the sentence numbers and contributor names, and the drill screen shows them under every sentence.
- Accent recordings: Speech Accent Archive, George Mason University (https://accent.gmu.edu), CC BY-NC-SA 4.0, re-encoded to mono 40 kbps. Sentence recordings: Tatoeba user CK, CC BY-NC-ND 3.0, played unmodified from audio.tatoeba.org.
- Kids' stories: Global African Storybook Project (https://africanstorybook.org), CC BY 3.0 / 4.0. Each story keeps its author, illustrator and licence, shown on its last page. Images re-encoded to 400 px WebP.
- Kids' phonics follow Letters and Sounds (UK Department for Education), Open Government Licence v3.0. Dolch sight words and the nursery rhymes are in the public domain. Kids' pictures are the phone's emoji font.
- Grammar in Use and English Vocabulary in Use are published by Cambridge University Press and are not included.
