# 6. Phoneme-level pronunciation scoring on the phone

Status: accepted

## Context
Until 2.1 the app graded speaking through the phone's speech recognizer: it compared the recognized words with the expected sentence. A recognizer is built to guess the intended word, so "sink" for "think" or "bag" without its final /g/ is usually recognized as the right word and never flagged. Those are exactly the errors Vietnamese speakers make: final consonants, clusters, /θ/ and /ð/, final /l/, /ʃ/ against /s/.

## Decision
Score pronunciation phone by phone with a CTC phoneme recognizer, fully on the phone.

- **Model:** wav2vec2 fine-tuned on speechocean762 (English read by learners) by nrshoudi, exported to ONNX int8 by asingingbird, Apache-2.0, 357 MB. Its vocabulary is ARPAbet, so it lines up with CMUdict without a translation table. It is downloaded once on request and checked by SHA-256. ONNX Runtime runs it.
- **Expected phones:** CMUdict (BSD-2). Where a word has several pronunciations, the one that best fits the audio is used.
- **Score:** CTC Viterbi forced alignment of the expected phones, then Goodness of Pronunciation per phone: the mean, over the aligned frames, of log P(expected phone) minus the best log P in that frame. Stress and error variants of a phone are merged into one class first, so stress is not counted as an error.
- **Judging rules**, chosen on real recordings (Speech Accent Archive paragraph, 10 native and 3 Vietnamese speakers):
  - Consonant: an error below -6, a near miss below -4. Vowel: an error only below -7, because vowels vary most between accents.
  - Not graded: function words (a, the, to, and...) because they are reduced in natural speech; R after a vowel, because British and many other accents drop it; a consonant shared across a word boundary ("six spoons"), because it is said once.
  - /ɔɪ/ is never an error, only a near miss: the model flagged it for 2 of 4 native speakers.
  - The sentence score counts words, not phones: a word with an error counts 0, a word with only near misses counts half.
- **Minimal pairs:** the best alignment score of the target word against the other word of the pair, per frame. At least +0.1 is "clear", 0 to 0.1 "unclear", below 0 "sounds like the other word".
- **Intonation:** pitch by YIN (written in Kotlin; TarsosDSP is GPL), as semitones around the speaker's median over the voiced part, compared by correlation with the same sentence synthesized by the TTS voice.

## Measurements (2026-12-08)
- PC, Speech Accent Archive paragraph, 222 phones: natives 2.3 phones flagged on average, Vietnamese speakers 9 to 20.
- A recent flagship Android phone: model load 724 ms; a 2-3 s sentence 150-330 ms of inference; the 22-33 s paragraph scored in 3.6-6.7 s end to end.
- Same phone, word score on the paragraph: natives 91-96, Vietnamese speakers 51-67.
- A unit test checks the Kotlin scorer against the Python reference on the same model output (tolerance 0.02 per phone).

## Consequences
- Errors a recognizer forgives are now visible, with a tip in Vietnamese for each.
- 357 MB more on disk when the learner opts in. Without it the rest of the app works as before.
- The model can still be wrong, more so with noise. The screen says the score is a guide for practice, not an exam mark, and the thresholds should be retuned with real learners' recordings.
- espeak-ng was not used for missing words because it is GPL; words not in CMUdict are shown as not graded.
