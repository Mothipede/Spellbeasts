"""Petrified Bone, the ribs of the sand lairs: old bone, charred black, with ash in its cracks.
PYTHONDONTWRITEBYTECODE=1 python3 art/petrified_bone.py <repo>"""
import json, os, random, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'bookwild'))
from tex import *
A = sys.argv[1] + '/base/src/main/resources/assets/spellbeasts/'
CHAR = ramp('#151211 #221D1B #302A26 #3F3732 #51473F #6A5D52')
ASH = ramp('#857768 #A39584')

def side(seed):
    """Round like a bone: lighter down the middle, dark at both edges. Cracks run along it."""
    r = random.Random(seed); im = new(); p = im.load()
    for x in range(16):
        tone = (1, 2, 3, 3, 4, 4, 4, 4, 3, 4, 3, 3, 3, 2, 2, 1)[x]
        for y in range(16): p[x, y] = CHAR[tone]
    for _ in range(14):
        x, y, long = r.randrange(1, 15), r.randrange(16), r.randint(4, 9); old = CHAR.index(p[x, y]); new_one = CHAR[max(1, min(4, old + r.choice((-1, 1))))]
        for i in range(long): p[x, (y + i) % 16] = new_one
    # One long crack with ash in it, and two short ones.
    for x, long in ((r.randint(5, 9), 11), (3, 4), (12, 5)):
        y = r.randrange(16)
        for i in range(long):
            p[x, (y + i) % 16] = CHAR[0]
            if i % 3 == 1: p[x + 1, (y + i) % 16] = ASH[0]
            if r.random() < .35: x = max(2, min(13, x + r.choice((-1, 1)))); p[x, (y + i) % 16] = CHAR[0]
    return im

def top(seed):
    """Cut across: a dark ring of bone round the burnt-out marrow."""
    r = random.Random(seed); im = new(); p = im.load()
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** .5 + r.random() * .7
            p[x, y] = CHAR[1] if max(abs(x - 7.5), abs(y - 7.5)) > 7 else CHAR[4 if r.random() < .7 else 3] if d > 6 else ASH[0] if d > 5.3 and r.random() < .3 else CHAR[2 if d > 4 else 1] if r.random() < .75 else CHAR[0]
    return im

os.makedirs(A + 'textures/block', exist_ok=True); os.makedirs(A + 'models/block', exist_ok=True)
side(5).save(A + 'textures/block/petrified_bone_side.png'); top(2).save(A + 'textures/block/petrified_bone_top.png')
B = 'spellbeasts:block/petrified_bone'
def write(path, o): open(A + path, 'w').write(json.dumps(o, indent=2) + '\n')
write('models/block/petrified_bone.json', {'parent': 'minecraft:block/cube_column', 'textures': {'end': B + '_top', 'side': B + '_side'}})
write('blockstates/petrified_bone.json', {'variants': {'axis=x': {'model': B, 'x': 90, 'y': 90}, 'axis=y': {'model': B}, 'axis=z': {'model': B, 'x': 90}}})
write('items/petrified_bone.json', {'model': {'type': 'minecraft:model', 'model': B}})
