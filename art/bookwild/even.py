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
    WOODS = (('black_log', lambda s: bark(BLACK, s)), ('paper_log', lambda s: oak([hx('#A0927F'), hx('#B8AB97'), *ramp('#CFC4B1 #DED4C3 #EAE2D3')], s)))
    for n, paint in WOODS:
        tiles = pick(paint, True); save(tiles, n + '_side')
        for i in range(COUNT): model(n, i, 'cube_column', side=name(n + '_side', i), end=n + '_top')
        write(f'blockstates/{n}.json', dict(variants={'axis=y': turned(n), 'axis=x': [dict(model=B + name(n, i), x=90, y=90) for i in range(COUNT)], 'axis=z': [dict(model=B + name(n, i), x=90) for i in range(COUNT)]}))
