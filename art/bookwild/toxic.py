"""The meter and the mould at the edge of the view for the toxic air in the caves. python3 art/bookwild/toxic.py <repo>"""
import heapq, math, os, random, sys
from PIL import Image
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
# The edge of the view: mould that creeps in from the corners, with one picture for each second. Pixels like those of the game's own
# frost, dark green where it is new and black where it is old. Square pixels on a wide screen.
W, H, STEPS = 256, 144, 90
R = random.Random(11); cost = [[R.choice((2.5, 4, 6, 9, 14)) for _ in range(W)] for _ in range(H)]
def inwards(x, y): return math.atan2(H / 2 - y, W / 2 - x)
# Threads that it grows along, with side threads, so that it reaches in with fingers and not as a flat wall.
def thread(x, y, turn, length, depth):
    for n in range(length):
        if not (0 <= x < W and 0 <= y < H): return
        cost[int(y)][int(x)] = .3; turn += R.uniform(-.35, .35); x += math.cos(turn); y += math.sin(turn)
        if depth and R.random() < .2: thread(x, y, turn + R.choice((-1, 1)) * R.uniform(.5, 1.1), length // 3, depth - 1)
for n in range(130):
    x, y = ((R.uniform(0, W - 1), R.choice((0, H - 1))) if n % 2 else (R.choice((0, W - 1)), R.uniform(0, H - 1))); thread(x, y, inwards(x, y) + R.uniform(-.6, .6), R.randint(10, 46), 2)
def late(x, y):
    """The middle of each side starts later than the corners."""
    return 11 * (1 - max(0, math.hypot((x - W / 2) / (W / 2), (y - H / 2) / (H / 2)) - 1) / .42)
when = {}; heap = [(late(x, y) + R.choice((0, 4, 8, 14)), x, y) for x in range(W) for y in range(H) if x in (0, W - 1) or y in (0, H - 1)]; heapq.heapify(heap)
while heap:
    t, x, y = heapq.heappop(heap)
    if (x, y) in when: continue
    when[x, y] = t
    for a, b in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
        if 0 <= a < W and 0 <= b < H and (a, b) not in when: heapq.heappush(heap, (t + cost[b][a], a, b))
# Spores float ahead of it: puffs and single ones.
PUFFS = (['.o.', 'o#o', '.o.'], ['.oo.', 'o##o', 'o##o', '.oo.'], ['o'], ['o'], ['o'], ['oo'])
puffs = []
for _ in range(330):
    x, y = R.randrange(2, W - 6), R.randrange(2, H - 6); puffs.append((when[x, y] - R.uniform(1, 9), x, y, R.choice(PUFFS)))
SHADES = [hx(c)[:3] for c in ('#35501A', '#263B14', '#19280E', '#0F190A', '#080D06', '#030503')]
os.makedirs(G + 'toxic_edge', exist_ok=True)
for second in range(1, STEPS + 1):
    step = 10 * second / STEPS - 1
    now = 2 + 25 * (second / STEPS) ** 1.1; im = Image.new('RGBA', (W, H)); p = im.load()
    for (x, y), t in when.items():
        if t <= now: age = min(5, int((now - t) / (4.2 - step * .27) + max(0, step - 6) / 6 + (cost[y][x] > 1) * 1.3)); p[x, y] = SHADES[age] + ((215, 228, 238, 246, 252, 255)[age],)
    for t, x, y, rows in puffs:
        if t <= now:
            for j, row in enumerate(rows):
                for i, c in enumerate(row):
                    if c != '.' and p[x + i, y + j][3] == 0: p[x + i, y + j] = SHADES[1 if c == 'o' else 3] + (225,)
    im.save(G + f'toxic_edge/{second}.png')
