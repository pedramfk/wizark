"""Rebuild the game's sound effects with python3 tools/generate_sounds.py."""

import math
import random
import struct
import wave
from itertools import zip_longest
from pathlib import Path


RATE = 22050
OUT = Path(__file__).resolve().parents[1] / "assets" / "audio"


def voice(start, length, hz, gain, end=None, *, attack=0.003, edge=0.2, noise=0):
    """Pitch glide with fading harmonics and optional filtered noise. Times in seconds."""
    samples = [0.0] * round(start * RATE)
    count = round(length * RATE)
    phase = hiss = 0.0
    rng = random.Random(hz)
    for i in range(count):
        t = i / (count - 1)
        frequency = hz * ((end or hz) / hz) ** t
        phase += math.tau * frequency / RATE
        envelope = min(1.0, i / (RATE * attack)) * (1 - t) ** 1.6
        harmonics = math.sin(phase * 2) + 0.6 * math.sin(phase * 3)
        tone = math.sin(phase) + edge * (1 - t) * harmonics
        if noise:
            hiss += min(1, frequency / 4000) * (rng.uniform(-1, 1) - hiss)
            tone = (1 - noise) * tone + noise * hiss * 2
        samples.append(gain * envelope * tone)
    return samples


def chimes(notes, spacing, length=0.36, gain=0.20):
    for i, midi in enumerate(notes):
        hz = 440 * 2 ** ((midi - 69) / 12)
        yield voice(i * spacing, length, hz, gain)
        yield voice(i * spacing, length * 0.55, hz * 2.01, gain * 0.30)


def channel():
    """Seamless low drone with detuned metal overtones and a pulsing arc."""
    for i in range(RATE * 2):
        t = math.tau * i / RATE
        ripple = math.sin(5.5 * t) + 0.35 * math.sin(13 * t)
        hum = 0.19 * math.sin(82 * t) + 0.12 * math.sin(123.5 * t + ripple * 0.25)
        grind = math.sin(164 * t + 1.8 * math.sin(246.5 * t) + ripple)
        ring = math.sin(458 * t + 1.25 * math.sin(719.5 * t)) + 0.48 * math.sin(1136 * t + ripple)
        yield (hum + 0.105 * grind + 0.058 * ring) * (0.84 + 0.13 * math.sin(8 * t))


def save(name, *tracks):
    mix = [round(32767 * sum(frame)) for frame in zip_longest(*tracks, fillvalue=0)]
    with wave.open(str(OUT / (name + ".wav")), "wb") as file:
        file.setparams((1, 2, RATE, 0, "NONE", "NONE"))
        file.writeframes(struct.pack(f"<{len(mix)}h", *mix))


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    save("bolt", voice(0, .17, 880, .22, 240), voice(.018, .15, 1320, .09, 360))
    save("dash", voice(0, .29, 650, .35, 3800, noise=.95, attack=.07),
         voice(.04, .20, 200, .10, 880))
    save("slam", voice(0, .42, 150, .35, 36, edge=.45),
         voice(0, .29, 3500, .17, 330, noise=1),
         voice(.08, .42, 440, .09, 220))
    save("beam", voice(0, .50, 440, .20, 880, attack=.06),
         voice(.03, .48, 660, .15, 1320, attack=.06),
         voice(.12, .40, 2400, .14, 500, noise=1))
    save("channel", channel())
    save("jump", voice(0, .24, 330, .22, 985), voice(.05, .23, 495, .08, 1477))
    save("hit", voice(0, .105, 240, .24, 75, edge=.45),
         voice(0, .075, 3900, .17, 550, noise=1))
    save("hurt", voice(0, .18, 245, .30, 110, edge=.6),
         voice(.10, .25, 196, .31, 65, edge=.5))
    save("coin", *chimes([88, 93], .055, .18, .14))
    save("potion", voice(0, .18, 392, .20, 784), voice(.085, .16, 494, .18, 988),
         voice(.17, .24, 659, .16, 1318))
    save("buy", *chimes([69, 73, 76, 81], .072))
    save("wave", *chimes([66, 69, 71, 76], .105))
    save("clear", *chimes([76, 80, 83, 80, 81], .085, .34, .18),
         voice(.34, .46, 220, .20), voice(.34, .39, 554, .12))
    save("shield", voice(0, .13, 580, .32, 90, edge=.34),
         voice(0, .09, 3600, .13, 950, noise=1),
         voice(.02, .25, 1175, .15), voice(.036, .19, 1760, .08))
    save("win", *chimes([64, 69, 71, 73, 76, 74, 76, 81], .11, .46),
         voice(.77, .70, 220, .24), voice(.77, .70, 330, .13))
    save("lose", *chimes([69, 67, 64, 60, 57], .18, .55),
         voice(.72, .68, 110, .24))
    save("boss", voice(0, 1.1, 110, .34, 73, edge=.55, attack=.05),
         voice(.035, 1.0, 165, .20, 109, edge=.4, attack=.05),
         voice(.25, .75, 1100, .30, 350, noise=.85, attack=.12))
