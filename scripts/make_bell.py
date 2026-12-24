#!/usr/bin/env python3
"""Writes the built-in alarm sound, app/src/main/res/raw/bell.wav. Standard library only.

A rising four-note bell phrase that repeats with a short rest. Made from sine waves here, so it has no license to track.
"""
import array, math, pathlib, wave

RATE = 22050
NOTES = [(0.0, 587.33), (0.32, 739.99), (0.64, 880.0), (0.96, 1174.66), (1.6, 880.0), (1.92, 1174.66)]
PARTIALS = [(1, 1.0, 3.5), (2.0, 0.45, 5), (3.01, 0.22, 7), (4.2, 0.10, 10)]  # ratio, loudness, decay
LENGTH = 3.2

mix = [0.0] * int(RATE * LENGTH)
for start, pitch in NOTES:
    first = int(start * RATE)
    for i in range(first, len(mix)):
        t = (i - first) / RATE
        attack = min(1.0, t / 0.004)
        mix[i] += attack * sum(a * math.exp(-d * t) * math.sin(2 * math.pi * pitch * r * t) for r, a, d in PARTIALS)
fade = int(RATE * 0.05)  # so the loop point doesn't click
for i in range(fade):
    mix[-1 - i] *= i / fade
peak = max(map(abs, mix))
samples = array.array("h", (int(v / peak * 31000) for v in mix))

out = pathlib.Path(__file__).parent.parent / "app/src/main/res/raw/bell.wav"
with wave.open(str(out), "wb") as w:
    w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE); w.writeframes(samples.tobytes())
print(out, out.stat().st_size, "bytes")
