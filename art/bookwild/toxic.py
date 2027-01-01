"""The meter and the green edge of the view for the toxic air in the caves. python3 art/bookwild/toxic.py <repo>"""
import os, random, sys
from PIL import Image, ImageFilter
from tex import hx, new
G = sys.argv[1] + '/extended/src/main/resources/assets/spellbeasts/textures/gui/'
os.makedirs(G + 'sprites/hud', exist_ok=True)
SKULL = ['..kkkkk..', '.klaaabk.', 'klaaaaabk', 'kakkakkbk', 'kakkakkbk', '.kaakabk.', '..kabak..', '..kakbk..', '...k.k...']
def symbol(name, colors, half=None):
    im = new(9, 9); p = im.load()
    for y, row in enumerate(SKULL):
        for x, c in enumerate(row):
            # Half of it is gone on the left, the side the meter runs out from.
            if c != '.': p[x, y] = hx((half if half and x < 4 else colors)[c])
    im.save(G + f'sprites/hud/{name}.png')
full = dict(k='#10160A', l='#E4F58A', a='#A9CF3F', b='#6E9427'); gone = dict(k='#10160A', l='#2E3422', a='#272C1E', b='#21251A')
symbol('toxic', full); symbol('toxic_half', full, gone); symbol('toxic_empty', gone)
# The edge: thick at the corners, thin in the middle, and uneven like smoke.
S = 128; R = random.Random(4); smoke = Image.new('L', (S, S)); q = smoke.load()
for y in range(S):
    for x in range(S): q[x, y] = R.randrange(256)
smoke = smoke.filter(ImageFilter.GaussianBlur(7)); lo, hi = smoke.getextrema(); q = smoke.load()
edge = Image.new('RGBA', (S, S)); p = edge.load()
for y in range(S):
    for x in range(S):
        far = ((abs(x - 63.5) / 64) ** 3 + (abs(y - 63.5) / 64) ** 3) ** (1 / 3); f = max(0, min(1, (far - .55) / .6 + ((q[x, y] - lo) / (hi - lo) - .5) * .3 * far))
        p[x, y] = (44, 60, 12, int(225 * f * f * (3 - 2 * f)))
edge.save(G + 'toxic_edge.png')
