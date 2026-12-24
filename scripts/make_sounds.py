"""Generates the app's sounds, so there are no recordings to license. Needs numpy.

Run from the top folder: python3 scripts/make_sounds.py
"""
import wave

import numpy as np

RATE = 32000
rng = np.random.default_rng(7)


def save(name, samples, peak):
    samples = samples / np.abs(samples).max() * peak
    with wave.open(f"app/src/main/res/raw/{name}.wav", "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(RATE)
        out.writeframes((samples * 32767).astype("<i2").tobytes())


def chime():
    """Three rising bell notes."""
    out = np.zeros(int(RATE * 1.0))
    for start, freq in ((0.0, 1046.5), (0.09, 1318.5), (0.18, 1568.0)):
        t = np.arange(len(out) - int(start * RATE)) / RATE
        note = sum(a * np.sin(2 * np.pi * freq * k * t) * np.exp(-t * d) for k, a, d in ((1, 1, 6), (2, 0.35, 9), (3, 0.12, 14)))
        note *= np.minimum(t / 0.004, 1)
        out[int(start * RATE):] += note
    return out * np.minimum(np.arange(len(out))[::-1] / (0.1 * RATE), 1)


def applause(seconds=2.6):
    """A small crowd: many short bursts of filtered noise, each clapper with their own pace and pitch."""
    out = np.zeros(int(RATE * seconds))
    n = int(0.03 * RATE)
    t = np.arange(n) / RATE
    freqs = np.fft.rfftfreq(n, 1 / RATE)
    for _ in range(28):
        center = rng.uniform(900, 2400)
        shape = np.exp(-(((freqs - center) / (center * 0.55)) ** 2))
        gain = rng.uniform(0.3, 1)
        when = rng.uniform(0, 0.35)
        pace = rng.uniform(0.15, 0.26)
        while when < seconds - 0.05:
            clap = np.fft.irfft(np.fft.rfft(rng.standard_normal(n)) * shape, n) * np.exp(-t * 170)
            i = int(when * RATE)
            out[i:i + n] += clap[: len(out) - i] * gain * rng.uniform(0.7, 1)
            when += pace * rng.uniform(0.88, 1.12)
    position = np.arange(len(out)) / RATE
    return out * np.minimum(position / 0.25, 1) * np.clip((seconds - position) / 1.1, 0, 1)


save("chime", chime(), 0.5)
save("applause", applause(), 0.6)
