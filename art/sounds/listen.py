"""Makes our sounds as the game would play them, so that they can be heard and measured without starting it.

  python3 art/sounds/listen.py get                       fetches the game's own sounds from Mojang (90 MB, once)
  python3 art/sounds/listen.py out.wav "beast.open" "wait 0.5" "beast.razorback.thud volume=1.5 pitch=0.8 ground=sand"
  python3 art/sounds/listen.py film base/build/run/clientGameTest/screenshots clip_razorback out.mp4    a filmed fight with its sounds
  python3 art/sounds/listen.py measure                   a line of numbers for every sound event

The game's sounds belong to Mojang: they stay in build/ and never go into the repository or the jar.
"""
import concurrent.futures, functools, glob, json, os, random, re, struct, subprocess, sys, urllib.request, wave
import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
GAME = os.environ.get("GAME_SOUNDS", os.path.join(ROOT, "build/game-sounds"))
RATE = 48000

def get():
    read = lambda url: urllib.request.urlopen(url, timeout=60).read()
    version = re.search(r"minecraft_version=(\S+)", open(ROOT + "/gradle.properties").read())[1]
    listed = json.loads(read("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))["versions"]
    index = json.loads(read(json.loads(read(next(v["url"] for v in listed if v["id"] == version)))["assetIndex"]["url"]))["objects"]
    def one(name):
        path = f"{GAME}/{name}"
        if not os.path.exists(path):
            os.makedirs(os.path.dirname(path), exist_ok=True)
            code = index[name]["hash"]
            open(path, "wb").write(read(f"https://resources.download.minecraft.net/{code[:2]}/{code}"))
    wanted = [n for n in index if n == "minecraft/sounds.json" or n.startswith("minecraft/sounds/") and "/music/" not in n and "/records/" not in n]
    with concurrent.futures.ThreadPoolExecutor(24) as pool: list(pool.map(one, wanted))

@functools.cache
def game():
    return json.load(open(f"{GAME}/minecraft/sounds.json"))

@functools.cache
def ours():
    all = {}
    for f in glob.glob(ROOT + "/*/src/main/sounds/*.json"): all.update(json.load(open(f)))
    return all

@functools.lru_cache(400)
def samples(name):
    space, path = name.split(":") if ":" in name else ("minecraft", name)
    files = [f"{GAME}/{space}/sounds/{path}.ogg"] + glob.glob(f"{ROOT}/*/src/main/resources/assets/{space}/sounds/{path}.ogg")
    file = next(f for f in files if os.path.exists(f))
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", file, "-ac", "1", "-ar", str(RATE), "-f", "f32le", "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).astype(float)

def at_pitch(s, pitch):
    if abs(pitch - 1) < 1e-3: return s
    return np.interp(np.arange(0, len(s) - 1, pitch), np.arange(len(s)), s)

def choose(entry, rnd, pitch=1, volume=1):
    """One file of an event, as the game picks it: (file, pitch, volume)."""
    if isinstance(entry, str): return entry, pitch, volume
    pitch, volume = pitch * entry.get("pitch", 1), volume * entry.get("volume", 1)
    if entry.get("type") != "event": return entry["name"], pitch, volume
    return pick(entry["name"], rnd, pitch, volume)

def pick(event, rnd, pitch=1, volume=1):
    space, name = event.split(":") if ":" in event else ("minecraft", event)
    sounds = (game() if space == "minecraft" else ours())[name]["sounds"]
    entry = rnd.choices(sounds, [1 if isinstance(s, str) else s.get("weight", 1) for s in sounds])[0]
    return choose(entry, rnd, pitch, volume)

def parts(event, volume=1, pitch=1, ground="grass", rnd=random):
    """Everything that is heard: (seconds, samples, loudness from 0 to 1)."""
    sound = (ours().get(event) or game().get(event.replace("minecraft:", "")))
    if sound is None: raise SystemExit("no such sound: " + event)
    volume = min(volume, 1) if event in ours() else volume
    file, p, v = pick(("spellbeasts:" if event in ours() else "") + event, rnd, pitch, volume)
    yield 0, at_pitch(samples(file), min(2, max(.5, p))), min(1, v)
    for layer in sound.get("layers", []):
        name = f"block.{ground}.break" if layer["name"] == "ground" else layer["name"]
        file, p, v = pick(name, rnd, pitch * layer.get("pitch", 1) * rnd.uniform(.95, 1.05), volume * layer.get("volume", 1))
        yield layer.get("after", 0) / 20, at_pitch(samples(file), min(2, max(.5, p))), min(1, v)

def place(track, at, s, gain):
    """Adds to a mono or stereo track and makes it longer if it has to be."""
    i = int(at * RATE)
    if i + len(s) > len(track): track = np.concatenate([track, np.zeros((i + len(s) - len(track),) + track.shape[1:])])
    track[i:i + len(s)] += s * gain if track.ndim == 1 else s[:, None] * np.asarray(gain)
    return track

def play(event, **how):
    track = np.zeros(1)
    for at, s, gain in parts(event, **how): track = place(track, at, s, gain)
    return track

def limited(track):
    """What OpenAL Soft does when all is louder than the sound card allows: it turns it down for that moment."""
    peak = np.abs(track) if track.ndim == 1 else np.abs(track).max(axis=1)
    block = 240
    peaks = np.array([peak[i:i + block].max() for i in range(0, len(peak), block)])
    ahead = np.maximum(peaks, np.append(peaks[1:], 0))
    gain, now = np.ones(len(ahead)), 1.0
    for i, p in enumerate(ahead):
        need = min(1, .97 / max(p, 1e-9))
        now = need if need < now else now + (need - now) * .03
        gain[i] = now
    curve = np.interp(np.arange(len(peak)), np.arange(len(gain)) * block, gain)
    return np.clip(track * (curve if track.ndim == 1 else curve[:, None]), -1, 1)

def write(path, track):
    track = limited(track)
    with wave.open(path, "wb") as w:
        w.setnchannels(1 if track.ndim == 1 else 2); w.setsampwidth(3); w.setframerate(RATE)
        w.writeframes((np.round(track.ravel() * 8388607).astype("<i4").view("u1").reshape(-1, 4)[:, :3]).tobytes())

def numbers(s):
    """Seconds, peak, loudness of the loudest 0.2 s in dB, how fast it hits in ms, middle of the spectrum in Hz, share of energy below 150, 150-600, 600-3000, above."""
    s = np.append(s, np.zeros(max(0, 9600 - len(s))))
    power = np.convolve(s * s, np.ones(9600) / 9600, "valid")
    spectrum = np.abs(np.fft.rfft(s)) ** 2
    hertz = np.fft.rfftfreq(len(s), 1 / RATE)
    share = lambda a, b: spectrum[(hertz >= a) & (hertz < b)].sum() / max(spectrum.sum(), 1e-12)
    heard = np.nonzero(np.abs(s) > .02)[0]
    first = heard[0] if len(heard) else 0
    return (len(s) / RATE, np.abs(s).max(), 10 * np.log10(power.max() + 1e-9), (np.abs(s).argmax() - first) / 48,
            (spectrum * hertz).sum() / max(spectrum.sum(), 1e-12), share(0, 150), share(150, 600), share(600, 3000), share(3000, 24000))

def film(pictures, clip, out, *how):
    """
    Puts the sounds that the game played while it filmed (SoundLog) under the pictures of a clip, ten a second. With "now" as the
    last word it takes our sounds as they are now, so that a sound can be changed without filming again.
    """
    track, rnd = np.zeros((int(RATE * len(glob.glob(f"{pictures}/{clip}_[0-9]*.png")) / 10), 2)), random.Random(5)
    log = f"{pictures}/{clip}.sounds"
    places = [log, f"{ROOT}/base/build/pictures/{clip}.sounds", f"{ROOT}/extended/build/pictures/{clip}.sounds"]
    for line in open(next(place for place in places if os.path.exists(place))):
        tick, event, file, pitch, volume, asked_pitch, asked_volume, reach, *spots = line.split()
        # The game's music isn't ours, and "get" doesn't fetch it.
        if int(tick) < 0 or ":music/" in file: continue
        x, y, z, ex, ey, ez, turn = map(float, spots)
        away = np.array([x - ex, y - ey, z - ez]); far = np.linalg.norm(away)
        near = max(0, 1 - far / float(reach))
        # Which side it comes from, softer than the game's own, because it has to work on loudspeakers too.
        right = -(away[0] * np.cos(np.radians(turn)) + away[2] * np.sin(np.radians(turn))) / max(far, 1e-6)
        angle = np.pi / 4 * (1 + .6 * right)
        if near == 0 or "now" in how and event == "layer": continue
        if "now" in how and event.startswith("spellbeasts:"):
            heard = parts(event[12:], float(asked_volume), float(asked_pitch), "grass", rnd)
        else:
            heard = [(0, at_pitch(samples(file), min(2, max(.5, float(pitch)))), min(1, float(volume)))]
        for at, s, gain in heard: track = place(track, int(tick) / 20 + at, s, near * gain * 1.4 * np.array([np.cos(angle), np.sin(angle)]))
    write(out + ".wav", track)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-framerate", "10", "-i", f"{pictures}/{clip}_%03d.png", "-i", out + ".wav", "-c:v", "libx264", "-crf", "20",
                    "-pix_fmt", "yuv420p", "-r", "20", "-c:a", "aac", "-b:a", "320k", "-shortest", out], check=True)
    os.remove(out + ".wav")

def measured(event): return numbers(play(event, rnd=random.Random(1)))

def main(args):
    if args[0] == "film": return film(*args[1:])
    if args[0] == "get": return get()
    if args[0] == "measure":
        print(f"{'event':44} sec  peak loud  hit  middle  <150 <600 <3k  >3k")
        events = [e for e in sorted(ours()) if not args[1:] or re.search(args[1], e)]
        with concurrent.futures.ProcessPoolExecutor() as pool: all = list(pool.map(measured, events, chunksize=4))
        for event, n in zip(events, all):
            print(f"{event:44} {n[0]:4.1f} {n[1]:4.2f} {n[2]:5.1f} {n[3]:4.0f} {n[4]:6.0f}   " + " ".join(f"{100 * x:3.0f}%" for x in n[5:]))
        return
    track, at, rnd = np.zeros(1), 0, random.Random(7)
    for line in args[1:]:
        words = line.split()
        if words[0] == "wait": at += float(words[1]); continue
        how = {k: v if k == "ground" else float(v) for k, v in (w.split("=") for w in words[1:])}
        s = play(words[0], rnd=rnd, **how)
        track = place(track, at, s, 1)
        at += len(s) / RATE + .3
    write(args[0], track)

if __name__ == "__main__": main(sys.argv[1:])
