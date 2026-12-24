#!/usr/bin/env python3
"""Reads Documents/ai-check.log (pulled from the device) and prints the variant table of the AI check "Tutor lab".

Usage: python tools/eval/lab_table.py ai-check.log [--classes] [--misses] [--replies]

The table is rebuilt from the per-call lines ("AICHECK LAB fix ..." and "AICHECK LAB reply ..."), not from the summary
lines, so a lab that was stopped half way still gives numbers for the passes that finished. When a variant ran more than
once (the lab was started twice), the last complete run of each variant is used.
"""
import math
import re
import statistics
import sys
from collections import OrderedDict, defaultdict

PAIR = re.compile(r'(\w+)=("(?:[^"\\]|\\.)*"|\S+)')


def parse(path):
    fixes, replies = [], []
    with open(path, encoding='utf-8', errors='replace') as f:
        for raw in f:
            i = raw.find('AICHECK LAB ')
            if i < 0:
                continue
            body = raw[i + len('AICHECK LAB '):].rstrip('\n')
            kind, _, rest = body.partition(' ')
            if kind not in ('fix', 'reply'):
                continue
            d = {k: v[1:-1] if v.startswith('"') else v for k, v in PAIR.findall(rest)}
            if 'variant' not in d:
                continue  # the "LAB fix instructions=..." header line, not a call
            d['ms'] = int(d.get('ms', 0))
            if 'pass' in d:
                d['pass'] = int(d['pass'])
            (fixes if kind == 'fix' else replies).append(d)
    return fixes, replies


def p90(v):
    s = sorted(v)
    return s[max(0, min(len(s) - 1, math.ceil(0.9 * len(s)) - 1))] if s else 0


def med(v):
    return int(round(statistics.median(v))) if v else 0


def latest_run(rows, key):
    """Rows of the last run of one variant: a new run starts when its first item (or turn) shows up again."""
    runs, cur, seen = [], [], set()
    for r in rows:
        k = key(r)
        if k in seen:
            runs.append(cur)
            cur, seen = [], set()
        cur.append(r)
        seen.add(k)
    runs.append(cur)
    return runs[-1]


def fix_table(fixes, show_classes, show_misses):
    by = OrderedDict()
    for r in fixes:
        by.setdefault(r['variant'], []).append(r)
    print('FIX CALL (dev set: 24 errors, 6 correct, 2 passes)')
    print('%-4s %-9s %-9s %-9s %-9s %-7s %-7s %-7s %-6s %-6s' % ('var', 'match P1', 'match P2', 'chgCorr1', 'chgCorr2', 'med ms', 'p90 ms', 'model', 'rules', 'errors'))
    for v, rows in by.items():
        rows = latest_run(rows, lambda r: (r['pass'], r['id']))
        per = defaultdict(lambda: [0, 0])
        for r in rows:
            p = r['pass']
            if r['changedCorrect'] == '-' and r['match'] == 'true':
                per[p][0] += 1
            if r['changedCorrect'] == 'true':
                per[p][1] += 1
        n_err = len({r['id'] for r in rows if r['changedCorrect'] == '-'})
        n_ok = len({r['id'] for r in rows if r['changedCorrect'] != '-'})
        ms = [r['ms'] for r in rows]
        model_ms = [r['ms'] for r in rows if r.get('src') != 'rules']
        rules = sum(1 for r in rows if r.get('src') == 'rules')
        errs = sum(1 for r in rows if 'err' in r)
        print('%-4s %-9s %-9s %-9s %-9s %-7d %-7d %-7d %-6d %-6d' % (
            v, '%d/%d' % (per[1][0], n_err), '%d/%d' % (per[2][0], n_err), '%d/%d' % (per[1][1], n_ok), '%d/%d' % (per[2][1], n_ok),
            med(ms), p90(ms), med(model_ms), rules, errs))
        if show_classes:
            cls = defaultdict(lambda: [0, 0])
            for r in rows:
                if r['changedCorrect'] == '-':
                    cls[r['class']][1] += 1
                    cls[r['class']][0] += r['match'] == 'true'
            print('     per class (both passes): ' + '; '.join('%s %d/%d' % (c, a, b) for c, (a, b) in cls.items()))
        if show_misses:
            for r in rows:
                if r['changedCorrect'] == 'true' or (r['changedCorrect'] == '-' and r['match'] != 'true'):
                    print('     P%s %s %s -> %r%s' % (r['pass'], r['id'], 'CHANGED' if r['changedCorrect'] == 'true' else 'miss', r.get('out', ''), ' ' + r['err'] if 'err' in r else ''))


def reply_table(replies, show_text):
    by = OrderedDict()
    for r in replies:
        by.setdefault(r['variant'], []).append(r)
    print()
    print('REPLY CALL (8 scripted turns)')
    print('%-4s %-7s %-7s %-8s %-6s' % ('var', 'med ms', 'p90 ms', 'avg wds', 'errors'))
    for v, rows in by.items():
        rows = latest_run(rows, lambda r: r['turn'])
        ms = [r['ms'] for r in rows]
        words = [int(r.get('words', 0)) for r in rows]
        print('%-4s %-7d %-7d %-8.1f %-6d' % (v, med(ms), p90(ms), sum(words) / len(words) if words else 0, sum(1 for r in rows if 'err' in r)))
        if show_text:
            for r in rows:
                print('     turn %s %5d ms  %s' % (r['turn'], r['ms'], r.get('out', '')))


def main(argv):
    args = [a for a in argv[1:] if not a.startswith('--')]
    flags = {a for a in argv[1:] if a.startswith('--')}
    if len(args) != 1:
        print(__doc__)
        return 2
    fixes, replies = parse(args[0])
    if not fixes and not replies:
        print('no "AICHECK LAB" lines in', args[0])
        return 1
    if fixes:
        fix_table(fixes, '--classes' in flags, '--misses' in flags)
    if replies:
        reply_table(replies, '--replies' in flags)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv))
