"""Takes the grid out of the Bookwild's ground, wood and leaves. python3 even.py <repo>

One tile on every block shows as a grid as soon as part of it is lighter than the rest, because the same spot comes back every
16 pixels. So each block gets four tiles, picked from many so that all are evenly bright, and the game mixes and turns them."""
import json, sys
import numpy as np
from pal import *
A = sys.argv[1] + '/extended/src/main/resources/assets/spellbeasts/' if len(sys.argv) > 1 else None
COUNT = 4

def light(im):
    a = np.asarray(im.convert('RGBA'), float); return (a[..., :3] @ [.3, .59, .11]) * a[..., 3] / 255
def blur(l, n=5): return sum(np.roll(l, (i, j), (0, 1)) for i in range(-(n // 2), n // 2 + 1) for j in range(-(n // 2), n // 2 + 1)) / n ** 2
def patchy(im, upright=False):
    """How much one part of the tile stands out. Upright lines may differ from each other in bark, so there only the height counts."""
    l = light(im)
    return blur(l).std() + l.mean(1).std() + (0 if upright else l.mean(0).std())
def pick(paint, upright=False, tries=500):
    """The most even tiles, all of nearly the same brightness."""
    made = [(patchy(im, upright), light(im).mean(), im) for im in (paint(seed) for seed in range(100, 100 + tries))]
    made.sort(key=lambda m: m[0]); best = made[:40]; middle = float(np.median([m[1] for m in best]))
    return [m[2] for m in sorted(best, key=lambda m: abs(m[1] - middle) + m[0])[:COUNT]]

# The logs. The tiles of one log are mixed at random, so whatever reaches the upper or lower edge has to be at the same place in all
# of them. Otherwise the lines of the bark jump from block to block and the trunk looks torn.
def plates(r, seed):
    """The bark of tex.py with its creases always at the same places. Only the cuts across them move."""
    R = random.Random(seed); im = new(); p = im.load(); x = 0
    for w in (3, 3, 2, 3, 2, 3):
        cut = R.randrange(1, 15); start, n = R.randrange(16), R.randint(5, 9)
        for y in range(16):
            lit = (y - start) % 16 < n
            for i in range(w): p[x + i, y] = r[0] if y == cut or i == w - 1 else r[3 if i == 0 and lit else 2]
        x += w
    return im
def streaks(r, seed):
    """The oak bark of tex.py. Lines that go on into the next block are straight at the edges, and may bend or break only in between."""
    R = random.Random(seed); im = new(); p = im.load()
    for y in range(16):
        for x in range(16): p[x, y] = r[3]
    for x in (0, 3, 5, 8, 11, 13):
        d = R.choice((-1, 0, 0, 1)); bend = R.randint(2, 9); bend = (bend, min(bend + R.randint(3, 7), 14))
        if x in (3, 11): first, n = R.randint(1, 5), R.randint(7, 10)
        else: n = R.randint(11, 14); first = R.randint(18 - n, 14)
        for k in range(n):
            y = (first + k) % 16; cx = (x + (d if bend[0] <= y < bend[1] else 0)) % 16
            p[cx, y] = r[1] if k in (0, n - 1) else r[0]; p[(cx + 1) % 16, y] = r[4]
            if (k + x) % 5 < 2 and 0 < y < 15: p[(cx - 1) % 16, y] = r[2]
    return im
WOODS = (('black_log', lambda s: plates(BLACK, s)), ('paper_log', lambda s: streaks([hx('#A0927F'), hx('#B8AB97'), *ramp('#CFC4B1 #DED4C3 #EAE2D3')], s)))
def logs(textures):
    for n, paint in WOODS:
        for i, im in enumerate(pick(paint, True)): im.save(f'{textures}{n}_side' + (f'_{i + 1}' if i else '') + '.png')

if __name__ == '__main__':
    B = 'spellbeasts:block/'
    def write(path, o): open(A + path, 'w').write(json.dumps(o, indent=2) + '\n')
    def name(n, i): return n + ('' if i == 0 else f'_{i + 1}')
    def save(tiles, n):
        for i, im in enumerate(tiles): im.save(A + f'textures/block/{name(n, i)}.png')
    def model(n, i, parent, **t): write(f'models/block/{name(n, i)}.json', dict(parent='minecraft:block/' + parent, textures={k: B + v for k, v in t.items()}))
    def turned(n, **extra): return [dict(model=B + name(n, i), **extra, **({'y': y} if y else {})) for i in range(COUNT) for y in (0, 90, 180, 270)]
    def report(n, old, new): print(n, 'was', round(patchy(old), 1), 'now', [round(patchy(t), 1) for t in new])
    old = lambda n: Image.open(A + f'textures/block/{n}.png')
    earth = pick(lambda s: soil(SOIL, s)); report('soil', old('paper_soil'), earth); save(earth, 'paper_soil')
    for i in range(COUNT): model('paper_soil', i, 'cube_all', all=name('paper_soil', i))
    write('blockstates/paper_soil.json', dict(variants={'': turned('paper_soil')}))
    for n, paint, r in (('paper_turf', turf, GOLD), ('crimson_moss', moss, MOSS)):
        tops = pick(lambda s: paint(r, s)); report(n, old(n + '_top'), tops); save(tops, n + '_top')
        save([side(tops[i], earth[i], r, 20 + i, SOIL[0]) for i in range(COUNT)], n + '_side')
        for i in range(COUNT): model(n, i, 'cube_bottom_top', top=name(n + '_top', i), side=name(n + '_side', i), bottom=name('paper_soil', i))
        write(f'blockstates/{n}.json', dict(variants={'': turned(n)}))
    for n, r, holes in (('crimson_leaves', CRIMSON, .55), ('golden_leaves', GILT, .55), ('page_leaves', WHITE, .22)):
        tiles = pick(lambda s: leaves(r, s, holes), tries=250); report(n, old(n), tiles); save(tiles, n)
        for i in range(COUNT): model(n, i, 'leaves', all=name(n, i))
        write(f'blockstates/{n}.json', dict(variants={'': turned(n)}))
    logs(A + 'textures/block/')
    for n, _ in WOODS:
        for i in range(COUNT): model(n, i, 'cube_column', side=name(n + '_side', i), end=n + '_top')
        write(f'blockstates/{n}.json', dict(variants={'axis=y': turned(n), 'axis=x': [dict(model=B + name(n, i), x=90, y=90) for i in range(COUNT)], 'axis=z': [dict(model=B + name(n, i), x=90) for i in range(COUNT)]}))
