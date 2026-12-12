# 9. Learning tracks

Status: accepted

## Context
Until 3.4 every learner got the same course, written for a QA engineer: standups, bug reports, demos,
releases. A second learner (an iPhone user who does not work in IT) needs communication English for her
own field. Measured by title, IT-specific items were about 16% of vocabulary topics, 27% of listening
units, 17% of shadowing sets and about 60% of role-plays.

## Decision
- **Track ids** live in `shared/.../data/Tracks.kt`: 15 jobs, 16 since 3.5.0 (`it`, `office`, `purchasing`, `sales`, `customer-service`,
  `marketing`, `hr`, `finance`, `banking`, `logistics`, `real-estate`, `hospitality`, `tourism`,
  `healthcare`, `education`, `beauty-retail`) plus `work` for any workplace. Ids never change; labels do.
- **Content** (vocabulary topics, listening units, shadowing sets, role-plays, mini stories, quick
  questions) has an optional `tracks` list. Empty means general: daily life, travel, small talk, shown to
  everyone. Grammar, IPA, global-communication lessons, personas and kids content have no tracks.
- **Tags come from a table**, `tools/content_tracks.csv`, applied by `tools/tag_tracks.py`. The script is
  idempotent and fails on an unknown id, so the table and the JSON cannot drift apart. A unit test checks
  every id in the content is known.
- **Learner setting:** DataStore key `tracks` per profile. Absent = never chosen = no filter, which is
  every profile created before 3.4.0, so an upgrade changes nobody's course. Empty = daily life only.
- **Selection:** `Tracks.eligible(item, learner)`: true for general items, for items that share a track
  with the learner, and for `work` items when the learner has at least one job. `Tracks.filter` falls
  back to the whole list when nothing is eligible, so no plan task is ever empty. The daily plan, new
  vocabulary, the level-up percentage, the course lists and the quick drill use it. Course lists show the
  learner's fields first with a chip for every field.
- **Tutor:** the free conversation prompt gets one line with the learner's jobs in English.

## Not done
- New content for the 14 non-IT jobs. It comes in the next releases, four fields at a time.
- Kids profiles have no tracks.

## Consequences
- A learner who picks only a non-IT job today gets the general and workplace content: 64 of 75 vocabulary
  topics and 28 of 76 role-plays, until that job's content is written.
- Tracks add one short list per item to the content JSON.
