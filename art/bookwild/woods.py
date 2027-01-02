"""Everything that is made of the three woods of the Bookwild: planks, doors, signs, boats and so on.
python3 woods.py <repo> <jar of the game's client>

Duskwood comes from the crimson trees, whitewood from the white ones and bleached wood from the golden ones. All pictures are our
own. The files that only say which block uses which model are those of the game's pale oak, with our names in them."""
import json, os, random, re, sys, zipfile
from pal import *

REPO, GAME = sys.argv[1:3]
RES = REPO + '/extended/src/main/resources/'
TEX = RES + 'assets/spellbeasts/textures/'
IRON = ramp('#232126 #38353C #55515A #77727C')

class Wood:
    def __init__(self, name, log, colors, planks=None, stairs=None):
        self.name, self.log, self.c = name, log, ramp(colors)
        self.old = [log] + [n for n in (planks, stairs) if n]  # There already, with files of their own.
        self.planks, self.stairs = planks or name + '_planks', stairs or name + '_stairs'

WOODS = [Wood('duskwood', 'black_log', '#171312 #272120 #38302E #4A403D #61534F', 'shelf_planks', 'shelf_stairs'),
         Wood('whitewood', 'paper_log', '#A79A83 #C8BDA6 #DAD1BD #E8E1D0 #F4EFE3'),
         Wood('bleached', 'bleached_log', '#7E5D3D #A58058 #C09B6D #D5B587 #E7CDA3')]

# ---- Pictures ----
def grain(c, seed, w, h, along='x', light=0):
    """Plain wood: short strokes that run along the boards."""
    R = random.Random(seed); im = new(w, h); p = im.load()
    for y in range(h):
        for x in range(w): p[x, y] = c[2 + light]
    for _ in range(w * h // 9):
        x, y, n, t = R.randrange(w), R.randrange(h), R.randrange(2, 6), c[min(4, max(0, 2 + light + R.choice((-1, -1, 1))))]
        for i in range(n):
            a, b = (x + i, y) if along == 'x' else (x, y + i)
            p[a % w, b % h] = t
    return im

def boards(c, seed, w, h, high=4):
    """Boards on top of each other, with a dark line below each and a joint somewhere in it."""
    R = random.Random(seed * 7 + 1); im = grain(c, seed, w, h); p = im.load()
    for top in range(0, h, high):
        joint = R.randrange(2, 14) + (8 if top // high % 2 else 0)
        for x in range(w):
            if R.random() < .6: p[x, top] = c[3]
            if top + high - 1 < h: p[x, top + high - 1] = c[0] if R.random() < .8 else c[1]
            if x % 16 == joint % 16:
                for y in range(top, min(h, top + high - 1)): p[x, y] = c[1]
    return im

def box(im, x0, y0, x1, y1, light, dark):
    """A raised edge: light above and on the left, dark below and on the right."""
    p = im.load()
    for x in range(x0, x1): p[x, y0] = light; p[x, y1 - 1] = dark
    for y in range(y0, y1): p[x0, y] = light; p[x1 - 1, y] = dark

def fill(im, x0, y0, x1, y1, color):
    p = im.load()
    for y in range(y0, y1):
        for x in range(x0, x1): p[x, y] = color

NOTHING = (0, 0, 0, 0)

def rings(c):
    im = new(); p = im.load()
    for y in range(16):
        for x in range(16):
            d = min(x, y, 15 - x, 15 - y); p[x, y] = c[1] if d == 0 else c[0] if d == 7 else c[3 if d % 2 else 2]
    return im

def door(w):
    """Two blocks high. Each wood has its own kind, so that one tells them apart from afar."""
    c, im = w.c, grain(w.c, 5, 16, 32, 'y'); p = im.load()
    for x in (4, 8, 12):
        for y in range(32): p[x, y] = c[1]
    if w.name == 'duskwood':  # Heavy, with iron bands and a small barred window.
        for y in (8, 22):
            fill(im, 0, y, 14, y + 2, IRON[1])
            for x in range(0, 14): p[x, y] = IRON[2]
            for x in (2, 7, 12): p[x, y] = IRON[3]
        fill(im, 5, 3, 11, 7, NOTHING); box(im, 4, 2, 12, 8, c[0], c[4])
        for y in range(3, 7): p[6, y] = p[9, y] = IRON[1]
    elif w.name == 'whitewood':  # Six panes above, two panels below.
        for x0 in (3, 9):
            for y0 in (3, 8, 13): fill(im, x0, y0, x0 + 4, y0 + 4, NOTHING)
        fill(im, 7, 2, 9, 18, c[3])
        for x0 in (3, 9): fill(im, x0, 21, x0 + 4, 29, c[1]); box(im, x0, 21, x0 + 4, 29, c[0], c[4])
    else:  # Slats with a slanting brace, like the door of a barn.
        for i in range(14):
            for t in range(3): p[1 + i, 29 - i - t] = c[3 if t == 0 else 2 if t == 1 else 0]
        for y in (2, 15): fill(im, 1, y, 15, y + 2, c[3]); fill(im, 1, y + 2, 15, y + 3, c[0])
        for x in (2, 5, 6, 9, 10, 13): fill(im, x, 6, x + 1, 12, NOTHING)
    box(im, 0, 0, 16, 32, c[4], c[0])
    fill(im, 12, 17, 14, 20, IRON[1]); p[12, 17] = IRON[3]
    return im

def trapdoor(w):
    c, im = w.c, boards(w.c, 9, 16, 16); p = im.load()
    if w.name == 'duskwood':
        for x in (3, 11): fill(im, x, 0, x + 2, 16, IRON[1]); fill(im, x, 0, x + 1, 16, IRON[2])
        for x in (3, 11):
            for y in (2, 8, 13): p[x, y] = IRON[3]
    elif w.name == 'whitewood':
        for x0 in (3, 9):
            for y0 in (3, 9): fill(im, x0, y0, x0 + 4, y0 + 4, NOTHING); box(im, x0 - 1, y0 - 1, x0 + 5, y0 + 5, c[1], c[4])
    else:
        for y in (3, 7, 11): fill(im, 3, y, 13, y + 2, NOTHING)
    box(im, 0, 0, 16, 16, c[4], c[0]); box(im, 1, 1, 15, 15, c[3], c[1])
    return im

def sheet(c, rects, w, h, seed):
    """Boards on each of these parts of a picture, a little darker towards the lower edge."""
    im = new(w, h)
    for i, (x0, y0, x1, y1) in enumerate(rects):
        part = boards(c, seed + i, x1 - x0, y1 - y0); q = part.load()
        for x in range(x1 - x0): q[x, y1 - y0 - 1] = c[1 if y1 - y0 > 2 else 2]
        im.paste(part, (x0, y0))
    return im

def sign(w):
    im = sheet(w.c, [(0, 0, 24, 2), (0, 2, 26, 14), (0, 16, 26, 28), (0, 28, 24, 30)], 32, 32, 3)
    for area in ((28, 0, 32, 14), (28, 16, 32, 30), (28, 30, 30, 32)): im.paste(bark(w, area[2] - area[0], area[3] - area[1]), area[:2])
    return im

def bark(w, wide, high):
    """A piece of the log, for posts."""
    return Image.open(TEX + f'block/{w.log}_side.png').convert('RGBA').crop((4, 1, 4 + wide, 1 + high))

CHAIN = {'a': IRON[3], 'b': IRON[2], 'c': IRON[0]}
def chain(im, x, y, rows):
    p = im.load()
    for v, row in enumerate(rows):
        for u, k in enumerate(row):
            if k != '.': p[x + u, y + v] = CHAIN[k]

def hanging_sign(w):
    im = sheet(w.c, [(0, 0, 16, 4), (0, 4, 20, 6), (0, 7, 20, 9), (0, 9, 16, 13)], 32, 32, 20)
    board = grain(w.c, 8, 32, 14, 'y', 1); im.paste(board.crop((2, 0, 16, 2)), (2, 14)); im.paste(board.crop((0, 2, 32, 12)), (0, 16)); im.paste(board.crop((2, 12, 16, 14)), (2, 26))
    for x in (0, 2, 16, 18): fill(im, x, 25, min(32, x + 14), 26, w.c[1])
    box(im, 2, 16, 16, 26, w.c[4], w.c[1]); box(im, 18, 16, 32, 26, w.c[4], w.c[1])
    for x in (2, 12): fill(im, x, 0, x + 1, 13, IRON[2]); fill(im, x + 1, 0, x + 2, 13, IRON[0])
    for y in (6,): fill(im, 0, y, 20, y + 1, NOTHING)
    chain(im, 20, 0, ['....abba....', '...ab..cb...', '..ab....cb..', '.ab......cb.', 'ab........cb', 'b..........c'])
    chain(im, 22, 7, ['b.c', 'bac', '...', '...', 'abb', 'b.c']); chain(im, 28, 8, ['abb', 'b.c', 'b.c', 'bcc'])
    return im

def shelf(w):
    c = w.c; im = grain(c, 12, 32, 32, 'x'); p = im.load()
    for y0 in (0, 12):  # The boards above and below what stands on it.
        box(im, 0, y0, 16, y0 + 4, c[4], c[1])
    for x0 in (1, 6, 11): fill(im, x0, 4, x0 + 4, 12, c[1]); box(im, x0, 4, x0 + 4, 12, c[0], c[2])  # Three compartments
    for x in (0, 5, 10, 15): fill(im, x, 4, x + 1, 12, c[3])
    im.paste(boards(c, 14, 16, 16), (16, 0)); box(im, 16, 0, 32, 16, c[3], c[0])
    # Powered, several shelves become one long one. Its wall goes on over the edge: both, neither, or one of the sides closed.
    for x0, y0, left, right in ((0, 16, True, False), (0, 24, False, False), (16, 16, False, True), (16, 24, True, True)):
        fill(im, x0, y0, x0 + 16, y0 + 8, c[1])
        for i in range(0, 16, 3): p[x0 + i, y0 + 2 + i % 5] = p[x0 + i + (i < 15), y0 + 2 + i % 5] = c[2]
        fill(im, x0, y0, x0 + 16, y0 + 1, c[0]); fill(im, x0, y0 + 7, x0 + 16, y0 + 8, c[3])
        if left: fill(im, x0, y0, x0 + 1, y0 + 8, c[3]); fill(im, x0 + 1, y0, x0 + 2, y0 + 7, c[0])
        if right: fill(im, x0 + 15, y0, x0 + 16, y0 + 8, c[3])
    return im

def part(im, c, seed, u, v, w, h, d, high=4):
    """One box of a model: its top and bottom above, its four sides below, as the game lays them out."""
    for i, (x, y, a, b) in enumerate(((u + d, v, w, d), (u + d + w, v, w, d), (u, v + d, d, h), (u + d, v + d, w, h), (u + d + w, v + d, d, h), (u + 2 * d + w, v + d, w, h))):
        p = boards(c, seed + i, a, b, high)
        if a > 2 and b > 2: box(p, 0, 0, a, b, c[3], c[0])
        im.paste(p, (x, y))

def boat(w, chest):
    im = new(128, 128 if chest else 64)
    part(im, w.c, 1, 0, 0, 28, 16, 3)
    for i, (v, long) in enumerate(((19, 18), (27, 16), (35, 28), (43, 28))): part(im, w.c, 10 * i + 7, 0, v, long, 6, 2, 3)
    for v in (0, 20): part(im, w.c, 60, 62, v, 2, 2, 18); part(im, w.c, 70, 62, v, 1, 6, 7)
    if chest:
        brown = ramp('#3B2512 #6B4522 #8C5E2F #A8763F #BF8D52')
        part(im, brown, 80, 0, 76, 12, 8, 12); part(im, brown, 90, 0, 59, 12, 4, 12); part(im, IRON, 99, 0, 59, 2, 4, 1)
    return im

def item(rows, w, **more):
    """Drawn with letters: 0 to 4 are the tones of the wood, i to l those of iron, and the others are given."""
    tones = {**{str(i): t for i, t in enumerate(w.c)}, **dict(zip('ijkl', IRON)), **more}
    im = new(); p = im.load()
    for y, row in enumerate(rows):
        for x, k in enumerate(row):
            if k != '.': p[x, y] = tones[k]
    return im

def door_item(w):
    """The door itself, half as high and wide, with a dark edge."""
    small = door(w).resize((16, 32), 0); im = new(); p, q = im.load(), small.load()
    for y in range(14):
        for x in range(8): p[4 + x, 1 + y] = q[min(15, x * 2 + 1), min(31, y * 32 // 14 + 1)]
    for y in range(1, 15):
        p[3, y] = w.c[0]; p[12, y] = w.c[0]
    for x in range(3, 13): p[x, 0] = p[x, 15] = w.c[0]
    return im

SIGN = ['................', '................', '.00000000000000.', '.04444444444430.', '.04112131121330.', '.04333333333320.', '.04121112311220.', '.04333333333320.',
        '.03222222222210.', '.00000000000000.', '......0220......', '......0210......', '......0210......', '......0210......', '......0000......', '................']
HANGING = ['.00000000000000.', '.04444444444430.', '.00000000000000.', '...ik......ik...', '...ki......ki...', '...ik......ik...', '.00000000000000.', '.04444444444430.',
           '.04112131121330.', '.04333333333320.', '.04121112311220.', '.04333333333320.', '.03222222222210.', '.00000000000000.', '................', '................']
BOAT = ['................', '............00..', '...........0330.', '..........0330..', '.000.....0320000', '.0430....0200340', '.04400000003440.', '.03440000034430.', '.02344444444320.',
        '..023333333320..', '..012222222210..', '...0111111110...', '....00000000....', '................', '................', '................']
CHEST_BOAT = ['................', '....bbbbbbbb....', '....byyyyyyb....', '....byxxxxyb....', '.000bbbllbbb000.', '.043bxxjjxxb340.', '.044bxxxxxxb440.', '.034bzzzzzzb430.', '.02344444444320.',
              '..023333333320..', '..012222222210..', '...0111111110...', '....00000000....', '................', '................', '................']

def paint(w):
    def save(im, name): os.makedirs(os.path.dirname(TEX + name), exist_ok=True); im.save(TEX + name + '.png')
    n, c = w.name, w.c
    if w.planks not in w.old: save(boards(c, 2, 16, 16), 'block/' + w.planks)
    save(grain(c, 4, 16, 16, 'y', 1), f'block/stripped_{n}_log'); save(rings(c), f'block/stripped_{n}_log_top')
    both = door(w); save(both.crop((0, 0, 16, 16)), f'block/{n}_door_top'); save(both.crop((0, 16, 16, 32)), f'block/{n}_door_bottom')
    save(trapdoor(w), f'block/{n}_trapdoor'); save(shelf(w), f'block/{n}_shelf')
    board, hung = sign(w), hanging_sign(w)
    save(board, f'block/{n}_sign'); save(hung, f'block/{n}_hanging_sign')
    # What one writes on: the front of the sign, as on the block.
    gui = new(24, 26); gui.paste(board.crop((0, 2, 24, 14)), (0, 0)); gui.paste(board.crop((28, 0, 30, 14)), (11, 12)); save(gui, f'gui/signs/{n}')
    gui = new(); gui.paste(hung.crop((0, 4, 16, 6)), (0, 0)); gui.paste(hung.crop((2, 16, 16, 26)), (1, 6))
    for x in (2, 12): fill(gui, x, 2, x + 1, 6, IRON[2]); fill(gui, x + 1, 2, x + 2, 6, IRON[0])
    save(gui, f'gui/hanging_signs/{n}')
    save(boat(w, False), f'entity/boat/{n}'); save(boat(w, True), f'entity/chest_boat/{n}')
    save(door_item(w), f'item/{n}_door'); save(item(SIGN, w), f'item/{n}_sign'); save(item(HANGING, w), f'item/{n}_hanging_sign'); save(item(BOAT, w), f'item/{n}_boat')
    b, x, y, z = ramp('#3B2512 #A8763F #BF8D52 #8C5E2F'); save(item(CHEST_BOAT, w, b=b, x=x, y=y, z=z), f'item/{n}_chest_boat')

# ---- Files ----
game = zipfile.ZipFile(GAME)
def write(path, o):
    if '/recipe/' in path: o = {'type': o['type'], 'show_notification': False, **o}  # No pop-up.
    os.makedirs(os.path.dirname(path), exist_ok=True); open(path, 'w').write(json.dumps(o, indent=2) + '\n')

def files(w):
    def ours(text):
        """The names of the game's pale oak, turned into ours."""
        for old, new_ in ((r'block/pale_oak_log_top', f'block/{w.log}_top'), (r'block/pale_oak_log(?=")', f'block/{w.log}_side'), (r'pale_oak_planks', w.planks), (r'pale_oak_stairs', w.stairs),
                          (r'(?<!stripped_)pale_oak_logs', w.name + '_logs'), (r'(?<!stripped_)pale_oak_log', w.log), (r'pale_oak', w.name)):
            text = re.sub(r'minecraft:(#?)((?:block/|item/|blocks/|recipes/\w+/)?(?:stripped_)?)' + old.replace('block/', '') if 'block/' not in old else 'minecraft:' + old,
                          (lambda m, n=new_: 'spellbeasts:' + m.group(1) + m.group(2) + n) if 'block/' not in old else 'spellbeasts:' + new_, text)
        return text
    for path in game.namelist():
        name = os.path.basename(path)[:-5]
        if 'pale_oak' not in name or not path.endswith('.json') or re.search('leaves|sapling|worldgen|villager|template_pool|tags/|particles', path): continue
        kind = name.replace('pale_oak_log', w.log) if name == 'pale_oak_log' else name.replace('pale_oak_planks', w.planks).replace('pale_oak_stairs', w.stairs).replace('pale_oak', w.name)
        if kind in w.old or any(kind.startswith(o + '_') for o in w.old) or 'pale_oak_log' in path and 'stripped' not in path: continue
        if name.startswith('pale_oak_wood') and 'loot' not in path and '/data/' not in '/' + path and 'items/' not in path: continue  # See below.
        text = ours(game.read(path).decode())
        where = re.sub(r'^(assets|data)/minecraft/', r'\1/spellbeasts/', path); where = re.sub(r'advancement/recipes/\w+/', 'advancement/recipes/', where)
        text = re.sub(r'spellbeasts:recipes/\w+/', 'spellbeasts:recipes/', text).replace('has_stripped_pale_oak_log', 'has_stripped_log')
        write(RES + where[:-len(name) - 5] + kind + '.json', json.loads(text))
    # Bark on all sides, with every look that the log has.
    looks = [''] + [f'_{i}' for i in (2, 3, 4)]; B = 'spellbeasts:block/'
    for l in looks:
        side = B + w.log + '_side' + l; write(RES + f'assets/spellbeasts/models/block/{w.name}_wood{l}.json', dict(parent='minecraft:block/cube_column', textures=dict(end=side, side=side)))
    turns = dict(x=dict(x=90, y=90), y={}, z=dict(x=90))
    write(RES + f'assets/spellbeasts/blockstates/{w.name}_wood.json', dict(variants={f'axis={a}': [dict(model=B + w.name + '_wood' + l, **t) for l in looks] for a, t in turns.items()}))
    for kind in ('block', 'item'):
        logs = [w.log, *(['thorny_' + w.log] if w.name == 'bleached' else []), w.name + '_wood', f'stripped_{w.name}_log', f'stripped_{w.name}_wood']
        write(RES + f'data/spellbeasts/tags/{kind}/{w.name}_logs.json', dict(values=['spellbeasts:' + l for l in logs]))

def tags():
    """Wherever the game's pale oak is in a tag, ours are too."""
    for path in game.namelist():
        if not re.match(r'data/minecraft/tags/(block|item)/.*\.json', path) or re.search('pale_oak|natural|leaves|saplings|flower_pots', path): continue
        found = [v for v in json.loads(game.read(path))['values'] if isinstance(v, str) and 'pale_oak' in v]
        if not found: continue
        mine = RES + path; old = json.load(open(mine))['values'] if os.path.exists(mine) else []
        for w in WOODS:
            for v in found:
                n = v.replace('minecraft:', '').replace('#', '')
                n = f'#spellbeasts:{w.name}_logs' if n == 'pale_oak_logs' else 'spellbeasts:' + (w.planks if n == 'pale_oak_planks' else w.stairs if n == 'pale_oak_stairs' else n.replace('pale_oak', w.name))
                if n not in old: old.append(n)
        write(mine, dict(values=old))
    # What the game takes for ground.
    path = RES + 'data/minecraft/tags/block/blocks_motion_no_leaves.json'; old = json.load(open(path))['values']
    for w in WOODS:
        for n in (w.planks, w.stairs, w.name + '_wood', f'stripped_{w.name}_log', f'stripped_{w.name}_wood', w.name + '_slab', w.name + '_fence', w.name + '_fence_gate', w.name + '_door', w.name + '_trapdoor'):
            if 'spellbeasts:' + n not in old: old.append('spellbeasts:' + n)
    write(path, dict(values=old))

for w in WOODS: paint(w); files(w)
# The planks of Duskwood are older than this file, and had a recipe of their own.
write(RES + 'data/spellbeasts/recipe/shelf_planks.json', dict(type='minecraft:crafting_shapeless', category='building', group='planks', ingredients=['#spellbeasts:duskwood_logs'], result=dict(id='spellbeasts:shelf_planks', count=4)))
write(RES + 'data/spellbeasts/advancement/recipes/black_log.json', dict(parent='minecraft:recipes/root', criteria=dict(has_it=dict(trigger='minecraft:inventory_changed', conditions=dict(items=[dict(items='#spellbeasts:duskwood_logs')]))), rewards=dict(recipes=['spellbeasts:shelf_planks'])))
tags()
