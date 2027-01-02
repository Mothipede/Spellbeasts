"""Textures for the new biomes, built like the game's own: small shapes with a light edge and a dark crease, few near tones."""
import random
from PIL import Image
def hx(s): return tuple(int(s[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
def ramp(s): return [hx(c) for c in s.split()]
def new(w=16, h=16): return Image.new('RGBA', (w, h))

def shapes(r, seed, sizes, crease=.5, tones=(2, 2, 3), base=1, light=.6):
    """Fills a tile with small shapes. sizes: (width, height) of the shapes. Each gets a light top edge and a dark crease under it."""
    R = random.Random(seed); own = {}; im = new(); p = im.load(); shape = []
    tries = [(R.randrange(16), R.randrange(16)) for _ in range(900)]
    for x, y in tries:
        w, h = R.choice(sizes); cells = []
        for j in range(h):
            cut0, cut1 = (R.randint(0, 1) if j in (0, h - 1) and w > 2 else 0), (R.randint(0, 1) if j in (0, h - 1) and w > 2 else 0)
            cells += [((x + i) % 16, (y + j) % 16) for i in range(cut0, w - cut1)]
        if any(c in own for c in cells): continue
        k = len(shape); shape.append(R.choice(tones))
        for c in cells: own[c] = k
    for y in range(16):
        for x in range(16):
            k = own.get((x, y))
            if k is None: p[x, y] = r[base]; continue
            t = shape[k]; up, down = own.get((x, (y - 1) % 16)) != k, own.get((x, (y + 1) % 16)) != k; left = own.get(((x - 1) % 16, y)) != k
            if down and R.random() < crease: t -= 1
            elif up and R.random() < light and (left or R.random() < .6): t += 1
            p[x, y] = r[max(0, min(len(r) - 1, t))]
    return im
def turf(r, seed):
    """Grass from above: short blades of 1x2 and 2x1, light on dark."""
    return shapes(r, seed, [(1, 2), (2, 1), (1, 2), (2, 2), (1, 3)], .25, (1, 2, 2, 2, 3), 1, .3)
def moss(r, seed): return shapes(r, seed, [(2, 2), (3, 2), (2, 3)], .55, (2, 2, 3), 1, .5)
def rock(r, seed): return shapes(r, seed, [(4, 2), (5, 3), (3, 2), (5, 2), (4, 3)], .7, (2, 2, 2, 3), 1, .55)
def soil(r, seed): return shapes(r, seed, [(2, 1), (2, 2), (3, 2), (1, 1)], .4, (1, 2, 2, 3), 1, .4)
def side(top, under, r, seed, dark):
    im = under.copy(); p, q = im.load(), top.load(); h = random.Random(seed).choices((2, 3, 3, 4, 5), k=16)
    for x in range(16):
        n = h[x]
        for y in range(n): p[x, y] = q[x, y]
        p[x, n - 1] = r[1]; p[x, n] = dark
    return im
def leaves(r, seed, holes=.55):
    """Clusters of leaves, 3 to 4 pixels each, lit from the upper left, with shade and gaps between them."""
    R = random.Random(seed); im = new(); p = im.load(); own = set()
    S = [('.21', '321', '210'), ('32.', '221', '.10'), ('.3.', '321', '.1.'), ('32', '21'), ('.32', '321', '10.')]
    for _ in range(700):
        s = R.choice(S); x, y = R.randrange(16), R.randrange(16); up = R.choice((0, 0, 0, 1)); cells = [((x + i) % 16, (y + j) % 16, int(c)) for j, row in enumerate(s) for i, c in enumerate(row) if c != '.']
        if sum((a, b) in own for a, b, _ in cells) > (1 if len(own) > 90 else 0): continue
        for a, b, t in cells: p[a, b] = r[min(4, t + up)]; own.add((a, b))
    for y in range(16):
        for x in range(16):
            if (x, y) not in own and R.random() > holes: p[x, y] = r[0]
    return im
def bark(r, seed):
    """Long ridges with a light left edge and a dark crease, broken now and then."""
    R = random.Random(seed); im = new(); p = im.load(); x = 0
    while x < 16:
        w = min(R.choice((2, 3, 3)), 16 - x); cut = R.randrange(16)
        for y in range(16):
            gap = (y - cut) % 16 < 1
            for i in range(w): p[x + i, y] = r[0] if gap or i == w - 1 else r[3 if i == 0 and (y + cut) % 7 < 4 else 2]
        x += w
    return im
def birch(r, d, seed):
    """Pale smooth bark with a few dark scars."""
    im = shapes(r, seed, [(5, 1), (6, 1), (4, 1), (7, 1)], .3, (3, 3, 4), 3, .3); p = im.load()
    for x, y, s in ((1, 2, ('.ddd', 'ddl.')), (9, 6, ('dddd', '.ddl')), (3, 10, ('ddd', 'l..')), (12, 12, ('.dd', 'dddl'))):
        for j, row in enumerate(s):
            for i, c in enumerate(row):
                if c != '.': p[(x + i) % 16, (y + j) % 16] = d if c == 'd' else r[1]
    return im
def oak(r, seed):
    """Oak bark: long upright lines that shift a pixel now and then and run out, with no cuts across."""
    R = random.Random(seed); im = new(); p = im.load()
    for y in range(16):
        for x in range(16): p[x, y] = r[3]
    for x in (0, 3, 5, 8, 11, 13):
        start, n, bend = R.randrange(16), R.randint(10, 14), R.randint(4, 8); d = R.choice((-1, 1))
        for k in range(n):
            y = (start + k) % 16; cx = (x + (d if k > bend else 0)) % 16
            p[cx, y] = r[1] if k in (0, n - 1) else r[0]; p[(cx + 1) % 16, y] = r[4]
            if (k + x) % 5 < 2: p[(cx - 1) % 16, y] = r[2]
    return im
def uneven(im):
    """How much of a grid you'd see if this tile covered a whole wall: big light and dark spots, and rows or columns that stand out."""
    a = [[sum(im.getpixel((x, y))[:3]) / 3 for x in range(16)] for y in range(16)]; mean = sum(map(sum, a)) / 256
    rows = sum((sum(r) / 16 - mean) ** 2 for r in a); cols = sum((sum(r[x] for r in a) / 16 - mean) ** 2 for x in range(16))
    soft = [[sum(a[(y + j) % 16][(x + i) % 16] for j in range(5) for i in range(5)) / 25 - mean for x in range(16)] for y in range(16)]
    return (rows + cols) / 8 + sum(v * v for r in soft for v in r) / 64
def even(make, n, tries=600):
    """The n most even tiles out of many. make(seed) paints one. Let the blockstate pick one of them at random for each block."""
    return [make(s) for _, s in sorted((uneven(make(s)), s) for s in range(tries))[:n]]
