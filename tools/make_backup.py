#!/usr/bin/env python3
"""Builds a BiKid's English backup (format 1) with a believable history, for the Tien bo device checks.

The file goes through the real import (Settings -> Nhap tu file), so the tab is checked on data the app itself
restored. Every time in it is relative to "today" in UTC+7, the zone the emulator is set to for the run
(Asia/Ho_Chi_Minh). The shape matches shared/.../data/Backup.kt (BackupFile) and the entities in Db.kt.

Usage:
    python tools/make_backup.py [--today YYYY-MM-DD] [--out backup-v317.json]

What it contains (the seed is fixed, so two runs give the same file):
    - a profile at level B1 with a 30 minute goal and a 4 s hesitation threshold
    - 40 days of DayLog ending today: a 12-day streak up to today, a day with study time but no XP, then 27 mixed
      days, with XP in every calendar level (0, 1-19, 20-59, 60+) and a daily check score on 15 of them
    - speech attempts over 30 days across quick, vien, roleplay, story, check, tutor and test (all with a latency)
      plus shadow and ipa (no latency use): this week faster than last week, a few at 00:30 and 06:59 local
    - card states in every stage with due cards, on real "topicId:word" keys from the bundled vocab.json, 7 errors, 2 level tests, some finished lessons
"""
import argparse
import json
import os
import random
from datetime import date, datetime, timedelta, timezone

ZONE = timezone(timedelta(hours=7))
EPOCH = date(1970, 1, 1)
APP = "BiKid's English"
VOCAB = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "content", "vocab.json")


def real_words(n):
    """The first n (topicId, word) pairs of the bundled vocabulary: the app finds a card by "topicId:word"."""
    with open(VOCAB, encoding="utf-8") as f:
        topics = json.load(f)["topics"]
    pairs = [(t["id"], w["word"]) for t in topics for w in t["words"][:6]]
    if len(pairs) < n:
        raise SystemExit("vocab.json has fewer than %d words" % n)
    return pairs[:n]


def epoch_day(d):
    return d.toordinal() - EPOCH.toordinal()


def millis(d, hour, minute, second=0):
    """Epoch milliseconds of local (UTC+7) day d at hour:minute:second."""
    return int(datetime(d.year, d.month, d.day, hour, minute, second, tzinfo=ZONE).timestamp() * 1000)


def build(today):
    rnd = random.Random(317)
    t = epoch_day(today)

    # ---- days: 12-day streak ending today, a gap on t-12, then 27 scattered days back to t-39 ----
    xp_cycle = [75, 25, 12, 64, 30, 8, 45, 100, 18, 22, 60, 35]  # covers 1-19, 20-59 and 60+
    days = []
    for back in range(0, 12):
        xp = xp_cycle[back]
        days.append((t - back, xp, "pron,grammar" if xp >= 25 else "vocab"))
    days.append((t - 12, 0, ""))  # the streak breaks here: study time but no XP
    for back in range(13, 40):
        xp = rnd.choice([0, 0, 5, 15, 25, 40, 70])
        days.append((t - back, xp, "vocab" if xp else ""))
    day_logs = []
    scored = 0
    for i, (d, xp, tasks) in enumerate(days):
        check = None
        if xp > 0 and scored < 18 and i % 2 == 0:
            check = min(100, 52 + scored * 2 + rnd.randint(-4, 6))
            scored += 1
            tasks = (tasks + ",check") if tasks else "check"
        day_logs.append({
            "day": d, "xp": xp, "seconds": 0 if xp == 0 and i % 3 else 300 + xp * 20, "tasks": tasks,
            "checkScore": check,
            "checkDetail": "grammar:80,vocab:60,listening:100,speaking:70" if check is not None else "",
        })

    # ---- speech attempts: this week (t-6..t) faster than last week (t-13..t-7), older days thinner ----
    speech = []
    sid = 0

    def attempt(d, hour, minute, kind, latency, score=80):
        nonlocal sid
        sid += 1
        speech.append({
            "id": sid, "at": millis(date.fromordinal(EPOCH.toordinal() + d), hour, minute), "kind": kind,
            "target": "target %d" % sid, "heard": "heard %d" % sid, "score": score, "latencyMs": latency,
        })

    kinds = ["quick", "vien", "roleplay", "story", "check", "tutor", "test"]
    for back in range(0, 7):                       # this week: about 3.2 s
        for n in range(3):
            attempt(t - back, 9 + n * 3, 15, kinds[(back + n) % len(kinds)], 3200 + rnd.randint(-500, 500))
    for back in range(7, 14):                      # last week: about 4.6 s
        for n in range(2):
            attempt(t - back, 10 + n * 4, 40, kinds[(back + n) % len(kinds)], 4600 + rnd.randint(-600, 600))
    for back in range(14, 30, 2):                  # older: about 5.5 s
        attempt(t - back, 18, 5, kinds[back % len(kinds)], 5500 + rnd.randint(-700, 700))
    # Edge times on the local day: 00:30 and 06:59 (the UTC day is the day before), also today.
    attempt(t, 0, 30, "quick", 2800)
    attempt(t, 6, 59, "vien", 3000)
    attempt(t - 1, 0, 30, "story", 3400)
    attempt(t - 8, 6, 59, "roleplay", 4300)
    # Kinds that record no usable latency (shadow, ipa) and one typed answer (latency 0).
    attempt(t - 2, 20, 0, "shadow", 0, 70)
    attempt(t - 3, 20, 5, "ipa", 0, 65)
    attempt(t - 4, 20, 10, "quick", 0, 60)

    # ---- cards: every stage, some due today or before ----
    mastered_due = 2 ** 62 - 1  # Long.MAX_VALUE / 2 rounded down: what Srs writes for a mastered card
    cards = []
    words = real_words(30)
    for i in range(30):
        stage = [1, 1, 1, 2, 2, 3, 4, 5, 6, 6][i % 10]
        if stage == 6:
            due = mastered_due
        elif i % 3 == 0:
            due = t - rnd.randint(0, 3)  # due today or earlier
        else:
            due = t + rnd.randint(1, 20)
        cards.append({
            "key": "%s:%s" % words[i], "topicId": words[i][0], "stage": stage,
            "dueDay": due, "lapses": 1 if i % 4 == 0 else 0,
            "lastReviewed": millis(date.fromordinal(EPOCH.toordinal() + t - 1), 10, 0),
        })

    errors = []
    pairs = [("I goed to school", "I went to school"), ("She don't like tea", "She doesn't like tea"),
             ("He have a car", "He has a car"), ("I am agree", "I agree"), ("Yesterday I see him", "Yesterday I saw him"),
             ("More better", "Better"), ("I look forward to see you", "I look forward to seeing you")]
    for i, (w, c) in enumerate(pairs):
        errors.append({
            "id": i + 1, "createdAt": millis(date.fromordinal(EPOCH.toordinal() + t - 20 + i * 2), 21, 0),
            "source": ["grammar", "speaking", "listening"][i % 3], "wrong": w, "correct": c, "noteVi": "", "reviews": i % 3,
        })

    tests = [
        {"id": 1, "at": millis(date.fromordinal(EPOCH.toordinal() + t - 30), 20, 0), "kind": "placement", "cefr": "A2",
         "grammar": 55, "vocab": 50, "listening": 45, "speaking": 40},
        {"id": 2, "at": millis(date.fromordinal(EPOCH.toordinal() + t - 8), 20, 0), "kind": "weekly", "cefr": "B1",
         "grammar": 70, "vocab": 66, "listening": 58, "speaking": 52},
    ]

    lessons = []
    for i, (lid, kind) in enumerate([("g01", "grammar"), ("g02", "grammar"), ("l01", "listening"), ("r01", "roleplay"),
                                      ("s01", "story"), ("ipa:p", "ipa")]):
        lessons.append({
            "id": lid, "kind": kind, "bestScore": 80 + i, "lastScore": 75 + i, "count": 1 + i % 2,
            "completedAt": millis(date.fromordinal(EPOCH.toordinal() + t - 12 + i), 19, 30),
        })

    profile = {
        "onboarded": True, "name": "Test", "goalMinutes": 30, "accent": "UK", "level": "B1", "reminderHour": 20,
        "reminderMinute": 0, "reminderOn": False, "aiBackend": "CPU", "speechRate": 0.9, "hesitationSec": 4,
        "darkMode": "system", "stickers": "", "bonusDay": 0, "bonusMinutes": 0, "voice": "", "highPitch": True,
        "tracks": None,
    }
    return {
        "format": 1, "app": APP, "versionName": "3.17.0", "schema": 2,
        "exportedAt": millis(today, 12, 0), "profile": profile, "cards": cards, "lessons": lessons,
        "days": sorted(day_logs, key=lambda x: -x["day"]), "errors": errors, "speech": speech, "tests": tests,
        "hidden": [],
    }


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--today", help="YYYY-MM-DD, the emulator's date in UTC+7 (default: now in UTC+7)")
    ap.add_argument("--out", default="backup-v317.json")
    a = ap.parse_args()
    today = date.fromisoformat(a.today) if a.today else datetime.now(ZONE).date()
    b = build(today)
    with open(a.out, "w", encoding="utf-8", newline="\n") as f:
        json.dump(b, f, ensure_ascii=True, separators=(",", ":"))
        f.write("\n")
    due = sum(1 for c in b["cards"] if c["stage"] < 6 and c["dueDay"] <= epoch_day(today))
    print("wrote %s for %s: %d days, %d attempts, %d cards (%d due), %d errors, %d tests, %d lessons" % (
        a.out, today, len(b["days"]), len(b["speech"]), len(b["cards"]), due, len(b["errors"]), len(b["tests"]),
        len(b["lessons"])))


if __name__ == "__main__":
    main()
