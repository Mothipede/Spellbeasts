"""The Frost Fern of the White Grove: pale fronds that fan out from the ground, frost on their tips, and a young one that is still rolled up. python3 art/bookwild/frost_fern.py <repo>"""
import sys
from tex import hx, new
OUT = sys.argv[1] + '/extended/src/main/resources/assets/spellbeasts/textures/block/frost_fern.png'
# The ribs fade towards their tips. They have the dusk red of the land, or nobody would see the fern on the snow.
ROOT, RIB, TIP, DARK, MID, PALE, FROST = (hx(c) for c in ('#6E3B3D', '#875A5E', '#98797F', '#8B7D84', '#AFA4AA', '#D0C8CC', '#FBF8F6'))
ROWS = ['......f.........',
        '.....pr.p..mmm..',
        '....m.rm..m...m.',
        '..f..mr..pm.r.m.',
        '.pr.p.rmp.m.mm..',
        'p.rm.mr....r....',
        '.m.r..rm.p.r..f.',
        '..mrm.mr..r..prp',
        'f..mrm.rm.r.mr.m',
        'prp.mr.r.mr.rm..',
        '.mrrm.rr.rrrm...',
        'm.mmrrdrmrmm.ppf',
        '.pp.mmrrrrmrrrmp',
        'prrrrrdrrrrmmd.m',
        'm.mdmdrrrdmd....',
        '......drrd......']
assert all(len(r) == 16 for r in ROWS)
im = new(); p = im.load()
for y, row in enumerate(ROWS):
    for x, c in enumerate(row):
        if c != '.': p[x, y] = dict(r=TIP if y < 7 else RIB if y < 12 else ROOT, d=DARK, m=MID, p=PALE, f=FROST)[c]
im.save(OUT)
