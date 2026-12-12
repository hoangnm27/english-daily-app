# Phase 2a - Purchasing track and work email templates (v3.5.0)

Status: accepted (2026-12-10)

## Who it is for
An office purchasing specialist at a Vietnamese consumer-electronics wholesaler and retailer. She buys
from authorised distributors and works with the brands' partner staff. She wants better English for
work (calls, meetings, emails, reading product and price documents) and for daily life. Level unknown:
the placement test sets it. She will pick the tracks "Mua hàng, nhà cung cấp" and "Văn phòng, hành chính".

## Scope
1. **Track `purchasing`** ("Mua hàng, nhà cung cấp"), English "purchasing and supplier management in
   consumer electronics". Added to `Tracks.jobs` (16 jobs) and to `tools/tag_tracks.py` KNOWN.
2. **Content for `purchasing`**, A2 to B2, written for this app:
   - 8 vocabulary topics, 13 words each, IPA from the bundled CMUdict via `tools/fill_ipa.py`.
   - 8 listening dialogues ("A:" / "B:" lines, two voices), 3 questions each.
   - 10 role-plays, new category `purchasing`; the partner is a distributor account manager, an Apple
     partner manager, a logistics coordinator or the learner's own manager.
   - 4 mini stories, 4 shadowing sets, 20 quick questions (topic `purchasing`).
   - Topics: quotations and price lists; purchase orders; stock, allocation and lead time; delivery,
     ETA and shipping problems; product names and specs (iPhone, iPad, Mac, Watch, AirPods: model,
     storage, colour, part number); launches, promotions and rebates; invoices, payment terms, credit
     notes; warranty, defective units and returns; sell-in and sell-out reports; negotiation.
3. **Content for `office`**: 3 vocabulary topics (schedules and meetings, documents and approvals,
   reports and numbers), 2 listening dialogues, 3 role-plays.
4. **Work email templates** (new feature): `content/emails.json`, 14 short templates (12 purchasing,
   2 office): request a quotation, place an order, confirm a PO, ask for ETA, chase a late delivery,
   report damaged or missing units, request a better price, ask for allocation for a launch, invoice
   query, ask for a credit note, request a meeting, follow up after a meeting, reschedule a meeting,
   leave request. Each has a Vietnamese situation, subject, body, and 4-6 key phrases with Vietnamese.
   Screen "Viết email công việc" in the Luyện nói tab: list (track filter chips like other lists) -> template
   (read aloud, key phrases, copy) -> "Tự viết" box where the AI tutor comments on the learner's email,
   or a plain checklist when the tutor model is not installed.
5. Tests: track ids known (existing test), emails parse with unique ids and known levels and tracks,
   purchasing learner gets a non-trivial course (counts).

## How content is added
New items are written in `tools/content/purchasing.json` (one file, sections per content file) and
merged by `tools/add_content.py`, which replaces items with the same id and appends new ones, keeps the
JSON format byte-stable (indent=1, ensure_ascii=False, no trailing newline), keeps IPA already filled
by `tools/fill_ipa.py`, and fails on a duplicate id across sources. `content_tracks.csv` gets a row per
new item and `tag_tracks.py` writes the tracks, so the table stays the single source of tracks.
The sources are split by kind: `purchasing_vocab.json`, `purchasing_listening.json`,
`purchasing_shadowing.json`, `purchasing_roleplays.json`, `purchasing_speaking_extra.json` (stories,
quick questions) and `purchasing_emails.json`.

## Not in scope
- Other job tracks (later releases).
- Email in the daily plan; the plan stays as it is.
- Real Apple programme names, prices or internal terms: companies, people and numbers are invented.
  Product names are public brand names.

## Risks
- Content errors: every item gets read back once by a second pass (grammar, level, Vietnamese).
- Daily plan for a purchasing learner: listening/role-play/story pools grow by the new items; checked
  on the emulator with a new profile.
