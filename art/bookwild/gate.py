"""The portal to the Bookwild and the altar: pictures, models and what the game needs to know about them. python3 gate.py <repo> [look of the portal]

The key block belongs to the Archivists' black and pale stone, and what shines out of its carvings is the red of the old runes. The
portal is a hole in the ground, see LOOKS. The one out of the colosseum is the same, three blocks wide."""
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

def paint(im, rows, left, up, tones):
    p = im.load()
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != '.': p[left + x, up + y] = tones[c]
    return im

# The old runes, as in OldRunes.java.
RUNES = ['  #  | # # |#   #|  #  |#####|  #  |  #  ', '#   #|#   #| # # |  #  | ### |#   #|#   #', '#### |#    |# ###|# # #|# # #|#   #|#####', '  #  |  #  |# # #|# # #| ### |  #  |  #  ',
         '  #  | # # |#   #| # # |  #  | # # |#   #', '#####|  #  |  #  |# # #|#   #| # # |  #  ', '  #  | ### |# # #|  #  |  #  |#   #| ### ', '#   #|##  #|# # #|#  ##|#   #|     |#####']
SILVER = ramp('#2F2826 #463D3A #5C524D #756A64 #90857D')
SIDES = dict(north=3, east=1, south=0, west=4)  # which rune each side of a key block has
# A disc of dull silver with a hole for the key. K is the hole, o the carved ring around it, and # the four marks at its rim.
DISC = ['................', '................', '.....abbbba.....', '....bcc##ccb....', '...bccooooccb...', '..accocKKcocca..', '..bcoccKKccocb..', '..b#occKKcco#b..',
        '..b#occKKcco#b..', '..bcoccKKccocd..', '..accocKKcocca..', '...bccooooccd...', '....bcc##ccd....', '.....abdddd.....', '................', '................']
# The strip of the hole runs from the top of the picture to its bottom, and lies across once the key has turned.
ACROSS = [''.join(row) for row in zip(*DISC)]

def slab(seed):
    """Black stone with a worn edge: light from above on the left, dark below."""
    im = shapes(STONE, seed, [(4, 2), (3, 2), (5, 1)], .12, (1, 2, 2, 2), 1, .1); p = im.load()
    for i in range(16):
        for a, b, t in ((i, 0, 4), (0, i, 3), (i, 15, 0), (15, i, 1)): p[a, b] = STONE[t]
    for a, b in ((0, 0), (15, 0), (0, 15), (15, 15)): p[a, b] = STONE[2]
    return im

def key_block():
    """Black stone with a disc of dull silver on top that holds the lock. Every side carries an old rune. What is carved glows once the key has turned."""
    glow = {'turned': dict(ring=RUNE[1], mark=RUNE[2], hole=RUNE[3], rune=RUNE[2], hot=RUNE[3]), 'open': dict(ring=RUNE[3], mark=RUNE[4], hole=ramp('#FFE2B8')[0], rune=RUNE[3], hot=RUNE[4])}
    disc = {'a': SILVER[1], 'b': SILVER[2], 'c': SILVER[3], 'd': SILVER[0], 'n': SILVER[3], 'o': SILVER[0], '#': SILVER[0], 'k': BLACK[0], 'K': BLACK[0]}
    for name, lies in (('key_block_top', DISC), ('key_block_top_across', ACROSS)):
        top = slab(21); p = top.load()
        for y in range(16):
            for x in range(16):
                # The disc lies in a round hollow.
                if 6.2 < math.hypot(x - 7.5, y - 7.5) < 7.4: p[x, y] = STONE[0]
        paint(top, lies, 0, 0, disc).save(A + f'textures/block/{name}.png')
    for state, g in glow.items():
        paint(new(), [''.join(c if c in 'o#kK' else '.' for c in r) for r in ACROSS], 0, 0, {'o': g['ring'], '#': g['mark'], 'k': g['hole'], 'K': g['hole']}).save(A + f'textures/block/key_block_top_{state}.png')
    for side, rune in SIDES.items():
        im = slab(30 + rune); p = im.load(); dots = [(5 + u, 5 + v) for v, line in enumerate(RUNES[rune].split('|')) for u, dot in enumerate(line) if dot == '#']
        # A band of dull silver runs round it under the top.
        for x in range(16):
            for y, t in ((1, 3), (2, 2), (3, 0)): p[x, y] = SILVER[t - (x % 8 == 7 and t > 0)]
        for x, y in dots:
            if (x, y + 1) not in dots: p[x, y + 1] = STONE[4]
        for x, y in dots: p[x, y] = BLACK[0]
        im.save(A + f'textures/block/key_block_{side}.png')
        for state, g in glow.items():
            lit = new(); q = lit.load()
            for x, y in dots: q[x, y] = g['hot'] if 7 <= y <= 9 else g['rune']
            lit.save(A + f'textures/block/key_block_{side}_{state}.png')
    cube = lambda end: {s: dict(texture='#' + s + end, uv=[0, 0, 16, 16], **({} if end else dict(cullface=s))) for s in ('up', *SIDES)}
    faces = cube(''); faces['down'] = dict(texture='#down', uv=[0, 0, 16, 16], cullface='down')
    base = dict(particle=B + 'smooth_black_stone', down=B + 'smooth_black_stone', up=B + 'key_block_top', **{s: B + f'key_block_{s}' for s in SIDES})
    stone = {'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces}
    write(A + 'models/block/key_block_empty.json', dict(parent='minecraft:block/block', textures=base, elements=[stone]))
    for state in glow:
        lit = {s + '_lit': B + f'key_block_{"top" if s == "up" else s}_{state}' for s in ('up', *SIDES)}
        write(A + f'models/block/key_block_{state}.json', dict(parent='minecraft:block/block', textures={**base, 'up': B + 'key_block_top_across', **lit}, elements=[stone,
            {'from': [-.02] * 3, 'to': [16.02] * 3, 'shade': False, 'light_emission': 15, 'faces': cube('_lit')}]))
    write(A + 'blockstates/key_block.json', dict(variants={f'facing={f},lock={s}': dict(model=B + 'key_block_' + s, **({'y': y} if y else {})) for s in ('empty', 'turned', 'open') for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}))
    write(A + 'items/key_block.json', dict(model=dict(type='minecraft:model', model=B + 'key_block_empty')))

NIGHT, HOT = ramp('#060307 #0E060C #180910 #260C12'), ramp('#FFD9A8 #FFF6E0')
def mix(a, b, k): return tuple(round(u + (v - u) * max(0, min(1, k))) for u, v in zip(a[:3], b[:3])) + (255,)
def beat(f, count, at=0): return math.cos(math.tau * (f / count - at)) * .5 + .5

def stars(size, count, seed, many, way, colors):
    """Small lights that drift across and begin again on the other side, on nothing. Some of them flicker."""
    R = random.Random(seed); frames = []
    spots = [(R.randrange(size), R.randrange(size), R.choice(colors), R.random(), R.random() < .4) for _ in range(many)]
    for f in range(count):
        im = Image.new('RGBA', (size, size)); p = im.load()
        for x, y, c, at, flickers in spots:
            p[round(x + way[0] * size * f / count) % size, round(y + way[1] * size * f / count) % size] = c[:3] + (int(255 * (.3 + .7 * beat(f * 3, count, at))) if flickers else 255,)
        frames.append(im)
    return frames

def night(size):
    """The ground of the hole: nearly black, with a dull red shine here and there."""
    return [shapes(NIGHT, 5, [(3, 2), (2, 2), (4, 1)], .3, (0, 1, 1, 2, 2), 2, .1)] if size == 16 else [tiled(size)]

def tiled(size):
    R = random.Random(12); waves = [(R.randint(-3, 3), R.randint(1, 3), R.random()) for _ in range(6)]; im = Image.new('RGBA', (size, size)); p = im.load()
    for y in range(size):
        for x in range(size):
            v = sum(math.sin(math.tau * (u * x / size + w * y / size + at)) for u, w, at in waves) / 6 + R.uniform(-.08, .08)
            p[x, y] = NIGHT[max(0, min(3, int((v * .9 + .5) * 3.4)))]
    return im

def signs(size, count, seed):
    """Eight old runes stand in a ring, and one after another lights up. In the middle a red light breathes."""
    frames = []; middle = size / 2 - .5
    for f in range(count):
        im = tiled(size); p = im.load()
        for y in range(size):
            for x in range(size):
                r = math.hypot(x - middle, y - middle)
                if abs(r - 21) < .55 or abs(r - 11) < .55: p[x, y] = RUNE[0]
                if r < 9: p[x, y] = mix(NIGHT[0], RUNE[3], (1 - r / 9) * (.5 + .5 * beat(f, count)))
        for i in range(8):
            angle = math.tau * i / 8; cx, cy = middle + 16 * math.cos(angle), middle + 16 * math.sin(angle); k = .25 + .75 * beat(f, count, i / 8) ** 2
            for v, line in enumerate(RUNES[i].split('|')):
                for u, c in enumerate(line):
                    if c == '#': p[round(cx) - 2 + u, round(cy) - 3 + v] = mix(NIGHT[2], RUNE[4], k)
        frames.append(im)
    return frames

def glowing_ground(size, count):
    """Far below: red light that swells in the middle and dies towards the walls."""
    R = random.Random(9); rough = [[R.uniform(-.09, .09) for _ in range(size)] for _ in range(size)]; tones = NIGHT + RUNE + HOT; frames = []
    for f in range(count):
        im = Image.new('RGBA', (size, size)); p = im.load()
        for y in range(size):
            for x in range(size):
                r = math.hypot(x - size / 2 + .5, y - size / 2 + .5) / (size / 2)
                p[x, y] = tones[max(0, min(10, int((1.05 - r * .95 + rough[y][x] + .08 * beat(f, count)) * 10)))]
        frames.append(im)
    return frames

def shaft(look):
    """The wall of the hole. Only the deep one has bricks, lit from below. The others fade into the dark."""
    im = new(); p = im.load()
    for y in range(16):
        for x in range(16):
            joint = y % 4 == 3 or (x + 4 * (y // 4 % 2)) % 8 == 7
            p[x, y] = mix(STONE[0] if joint else STONE[2], RUNE[2], max(0, (y - 5) / 13) * (.45 if joint else .8)) if look == 'glow' else NIGHT[min(3, (15 - y) // 5)]
    return im

def rays(count=8):
    """Light that stands over the outer edges, so that one sees the portal from afar and from the side."""
    R = random.Random(4); frames = []
    each = [(R.uniform(.5, 1), R.randrange(count), R.uniform(.55, 1)) for _ in range(16)]
    for f in range(count):
        im = new(); p = im.load()
        for x, (strong, when, tall) in enumerate(each):
            k = strong * (.65 + .35 * math.cos(math.tau * (f - when) / count))
            for y in range(16):
                up = (15 - y) / 15 / tall
                if up < 1: p[x, y] = (RUNE[4] if up < .2 else RUNE[3] if up < .55 else RUNE[2])[:3] + (int(245 * k * (1 - up) ** 1.1),)
        frames.append(im)
    return frames

def film(name, frames, time):
    size = frames[0].width; strip = Image.new('RGBA', (size, size * len(frames)))
    for i, im in enumerate(frames): strip.paste(im, (0, size * i))
    strip.save(A + f'textures/block/{name}.png')
    mcmeta = A + f'textures/block/{name}.png.mcmeta'
    if len(frames) > 1: write(mcmeta, dict(animation=dict(frametime=time, **(dict(interpolate=True) if len(frames) < 40 else {}))))
    elif os.path.exists(mcmeta): os.remove(mcmeta)

# What the portal can look like: its layers from the top down, as (height, pictures for three by three blocks, ticks for each).
PALE = ramp('#FFF6E0 #FFD9A8')
LOOKS = dict(
    stars=[(14.5, lambda: stars(48, 48, 1, 26, (1, 0), [*PALE, RUNE[4]]), 6), (11, lambda: stars(48, 48, 2, 60, (0, 1), [PALE[1], RUNE[4], RUNE[3]]), 9),
        (7, lambda: stars(48, 48, 3, 110, (-1, 1), [RUNE[3], RUNE[2], RUNE[1]]), 14), (2, lambda: night(48), 1)],
    runes=[(14, lambda: signs(48, 32, 1), 3)],
    glow=[(2, lambda: glowing_ground(48, 8), 5)])

def portal(look):
    """A hole of three by three blocks. One looks down into it, through its layers and along its walls."""
    for old in os.listdir(A + 'textures/block'):
        if old.startswith('bookwild_portal'): os.remove(A + 'textures/block/' + old)
    layers = LOOKS[look]; shaft(look).save(A + 'textures/block/bookwild_portal_wall.png'); film('bookwild_portal_light', rays(), 5)
    for i, (_, draw, time) in enumerate(layers): film(f'bookwild_portal_{"abcd"[i]}', draw(), time)
    TOP, IN = 15, .03; variants = {}  # A little inside, or the stones around it would show through.
    def edge(side):
        a, b = dict(north=([0, IN], [16, IN]), south=([0, 16 - IN], [16, 16 - IN]), west=([IN, 0], [IN, 16]), east=([16 - IN, 0], [16 - IN, 16]))[side]
        ways = ('north', 'south') if side in ('north', 'south') else ('west', 'east'); inwards = dict(north='south', south='north', west='east', east='west')[side]
        yield {'from': [a[0], 0, a[1]], 'to': [b[0], TOP, b[1]], 'shade': False, 'light_emission': 8, 'faces': {inwards: dict(texture='#wall', uv=[0, 1, 16, 16])}}
        yield {'from': [a[0], TOP, a[1]], 'to': [b[0], TOP + 16, b[1]], 'shade': False, 'light_emission': 15, 'faces': {w: dict(texture='#light', uv=[0, 0, 16, 16]) for w in ways}}
    textures = dict(particle=B + 'bookwild_portal_wall', wall=B + 'bookwild_portal_wall', light=B + 'bookwild_portal_light', **{'abcd'[i]: f'{B}bookwild_portal_{"abcd"[i]}' for i in range(len(layers))})
    for part in range(1, 10):
        x, z = (part - 1) % 3, (part - 1) // 3
        uv = [x * 16 / 3, z * 16 / 3, (x + 1) * 16 / 3, (z + 1) * 16 / 3]
        edges = [s for s, out in dict(north=z == 0, south=z == 2, west=x == 0, east=x == 2).items() if out]
        write(A + f'models/block/bookwild_portal_{part}.json', dict(ambientocclusion=False, textures=textures, elements=[
            *({'from': [0, y, 0], 'to': [16, y, 16], 'shade': False, 'light_emission': 15, 'faces': dict(up=dict(texture='#' + 'abcd'[i], uv=uv))} for i, (y, _, _) in reversed(list(enumerate(layers)))),
            *(e for side in edges for e in edge(side))]))
        variants[f'part={part}'] = dict(model=f'{B}bookwild_portal_{part}')
    write(A + 'blockstates/bookwild_portal.json', dict(variants=variants))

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

LOOK = sys.argv[2] if len(sys.argv) > 2 else 'stars'
key_block(); portal(LOOK); altar(); gate_key()
