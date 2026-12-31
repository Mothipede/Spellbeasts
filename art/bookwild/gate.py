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

def altar():
    seal = shapes(ramp('#15100F #211A18 #2F2623 #3F3430 #50433D'), 9, [(4, 2), (3, 2), (5, 3)], .5, (1, 1, 2), 1, .3); p = seal.load()
    for i in range(16): p[i, 0] = p[0, i] = BLACK[3]; p[i, 15] = p[15, i] = BLACK[0]
    seal.save(A + 'textures/block/altar_seal.png')
    write(A + 'models/block/altar_seal.json', dict(parent='minecraft:block/cube_all', textures=dict(all=B + 'altar_seal')))
    write(A + 'blockstates/altar_seal.json', dict(variants={'': dict(model=B + 'altar_seal')}))
    pale, dark = '#pale', '#dark'
    def box(a, b, tex, up=None, **more):
        faces = {s: dict(texture=tex) for s in ('north', 'south', 'west', 'east', 'down')}; faces['up'] = dict(texture=up or tex)
        return {'from': a, 'to': b, 'faces': faces, **more}
    write(A + 'models/block/altar_stand.json', dict(parent='minecraft:block/block', textures=dict(pale=B + 'pale_stone', dark=B + 'smooth_black_stone', particle=B + 'pale_stone'),
        elements=[box([1, 0, 1], [15, 3, 15], pale), box([4, 3, 4], [12, 10, 12], pale), box([1, 10, 1], [15, 14, 15], pale, dark)]))
    parts = [dict(apply=dict(model=B + 'altar_stand'))]
    for i, land in enumerate(LANDS):
        # Blocks can't use the pictures of items, so this is a copy.
        Image.open(A + f'textures/item/altar_piece_{land}.png').save(A + f'textures/block/altar_piece_{land}.png')
        face = dict(texture='#piece', uv=[0, 0, 16, 16])
        write(A + f'models/block/altar_piece_{land}.json', dict(textures=dict(piece=B + f'altar_piece_{land}', particle=B + f'altar_piece_{land}'), elements=[
            {'from': [2, 14.05 + .15 * k, 2], 'to': [14, 14.05 + .15 * k, 14], 'light_emission': 12, 'shade': False, 'faces': dict(up=face)} for k in range(5)]))
        parts.append(dict(when=dict(piece=str(i + 1)), apply=dict(model=B + f'altar_piece_{land}')))
    write(A + 'blockstates/altar_stand.json', dict(multipart=parts))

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
