"""Draft of the Bookwild's caves: three blocks in the style of the biomes. python3 art/bookwild/caves.py <repo>"""
import json, random, sys
from PIL import Image
from tex import *
from pal import *
A = sys.argv[1] + '/extended/src/main/resources/assets/spellbeasts/'
WAX = ramp('#4E1014 #701A1C #922726 #AF3A32 #C95645')
def save(im, n): im.save(A + f'textures/block/{n}.png')
def wj(p, o): open(A + p + '.json', 'w').write(json.dumps(o, indent=2) + '\n')
def pens(r): return {str(i): c for i, c in enumerate(r)}
def draw(rows, p):
    im = new(); q = im.load()
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != '.': q[x, y] = p[c]
    return im
# The rock and the wax cover whole walls, so there are several of each, and none of them has spots that line up in a grid.
rocks = even(lambda s: shapes(ROCK, s, [(4, 2), (5, 3), (3, 2), (3, 3), (4, 3)], .55, (2, 2, 2, 3), 1, .45), 8)
# Wax that ran down and set: rounded drops, longer than wide, lit from the upper left.
waxes = even(lambda s: shapes(WAX, s, [(3, 5), (3, 4), (2, 4), (4, 5), (2, 3)], .7, (2, 2, 2, 3), 1, .5), 8)
def many(name, tiles):
    for i, t in enumerate(tiles):
        k = name + (f'_{i}' if i else ''); save(t, k); wj('models/block/' + k, {'parent': 'minecraft:block/cube_all', 'textures': {'all': 'spellbeasts:block/' + k}})
    wj('blockstates/' + name, {'variants': {'': [{'model': 'spellbeasts:block/' + name + (f'_{i}' if i else '')} for i in range(len(tiles))]}})
many('pressed_paper', rocks); many('red_wax', waxes)
def spike(r, thick, seed):
    """A hanging spike, wide at the top: light on the left, dark on the right, with a few drops that ran down it."""
    R = random.Random(seed); im = new(); q = im.load(); a, b, end = ((5, 0, 13), (8, 5, 16), (11, 8, 16))[thick]
    drops = [(R.random(), R.randrange(16), R.randint(3, 5)) for _ in range(5)]
    for y in range(end):
        w = max(1, round(a + (b - a) * y / end)); x0 = 8 - (w + 1) // 2
        for i in range(w):
            f = (i + .5) / w; t = 3 if f < .3 else 2 if f < .62 else 1
            for at, top, n in drops:
                if int(at * w) == i and top <= y < top + n: t += 1 if y - top < 2 else -1 if y - top == n - 1 else 0
            q[x0 + i, y] = r[max(0, min(4, t))] if i < w - 1 or w < 3 else r[0]
    return im
up = lambda im: im.transpose(Image.FLIP_TOP_BOTTOM)
for name, r in (('red_spike', WAX), ('black_spike', ROCK)):
    states = {}
    for t in range(3):
        im = spike(r, t, 5 + t)
        for hang in (True, False):
            k = f'{name}_{"down" if hang else "up"}_{t}'; save(im if hang else up(im), k)
            wj('models/block/' + k, {'parent': 'minecraft:block/pointed_dripstone', 'textures': {'cross': 'spellbeasts:block/' + k}})
            states[f'hanging={str(hang).lower()},thick={t}'] = {'model': 'spellbeasts:block/' + k}
    wj('blockstates/' + name, {'variants': states})
# A creeper in the red of the leaves: one thin stem, leaves in pairs.
V = dict(pens(CRIMSON), s=BLACK[2], t=BLACK[4])
vine = ['.......s........', '...33..s........', '..3421.ts.......', '..2210.s..33....', '....11ts.3421...', '.......s12210...', '.......s.110....', '......ts........', '..33..s.........', '.3421.s.........',
        '.22101st........', '..110..s..33....', '.......s.3421...', '.......ts2210...', '.......s..110...', '.......s........']
vtip = ['.......s........', '..33...s........', '.3421.ts........', '.2210.s...33....', '..11.1s..3421...', '......s112210...', '......ts..11....', '......343.......', '.....34p43......', '.....3pqp3......', '....24pwqp2.....', '.....3pqp3......', '.....24p42......', '......2.2.......', '................', '................']
V.update(p=hx('#F08A3C'), q=hx('#FFC062'), w=hx('#FFE9A8'))
save(draw(vine, V), 'crimson_vine'); save(draw(vtip, V), 'crimson_vine_tip')
B = 'spellbeasts:block/'
for n in ('crimson_vine', 'crimson_vine_tip'):
    wj('models/block/' + n, {'parent': 'minecraft:block/cross', 'textures': {'cross': B + n}})
m = lambda n: {'model': B + n}
wj('blockstates/crimson_vine', {'variants': {'hanging=true,tip=true': m('crimson_vine_tip'), 'hanging=true,tip=false': m('crimson_vine'), 'hanging=false,tip=true': m('crimson_vine_tip'), 'hanging=false,tip=false': m('crimson_vine')}})
# Runesilver in the cave rock. A stand-in: the real one comes with the armor.
stone = rocks[0]; ore = stone.copy(); q = ore.load()
O = {'k': hx('#120D0D'), 'a': hx('#7A6F70'), 'b': hx('#B9B0AE'), 'c': hx('#F2EBE6'), 'r': hx('#FF4A38'), 'd': hx('#A81E22')}
for y, row in enumerate(['................', '..kk......kkk...', '.kcbk....kcbbk..', '.kbrak...kbrdak.', '..kadk...kkdakk.', '...kk......kk...', '................', '.....kkkk.......', '....kccbbk......', '....kbrrdak..kk.', '....kkbrdak.kcbk', '......kaakk.kbdk', '..kk...kk....kk.', '.kcbk...........', '.kbdk...........', '..kk............']):
    for x, c in enumerate(row):
        if c != '.': q[x, y] = O[c]
save(ore, 'runesilver_ore')
# Items.
for n, t in (('red_spike', 'red_spike_up_0'), ('black_spike', 'black_spike_up_0'), ('crimson_vine', 'crimson_vine_tip')):
    wj('models/item/' + n, {'parent': 'minecraft:item/generated', 'textures': {'layer0': B + t}}); wj('items/' + n, {'model': {'type': 'minecraft:model', 'model': 'spellbeasts:item/' + n}})
wj('items/red_wax', {'model': {'type': 'minecraft:model', 'model': B + 'red_wax'}})
