"""
The beam out of an eye of the Quiet One. Calculated here, not taken from the game or from a recording. Never a beep or a buzz: a blast
with weight, the air that it tears open, and a high ring that hangs over it.

    python3 art/sounds/beams.py             writes the chosen kind into the sounds of the base mod
    python3 art/sounds/beams.py folder      writes every kind as .wav into a folder, to choose from
"""
import os, sys
import numpy as np
from voices import RATE, ROOT, finish, hall, write

def band(s, low, high):
    """Lets through what lies between these, in Hz."""
    size = 2 * len(s)
    hertz = np.fft.rfftfreq(size, 1 / RATE) + 1e-9
    return np.fft.irfft(np.fft.rfft(s, size) / (1 + (low / hertz) ** 4) / (1 + (hertz / high) ** 4), size)[:len(s)]

def fades(n, seconds, grows=.002):
    t = np.arange(n) / RATE
    return np.minimum(1, t / grows) * np.exp(-t / seconds)

def one(s): return s / np.abs(s).max()

def beam(rnd, weight, tear, ring, notes, rings_for, deep=(190, 48), seconds=.75, loudness=-11, drive=2.6):
    """
    :param weight: how loud the blast is, and likewise the torn air and the ring
    :param notes: what rings, in Hz. They don't fit together, as in struck steel, so that it is never a tune
    :param deep: from where to where the blast falls, in Hz
    """
    n = int(seconds * RATE); t = np.arange(n) / RATE
    fall = deep[1] + (deep[0] - deep[1]) * np.exp(-t / .035)
    blast = np.sin(2 * np.pi * np.cumsum(fall) / RATE) * fades(n, .11) + .8 * one(band(rnd.normal(0, 1, n), 90, 700) * fades(n, .07))
    # The air is torn from high to low.
    air = rnd.normal(0, 1, n)
    torn = one(band(air, 2200, 9000) * fades(n, .035, .0006)) + .8 * one(band(air, 900, 3800) * fades(n, .12, .004))
    off = rnd.uniform(.985, 1.015)
    rings = sum(a * (np.sin(2 * np.pi * f * off * t) + np.sin(2 * np.pi * f * off * 1.0045 * t + 1)) * np.exp(-t / (rings_for * (notes[0] / f) ** .5)) for f, a in zip(notes, (1, .7, .5, .35)))
    # It doesn't ring like a bell: the beam shakes it.
    rings *= np.minimum(1, t / .004) * (1 + .5 * band(rnd.normal(0, 1, n), 40, 160) / .08)
    s = np.tanh(drive * (weight * one(blast) + tear * one(torn))) + ring * one(rings)
    return finish(hall(one(s), rnd, .5, .22, .002), loudness)

def god_beam(rnd, holds, notes=(3140, 4630, 6410, 7900), loudness=-9):
    """
    A pillar of sunlight that burns: it hits with the blast of the heavy beam and the clap and ring of the searing one, roars and crackles for as long as it holds, and snaps off.

    :param holds: for how long, in seconds
    """
    n, m = int((holds + .25) * RATE), int(holds * RATE); t = np.arange(n) / RATE
    # It is fully there at once, sinks a little, and then it is cut off.
    shape = np.interp(t, (0, .004, .08, holds - .012, holds + .012, holds + .1, n / RATE), (0, 1, .8, .9, .12, .02, 0))
    # Electricity: torn air and a deep growl, both chopped 58 times a second, never evenly.
    beat = (np.cumsum(58 * (1 + .07 * one(band(rnd.normal(0, 1, n), 1, 25)))) / RATE) % 1
    chop = .3 + .7 * np.exp(-5 * beat)
    deep = sum(1 - 2 * ((f * t + rnd.random()) % 1) for f in (43.5, 58, 58.7, 87.4))
    growl = one(band(deep, 30, 420))
    roar = one(band(rnd.normal(0, 1, n), 130, 1500)) * 1.3
    sizzle = one(band(rnd.normal(0, 1, n), 1800, 7500)) * chop ** 1.5
    sparks = one(band((rnd.random(n) < 90 / RATE) * rnd.normal(0, 1, n), 1200, 9000))
    held = np.tanh(2.2 * shape * (growl * (.7 + .3 * chop) + roar * chop + .95 * sizzle + .8 * sparks))
    # The blow with which it lands.
    fall = 40 + 130 * np.exp(-t / .05)
    blast = np.tanh(3 * (np.sin(2 * np.pi * np.cumsum(fall) / RATE) * fades(n, .16) + .7 * one(band(rnd.normal(0, 1, n), 80, 2500) * fades(n, .04, .0008))))
    off = rnd.uniform(.985, 1.015)
    rings = sum(a * np.sin(2 * np.pi * f * off * t + 2.5 * one(band(rnd.normal(0, 1, n), 20, 90))) for f, a in zip(notes, (1, .7, .5, .35)))
    # Loudest as it lands, and a little of it stays for as long as the beam holds.
    rings *= np.minimum(1, t / .004) * np.exp(-t / .13) + .25 * shape
    clap = one(band(rnd.normal(0, 1, n), 2200, 9000) * fades(n, .035, .0006))
    return finish(hall(one(band(held, 40, 9000) + .35 * band(held, 700, 9000) * 2 + .85 * blast + .55 * one(rings) + .6 * clap), rnd, .9, .2, .002), loudness)

KINDS = {
    "god": dict(holds=.33),
    "a_heavy": dict(weight=1, tear=.5, ring=.35, notes=(2350, 3730, 5290, 6870), rings_for=.16),
    "b_searing": dict(weight=.55, tear=1, ring=.5, notes=(3140, 4630, 6410, 7900), rings_for=.12, deep=(260, 70)),
    "c_ringing": dict(weight=.95, tear=.45, ring=1, notes=(1870, 3010, 4390, 6130), rings_for=.28, drive=2),
}

CHOSEN = "god"

if __name__ == "__main__":
    folder = sys.argv[1] if len(sys.argv) > 1 else None
    out = folder or ROOT + "/base/src/main/resources/assets/spellbeasts/sounds/quiet_one"
    os.makedirs(out, exist_ok=True)
    for k, (name, how) in enumerate(KINDS.items()):
        for i in range(1, 5):
            if folder or name == CHOSEN: write(f"{out}/{name}_{i}.wav" if folder else f"{out}/beam_{i}.ogg", (god_beam if "holds" in how else beam)(np.random.default_rng(10 * k + i), **how))
