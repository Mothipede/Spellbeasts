"""The portal to the Bookwild and the altar: pictures, models and what the game needs to know about them. python3 gate.py <repo>

The key block belongs to the Archivists' black stone, and what shines through its lock is the red of the old runes. The portal is ink
that turns, with red and white in it. The way to the colosseum is a hole full of stars."""
import json, math, os, random, sys
from PIL import Image
from pal import *

A = sys.argv[1] + '/extended/src/main/resources/assets/spellbeasts/'
B = 'spellbeasts:block/'
STONE = ramp('#231B19 #2E2523 #3A2F2C #463A36 #56483F')
RUNE = ramp('#8A1016 #B31A1B #D62A22 #EE4431 #FF7C58')
IRON = ramp('#2B2A2E #45434A #66636C #8D8994 #B9B5BE')
SLANT = 15  # of the altar's top, as in AltarBlock.java
LANDS = 'red_forest golden_plains black_lakes caves white_grove black_spires'.split()  # as in Lands.java

def write(path, o):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, 'w').write(json.dumps(o, indent=2) + '\n')

def tile():
    """A cut stone with an iron band around it."""
    im = shapes(STONE, 21, [(3, 1), (4, 1), (2, 2)], .2, (2, 2, 2, 3), 2, .15); p = im.load()
    for i in range(16):
        for a, b, t in ((i, 0, 3), (0, i, 3), (i, 15, 1), (15, i, 1)): p[a, b] = IRON[t]
    for i in range(1, 15):
        for a, b in ((i, 1), (1, i), (i, 14), (14, i)): p[a, b] = STONE[0]
    for a, b in ((0, 0), (15, 0), (0, 15), (15, 15)): p[a, b] = IRON[4]
    return im

def paint(im, rows, left, up, tones):
    p = im.load()
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != '.': p[left + x, up + y] = tones[c]
    return im

LOCK = ['.oooo.', 'o####o', 'o####o', 'o####o', '.o##o.', '.o##o.', 'o####o', 'o####o', 'oooooo']
KEY_IN = ['.oooo.', 'o+**+o', 'o*kk*o', 'o*kk*o', '.okko.', '.okko.', 'o+kk+o', 'o*kk*o', 'oooooo']
SLOT = ['oooooo', 'o####o', 'o####o', 'oooooo']
def lock_tones(lit):
    return {'o': IRON[2], '#': BLACK[0], '*': RUNE[3], '+': RUNE[1], 'k': IRON[4] if lit == 'turned' else RUNE[4]}

def key_block():
    for state in ('empty', 'turned', 'open'):
        tones = lock_tones(state)
        top = paint(tile(), LOCK if state == 'empty' else KEY_IN, 5, 4, tones)
        side = paint(tile(), SLOT if state == 'empty' else [r.replace('#', '*') for r in SLOT], 5, 6, tones)
        top.save(A + f'textures/block/key_block_top_{state}.png'); side.save(A + f'textures/block/key_block_side_{state}.png')
        write(A + f'models/block/key_block_{state}.json', dict(parent='minecraft:block/cube_bottom_top',
            textures=dict(top=B + f'key_block_top_{state}', side=B + f'key_block_side_{state}', bottom=B + 'smooth_black_stone')))
    write(A + 'blockstates/key_block.json', dict(variants={f'lock={s}': dict(model=B + 'key_block_' + s) for s in ('empty', 'turned', 'open')}))
    write(A + 'items/key_block.json', dict(model=dict(type='minecraft:model', model=B + 'key_block_empty')))

def flat(name, frames, time):
    """An animated picture on a level face three quarters up, seen from both sides."""
    strip = Image.new('RGBA', (16, 16 * len(frames)))
    for i, im in enumerate(frames): strip.paste(im, (0, 16 * i))
    strip.save(A + f'textures/block/{name}.png')
    write(A + f'textures/block/{name}.png.mcmeta', dict(animation=dict(frametime=time, interpolate=True)))
    face = dict(texture='#top')
    write(A + f'models/block/{name}.json', dict(textures=dict(top=B + name, particle=B + name), elements=[
        {'from': [0, 12, 0], 'to': [16, 12, 16], 'shade': False, 'light_emission': 15, 'faces': dict(up=face, down=face)}]))
    write(A + f'blockstates/{name}.json', dict(variants={'': dict(model=B + name)}))

def portal():
    """Two arms that turn into the middle, and scraps of paper that go with them."""
    count, frames = 16, []
    tones = [BLACK[0], BLACK[1], RUNE[0], RUNE[1], RUNE[2], RUNE[3], RUNE[4]]
    scraps = [(random.Random(s).uniform(2.5, 7.5), random.Random(s + 50).uniform(0, math.tau)) for s in range(5)]
    for f in range(count):
        im = new(); p = im.load(); turn = math.pi * f / count
        for y in range(16):
            for x in range(16):
                dx, dy = x - 7.5, y - 7.5; r = math.hypot(dx, dy)
                wave = math.cos(2 * (math.atan2(dy, dx) + turn) + r * .85)
                glow = (wave * .5 + .5) * (1.05 - r / 16) + max(0, 1 - r / 2.6) * .5
                p[x, y] = tones[max(0, min(6, int(glow * 6.4 - .4)))]
        # Half a turn in all frames, so each scrap stands opposite a second one.
        for r, at in scraps:
            for half in (0, math.pi):
                x, y = int(7.5 + r * math.cos(at - turn + half) + .5), int(7.5 + r * math.sin(at - turn + half) + .5)
                if 0 <= x < 16 and 0 <= y < 16: p[x, y] = WHITE[3]
        frames.append(im)
    flat('bookwild_portal', frames, 2)

def stars():
    R = random.Random(8); count = 8; night = ramp('#06050B #0A0912 #100D1C')
    sky = [(R.randrange(16), R.randrange(16), R.choice(ramp('#F4F1E6 #7EC8C0 #A889D6 #8E8E9C')), R.randrange(count)) for _ in range(22)]
    base = shapes(night, 5, [(4, 2), (3, 3), (5, 2)], .3, (0, 1, 1, 2), 0, .2); frames = []
    for f in range(count):
        im = base.copy(); p = im.load()
        for x, y, c, beat in sky:
            k = .45 + .55 * (math.cos(math.tau * (f - beat) / count) * .5 + .5)
            p[x, y] = tuple(int(v * k) for v in c[:3]) + (255,)
        frames.append(im)
    flat('colosseum_way', frames, 7)

# The old runes, as in OldRunes.java.
RUNES = ['  #  | # # |#   #|  #  |#####|  #  |  #  ', '#   #|#   #| # # |  #  | ### |#   #|#   #', '#### |#    |# ###|# # #|# # #|#   #|#####', '  #  |  #  |# # #|# # #| ### |  #  |  #  ',
         '  #  | # # |#   #| # # |  #  | # # |#   #', '#####|  #  |  #  |# # #|#   #| # # |  #  ', '  #  | ### |# # #|  #  |  #  |#   #| ### ', '#   #|##  #|# # #|#  ##|#   #|     |#####']
# Which runes each tablet has, and how far it lies from the middle before all of them come together. The offsets are also in AltarRenderer.java.
TABLETS = dict(red_forest=[0], golden_plains=[3, 6], black_lakes=[4, 1], caves=[2, 5], white_grove=[7], black_spires=[1, 3])
SPREAD = (4, 3)

def tablets():
    """One big tablet of 36 by 30 dots in the middle of a square of 48, broken into six. Gives the dots of each piece."""
    random.seed(11)
    def crack(start, count, most):
        line, at = [], start
        for _ in range(count):
            line.append(at); at = max(start - most, min(start + most, at + random.choice((-1, 0, 0, 1))))
        return line
    rows, left, right = crack(24, 48, 1), crack(18, 48, 1), crack(30, 48, 1)
    pieces = [set() for _ in LANDS]
    for x in range(6, 42):
        for y in range(9, 39):
            if min(x - 6, 41 - x) + min(y - 9, 38 - y) < 2: continue
            pieces[(3 if y >= rows[x] else 0) + (0 if x < left[y] else 1 if x < right[y] else 2)].add((x, y))
    return pieces

def altar():
    """A desk of three by three blocks with a slanting top, hollows for the six tablets, and the tablets with their runes."""
    stone = Image.open(A + 'textures/block/pale_stone.png').convert('RGBA')
    dark = Image.open(A + 'textures/block/smooth_black_stone.png').convert('RGBA')
    def tiled(im):
        big = Image.new('RGBA', (48, 48))
        for i in range(9): big.paste(im, (i % 3 * 16, i // 3 * 16))
        return big
    def shade(c, k): return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (255,)
    top = tiled(stone); p = top.load()
    pieces = tablets()
    os.makedirs(A + 'textures/item/altar', exist_ok=True)
    for i, (land, piece) in enumerate(zip(LANDS, pieces)):
        dx, dy = (i % 3 - 1) * SPREAD[0], (-1 if i < 3 else 1) * SPREAD[1]
        for x, y in piece: p[x + dx, y + dy] = shade(p[x + dx, y + dy], .62 if (x, y - 1) in piece else .4)
        tablet, runes = Image.new('RGBA', (48, 48)), Image.new('RGBA', (48, 48))
        t, r = tablet.load(), runes.load()
        for x, y in piece:
            k = 1.08 if (x, y - 1) not in piece or (x - 1, y) not in piece else .8 if (x, y + 1) not in piece or (x + 1, y) not in piece else .97
            t[x, y] = shade(stone.getpixel((x % 16, y % 16)), k)
        wide = [min(q[0] for q in piece), max(q[0] for q in piece)]; tall = [min(q[1] for q in piece), max(q[1] for q in piece)]
        cx, cy = (wide[0] + wide[1] + 1) / 2, (tall[0] + tall[1] + 1) / 2
        spots = {1: [(-2.5, -3.5)], 2: [(-5.5, -5), (.5, -2)]}[len(TABLETS[land])]
        dots = [(round(cx + ox) + u, round(cy + oy) + v) for rune, (ox, oy) in zip(TABLETS[land], spots)
                for v, line in enumerate(RUNES[rune].split('|')) for u, dot in enumerate(line) if dot == '#']
        # Moved a little if they would run over the edge.
        inside = {q for q in piece if all((q[0] + u, q[1] + v) in piece for u, v in ((1, 0), (-1, 0), (0, 1), (0, -1)))}
        mx, my = max(((u, v) for u in range(-2, 3) for v in range(-2, 3)), key=lambda m: (sum((x + m[0], y + m[1]) in inside for x, y in dots), -abs(m[0]) - abs(m[1])))
        for x, y in dots:
            if (x + mx, y + my) in piece: r[x + mx, y + my] = (255, 255, 255, 255)
        for name, im in ((f'tablet_{land}', tablet), (f'runes_{land}', runes)):
            im.save(A + f'textures/item/altar/{name}.png')
            write(A + f'models/item/altar/{name}.json', dict(parent='minecraft:item/generated', textures=dict(layer0=f'spellbeasts:item/altar/{name}')))
            model = dict(type='minecraft:model', model=f'spellbeasts:item/altar/{name}')
            if name.startswith('runes'): model['tints'] = [dict(type='minecraft:custom_model_data', index=0, default=-1)]
            write(A + f'items/altar/{name}.json', dict(model=model))
    top.save(A + 'textures/block/altar_top.png'); tiled(stone).save(A + 'textures/block/altar_pale.png'); tiled(dark).save(A + 'textures/block/altar_dark.png')

    def box(a, b, tex, up=None, **more):
        """The pictures are three blocks wide, so that nothing is stretched."""
        (x0, y0, z0), (x1, y1, z1) = [[v + 16 for v in q] for q in (a, b)]
        flat_, side, end = [x0, z0, x1, z1], [x0, 48 - y1, x1, 48 - y0], [z0, 48 - y1, z1, 48 - y0]
        faces = {s: dict(texture=tex, uv=[v / 3 for v in uv]) for s, uv in dict(north=side, south=side, west=end, east=end, down=flat_, up=flat_).items()}
        if up: faces['up']['texture'] = up
        return {'from': a, 'to': b, 'faces': faces, **more}
    slant = dict(rotation=dict(origin=[8, 14.5, 8], axis='x', angle=SLANT))
    write(A + 'models/block/altar.json', dict(parent='minecraft:block/block', textures=dict(pale=B + 'altar_pale', dark=B + 'altar_dark', top=B + 'altar_top', particle=B + 'pale_stone'), elements=[
        box([-14, 0, -14], [30, 3, 30], '#dark'), box([-11, 3, -12], [27, 6, 26], '#pale'), box([-8, 6, -10], [24, 9, 21], '#pale'), box([-8, 9, -10], [24, 13, 7], '#pale'),
        box([-11, 6, -12], [-7, 13, 4], '#dark'), box([23, 6, -12], [27, 13, 4], '#dark'),
        box([-16, 11.5, -15], [32, 13, 31], '#dark', **slant), box([-15, 13, -14], [31, 16, 30], '#pale', '#top', **slant)]))
    write(A + 'blockstates/altar.json', dict(variants={f'facing={side}': dict(model=B + 'altar', **(dict(y=turn) if turn else {}))
        for side, turn in dict(south=0, west=90, north=180, east=270).items()}))

def gate_key():
    """A heavy key of black iron, with the red of the runes in its bow."""
    rows = ['................', '..kkkk..........', '.kHHHHk.........', 'kHk**kHk........', 'kHk*+kMk........', 'kHk++kMk........', '.kMMMMk.........', '..kkkMMk........',
            '.....kHMk.......', '......kHMk......', '.......kHMkkk...', '........kHMMHk..', '.........kHMkk..', '........kMkHMkk.', '.........kkkMHk.', '............kk..']
    paint(new(), rows, 0, 0, {'k': IRON[0], 'H': IRON[3], 'M': IRON[1], '*': RUNE[3], '+': RUNE[1]}).save(A + 'textures/item/gate_key.png')
    write(A + 'models/item/gate_key.json', dict(parent='minecraft:item/generated', textures=dict(layer0='spellbeasts:item/gate_key')))
    write(A + 'items/gate_key.json', dict(model=dict(type='minecraft:model', model='spellbeasts:item/gate_key')))
    # Its lower half, broken off slantwise.
    broken = ['................', '................', '................', '................', '.....k..........', '....kHk.........', '....kMHk........', '.....kkHk.......',
              '.......kHMk.....', '........kHMkkk..', '.........kHMMHk.', '..........kHMkk.', '.........kMkHMk.', '..........kkkMk.', '.............k..', '................']
    paint(new(), broken, 0, 0, {'k': IRON[0], 'H': IRON[3], 'M': IRON[1]}).save(A + 'textures/item/gate_key_fragment.png')
    write(A + 'models/item/gate_key_fragment.json', dict(parent='minecraft:item/generated', textures=dict(layer0='spellbeasts:item/gate_key_fragment')))
    write(A + 'items/gate_key_fragment.json', dict(model=dict(type='minecraft:model', model='spellbeasts:item/gate_key_fragment')))
    write(A + 'items/splash_dragon_breath.json', dict(model=dict(type='minecraft:model', model='minecraft:item/splash_potion', tints=[dict(type='minecraft:potion', default=-3912746)])))

key_block(); portal(); stars(); altar(); gate_key()
