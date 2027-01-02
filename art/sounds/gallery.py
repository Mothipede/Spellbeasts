"""A film of every sound of our own, one after the other, in the game and with its name on it.

  python3 art/sounds/gallery.py plan new '^shapeshifter[.]' '^founder[.]'   what to play, into extended/build/pictures/heard_new.plan
  sh gradlew :extended:runClientGameTest -Pbeast=heard_new                 plays it in the game and films that (SoundGallery)
  python3 art/sounds/gallery.py film new out.mp4                          puts pictures, sounds and names together

"plan" needs the game's sounds: see listen.py. Each sound is played close by, at the loudness and pitch that its file gives it.
"""
import concurrent.futures, glob, json, os, random, re, subprocess, sys
import numpy as np
import listen

ROOT = listen.ROOT
# Whose sounds these are, if that isn't in their name. Everything else is a block or a thing that is shown instead.
SHOWN = [(r"^beast\.(open|step)$", "entity:razorback"), (r"^beast\.(\w+)\.", r"entity:\1"), (r"^boss\.", "entity:nine_blades"),
         (r"^keymaster\.", "entity:keymaster"), (r"^binder\.(scribe|ink|blot|light|burn)", "entity:binder_scribe"), (r"^binder\.(catcher|snatch|throw|chain|slap|whirl)", "entity:binder_catcher"),
         (r"^binder\.", "entity:binder_warden"), (r"^(shapeshifter|founder)\.", r"entity:\1"), (r"^power\.kitefox", "entity:kitefox"),
         (r"^power\.stormheron", "entity:stormheron"), (r"^block\.wax\.", "blocks:red_wax"), (r"^rune_stone\.", "blocks:rune_stone"),
         (r"^block\.(keystone|bookwild_portal)\.", "portal"), (r"^block\.(altar|colosseum_way)\.", "blocks:altar"), (r"^map\.", "blocks:minecraft:cartography_table"),
         (r"^death_curse\.", "blocks:minecraft:wither_rose"), (r"^cursed_night\.", "blocks:minecraft:bell"),
         (r"^island\.(\w+)", r"island:\1")]
# The game itself plays the sounds of a block at these pitches.
PITCH = {"block.wax.break": .8, "block.wax.place": .8, "block.wax.hit": .5, "block.wax.fall": .75}
LONGEST, SHORTEST = 120, 24
# A voice says something else each time, so one has to hear it more than once.
VOICES = r"^(binder\.\w+|keymaster|shapeshifter)\.(ambient|murmurs|hurt)$"

def texts():
    all = {}
    for f in glob.glob(ROOT + "/*/src/main/lang/*.json"): all.update(json.load(open(f)))
    return all

def ticks(event):
    """How long one hears it, and a moment of silence."""
    s = listen.play(event, rnd=random.Random(1))
    loud = np.array([np.sqrt((s[i:i + 2400] ** 2).mean()) for i in range(0, len(s), 2400)])
    heard = np.nonzero(loud > max(.006, loud.max() * .03))[0]
    return min(LONGEST, max(SHORTEST, (heard[-1] + 1 if len(heard) else 0) + 10)) // 2 * 2

def scene(event):
    for pattern, shown in SHOWN:
        found = re.search(pattern, event)
        if found: return found.expand(shown)
    return "blocks:minecraft:jukebox"

def plan(name, *patterns):
    """In the order of the patterns, and then by the names of those who make them."""
    lang, place = texts(), lambda e: next((i for i, p in enumerate(patterns) if re.search(p, e)), None)
    events = [e for e in listen.ours() if place(e) is not None]
    events.sort(key=lambda e: (place(e), title(scene(e), e, lang), scene(e)))
    with concurrent.futures.ProcessPoolExecutor() as pool: long = list(pool.map(ticks, events, chunksize=4))
    os.makedirs(ROOT + "/extended/build/pictures", exist_ok=True)
    events, long = ([x for e, x in zip(events, l) for _ in range(3 if re.search(VOICES, e) else 1)] for l in (events, long))
    with open(f"{ROOT}/extended/build/pictures/heard_{name}.plan", "w") as f:
        for event, n in zip(events, long): f.write(f"{scene(event)} {event} {n} {PITCH.get(event, 1)}\n")
    print(len(events), "sounds,", sum(long) // 20, "seconds")

def film(name, out):
    lang, pictures = texts(), f"{ROOT}/extended/build/run/clientGameTest/screenshots"
    clock = lambda t: f"{int(t // 3600)}:{int(t // 60) % 60:02}:{t % 60:05.2f}"
    lines, chapters, now, before = [], [], 0, None
    for line in open(f"{ROOT}/extended/build/pictures/heard_{name}.plan"):
        shown, event, n, _ = line.split()
        until, who = now + int(n) / 20, title(shown, event, lang)
        what = lang.get(listen.ours()[event].get("subtitle"), event)
        lines += [f"Dialogue: 0,{clock(now)},{clock(until)},Who,,0,0,0,,{who}", f"Dialogue: 0,{clock(now)},{clock(until)},What,,0,0,0,,{what}",
                  f"Dialogue: 0,{clock(now)},{clock(until)},Id,,0,0,0,,{event}"]
        if who != before: chapters.append((clock(now)[2:7], who)); before = who
        now = until
    style = lambda n, size, up, color: f"Style: {n},DejaVu Sans,{size},&H00{color},&H00000000,&H90000000,{int(n != 'Id')},1,2,0,2,10,10,{up}"
    with open(out + ".ass", "w") as f:
        f.write("[Script Info]\nPlayResX: 960\nPlayResY: 540\n[V4+ Styles]\nFormat: Name,Fontname,Fontsize,PrimaryColour,OutlineColour,BackColour,Bold,BorderStyle,Outline,Shadow,Alignment,MarginL,MarginR,MarginV\n"
                + "\n".join([style("Who", 22, 500, "8AC8FF"), style("What", 30, 42, "FFFFFF"), style("Id", 15, 18, "D0D0D0")])
                + "\n[Events]\nFormat: Layer,Start,End,Style,Name,MarginL,MarginR,MarginV,Effect,Text\n" + "\n".join(lines) + "\n")
    listen.film(pictures, "heard_" + name, out + ".plain.mp4")
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", out + ".plain.mp4", "-vf", f"ass={out}.ass", "-c:v", "libx264", "-crf", "24", "-preset", "fast", "-pix_fmt", "yuv420p",
                    "-c:a", "copy", "-movflags", "+faststart", out], check=True)
    os.remove(out + ".plain.mp4"); os.remove(out + ".ass")
    print("\n".join(f"{at} {who}" for at, who in chapters))

def title(shown, event, lang):
    kind, _, what = shown.partition(":")
    if kind == "entity": return lang.get("entity.spellbeasts." + what, what)
    if kind == "island": return "The islands of the colosseum"
    return {"blocks:red_wax": "Wax", "blocks:rune_stone": "Rune Stone", "portal": "Locks" if "keystone" in event else "Portal", "blocks:altar": "Altar",
            "blocks:minecraft:cartography_table": "Maps", "blocks:minecraft:wither_rose": "Death curse",
            "blocks:minecraft:bell": "Cursed night"}.get(shown, event)

if __name__ == "__main__": {"plan": plan, "film": film}[sys.argv[1]](*sys.argv[2:])
