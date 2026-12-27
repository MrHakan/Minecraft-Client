#!/usr/bin/env python3
"""How people play Minecraft, measured: the figures behind Gaze, Felling and the steps of the Navigator.

Reads recordings of the contractor data of OpenAI's Video PreTraining (https://github.com/openai/Video-Pre-Training):
for every tick of a session where the player stood and looked, which keys and buttons were down, and what the
game's own statistics counted. Nothing of it is kept in this repository; docs/HUMAN_PLAY.md has what came out.

    python3 tools/human-play/measure.py fetch  <folder> [clips]   # 115 clips are 3.5 GB; only the .jsonl, never the video
    python3 tools/human-play/measure.py report <folder>
    python3 tools/human-play/measure.py people <folder> [sessions]  # 14 sessions of each person, for how far people are from each other

Needs numpy. `fetch` takes the first clip of a session, where people start from nothing and go for wood.

The names of the files begin with who played, as three words (paper, appendix B.2), and go on with the session. `fetch` spreads its
clips over sessions and not over people, so 42 of the 115 are by one of them. `people` takes the same number of sessions of each
of the 24 there are, and keeps of a recording only what CrowdMaker reads: a line a tick, and nothing that was not asked for.
"""
import collections
import concurrent.futures
import glob
import json
import math
import os
import random
import re
import sys
import urllib.request

HOME = 'https://openaipublic.blob.core.windows.net/minecraft-rl/'
INDEX = HOME + 'snapshots/all_7xx_Apr_6.json'
YAW, PITCH, X, Y, Z, ATTACK, FORWARD, JUMP, SNEAK, SCREEN, LOGS = range(11)


def fetch(folder, clips):
    os.makedirs(folder, exist_ok=True)
    sessions = collections.defaultdict(lambda: collections.defaultdict(list))
    for path in json.load(urllib.request.urlopen(INDEX))['relpaths']:
        found = re.match(r'data/[\d.]+/(.+)-([0-9a-f]{12})-(\d{8})-(\d{6})\.mp4', path)
        if found:
            name, person, day, time = found.groups()
            sessions[person][name, day].append((time, path))
    chance, chosen = random.Random(7), []
    for days in sessions.values():
        keys = list(days)
        chance.shuffle(keys)
        chosen += [sorted(days[key])[0][1][:-4] + '.jsonl' for key in keys[:3]]
    chance.shuffle(chosen)

    def one(path):
        to = os.path.join(folder, os.path.basename(path))
        try:
            if not os.path.exists(to):
                urllib.request.urlretrieve(HOME + path, to + '.part')
                os.replace(to + '.part', to)
            return True
        except OSError:
            return False  # Some that are listed are not there.

    with concurrent.futures.ThreadPoolExecutor(8) as pool:
        print(sum(pool.map(one, chosen[:clips])), 'of', clips, 'clips')


SNAPSHOTS = ['all_6xx_Jun_29', 'all_7xx_Apr_6', 'all_8xx_Jun_29', 'all_9xx_Jun_29', 'all_10xx_Jun_29']


def walk(job):
    """One recording, as place, view, whether nothing but walking went on, and the keys for forward and for jumping."""
    path, to = job
    if os.path.exists(to):
        return True
    lines, before = [], None
    try:
        with urllib.request.urlopen(HOME + path, timeout=60) as recording:
            for line in recording:
                try:
                    tick = json.loads(line)
                except ValueError:
                    continue
                stats, keys = tick.get('stats', {}), tick['keyboard']['keys']
                wet = sum(stats.get(f'minecraft.custom:minecraft.{way}_one_cm', 0) for way in ('swim', 'walk_under_water', 'walk_on_water'))
                free = not tick['isGuiOpen'] and not {0, 1} & set(tick['mouse']['buttons']) and (before is None or wet <= before)
                before = wet
                lines.append(f"{tick['xpos']:.4f},{tick['ypos']:.4f},{tick['zpos']:.4f},{tick['yaw']:.3f},{tick['pitch']:.3f},"
                             f"{free:d},{'key.keyboard.w' in keys:d},{'key.keyboard.space' in keys:d}\n")
    except OSError:
        return False  # Some that are listed are not there.
    if len(lines) < 200:
        return False
    with open(to + '.part', 'w') as out:
        out.writelines(lines)
    os.replace(to + '.part', to)
    return True


def people(folder, sessions):
    os.makedirs(folder, exist_ok=True)
    clips = collections.defaultdict(lambda: collections.defaultdict(set))
    for snapshot in SNAPSHOTS:
        for path in json.load(urllib.request.urlopen(f'{HOME}snapshots/{snapshot}.json'))['relpaths']:
            found = re.match(r'data/[\d.]+/([a-z]+-[a-z]+-[a-z]+)-([0-9a-f]{12})-\d{8}-\d{6}\.mp4', path)
            if found:
                clips[found[1]][found[2]].add(path)
    chance, jobs = random.Random(7), []
    for person in sorted(clips):
        order = sorted(clips[person])
        chance.shuffle(order)
        # Whoever played few sessions gives more than the first clip of each.
        each = 1 if len(order) >= 10 else -(-10 // len(order))
        chosen = [path for session in order for path in sorted(clips[person][session])[:each]][:sessions]
        jobs += [(path[:-4] + '.jsonl', os.path.join(folder, f'{person}__{os.path.basename(path)[:-4]}.csv')) for path in chosen]
    with concurrent.futures.ProcessPoolExecutor(8) as pool:
        print(sum(pool.map(walk, jobs)), 'of', len(jobs), 'clips by', len(clips), 'people')


def read(file):
    rows = []
    for line in open(file, 'rb'):
        try:
            tick = json.loads(line)
        except ValueError:
            continue
        keys, logs = tick['keyboard']['keys'], sum(n for name, n in tick.get('stats', {}).items() if name.startswith('minecraft.mine_block:') and name.endswith('_log'))
        rows.append((tick['yaw'], tick['pitch'], tick['xpos'], tick['ypos'], tick['zpos'], 0 in tick['mouse']['buttons'], 'key.keyboard.w' in keys,
                     'key.keyboard.space' in keys, 'key.keyboard.left.shift' in keys, tick['isGuiOpen'], logs))
    return rows


def spread(values, digits=1):
    import numpy as np
    return f'{len(values):6d}   ' + '  '.join(f'{np.percentile(values, p):7.{digits}f}' for p in (10, 25, 50, 75, 90)) if len(values) else '     0'


def report(folder):
    import numpy as np
    with concurrent.futures.ProcessPoolExecutor(max(1, (os.cpu_count() or 2) // 2)) as pool:
        clips = [np.array(rows, float) for rows in pool.map(read, sorted(glob.glob(os.path.join(folder, '*.jsonl')))) if len(rows) > 100]
    turns, shape, walking, digging, hops, trees, looks, setting_off, moves_on = [], [], [], [], [], [], [], [], []
    for clip in clips:
        yaw, pitch, open_ = np.degrees(np.unwrap(np.radians(clip[:, YAW]))), clip[:, PITCH], clip[:, SCREEN] > 0
        moved = np.hypot(np.diff(yaw) * np.cos(np.radians(pitch[:-1])), np.diff(pitch))
        moved[open_[1:] | open_[:-1]] = np.nan
        speed = np.hypot(np.diff(clip[:, X]), np.diff(clip[:, Z]))
        walks, runs = (clip[1:, FORWARD] > 0) & (speed > .15) & (speed < .6), (clip[1:, FORWARD] > 0) & (speed > .25) & (speed < .7)
        walking += list(moved[walks & ~np.isnan(moved)])
        looks += list(pitch[1:][walks])
        went = np.degrees(np.arctan2(-np.diff(clip[:, X]), np.diff(clip[:, Z])))
        for i in range(25, len(speed) - 15):
            if speed[i - 10:i].max() < .01 and clip[i + 1, FORWARD] and speed[i + 4:i + 12].min() > .1 and not open_[i - 20:i + 12].any():
                setting_off.append(abs((went[i + 8] - yaw[i] + 180) % 360 - 180))
        digs = (clip[1:, ATTACK] > 0) & (clip[:-1, ATTACK] > 0) & (speed < .02) & ~np.isnan(moved)
        digging += list(moved[digs])
        if runs.sum() > 200:
            hops.append(clip[1:, JUMP][runs].mean() * 100)
        # One stroke of the hand: a stretch in which the view moves, and does not double back.
        i = 0
        while i < len(moved):
            if not moved[i] > .6:
                i += 1
                continue
            j = i
            while j < len(moved) and moved[j] > .6:
                j += 1
            if 2 <= j - i <= 40 and 2 < i and j < len(moved) - 3:
                stroke = moved[i:j]
                angle = math.hypot((yaw[j] - yaw[i]) * math.cos(math.radians(pitch[i:j].mean())), pitch[j] - pitch[i])
                if angle > 3 and stroke.sum() / angle < 1.15:
                    turns.append((angle, j - i, stroke.max()))
                    if angle > 30 and j - i > 2:
                        done = np.concatenate([[0], np.cumsum(stroke)]) / stroke.sum()
                        shape.append(np.interp(np.linspace(0, 1, 11), np.linspace(0, 1, len(done)), done))
            i = j + 1
        run = []
        for tick in [i + 1 for i in np.nonzero(np.diff(clip[:, LOGS]) == 1)[0]] + [None]:
            far = run and (tick is None or tick - run[-1] > 160 or math.hypot(clip[tick, X] - clip[run[-1], X], clip[tick, Z] - clip[run[-1], Z]) > 3)
            if far:
                if len(run) >= 4:
                    trees.append((clip, run))
                    for one, two in zip(run, run[1:]):
                        still = np.nonzero(moved[one - 1:two] > .6)[0]
                        moves_on += list(still[:1])
                run = []
            if tick is not None:
                run.append(tick)
    turns = np.array(turns)
    print(len(clips), 'clips,', sum(map(len, clips)), 'ticks\n' + ' ' * 45 + 'count   ' + '  '.join(f'{p:>6d}%' for p in (10, 25, 50, 75, 90)))
    line = lambda name, values, digits=1: print(f'{name:42s}', spread(values, digits))
    for low, high in ((3, 6), (6, 12), (12, 25), (25, 50), (50, 90), (90, 180)):
        some = turns[(turns[:, 0] >= low) & (turns[:, 0] < high)]
        line(f'turns of {low} to {high} degrees, ticks', some[:, 1])
        line('    fastest, degrees a tick', some[:, 2])
    slope, start = np.polyfit(np.log2(turns[:, 0]), turns[:, 1], 1)
    print(f'ticks of a turn = {start:.2f} + {slope:.2f} * log2(degrees)')
    print('share of a turn done after each tenth of its time:', np.round(np.median(shape, 0), 2))
    print(f'view at rest: {np.mean(np.array(walking) < .2) * 100:.0f}% of the ticks walking, {np.mean(np.array(digging) < .05) * 100:.0f}% of the ticks digging')
    line('pitch while walking, degrees down', looks)
    line('view off the way gone when setting off', setting_off)
    line('jump held while running, % per person', hops)
    for nth in range(6):
        line(f'pitch at log {nth + 1}', [clip[run[nth] - 1, PITCH] for clip, run in trees if len(run) > nth])
    line('ticks from a log breaking to the view moving', moves_on)
    order = collections.Counter()
    for clip, run in trees:
        first, second, third = (clip[tick - 1, PITCH] for tick in run[:3])
        order[tuple('down' if b > a + 12 else 'up' if b < a - 12 else 'same' for a, b in ((first, second), (second, third)))] += 1
    print('view from the first log to the second to the third:', ', '.join(f'{a} then {b} {n * 100 // len(trees)}%' for (a, b), n in order.most_common(5)))
    under = [(clip, run, [t for t in run if clip[t - 1, PITCH] < -72]) for clip, run in trees]
    line('distance to the trunk at the first log', [math.hypot(clip[run[0], X] - math.floor(clip[up[-1], X]) - .5, clip[run[0], Z] - math.floor(clip[up[-1], Z]) - .5) for clip, run, up in under if up], 2)
    crouched = [np.mean([clip[t, SNEAK] for t in range(max(0, run[0] - 40), run[-1]) if clip[t, ATTACK]] or [0]) for clip, run in trees]
    print(f'trees with any crouching: {np.mean(np.array(crouched) > .05) * 100:.0f}% of {len(trees)}')


if __name__ == '__main__':
    if len(sys.argv) < 3 or sys.argv[1] not in ('fetch', 'report', 'people'):
        sys.exit(__doc__)
    if sys.argv[1] == 'fetch':
        fetch(sys.argv[2], int(sys.argv[3]) if len(sys.argv) > 3 else 150)
    elif sys.argv[1] == 'people':
        people(sys.argv[2], int(sys.argv[3]) if len(sys.argv) > 3 else 14)
    else:
        report(sys.argv[2])
