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
DISC = ['................', '................', '.....abbbba.....', '....bcc##ccb....', '...bccccccccb...', '..accoooooocca..', '..bccoccccoccb..', '..b#cockkcoc#b..',
        '..b#cockkcoc#b..', '..bccocKKcoccd..', '..acconKKnocca..', '...bcoooooocd...', '....bcc##ccd....', '.....abdddd.....', '................', '................']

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
    top, disc = slab(21), {'a': SILVER[1], 'b': SILVER[2], 'c': SILVER[3], 'd': SILVER[0], 'n': SILVER[3], 'o': SILVER[0], '#': SILVER[0], 'k': BLACK[0], 'K': BLACK[0]}
    p = top.load()
    for y in range(16):
        for x in range(16):
            # The disc lies in a round hollow.
            if 6.2 < math.hypot(x - 7.5, y - 7.5) < 7.4: p[x, y] = STONE[0]
    paint(top, DISC, 0, 0, disc).save(A + 'textures/block/key_block_top.png')
    for state, g in glow.items():
        paint(new(), [''.join(c if c in 'o#kK' else '.' for c in r) for r in DISC], 0, 0, {'o': g['ring'], '#': g['mark'], 'k': g['hole'], 'K': g['hole']}).save(A + f'textures/block/key_block_top_{state}.png')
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
        write(A + f'models/block/key_block_{state}.json', dict(parent='minecraft:block/block', textures={**base, **lit}, elements=[stone,
            {'from': [-.02] * 3, 'to': [16.02] * 3, 'shade': False, 'light_emission': 15, 'faces': cube('_lit')}]))
    write(A + 'blockstates/key_block.json', dict(variants={f'lock={s}': dict(model=B + 'key_block_' + s) for s in ('empty', 'turned', 'open')}))
    write(A + 'items/key_block.json', dict(model=dict(type='minecraft:model', model=B + 'key_block_empty')))

NIGHT, HOT = ramp('#060307 #0E060C #180910 #260C12'), ramp('#FFD9A8 #FFF6E0')
def mix(a, b, k): return tuple(round(u + (v - u) * max(0, min(1, k))) for u, v in zip(a[:3], b[:3])) + (255,)
def beat(f, count, at=0): return math.cos(math.tau * (f / count - at)) * .5 + .5

def stars(size, count, seed, thick, clear=True):
    """Small lights that come and go, on nothing."""
    R = random.Random(seed); frames = []
    spots = [(R.randrange(size), R.randrange(size), R.choice([RUNE[3], RUNE[4], HOT[0], HOT[1]]), R.random()) for _ in range(size * size // thick)]
    for f in range(count):
        im = Image.new('RGBA', (size, size)); p = im.load()
        for x, y, c, at in spots: p[x, y] = c[:3] + (int(70 + 185 * beat(f, count, at)),)
        frames.append(im)
    return frames

def clouds(size, count, seed, tones, holes=0):
    """Mist that drifts round in a circle and fits to itself on all sides. Above 0, the darkest part is clear."""
    R = random.Random(seed); waves = [(R.randint(-2, 2) or 1, R.randint(-2, 2), R.random(), R.choice((-1, 1)), R.uniform(.6, 1)) for _ in range(7)]
    frames = []
    for f in range(count):
        im = Image.new('RGBA', (size, size)); p = im.load()
        for y in range(size):
            for x in range(size):
                v = sum(k * math.sin(math.tau * (u * x / size + w * y / size + at + way * f / count)) for u, w, at, way, k in waves) / 4.2
                i = int((v * .5 + .5) * len(tones))
                p[x, y] = (0, 0, 0, 0) if i < holes else tones[max(0, min(len(tones) - 1, i))]
        frames.append(im)
    return frames

def signs(size, count, seed):
    """Old runes in the dark. Alone, one big sign after another lights up. In the large one eight of them stand in a ring."""
    frames = []; middle = size / 2 - .5
    for f in range(count):
        im = Image.new('RGBA', (size, size)); p = im.load()
        for y in range(size):
            for x in range(size):
                r = math.hypot(x - middle, y - middle); d = min(x, y, size - 1 - x, size - 1 - y)
                p[x, y] = NIGHT[3] if d == 0 else NIGHT[2] if d == 1 else NIGHT[1 if (x * 7 + y * 13) % 5 else 0]
                if size > 16 and abs(r - 21) < .55 or size > 16 and abs(r - 11) < .55: p[x, y] = RUNE[0]
        if size == 16:
            now = f * 4 // count; k = beat(f * 4 % count, count, .5)
            for v, line in enumerate(RUNES[(0, 3, 6, 4)[now]].split('|')):
                for u, c in enumerate(line):
                    if c == '#':
                        for a in (0, 1):
                            for b in (0, 1): p[3 + 2 * u + a, 1 + 2 * v + b] = mix(NIGHT[3], RUNE[4] if v == 3 else RUNE[3], k * 1.3)
        else:
            for i in range(8):
                angle = math.tau * i / 8; cx, cy = middle + 16 * math.cos(angle), middle + 16 * math.sin(angle); k = .25 + .75 * beat(f, count, i / 8) ** 2
                for v, line in enumerate(RUNES[i].split('|')):
                    for u, c in enumerate(line):
                        if c == '#': p[round(cx) - 2 + u, round(cy) - 3 + v] = mix(NIGHT[2], RUNE[4], k)
            for y in range(size):
                for x in range(size):
                    r = math.hypot(x - middle, y - middle)
                    if r < 9: p[x, y] = mix(NIGHT[0], RUNE[3], (1 - r / 9) * (.5 + .5 * beat(f, count)))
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

def shaft():
    """The wall of the well: black bricks that are lit from below, and an old rune in them."""
    im = new(); p = im.load()
    for y in range(16):
        for x in range(16):
            joint = y % 4 == 3 or (x + 4 * (y // 4 % 2)) % 8 == 7
            p[x, y] = mix(STONE[0] if joint else STONE[2], RUNE[2], max(0, (y - 5) / 13) * (.45 if joint else .8))
    for v, line in enumerate(RUNES[5].split('|')):
        for u, c in enumerate(line):
            if c == '#': p[5 + u, 3 + v] = RUNE[3]
    return im

def film(name, frames, time):
    size = frames[0].width; strip = Image.new('RGBA', (size, size * len(frames)))
    for i, im in enumerate(frames): strip.paste(im, (0, size * i))
    strip.save(A + f'textures/block/{name}.png')
    write(A + f'textures/block/{name}.png.mcmeta', dict(animation=dict(frametime=time, interpolate=True)))

# What the portal can look like: its layers, from the top down, as (height, picture for one block and for three by three, ticks for each frame).
LOOKS = dict(
    well=[(2, lambda n: glowing_ground(n, 8), 5)],
    runes=[(14, lambda n: signs(n, 32, 1), 3)],
    stars=[(15, lambda n: stars(n, 12, 1, 22), 4), (11, lambda n: clouds(n, 24, 3, [NIGHT[3], NIGHT[3], RUNE[0][:3] + (150,), RUNE[1][:3] + (170,), RUNE[2][:3] + (190,)], 3), 4), (8, lambda n: stars(n, 12, 2, 14), 5), (3, lambda n: clouds(n, 24, 5, NIGHT + [RUNE[0]]), 5)],
    mist=[(15, lambda n: clouds(n, 24, 8, [NIGHT[0], RUNE[0][:3] + (120,), RUNE[1][:3] + (170,), RUNE[3][:3] + (200,), RUNE[4][:3] + (220,)], 2), 3), (10, lambda n: clouds(n, 24, 11, NIGHT[1:] + RUNE[:3]), 4)])

def portal(look):
    """Alone, or as a ninth of a large one. One looks down into it, through its layers and along the walls of the hole."""
    layers = LOOKS[look]; shaft().save(A + 'textures/block/bookwild_portal_wall.png')
    if look != 'well':  # Without bricks: only darkness.
        dark = new(); [dark.putpixel((x, y), NIGHT[min(3, (15 - y) // 5)]) for x in range(16) for y in range(16)]; dark.save(A + 'textures/block/bookwild_portal_wall.png')
    for i, (_, draw, time) in enumerate(layers):
        film(f'bookwild_portal_{"abcd"[i]}', draw(16), time); film(f'bookwild_portal_large_{"abcd"[i]}', draw(48), time)
    TOP = 15
    def wall(side):
        at = dict(north=([0, 0, 0], [16, TOP, 0], 'south'), south=([0, 0, 16], [16, TOP, 16], 'north'), west=([0, 0, 0], [0, TOP, 16], 'east'), east=([16, 0, 0], [16, TOP, 16], 'west'))[side]
        return {'from': at[0], 'to': at[1], 'shade': False, 'light_emission': 8, 'faces': {at[2]: dict(texture='#wall', uv=[0, 1, 16, 16])}}
    variants = {}
    for part in range(10):
        x, z = ((part - 1) % 3, (part - 1) // 3) if part else (0, 0)
        large = 'large_' if part else ''; uv = [x * 16 / 3, z * 16 / 3, (x + 1) * 16 / 3, (z + 1) * 16 / 3] if part else [0, 0, 16, 16]
        edges = [s for s, out in dict(north=z == 0, south=z == 2 or not part, west=x == 0, east=x == 2 or not part).items() if out]
        name = f'bookwild_portal_{part}' if part else 'bookwild_portal'
        write(A + f'models/block/{name}.json', dict(ambientocclusion=False, textures=dict(particle=B + 'bookwild_portal_wall', wall=B + 'bookwild_portal_wall', **{'abcd'[i]: f'{B}bookwild_portal_{large}{"abcd"[i]}' for i in range(len(layers))}), elements=[
            *({'from': [0, y, 0], 'to': [16, y, 16], 'shade': False, 'light_emission': 15, 'faces': dict(up=dict(texture='#' + 'abcd'[i], uv=uv))} for i, (y, _, _) in reversed(list(enumerate(layers)))), *map(wall, edges)]))
        variants[f'part={part}'] = dict(model=B + name)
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

LOOK = sys.argv[2] if len(sys.argv) > 2 else 'well'
key_block(); portal(LOOK); altar(); gate_key()
