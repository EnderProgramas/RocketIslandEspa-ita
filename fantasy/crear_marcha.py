"""Compose the original menu cue, Marcha del Huerto, into a mono WAV."""

import math
from pathlib import Path
import random
import struct
import sys
import wave

RATE = 22050
BEAT = 60 / 104
BAR = 4 * BEAT
TOTAL = round(8 * BAR * RATE)
TAU = 2 * math.pi
SCORE = [
    [(0, 67, .9), (1, 72, .7), (2, 75, .65), (3, 77, .78)],
    [(0, 79, 1.2), (1.5, 75, .4), (2, 74, .7), (3, 72, .78)],
    [(0, 70, .85), (1, 74, .65), (2, 77, .85), (3, 75, .72)],
    [(0, 74, 1.15), (1.5, 72, .42), (2, 70, .85), (3, 67, .72)],
    [(0, 72, .85), (1, 75, .8), (2, 79, .8), (3, 82, .64)],
    [(0, 80, 1.2), (1.5, 79, .42), (2, 77, .88), (3, 75, .8)],
    [(0, 74, .8), (1, 77, .7), (2, 79, .65), (3, 83, .8)],
    [(0, 84, 1.3), (1.5, 79, .42), (2, 75, .7), (3, 72, .72)],
]
BASS = [48, 48, 46, 43, 48, 53, 43, 48]
track = [0.0] * TOTAL
rng = random.Random(1492)


def horn(start, duration, midi, level, overtones):
    first = round(start * RATE)
    seconds = duration * BEAT
    freq = 440 * 2 ** ((midi - 69) / 12)
    for i in range(min(round(seconds * RATE), TOTAL - first)):
        t = i / RATE
        attack = min(1.0, t / .045)
        tail = min(1.0, (seconds - t) / .12)
        phase = TAU * freq * t + .12 * math.sin(TAU * 5.1 * t)
        tone = sum(gain * math.sin(phase * harmonic)
                   for harmonic, gain in enumerate(overtones, start=1))
        track[first + i] += level * attack * tail * tone


def drum(start, accent):
    first = round(start * RATE)
    last = 0.0
    for i in range(min(round(.17 * RATE), TOTAL - first)):
        t = i / RATE
        sample = rng.uniform(-1, 1)
        noise = sample - .7 * last
        last = sample
        hit = math.sin(TAU * (146*t - 174*t*t))
        track[first + i] += accent * min(1, t / .003) * (hit * math.exp(-45*t) + .32 * noise * math.exp(-40*t))


for m, melody in enumerate(SCORE):
    for beat, note, length in melody:
        horn(m * BAR + beat * BEAT, length, note, .20, (1, .28, .17, .06))
    for beat in range(4):
        horn(m * BAR + beat * BEAT, .58, BASS[m] + (7 if beat in (1, 3) else 0),
             .16, (1, .24, .08))
        drum(m * BAR + beat * BEAT, .10 if beat % 2 == 0 else .045)
        if beat in (1, 3):
            drum(m * BAR + (beat + .75) * BEAT, .05)

with wave.open(str(Path(sys.argv[1])), "wb") as wav:
    wav.setparams((1, 2, RATE, TOTAL, "NONE", "not compressed"))
    wav.writeframes(struct.pack("<" + "h" * TOTAL, *(round(28_000 * p) for p in track)))
