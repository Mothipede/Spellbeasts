"""
The voices of the Archivists that the game has nothing for: how they grunt, and how the Keymaster breathes and speaks. All of it is
calculated here. None of it is taken from the game or from a recording.

    python3 art/sounds/voices.py            writes them into base/src/main/resources/assets/spellbeasts/sounds/archivist
    python3 art/sounds/voices.py folder     writes them as .wav into a folder, to try something out

A voice is a buzz (the vocal cords) and a hiss (the breath), shaped by a mouth that moves from one vowel to the next. What makes it
sound like something in a mask: the pitch stands still or steps instead of gliding, and a metal tube behind the mouth rings along.
"""
import os, subprocess, sys
import numpy as np

RATE = 48000
OUT = os.path.join(os.path.dirname(__file__), "../../base/src/main/resources/assets/spellbeasts/sounds/archivist")
FRAME, HOP = 1536, 384
# The first three resonances of the mouth in Hz. There are no words, only the shapes between which a mouth mumbles.
VOWELS = {"a": (700, 1150, 2500), "o": (480, 850, 2400), "u": (330, 780, 2250), "e": (480, 1650, 2500), "i": (300, 2050, 2800), "m": (250, 1050, 2150), "h": (600, 1300, 2600)}

def curve(points, n):
    """From (seconds, value) points, in straight lines."""
    return np.interp(np.arange(n) / RATE, *zip(*points))

def buzz(pitch, rasp, rnd):
    """The vocal cords. Rasp makes every second beat weaker and no two beats alike, like a throat full of gravel."""
    phase = np.cumsum(pitch) / RATE
    beat = phase.astype(int)
    uneven = 1 - rasp * (.55 * (beat % 2) + .45 * rnd.random(beat[-1] + 1)[beat])
    return (1 - 2 * (phase % 1)) * uneven

def mouth(s, shapes, size, sharp=1.0, bright=.0):
    """Lets the sound through a mouth of this size (1 is a man's, more is bigger), whose shape changes at the given seconds."""
    n, window = len(s), np.hanning(FRAME + 1)[:-1]
    s, out = np.pad(s, (FRAME, FRAME)), np.zeros(n + 2 * FRAME)
    hertz = np.fft.rfftfreq(FRAME, 1 / RATE)
    times = [t for t, _ in shapes]
    table = np.array([VOWELS[v] for _, v in shapes], float) / size
    for i in range(0, n + FRAME, HOP):
        middle = (i - FRAME / 2) / RATE
        gain = np.zeros(len(hertz))
        for k, (wide, loud) in enumerate([(90, 1), (120, .55), (190, .28)]):
            at = np.interp(middle, times, table[:, k])
            gain += loud / (1 + ((hertz - at) / (wide / sharp)) ** 2)
        gain += .03
        gain *= (1 + (hertz / 500) ** 2) ** (bright / 2)
        gain *= 1 / (1 + (hertz / 5200) ** 4)
        out[i:i + FRAME] += np.fft.irfft(np.fft.rfft(s[i:i + FRAME] * window) * gain, FRAME)
    return out[FRAME:-FRAME] * HOP * 2 / FRAME

def tube(s, millis, back):
    """A metal tube of this length, which gives back part of what goes in."""
    d = int(millis * RATE / 1000)
    out = s.copy()
    for i in range(d, len(out), d):
        part = out[i - d:i]
        out[i:i + d] += back * part[:len(out[i:i + d])]
    return out

def finish(s, loud):
    """Takes out the rumble, brings it to this loudness (of its loudest fifth of a second) and softens the edges."""
    spectrum, hertz = np.fft.rfft(s), np.fft.rfftfreq(len(s), 1 / RATE)
    s = np.fft.irfft(spectrum * (hertz ** 4 / (hertz ** 4 + 55 ** 4)), len(s))
    power = np.convolve(s * s, np.ones(4800) / 4800, "same").max()
    s = np.tanh(s * 10 ** (loud / 20) / np.sqrt(power))
    edge = int(.006 * RATE)
    s[:edge] *= np.linspace(0, 1, edge); s[-edge:] *= np.linspace(1, 0, edge)
    return s * .95

def voice(seconds, pitch, loud, shapes, rnd, size=1.0, rasp=.0, breath=.1, ring=4.3, back=.45, tuned=(1,), bright=.7, loudness=-13):
    """
    :param pitch: (seconds, Hz) points
    :param loud: (seconds, 0 to 1) points
    :param tuned: the same voice at these multiples of the pitch at once, like a choir in one helmet
    """
    n = int(seconds * RATE)
    hertz = curve(pitch, n)
    cords = sum(buzz(hertz * t, rasp, rnd) for t in tuned) / len(tuned) ** .5
    air = rnd.normal(0, .5, n)
    # The breath comes in beats with the voice.
    s = (cords * (1 - breath) + air * breath * (.6 + .4 * np.sin(2 * np.pi * np.cumsum(hertz) / RATE))) * curve(loud, n) ** 1.5
    s = mouth(s, shapes, size, bright=bright)
    return finish(np.tanh(2.2 * tube(s, ring, back) / np.abs(s).max()), loudness)

def steps(pitches, each):
    """A pitch that jumps and then stands still."""
    return [p for i, hertz in enumerate(pitches) for p in ((i * each, hertz), ((i + 1) * each - .004, hertz))]

def breath(seconds, loud, colour, rnd, back):
    """Air through a mask: two resonances, a tube and a little flutter of its valve."""
    n = int(seconds * RATE)
    flutter = 1 + .18 * np.sin(2 * np.pi * np.cumsum(np.linspace(27, 21, n)) / RATE)
    return tube(mouth(rnd.normal(0, 1, n) * curve(loud, n) * flutter, colour, 1.0, sharp=.7), 3.1, back)

def valve(rnd):
    """The click with which the mask shuts."""
    n = int(.03 * RATE)
    return tube(rnd.normal(0, 1, n) * np.exp(-np.arange(n) / 130), 1.3, .6)

def joined(parts, seconds):
    out = np.zeros(int(seconds * RATE))
    for at, s, gain in parts:
        i = int(at * RATE)
        out[i:i + len(s)] += gain * (s / np.abs(s).max())[:len(out) - i]
    return out

def all_voices():
    for i in range(1, 4):
        r = lambda salt: np.random.default_rng(100 * salt + i)
        up = [1, 1.07, .94][i - 1]
        # The Catcher is the plain one.
        yield f"catcher_hurt_{i}", voice(.34, [(0, 128 * up), (.08, 118 * up), (.34, 84 * up)], [(0, 0), (.02, 1), (.13, .8), (.34, 0)],
            [(0, "h"), (.07, "ao"[i % 2]), (.34, "u")], r(1), 1.05, .3, .2)
        # The Guard is the biggest, and his throat is full of gravel.
        yield f"guard_hurt_{i}", voice(.46, [(0, 88 * up), (.1, 80 * up), (.46, 56 * up)], [(0, 0), (.03, 1), (.2, .85), (.46, 0)],
            [(0, "u"), (.1, "oao"[i - 1]), (.46, "u")], r(2), 1.3, .85, .34, ring=6.1, back=.5)
        # The Scribe is offended: short, through the nose, and up at the end.
        yield f"scribe_hurt_{i}", voice(.25, [(0, 205 * up), (.1, 198 * up), (.25, 262 * up)], [(0, 0), (.012, 1), (.12, .75), (.25, 0)],
            [(0, "h"), (.05, "eie"[i - 1]), (.25, "m")], r(3), .86, .08, .16, ring=2.7, back=.4, bright=1.3, loudness=-15)
        # The gravel under the Guard's mutter.
        yield f"guard_rasp_{i}", voice(1.3, [(0, 62 * up), (.35, 70 * up), (.8, 58 * up), (1.3, 50 * up)], [(0, 0), (.08, .9), (.4, .5), (.55, 1), (.95, .55), (1.3, 0)],
            [(0, "m"), (.25, "o"), (.5, "u"), (.75, "a"), (1.3, "m")], r(8), 1.35, 1, .5, ring=6.1, back=.5, loudness=-20)
        # The Keymaster hardly shows it. Two voices a fifth apart.
        yield f"keymaster_hurt_{i}", voice(.5, steps([98 * up, 87 * up, 73 * up], .17), [(0, 0), (.02, 1), (.28, .8), (.5, 0)],
            [(0, "o"), (.15, "a"), (.5, "u")], r(4), 1.2, .25, .2, ring=5.2, back=.62, tuned=(1, 1.5, .5), loudness=-12)
    for i in range(1, 3):
        r = lambda salt: np.random.default_rng(100 * salt + i)
        up = [1, .93][i - 1]
        yield f"catcher_death_{i}", voice(.95, [(0, 140 * up), (.2, 122 * up), (.95, 58 * up)], [(0, 0), (.03, 1), (.4, .7), (.95, 0)],
            [(0, "a"), (.3, "o"), (.95, "u")], r(5), 1.05, .45, .25)
        yield f"guard_death_{i}", voice(1.25, [(0, 92 * up), (.3, 78 * up), (1.25, 40)], [(0, 0), (.04, 1), (.6, .75), (1.25, 0)],
            [(0, "o"), (.35, "a"), (1.25, "u")], r(6), 1.3, .95, .4, ring=6.1, back=.5)
        yield f"scribe_death_{i}", voice(.85, [(0, 250 * up), (.15, 285 * up), (.85, 120 * up)], [(0, 0), (.02, 1), (.35, .7), (.85, 0)],
            [(0, "h"), (.1, "e"), (.45, "a"), (.85, "m")], r(7), .86, .2, .25, ring=2.7, back=.4, bright=1, loudness=-14)
    r = np.random.default_rng(900)
    out = lambda rnd: breath(1.35, [(0, 0), (.08, 1), (.5, .8), (1.35, 0)], [(0, "a"), (1.35, "u")], rnd, .6)
    into = lambda rnd: breath(1.05, [(0, 0), (.25, .55), (.85, 1), (1.05, 0)], [(0, "u"), (1.05, "e")], rnd, .68)
    for i in range(1, 4):
        # In, the valve, out.
        yield f"keymaster_breath_{i}", finish(joined([(0, into(r), .7), (1.06, valve(r), .3), (1.16, out(r), 1)], 2.55), -19)
    for i, (notes, shapes) in enumerate([((87, 87, 78, 73), "oumao"), ((73, 82, 82, 65, 65), "uomaou"), ((92, 78, 78, 69), "aumou")], 1):
        # In, the valve, and then he speaks: notes that stand still, one for each sound of his mouth.
        each = .19
        said = len(notes) * each + .15
        loud = [(0, 0)] + [p for k in range(len(notes)) for p in ((k * each + .03, 1), ((k + 1) * each - .035, .75), ((k + 1) * each, .22))] + [(said, 0)]
        words = voice(said, steps(notes, each) + [(said, notes[-1] * .94)], loud, [(k * each, v) for k, v in enumerate(shapes)], r, 1.22, .22, .18,
            ring=5.2, back=.62, tuned=(1, 1.5, .5))
        yield f"keymaster_speaks_{i}", finish(joined([(0, into(r), .28), (1.06, valve(r), .15), (1.14, words, 1)], 1.2 + said), -15)
    fall = voice(1.5, steps([110, 98, 87, 73, 61, 49], .2) + [(1.5, 36)], [(0, 0), (.03, 1), (.9, .8), (1.5, 0)], [(0, "a"), (.5, "o"), (1.5, "u")], r, 1.25, .5, .3,
        ring=5.2, back=.66, tuned=(1, 1.5, .5))
    yield "keymaster_death_1", finish(joined([(0, fall, 1), (1.3, out(r), .45)], 2.7), -12)

def main(folder=None):
    os.makedirs(folder or OUT, exist_ok=True)
    for name, s in all_voices():
        raw = (np.clip(s, -1, 1) * 32767).astype("<i2").tobytes()
        end = ["-c:a", "libvorbis", "-q:a", "5", "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", f"{OUT}/{name}.ogg"] if folder is None else [f"{folder}/{name}.wav"]
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "s16le", "-ar", str(RATE), "-ac", "1", "-i", "-", *end], input=raw, check=True)
        print(name, f"{len(s) / RATE:.2f} s")

if __name__ == "__main__": main(*sys.argv[1:])
