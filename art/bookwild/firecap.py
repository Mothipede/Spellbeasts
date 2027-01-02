"""The firecap, a mushroom that burns: a red cap with yellow spots and flames on top of it. python3 art/bookwild/firecap.py <repo>"""
import sys
from tex import hx, new
OUT = sys.argv[1] + '/extended/src/main/resources/assets/spellbeasts/textures/block/firecap'
PENS = dict(r='#B5281C', o='#F0701E', y='#FFC23A', w='#FFF0A8', k='#3A0D10', s='#7C1719', l='#A82620', p='#D9C3A2', q='#B0957A', g='#F7A04A', t='#8A6E5A')
MUSHROOM = ['....lssssssl....', '..lsysslsslysk..', '.lsslssyssslssk.', '.ksysslsslsysskk', 'kkkkkkkkkkkkkkk.', '.o...gpgq..o....', '......pqt.......', '......pqt...ls..', '......pqt..sysk.', '......pqt..kkkkk', '.....ppqtt...pq.']
# The flames of the big one and the small one, for each picture of the animation.
FLAMES = [
    (['........r.......', '....r..ro.......', '....o..oor..r...', '...roroyoo.ro...', '...oyoywyoooy...'], ['............r...', '............o...']),
    (['.......r........', '.......or.r.....', '...r..roo.o.....', '...oo.oyyoor....', '...yoooywwyoo...'], ['.............r..', '............o...']),
    (['......r.........', '......or...r....', '...r.roo..ro....', '...oroyyo.oor...', '...oyoywyyoyo...'], ['............r...', '............o...']),
    (['.....r..........', '.....or..r......', '....roo.ro..r...', '...rooyooyr.o...', '...oyywyoywyo...'], ['...........r....', '............o...']),
]
WIDE = len(FLAMES) * 16
def paint(rows, x0, y0):
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != '.': p[x0 + x, y0 + y] = hx(PENS[c])
im = new(16, WIDE); p = im.load()
for i, (big, small) in enumerate(FLAMES): paint(MUSHROOM, 0, 16 * i + 5); paint(big, 0, 16 * i); paint(small, 0, 16 * i + 11)
im.save(OUT + '.png')
# Only the fire and the spots glow in the dark.
glow = im.copy(); q = glow.load()
for y in range(WIDE):
    for x in range(16):
        if q[x, y] not in [hx(PENS[c]) for c in 'oywg']: q[x, y] = (0, 0, 0, 0)
glow.save(OUT + '_glow.png')
for name in ('', '_glow'): open(OUT + name + '.png.mcmeta', 'w').write('{"animation":{"frametime":4}}\n')
