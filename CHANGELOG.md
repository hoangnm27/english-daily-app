# Changelog

All notable changes to BiKid's English. The format follows Keep a Changelog; versions follow semantic versioning.

## [3.23.0] - 2026-12-25

The AI tutor and the pronunciation lab come to iPhone and iPad. Android keeps its models and screens; the code behind them is now shared.

### Added
- AI tutor on iOS, marked "Thử nghiệm" (experimental): free chat, chat with the six colleagues, comments on role-play and story answers, and email feedback. It uses Apple Intelligence on the device, so it needs iOS 26 or later, a supported iPhone or iPad and Apple Intelligence turned on; nothing is downloaded and nothing leaves the device. When it cannot run, the screen says why.
- Corrections on iOS start with a small set of grammar rules (days, dates and clock times, adverb position, simple past with a finished time, a few articles), then the model reads the sentence. The "Sửa:" line and its hint are computed from the two sentences, not written by the model.
- Phòng phát âm on iOS: the same phoneme model as Android (357 MB, downloaded once on request, checked by SHA-256), with minimal pairs and the intonation line.

### Changed
- The tutor on iOS wakes the model while you type or speak, so the answer after a pause comes in about 2 seconds.
- Tutor chat: with the keyboard open on a wide screen the conversation gets the height of the caption and topic chips, and the list moves on to the reply when a long correction would hide it.
- The tutor, pronunciation lab and model settings screens are the same code on both platforms.

### Known limits
- The iOS tutor still misses mistakes: on 56 unseen sentences with one mistake each it corrected about 8 in 10. Its replies can leave the topic when the learner changes subject from one message to the next, and now and then a reply has a grammar mistake of its own.

## [3.22.0] - 2026-12-13

Fixes from a self-test of the app: a crafted backup can no longer break the start-up, downloaded AI models are checked, the kids lock and extra time behave, weak lessons say so, and the screens read better at large text sizes.

### Security
- Backup import: every setting is clamped to the range Settings offers (reminder hour 0-23, hesitation 2-10 seconds, speech rate 0.5-1.3, and so on), also for values already stored, so a file with a reminder hour of 99 no longer crashes the app at every start. A file over 20 MB, or with more than 200 000 rows, is refused. The file is read and parsed off the main thread.
- The reminder scheduler never throws; a failure goes to the crash log.
- AI models: both downloads are pinned to a fixed Hugging Face commit. The tutor model is now checked by SHA-256 after the download (the pronunciation model already was), and the result of the file rename is checked. A checked file gets a marker next to it. Models downloaded by an earlier version are checked once in the background after the update; a file that does not match is deleted and the usual download prompt appears.
- One download job per model, also after the app is killed and reopened: the running job is followed instead of started again.
- The parent gate's wrong-answer lock (30 seconds after five misses, doubling up to 15 minutes) is kept on the phone, so closing the app no longer resets it. The sum asked when no PIN is set counts too.

### Fixed
- Kids: the daily limit stops counting while the time-up screen or the parent gate shows, so "15 more minutes" gives 15 minutes from the tap. The lock no longer flips back to the home screen for a moment after the last minute is saved.
- A grammar lesson finished with a score under 50 shows "Cần ôn" in amber, in the list and on Hôm nay, instead of a green tick. It still counts as done for the path and the plan.
- Lesson progress bar: the track is visible and question 1 shows a first segment.
- Answer options are neutral before checking, with a radio circle; the colour only appears after "Kiểm tra". The info icon on banners is no longer red.
- Font size 150%: the Hôm nay ring label stays inside the ring and row subtitles take two lines.
- Wording: "Việt sang Anh", "Lên A2: 6%", "Thời gian chờ gợi ý", "Giai đoạn 2 - đọc tự nhiên", and no repeated prefixes in Hôm nay rows.
- A phone held sideways: after an answer the result card is a compact row (text left, button right) and the lesson scrolls so the option you chose stays on screen.
- Kids "Lật thẻ": all the cards fit the screen without scrolling; a short or wide screen uses more columns and fewer rows.
- Screen readers: the listen buttons in the kids quizzes and games (listen and choose, "Nghe đúng từ", "Đố bé", spelling, bubbles) no longer say the answer word.
- Microphone: when the permission is refused a short note says what to do (a note for the parent on kids profiles). The IPA lesson shows "Đang nghe bạn nói" and scrolls the mic into view while listening.
- Small items: IPA symbols never break across lines, the two "Nghe" buttons in the IPA lesson say what they play, selected filter chips share one colour, and kids screens keep rows aligned with Trước/Tiếp at the bottom.
- Kids word, phrase and story pages on a tablet or a phone held sideways: the picture sits on the left and the word, the translation and the buttons on the right, so nothing is pushed off the screen.
- Kids parent area on a tablet: the content keeps a comfortable width in the middle instead of stretching across the whole screen.
- Kids home on a tablet: the tiles share the height of the screen, with their content centred, so the bottom third is no longer empty.
- New profile dialog: the name field fills the dialog.
- Luyện tập on a wide screen keeps the same width as Lộ trình and Tiến bộ.
- Setup chips (minutes a day, accent, reminder time) are 48 dp tall, easier to tap.

### Changed
- The Phòng phát âm tile on the kids home reads the model's marker once per resume instead of the file on every redraw.
- The two AI models free their memory when Android asks apps to give memory back, and load again on the next use (the chat shows "Đang nạp model" for a few seconds).
- Leaving the app also stops a recorded clip that was still playing.
- Kids story pictures decode off the main thread.

## [3.21.0] - 2026-12-13

Kids mode gets a polish: readable colours, a sticker reward with confetti, flipping memory cards, a bigger parent area with limits and a 7-day chart, and an optional night scheme.

### Added
- Kids: a reward overlay for stickers. The sticker springs in over the whole screen, confetti falls, the voice says "Well done" once and the phone ticks. Back or "Tuyệt!" closes it.
- Kids: memory cards turn over, and the face-down card is plain grape with a white question mark. The listen, blend and sight games shake a wrong answer (with a short tick from age 6). With Reduce motion on, only the colour changes.
- Kids: the parent area shows the limit chips (the same ones as on the adult profile screen), today against the limit, and a bar chart of the last seven days. A new limit reaches the lock-out screen and the home time bar at once.
- Kids: an optional dark scheme from 19:00 to 06:00, switched on by a parent in the parent area ("Giao diện tối vào buổi tối"). It is off by default and off in older backups, flips by itself without a restart, and on Android the system bars follow it. The time bar shows a moon at night.
- Kids: "Xong" card at the end of words and phrases instead of wrapping round to the first card.
- Kids: arrow buttons for pre-readers. Words, story and phrases share one Trước/Tiếp control: big arrows for ages 3-5, arrow plus word for 6-8, words for 9-12.
- Cards come in Outlined, Tonal and Elevated styles.

### Changed
- Kids home: the tiles take their height from the window (taller on a tall screen) and the time line is a bar with the minutes left. From 600 dp wide the grid uses more columns.
- Kids: the listen game scrolls and shares the remaining height between its three answer boxes.
- The coral and teal of the kids screens reach 4.5:1 with white text and as text on the kids backgrounds. Dialogs and switches in the light kids scheme are warm cream instead of lavender.
- The lesson progress bar is thicker with a rounded track, and about 25 strings of the lesson frame and shared controls moved into string resources.

### Fixed
- Kids: every tappable box has a role and a spoken action for screen readers.
- Kids: memory cards start face down again after "Chơi lại", and the shake always settles back.
- Kids: the parent area opens only through the home screen's gate; a restored back stack returns to the kids home. The gate's answer field is labelled "Đáp án".
- Kids: today's bar in the parent chart shows the same minutes as the "Hôm nay" line.
- The kids' parent area, the lock-out screen and the profile switcher showed the adult as "Bạn" after onboarding or a rename in Settings. Names in the profile list now follow the settings, and blank names are repaired once at start.
- Internal: the iOS CI job limit is 120 minutes.

## [3.20.0] - 2026-12-13

A friendlier first run, safer profile and PIN controls, and a round of fixes across the practice screens.

### Added
- First run: three intro slides, then the setup steps with a Back, dots and Next bar that stays at the bottom. What you typed survives a rotation. The app no longer asks for the microphone or notifications at the start: the first microphone tap asks, and after the first finished lesson a card offers the daily reminder once.
- Placement and weekly tests: an exit dialog, "Previous question", a wrong answer that stays on screen until you move on, and progress that is kept if the screen is recreated and cannot save a result twice.
- Grammar explanations in blocks: Quy tắc, Cấu trúc (a two-column table), Cách dùng and a collapsed "Lỗi hay gặp", with the English parts in bold.
- Vocabulary cards turn over, and review cards are graded Quên, Khó or Dễ (a swipe past 40 percent of the width works too). Khó keeps the stage and brings the review forward to half the interval. The microphone sits behind a "Nói thử" button.
- Hiding a phrase in Việt sang Anh or deleting an error in the error review can be undone. The last phrase of a round stays on screen with an inline undo.
- Email: Mẫu, Câu hay dùng and Tự viết segments. A check of 4 of 5 saves 100 and 8 XP once, or you can mark it as written for 60. Below 4 the card lists what is missing.
- Role-play and story list the key words as chips with a check or a dot, scored by the same rule as the result.
- Quick: the comment after five answers opens as a sheet before the sixth question.
- Profiles: a "Chuyển" button on each profile card, a show-PIN eye, and a labelled avatar picker. Touching a chip or the delete link no longer switches profile.
- AI tutor: after the first message the composer is one row of field, microphone and send. An AI failure shows a short card with a retry.
- Phòng phát âm: results are marked with a check, a dotted or a wavy underline as well as colour, the melody chart uses solid and dashed lines, and scoring shows a progress bar.
- Personas show a letter circle with a flag badge.
- An app-wide snackbar for short messages.

### Changed
- The Progress level card offers the placement test when you have none, and a retake otherwise.
- Global opens on your own level when that level has lessons. Accents uses a segmented row and its guess tab scrolls.
- Tappable words and word marks are 48 dp tall.

### Fixed
- A restored backup could pay the email XP twice; the paid flag is now saved before the write.
- Spoken words in the tutor are added to the field instead of being sent at once.
- The test result is saved even if you leave the screen right after finishing.
- Screen readers: personas read as one line, the avatar row is a selectable group, and the PIN eye says whether the PIN is shown.
- The "asked about notifications" choice is stored on the device only and is not in backups. Learners who already finished onboarding are not asked again.
- Internal: pure tests for the new rules and source checks for the changed screens.

## [3.19.0] - 2026-12-13

Kids mode, daily reminders and backup files arrive on iPhone and iPad, and study time stops counting after five idle minutes.

### Added
- iOS: Kids mode. A kid profile opens the same kids screens as on Android (pictures, recording, stickers, high-pitch voice, daily limit). There is no pronunciation tile on iOS.
- iOS: a daily reminder. The next seven days are scheduled, the first one carries the streak, and a day with 20 XP already earned is skipped. The first schedule on an updated install asks for notification permission once. If it is refused, Settings shows "Thông báo đang tắt - mở Cài đặt". Banners show while the app is in front. Onboarding asks for the microphone, then notifications.
- iOS: "Xuất ra file" and "Nhập từ file" in Settings, with the same dialog and messages as Android. "Đã xuất" shows only when the file was saved, and cancelling or swiping the picker away does nothing.

### Changed
- Study time stops counting after 5 minutes without a touch, key press or typing; the idle gap is not credited, even when the next touch comes much later. Playing a voice or a clip, recorder playback and listening to the microphone keep counting. The kids daily limit still counts real time in front.
- The kids screens now live in shared code, with no change on Android.

### Fixed
- iOS: a phone that slept past midnight shows the new day, and the date is read again when the app becomes active or the time zone changes.
- iOS: earning XP no longer reschedules the reminders every minute. Reminder times use the Gregorian calendar.
- Android: the home-screen widget is refreshed on every pause, after the save.
- The backup export's temporary file is deleted also when the export is cancelled.
- Internal: the iOS CI job limit is 120 minutes, a build fix for the notification delegate, and tests that keep the kids code free of Android-only calls.

## [3.18.0] - 2026-12-12

Lists show your progress, screens move with transitions, and predictive back works on Android 14 and 15.

### Added
- "Cách học" cards: open on the first visit, a one-line row afterwards. The choice is not part of a backup.
- List rows show done or not started, with a score badge for each kind that has a score and an "N / M đã xong" header. Each row reads its Vietnamese title, level, unit and count to a screen reader.
- The IPA list is a grid of tiles (4 columns on a phone, 6 from 600 dp wide) with a "Hôm nay" mark on the next sounds, a done check and an "N / 44" header.
- Screen transitions: a short fade between tabs, a slide for opening and going back, and a fade into the next lesson. With Reduce motion on (Android's animation scale, iOS Reduce Motion) they become a plain fade.
- Android 14 and 15: the predictive back gesture, as Android 16 already did for this app.

### Changed
- The bottom bar and the navigation rail fade in and out over a full-size screen, so no screen changes size when they appear or go. Tab screens reserve the bar's measured height and the rail's measured width.

### Fixed
- Font size 200%: the bar no longer covers the last card, bar and rail labels stay on one line, Luyện tập uses one column on a phone above 150% with titles on two lines, and the IPA grid drops to 3 columns.
- Lists draw no header or marks until their data has loaded. The "Cách học" card does not collapse while you read, and the next-lesson fade survives a rotation.
- Internal: a source check for predictive back, and an iOS layout test for the tab inset.

## [3.17.0] - 2026-12-12

The Tiến bộ tab reads at a glance, and loading screens say so instead of staying blank.

### Added
- Tiến bộ for a new learner (under two study days): stat tiles, one card saying to study a few days, and the level card. The vocabulary, error book and chart cards appear once they have content.
- Reaction speed: "Nhanh hơn N% so với 7 ngày trước" (or slower, or "Giữ nguyên tốc độ") with a 30-day line where faster is higher.
- Vocabulary: a stacked bar of the six stages with a legend and an "Ôn ngay (N)" button.
- "5 tuần gần nhất" calendar from Monday to Sunday, in four levels of XP, with today ringed.
- Charts have gridlines with labelled values, the first and last dates, a labelled last point and a summary for screen readers.
- Loading and empty states in the vocabulary session, the daily check and the error review, instead of a blank screen.

### Changed
- Streak, total XP and days learned are counted over all history and read from one place, so Home, Tiến bộ, the lesson complete screen and the widget agree. A streak over 400 days shows "400+".
- Tiến bộ waits until everything has loaded, with a skeleton after 200 ms, so nothing flashes half drawn.
- The level card has one main button, "Kiểm tra lại ngay". In the error book the wrong line is red and the correct one green.
- The reaction trend counts local days, not UTC days.

### Fixed
- A test score drop of 1-3 points no longer shows "+0" in the good colour.
- The middle gridline of a chart shows its true value, chart points sit at their day, and the last value is drawn beside the last point, off the line.
- The reaction percentage rounds the same way for faster and slower.
- Internal: a script that builds a backup for device checks (real vocabulary keys), and an iOS compose test of the Tiến bộ content.

## [3.16.0] - 2026-12-12

Lộ trình becomes a path tied to today's plan, and Luyện tập suggests what to practise.

### Added
- Lộ trình: a path of seven steps with a node and connector each, a state for every step (xong, đang học, chưa bắt đầu, bỏ qua từ B2, chưa có bài ở cấp này), a counter with a bar, and a one-line benefit under each name.
- Lộ trình: a "Hôm nay" marker on the step of today's next plan task, matching Home, with a "Học bài hôm nay" button under it. "Xong bài hôm nay" shows when the plan is done.
- Lộ trình: a level ring with its percentage, and from 80% a "Kiểm tra lên A2" button (placement test if you have none, else the weekly test). At C1 it reads "Cấp cao nhất".
- Lộ trình: "Nguồn học" opens a sheet with every credit, each marked as a suggestion of the original video. Step 6 opens a sheet with Mini story and Role-play công việc.
- Luyện tập: a daily suggestion card (ôn sổ lỗi, a slow-reaction kind, a low-match kind, or the kind you practised least recently) and up to three "Gần đây" chips.
- Luyện tập: each tile icon sits in a circle tinted with its pillar colour.
- Android: the AI tutor and Phòng phát âm tiles show their model state (Sẵn sàng, Đang tải, "Tải dở - mở để tải lại", or "Cần tải" with the size).

### Changed
- Lộ trình steps have new names (Âm IPA, Ngữ điệu, Ngữ pháp, Từ vựng, Nghe chép chính tả, Phản xạ nói, Giao tiếp quốc tế), and the bottom outlined button is gone.
- Lộ trình waits for the level and the tests list, so the test button does not pop in.
- The Phòng phát âm download keeps running and its status stays live after you leave the lab.
- Tappable cards are read as buttons by screen readers.

### Fixed
- TalkBack gets one stop for each step and for the header, in a single sentence with no arrow read aloud.
- The highest level wins over "level finished" in the header, and every book credit, step 6 included, is marked as a suggestion.
- Luyện tập follows local midnight and holds the place of the suggestion and chips until they load.
- The model badges no longer ask Gemini Nano every 2 seconds during a download; a "no" answer is kept for a minute.
- Internal: a 14-day attempts query, an error-review day setting kept out of backups, and source and contrast tests for the new screens.

## [3.15.0] - 2026-12-12

The app adapts to iPad, Android tablets and phones held sideways, and single-word speech recognition on Android is fixed.

### Added
- Wide windows: from 600 dp the bottom bar becomes a navigation rail at the side, Home uses two columns from 840 dp, Luyện tập shows three tiles per row where there is room, and lessons, onboarding and the other screens keep a readable width, centred. A phone held upright looks as before.
- iPad: the iOS app runs on iPad in every orientation, in a single window.
- Android Settings: the offline speech pack row shows its real state (Đã cài, Đang tải with a percentage, scheduled, Chưa có - bấm để tải, Máy không hỗ trợ, or "Không kiểm tra được - bấm để thử lại"). A tap downloads the pack or checks again.
- After a missed single word in a drill, the microphone shows a hint to get the offline speech pack, with a "Mở Cài đặt" button. Adults only; kids never see it.

### Changed
- Rotating or resizing the window in the middle of a lesson keeps the lesson where it was.
- Content stays clear of the camera cutout, the side navigation bar and the iPad home indicator in landscape.

### Fixed
- Android: a single word such as "sit" in IPA 44 âm failed with "Không nghe ra câu nào". The silence length is now sent in the form the recognizer reads.
- The offline pack row starts in a checking state instead of a stale answer, and the hint clears on the next word.
- Internal: an iPad simulator smoke test in CI.

## [3.14.0] - 2026-12-12

Internal: the adult screens now live in shared code that the iPhone version will use. Screens and behaviour stay the same on Android.

### Changed
- The adult app (theme, Bitter font, components, tabs, lessons, practice, profiles, Settings) moved to a shared Compose Multiplatform module behind platform interfaces for voice, speech, recording, sharing and files.
- Settings is one shared screen; the Android-only rows (offline speech pack, reminder, widget, AI tutor and pronunciation models, backup) plug into it.
- AI tutor and Phòng phát âm stay Android-only routes; where a platform lacks them, links open Hỏi nhanh and IPA 44 âm instead.

## [3.13.0] - 2026-12-12

Internal: newer interface libraries, the first step towards the iPhone version. Screens and behaviour stay the same.

### Changed
- Compose 1.11 and Material 3 1.4 (from 1.7 and 1.3), navigation 2.9, lifecycle 2.10: the versions that the shared iPhone code builds on.
- Outlined buttons keep their red labels; Material 3 1.4 would have turned them grey.

## [3.12.0] - 2026-12-12

Home shows one next step and how today is going; switching tabs and profiles behaves.

### Added
- Home: a daily goal ring (minutes today of your goal; tap it for Tiến bộ), the streak and this week's days in one card.
- Home: switch profile from the avatar button at the top when there are two or more profiles. Switching to a kid profile asks first, here and on the Hồ sơ screen, since coming back needs the PIN or a sum.

### Changed
- Home: today's lessons are rows of one card, with done rows marked "Đã xong", and the level test prompt is one row instead of a second red block.
- Home waits until all of its data has loaded before drawing, so it no longer flashes "Xong bài hôm nay" or the wrong test card on start.
- Pillar colours (red, teal, bronze, slate blue, burnt orange) are lighter in the dark theme, so bars, numbers and icons stay visible there.
- The window behind the app starts in the app's own theme on Android 12 and later, also right after switching profile (kid profiles are always light).

### Fixed
- After the first-run setup, switching tabs and pressing Back walked back through every tab instead of leaving from Hôm nay.
- TalkBack read each bottom tab's name twice.

## [3.11.0] - 2026-12-12

Internal: progress, settings, profiles and backups now live in the shared code that the iOS app will use. Nothing changes for the learner.

### Changed
- The database, settings, progress, streak and daily plan, profiles with the parent PIN, and backup code moved to the Kotlin Multiplatform module. The database file, its schema, the settings files, `profiles.json`, PIN hashes and the backup format are unchanged, so an update keeps everything.
- Dates use kotlinx-datetime; the day that counts for streaks and the daily plan is still the phone's calendar day.
- New tests on the emulator prove that a backup import that fails half way changes nothing.

## [3.10.0] - 2026-12-12

Readable small text and a clearer word-order exercise.

### Changed
- Instructions, captions and counters are bigger: small body text 12 -> 14sp, small labels 11 -> 12sp, medium labels 12 -> 13sp, and pills 12 -> 13sp. Labels keep their medium weight. Kids screens are unchanged.
- Grammar word order: the sentence you build is a row of word chips, and tapping one puts it back. The bank shows only the words not used yet, and a word taken back returns to its old place. After "Kiểm tra" your sentence stays fully readable next to the answer.

### Fixed
- Layouts that the bigger text would break: the Home "Học tiếp" button grows instead of cutting its second line, stat, practice and completion tiles share one height when a label wraps, the vocabulary stages on Tiến bộ get equal columns, and the pronunciation legend wraps.

## [3.9.0] - 2026-12-11

The lesson loop, part 2: the speaking and pronunciation practice moves to the same frame as the other lessons.

### Changed
- Role-play, mini story, quick questions, Vietnamese to English, shadowing, IPA sounds and the error review use the shared lesson frame: progress on top, the main action at the bottom, "Câu trước" where it was before.
- After a spoken answer, a panel slides up with the score, what the app heard, the reaction time and the sample sentence, with "Nói lại" and "Tiếp". It is neutral in colour: speaking scores are estimates, not right or wrong.
- These lessons end on the same completion screen as the others, with the XP, the score, the streak and "Bài tiếp theo".
- Quick questions show the reaction time as the result, and the topic chips are locked while a round is under way, so a stray tap no longer wipes it.
- The error review opens the notebook from its top bar ("Sổ lỗi") and comes back to the same question.
- The record buttons of shadowing, IPA sounds and the pronunciation lab start recording right after the microphone is allowed, and show how to turn it back on after a permanent denial.

### Fixed
- The error review could pay its 5 XP again each time the notebook was scrolled up and down after finishing.
- Role-play, mini story and Vietnamese to English saved from the completion card; leaving at once could lose the XP and the plan tick. Every lesson now saves once, in the background, and "Làm lại" / "Thêm 10 câu" still pay again as before.
- A late AI comment in a role-play could bring back an answer that had been redone, or land on the next turn. It now goes only to the answer it was asked for. The same for the mini story retell.
- The real-voice clip in Vietnamese to English kept playing after leaving the lesson.

## [3.8.0] - 2026-12-11

The lesson loop, part 1: one frame for step-by-step lessons, clear right/wrong feedback and one completion screen.

### Changed
- Grammar, vocabulary, dictation and the daily check use a shared lesson frame: a close button and a progress bar on top ("1 / 8" on the first question, not "0 / 8"), the main action pinned at the bottom where the thumb is.
- After an answer, a panel slides up from the bottom with "Chính xác!" or "Chưa đúng", the answer and the explanation, and a short vibration that differs for right and wrong. TalkBack reads it out.
- Multiple-choice answers are selected first and confirmed with "Kiểm tra", so a stray tap no longer answers.
- One completion screen shows the XP earned, the score and the streak, with a "Bài tiếp theo" button that opens the next open task of today's plan; Back from it returns to Home.
- Right, almost and wrong colours are darker on the light theme and lighter on the dark theme, so they are readable as text (at least 4.5:1).
- Typed answers no longer get autocorrected or capitalised, and the keyboard's Done key checks a fill-in answer.

### Fixed
- Leaving a lesson half way (back gesture or close button) dropped the answers without asking. Every step-by-step lesson now asks "Thoát bài?" once something has been answered.
- Rotating the phone or switching light/dark restarted the lesson in progress.
- Dictation and shadowing saved only when a button on the last card was pressed; leaving from that card lost the score, the XP and the plan tick. Dictation now saves when step 4 ends and shadowing when the set is finished, once.
- A denied microphone permission left the mic button dead. A grant from the prompt now starts listening at once, and a permanent denial shows how to turn the microphone back on, with a button to the app's Android settings.

## [3.7.0] - 2026-12-11

### Changed
- Settings is one screen again, in groups (Học tập, Giọng đọc và nói, Nhắc học, Giao diện, AI và dữ liệu tải về, Sao lưu tiến độ, Hồ sơ, Thông tin). Every row shows its current value; a tap opens a bottom sheet or a dialog sized to its content, and switches sit on the row. The 3.6.0 sub-pages, mostly empty, are gone.
- The reminder time can be any hour and minute, picked on a clock dial.
- Sliders (speech rate, hesitation threshold) save when released instead of on every move.
- Turning the reminder on asks for the notification permission when Android needs it.
- Deleting the AI model, the pronunciation model or the crash log asks for confirmation.
- Export and import results show in a snackbar.

### Fixed
- Leaving the screen while the AI model downloaded cancelled the progress check, so the status stayed at "đang tải n%" and the model was not loaded after the download. The download now runs in the app's scope.

## [3.6.1] - 2026-12-11

### Fixed
- A crash right after switching profiles: the app closed the previous profile's database 5 seconds after the switch, and a screen of that profile still writing to it (a spoken answer, an error note) then stopped the app with "connection pool has been closed". The previous profile's database now stays open until the app closes.

## [3.6.0] - 2026-12-10

A shorter, easier to scan app. No feature was removed and nothing in your progress or settings changes.

### Changed
- Settings is now a short list. Each row shows its current value and opens its own page: Học tập (name, daily goal, level, learning tracks), Giọng đọc, Micro và nói (offline speech pack, hesitation threshold), Nhắc học, Giao diện và widget, AI và dữ liệu tải về (AI tutor and the pronunciation model), Sao lưu tiến độ, Hồ sơ người học và mã PIN, Thông tin (sources and licences, version, crash log, limits). The old single page was about seven screens long.
- The "Luyện nói" tab is now "Luyện tập": 13 tiles in four groups (Nói phản xạ, Phát âm, Nghe, Công việc và quốc tế), about a screen and a half instead of four.
- Descriptions on Home's daily plan and on the Roadmap cards fit on one line, so more of today's plan shows without scrolling.
- Texts that sent you to a place in Settings or to the old tab name point to the new places.

### Removed
- Duplicate entry points: "Kiểm tra trình độ lại" in Settings (the Progress tab has it, and offers the placement test when no test was taken yet) and the "Kiểm tra hôm nay" card in the practice tab (it is part of Home's daily plan every day).

## [3.5.0] - 2026-12-10

### Added
- New learning track "Mua hàng, nhà cung cấp" (purchasing and supplier work in consumer electronics, written around a buyer at a consumer-electronics wholesaler and retailer): 8 vocabulary topics, 8 listening dialogues, 10 role-plays with a distributor, an Apple partner manager or a logistics coordinator, 4 mini stories, 4 shadowing sets and 20 quick questions, A2 to B2. Topics: stock and ordering, product specs, quotations and prices, delivery problems, invoices and payment, launch allocation and promotions, negotiation and sales reports.
- More "Văn phòng, hành chính" content: 3 vocabulary topics, 2 listening dialogues, 3 role-plays (meetings, approvals, weekly updates).
- "Viết email công việc" in the Luyện nói tab: 14 short work email templates (quotation, order, order change, ETA, late delivery, damaged units, better price, invoice, payment, launch allocation, meeting request, meeting summary, reschedule, day off). Each has the situation in Vietnamese, the email read aloud, key phrases with Vietnamese and a box to write your own: a checklist runs on the phone, and the AI tutor comments when it is installed.

### Fixed
- Spoken answers with numbers are scored correctly: speech recognition writes "50 units" or "20%", and every number up to 999,999 now matches its words ("fifty units", "twenty percent"). Before, only a few small numbers did.

## [3.4.0] - 2026-12-10

### Added
- Learning tracks ("Lĩnh vực học"). A new learner picks, during setup, the fields they use English for: 15 jobs (IT and QA, office, sales, customer service, marketing, HR, finance, banking, logistics, real estate, restaurants and hotels, tourism, healthcare, education, beauty and retail), several at once, or "daily life only". The daily plan, new vocabulary, the level-up progress and the course lists then use that field's content plus the daily-life and general workplace lessons. Course lists show "Lĩnh vực của tôi" first, with a chip to see every field. It can be changed in Settings at any time. See ADR 0009.
- The AI tutor's free conversation knows the learner's field and uses examples from it.

### Changed
- Existing profiles keep the course they had: nothing is filtered until the learner chooses a field in Settings.
- The content that exists today is tagged: IT and QA items (standups, bugs, demos, releases) and general workplace items (meetings, email, presentations, negotiating). New content for the other fields comes in the next releases.

## [3.3.0] - 2026-12-10

No change to what you see or to your data. This release prepares the iPhone version.

### Changed
- The platform-free core of the app (content models and loading, CEFR levels, answer scoring, the AI tutor's reply parsing, the phrase of the day, and the pronunciation maths) moved into a Kotlin Multiplatform module, `shared/`, that also builds for iOS. See ADR 0008.
- Kotlin 2.1.0 -> 2.3.21, KSP 2.3.15, Room 2.6.1 -> 2.8.5, kotlinx-serialization 1.9.0. The database schema is unchanged (same identity hash), so nothing is migrated.
- CI also runs the shared module's tests and compiles it for iOS, so code that iOS cannot build fails the pull request.

## [3.2.1] - 2026-12-09

### Fixed
- Speaking a word such as "scope creep" often ended with "Không nghe ra câu nào" or, now and then, "Lỗi nhận diện giọng nói (N)". On a phone without the offline English speech pack, the on-device recognizer fails with a missing language pack (error 13), and recognition falls back to Google's online recognizer, which depends on the mobile signal. Changes:
  - When the recognizer heard words while you spoke but was not sure at the end, the app now uses what it heard instead of reporting nothing.
  - For repeat-after tasks (vocabulary, shadowing, Pronunciation drills, kids' "say it"), the expected word or sentence is passed to the recognizer as a hint (Android 13+), so rare phrases are not turned into common words. Free answers get no hint.
  - A busy or disconnected recognizer (errors 5, 8, 11) is re-created and tried once more instead of failing.
  - Once the offline pack is found missing, the app stops trying the on-device recognizer for the rest of the session and says under the microphone that recognition goes online, with the way to install the pack.
  - Error messages name the cause for errors 11, 12 and 13.
  - The vocabulary card shows what the app heard next to the score.
- The welcome screen said speech is always recognized on the phone. It now says this holds only when the offline English pack is installed.

## [3.2.0] - 2026-12-09

### Added
- Dialogues are read with one voice per speaker. In listening lessons each "A:", "B:" and "C:" speaker gets their own voice: A the voice picked in Settings (or a male voice), B a voice of the other sex, C another voice again. In "Nhiều nước" mode each speaker also gets a different country. On a phone with fewer voices than speakers, a voice is reused at a different pitch. This applies to "Nghe cả bài", the per-line buttons and the dictation steps.

## [3.1.0] - 2026-12-09

### Fixed
- The streak did not grow after the first lesson of the day: a day counted only from 20 XP, and most lessons give 10. A day now counts as soon as one lesson of the daily plan is finished (or 10 XP of other practice). The widget says "học 1 bài để giữ chuỗi" instead of an XP target.
- The end of a vocabulary session said "Nhớ 0 / 0 từ ôn" on days with nothing to review, which looked like a counting bug. It now lists the new words, the day they come back for review, and the total number of words learned; the review line shows only when there were reviews.
- Switching profile could open a different profile than the one tapped: a second touch while the switch was running (a slip or a double tap) switched again. The first tap now wins.

### Added
- "< Câu trước" in lessons (vocabulary, grammar exercises, shadowing, dictation, role-play, mini story, quick questions, Vietnamese -> English) to go back to the previous item. A redone item replaces its earlier result. The daily check and level tests have no way back, so their scores stay fair.
- Tap any word in a listening script, shadowing sentence, example sentence, role-play line or mini story to hear that word alone. Words in the green/red comparison are tappable too.
- Voice picker in Settings (and in the parent area for children): the phone's offline UK or US voices, labelled male or female where the voice name tells, each with a sample. A link opens Android's voice settings to install more.
- Kids: a higher reading voice, on by default, that a parent can turn off. Phones have no real child voice; this is an adult voice raised in pitch.
- Kids: a games corner with three new games next to "Nghe và chọn": memory cards (two equal pictures for 3-5, picture and word from 6), bubbles to pop on the word heard, and spelling with letter tiles (from 6). Each game earns stickers.

## [3.0.1] - 2026-12-08

### Fixed
- Settings still said that the app does not analyse individual sounds, which stopped being true with the Pronunciation Lab in 2.2. It now says what the Lab grades and what it does not (word stress).
- The staging build had the same icon as the real app, so a phone with both showed two identical icons. It now has its own icon with a grey TEST band.

## [3.0.0] - 2026-12-08

### Added
- Learner profiles (Cài đặt -> Hồ sơ người học): each person has their own progress, level, error book and settings. Tap a profile to switch. The existing learner becomes the first profile and keeps everything.
- Kids mode for three age bands, 3-5, 6-8 and 9-12, with its own bright theme and large buttons:
  - Picture words in 20 topics (194 words) with normal and slow voice, and a listen-and-pick-the-picture game.
  - 47 illustrated stories from the Global African Storybook Project (CC BY), read aloud page by page or as a whole, chosen by length for each band, with author and illustrator credits.
  - 16 traditional nursery rhymes, line by line.
  - Phonics from the UK Letters and Sounds programme (65 letter sounds, phases 2, 3 and 5) with a sound-blending game, for ages 6-12.
  - Dolch sight words as cards and a quick listening quiz, for ages 6-12.
  - 30 everyday phrases with a speaking check: ages 3-5 record and hear themselves, ages 6-12 are checked by the phone's speech recognizer with a lenient pass mark.
  - Stickers for finished activities, collected in an album.
  - A daily time limit per child (default 15, 20 or 30 minutes by age, adjustable or off). When it runs out, a parent can add 15 minutes.
  - Ages 9-12 can also open the Pronunciation Lab when its model is installed.
- Parent PIN: needed to leave a child's profile for an adult one, to open the parent area and to add time. Setting it shows a one-time recovery code for a forgotten PIN. Five wrong PINs in a row lock the PIN for 30 seconds, then longer.
- Sources and licences for the kids' content are listed under Nguồn học.

### Changed
- The APK grows by about 6.4 MB for the story illustrations.

## [2.2.1] - 2026-12-08

### Fixed
- ONNX Runtime, added in 2.2.0 for the Pronunciation Lab, brings a component that starts Microsoft usage telemetry when the app opens (device id, phone model, battery and network state). The app promises that nothing leaves the phone, so that component is now removed from the build and telemetry is switched off in the scorer as well.

## [2.2.0] - 2026-12-08

### Added
- Pronunciation Lab ("Phòng phát âm", in Luyện nói): say a sentence and see which sounds were right, near or wrong, word by word and phone by phone, with the three to fix first and a tip in Vietnamese for each. Scoring runs on the phone with an open phoneme model (357 MB, downloaded once on request and checked by SHA-256), so nothing is sent anywhere.
- Practice sentences grouped by the sounds Vietnamese speakers find hardest (TH, final consonants, clusters, S/SH, L/R, V/F/W, questions), or type your own.
- Minimal pairs: say "think", "three", "ship"... and the app tells whether it heard that word or its pair ("sink", "tree", "sheep").
- Intonation: your pitch line drawn against the model voice, with a note when a yes/no question falls or a statement rises.
- IPA for every practice sentence, British by default (no R after vowels, weak vowels as schwa), American when the voice is set to US.
- Settings shows whether the pronunciation model is installed and can delete it to free 357 MB.

### Changed
- The debug build also contains x86_64 code, so instrumented tests run on the emulator instead of a phone.
- The release APK grows from about 37 MB to 75 MB, almost all of it ONNX Runtime's native library (36 MB), which the scorer needs.

## [2.1.0] - 2026-12-08

### Fixed
- In light mode with the phone in dark mode, the status bar icons were white on paper and could not be seen. System bar icons now follow the app's own theme.
- The shadowing screen printed each sentence twice and showed two recording controls. Scoring with the microphone is now step 1; recording and comparing your voice is an optional step 2, collapsed by default.
- "Giọng mình" in record-and-compare could play the recording of the previous sentence.
- The roadmap numbered its first two stages "1"; stages now run 1 to 7.

### Changed
- Level filters, the country filter in "Nghe nhiều giọng" and the reminder times scroll on one line instead of wrapping.
- The speaking hub is grouped: talking with people from other countries, daily reflexes, pronunciation and listening.
- "Ôn lỗi cũ" on Home looks like the other tasks and shows how many sentences are in the error book.
- Category labels are easier to read on both themes; the streak tile says "chuỗi ngày" on one line; persona cards say "0/2 bài".
- The speaking score in Progress is marked as an estimate, because it does not grade pronunciation yet.
- The development build has its own launcher icon with a "DEV" band.

## [2.0.0] - 2026-12-08

### Added
- Release builds are shrunk and optimized with R8 and resource shrinking, with keep rules for MediaPipe, protobuf and ML Kit GenAI. The APK went from 43.5 MB to 37.3 MB; most of what remains is native AI and audio.
- A baseline profile for the app's startup code, installed by ProfileInstaller on sideloaded APKs. Library profiles (Compose, Room, Navigation) are merged in as before.
- A "staging" build type: the release build with its R8 settings under a different package id, so a release candidate can be tested on a phone next to the real app.

### Fixed
- Persona chat missed subject-verb agreement mistakes ("We has a meeting" was accepted). The correction prompt now has examples for agreement, past tense and plurals, and a correction that only changes punctuation is not shown.
- Persona replies could end with tokenizer debris; replies and corrections are now limited to printable ASCII after mapping typographic quotes.

## [1.8.0] - 2026-12-08

### Added
- Home-screen widget in a manga panel style: heavy ink border, screen-tone dots, a speech balloon and BiKid, a mascot drawn for this app. The wide size shows the day streak, today's XP, the phrase of the day with its Vietnamese meaning, and a "Học tiếp" button; the small size shows the streak and the button. Any tap opens the app.
- The phrase of the day stays the same all day, comes from the learner's level or the one just below, and skips hidden pairs. Unit tests cover the choice.
- "Thêm widget ra màn hình chính" in Settings asks the launcher to place the widget.
- The widget refreshes when you leave the app and every three hours.

## [1.7.0] - 2026-12-08

### Added
- "Đồng nghiệp các nước": six colleague personas (UK, Pakistan, India, Australia, Nigeria, USA), each with a short profile, culture tips in Vietnamese, useful phrases read in that country's voice, and two role-plays.
- Twelve new role-plays (category "Đồng nghiệp các nước") spoken with the persona's voice when the phone has it installed.
- Free chat with a persona through the on-device AI. Each turn makes two calls: one corrects only your last message ("Nên nói: ..."), one answers in character with a short reply and a question. Splitting the calls was measured to work better on Qwen2.5 1.5B than a single combined prompt.
- Content test that every persona points at real role-plays.

## [1.6.0] - 2026-12-08

### Added
- "Nghe nhiều giọng": 40 recordings from the Speech Accent Archive (UK, Pakistan, India, Nigeria, Australia, USA, Philippines, Singapore, Ireland, Vietnam), everyone reading the same paragraph. Listen by country, or play "Đoán giọng" (guess the country).
- "Giọng người thật" in the Vietnamese -> English drill: 1,033 sentences have a human recording by Tatoeba user CK, downloaded on first play and then played offline.
- Credits for both sources on the Sources screen and in the README; content tests check the accent files and recording licences.

## [1.5.0] - 2026-12-08

### Added
- Export all progress (profile, word cards, lessons, days, errors, spoken answers, tests, hidden items) to a JSON file, and import it back after a confirmation. Files from newer app versions or other apps are refused with a clear message.
- Android backup rules: progress and settings are included; the AI model, audio packs and the crash log are excluded so the 25 MB backup limit is never exceeded.
- "Câu tiếng Việt dịch sai? Ẩn câu này" in the Vietnamese -> English drill hides a bad pair on this phone; hidden pairs travel with the export file.
- Unit tests for the backup format.

## [1.4.0] - 2026-12-08

### Added
- Product documents: PRD, roadmap, architecture decision records, privacy notes, contributing and release guides.
- Database schema history in `app/schemas` and an automatic migration to schema 2 (hidden content items). An instrumented test checks that progress survives the migration.
- Unit tests for answer scoring, spaced repetition and CEFR levels, plus a test that parses every content file and checks ids, levels, links and attribution.
- Android Lint with a baseline, and a content check for ASCII punctuation.
- GitHub Actions: lint, tests and a debug build on every push and pull request; a signed release APK attached to a GitHub release for every `v*` tag.
- Release signing from a local key file or CI secrets; the debug build now installs next to the real app as "BiKid's English (dev)".
- Local crash log: Settings can send or clear it. Nothing is uploaded.
- Version shown in Settings.

### Changed
- British voice is the default for new installs, and "Anh" comes first in the accent choices.
- Phrase bank reviewed: 1,594 pairs kept out of 1,800. A pair stays only when the Vietnamese translator declares native Vietnamese on Tatoeba, nobody rated either sentence negatively, and a meaning check found the two sentences equivalent.

### Fixed
- The on-device speech recogniser call is guarded by an API level check.

## [1.3.0] - 2026-12-08

### Added
- Global communication module (14 lessons with role-plays), mixed-country voices, Vietnamese -> English reaction drill with Tatoeba sentences, free international listening sources, adaptive launcher icon.

## [1.2.0] - 2026-12-08

### Changed
- Renamed to BiKid's English with a retro matte titanium design and the Bitter typeface.

## [1.1.0] - 2026-12-08

### Added
- Course extended from A1-A2 to A1-C1, placement test up to C1, level-aware daily plan, level-up offer.

## [1.0.0] - 2026-12-07

### Added
- First release: the A1-A2 roadmap from the Handsome English reel, offline AI tutor, placement test, daily check, error notebook.
