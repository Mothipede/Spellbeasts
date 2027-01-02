"""The mushrooms of the Rune Wilds. Poison caps stand alone or in twos and threes, like candles; a firecap drips magma. python3 art/bookwild/mushrooms.py <repo>"""
import json, sys
from PIL import Image
from tex import hx, new
RES = sys.argv[1] + '/extended/src/main/resources/assets/spellbeasts/'
OUT = RES + 'textures/block/'
def paint(im, rows, x0, y0, pens):
    p = im.load()
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != '.': p[x0 + x, y0 + y] = hx(pens[c])
def glow(im, pens, lit):
    """Only these colors shine in the dark."""
    out = im.copy(); p = out.load(); lit = [hx(pens[c]) for c in lit]
    for y in range(im.height):
        for x in range(im.width):
            if p[x, y] not in lit: p[x, y] = (0, 0, 0, 0)
    return out
def save(im, pens, lit, name, mcmeta=None):
    for image, n in ((im, name), (glow(im, pens, lit), name + '_glow')):
        image.save(OUT + n + '.png')
        if mcmeta: open(OUT + n + '.png.mcmeta', 'w').write(json.dumps(mcmeta) + '\n')
# ---------- the poison cap ----------
P = dict(k='#211B19', l='#3E3431', y='#8CFF4A', g='#4FC22E', w='#C4B6A3', p='#DCD0BE', q='#A59683')
ONE = ['.....kll......', '...kklylkk....', '..kyllllykk...', '..klllyllkk...', '.kkyllllllyk..', '.kgkkkkkkkgk..', '.g..wpqp..g...', '....wpqp......', '.....pq.......', '.....pq.......', '.....pq.......', '.....pqp......', '....wpqp......', '....wpqq......']
TALL = ['...kll...', '.kklylkk.', '.kyllllk.', 'kkllylllk', 'kgkkkkkgk', 'g..wpq..g', '...wpq...', '...wpq...', '...wpq...', '...wpq...', '...wpq...', '...wpq...', '..wwpqq..']
MIDDLE = ['..kkl..', '.klylk.', 'kyllllk', 'kkkkkyk', '..wpqg.', '..wpq..', '..wpq..', '..wpq..', '..wpq..']
LOW = ['..kkk..', '.kylkk.', 'kllllyk', 'kgkkkkk', '..wpq..', '..wpq..', '..wpq..']
im = new(); paint(im, ONE, 1, 2, P); save(im, P, 'yg', 'poison_cap')
im = new(); paint(im, TALL, 0, 3, P); paint(im, MIDDLE, 9, 7, P); paint(im, LOW, 9, 0, P); save(im, P, 'yg', 'poison_caps')
# Where each one is in the picture, and the middle of its foot in the block.
SPOTS = {2: [((0, 3, 9, 13), (5, 6)), ((9, 7, 7, 9), (11.5, 10.5))], 3: [((0, 3, 9, 13), (5.5, 4.5)), ((9, 7, 7, 9), (12, 9)), ((9, 0, 7, 7), (5, 12))]}
def cross(spots):
    """Two planes for each mushroom, and the same again for what shines."""
    out = []
    for texture in ('#cross', '#cross_emissive'):
        for (u, v, w, h), (x, z) in spots:
            turn = dict(origin=[x, 8, z], axis='y', angle=45)
            uv = [u, v, u + w, v + h]; face = dict(uv=uv, texture=texture)
            for box, sides in ((([x - w / 2, 0, z], [x + w / 2, h, z]), ('north', 'south')), (([x, 0, z - w / 2], [x, h, z + w / 2]), ('west', 'east'))):
                out.append({'from': box[0], 'to': box[1], 'rotation': turn, 'shade_direction_override': 'up', **({'light_emission': 15} if texture != '#cross' else {}), 'faces': {s: face for s in sides}})
    return out
for n, spots in SPOTS.items():
    with open(RES + f'models/block/poison_cap_{n}.json', 'w') as f:
        f.write(json.dumps({'ambientocclusion': False, 'textures': {'particle': '#cross', 'cross': 'spellbeasts:block/poison_caps', 'cross_emissive': 'spellbeasts:block/poison_caps_glow'}, 'elements': cross(spots)}, indent=2) + '\n')
with open(RES + 'blockstates/poison_cap.json', 'w') as f:
    f.write(json.dumps({'variants': {f'mushrooms={n}': {'model': 'spellbeasts:block/poison_cap' + (f'_{n}' if n > 1 else '')} for n in (1, 2, 3)}}, indent=2) + '\n')
# ---------- the firecap ----------
F = dict(r='#B5281C', o='#F0701E', y='#FFC23A', h='#FFF0A8', k='#3A0D10', s='#7C1719', l='#A82620', p='#D9C3A2', q='#B0957A', t='#8A6E5A', g='#F7A04A')
CAP = ['.....yhyyo......', '...oyyhhyyoo....', '..oyyyoyyyyoor..', '.royoosoyolsoys.', '.sooslssoyslsok.', 'ksolsslssolsskkk', 'kkkkkkkkkkkkkkkk', '......gpqt......', '......wpqt......', '......wpqt......', '......wpqt......', '......wpqt......', '.....wwpqtt.....']
F['w'] = '#EAD8BC'
# The magma that runs off the rim: where, and how far each drop is when the picture starts.
DRIPS = [(1, 0), (4, 9), (9, 5), (12, 11), (14, 3)]; FRAMES, RIM, FLOOR = 14, 9, 15
im = new(16, 16 * FRAMES); p = im.load()
for i in range(FRAMES):
    top = 16 * i; paint(im, CAP, 0, top + 3, F)
    for x, start in DRIPS:
        t = (i + start) % FRAMES
        p[x, top + RIM] = hx(F['o'])
        # First it swells and hangs lower, then it lets go and falls.
        drop = [(1, 'o')] if t in (3, 4) else [(1, 'o'), (2, 'y')] if t in (5, 6, 7) else [(1, 'r'), (2, 'o'), (3, 'y')] if t == 8 else [(4, 'y'), (3, 'o')] if t == 9 else [(5, 'y'), (4, 'o')] if t == 10 else [(6, 'o')] if t == 11 else []
        for down, c in drop:
            if p[x, top + RIM + down][3] == 0: p[x, top + RIM + down] = hx(F[c])
    # And it runs down over the cap.
    for x, y0 in ((3, 4), (8, 6), (11, 5)):
        y = y0 + (i // 2 + x) % 5
        if y < RIM: p[x, top + y] = hx(F['h' if y < 6 else 'y'])
save(im, F, 'oyhg', 'firecap', {'animation': {'frametime': 3}})
