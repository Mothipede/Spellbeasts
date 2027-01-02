"""The Snow Puff of the White Grove and the Rattle Pod of the Golden Plains. python3 art/bookwild/noisy_plants.py <repo>"""
import json, random, sys
from tex import hx, new
RES = sys.argv[1] + '/extended/src/main/resources/assets/spellbeasts/'
OUT = RES + 'textures/block/'
S = 'spellbeasts:block/'
def wj(path, o):
    with open(RES + path, 'w') as f: f.write(json.dumps(o, indent=2) + '\n')
# ---------- the puff: a ball of skin with freckles, and a pore on top that the dust comes out of ----------
SKIN = [hx(c) for c in ('#A99F9C', '#C6BDB8', '#DDD6D0', '#EFEAE4', '#FBF8F4')]; RED = [hx('#7C1719'), hx('#A8383A')]
R = random.Random(5)
side = new(); p = side.load()
for y in range(16):
    for x in range(16):
        tone = 4 - int(max(0, y - 9) / 3) - (x in (0, 15)) - (R.random() < .22)
        p[x, y] = SKIN[max(0, min(4, tone))]
for x, y in ((4, 7), (7, 8), (10, 7), (12, 9), (5, 10), (9, 10), (3, 9)): p[x, y] = RED[1]
for x, y in ((6, 7), (11, 8)): p[x, y] = RED[0]
side.save(OUT + 'snow_puff_side.png')
top = new(); p = top.load()
for y in range(16):
    for x in range(16):
        d = max(abs(x - 7.5), abs(y - 7.5))
        p[x, y] = hx('#2A1715') if d < 1 else RED[0] if d < 2 and (x + y) % 3 else RED[1] if d < 3.2 and R.random() < .45 else SKIN[4 if R.random() > .25 else 3]
top.save(OUT + 'snow_puff_top.png')
husk = new(); p = husk.load()
for x in range(16):
    for y in range(16 - R.choice((1, 2, 3, 3, 4)), 16): p[x, y] = SKIN[max(0, 3 - (16 - y) // 2 - (R.random() < .3))]
husk.save(OUT + 'snow_puff_husk.png')
floor = new(); p = floor.load()
for y in range(16):
    for x in range(16): p[x, y] = R.choice((hx('#3B2321'), hx('#4C2C29'), hx('#5E3835')))
floor.save(OUT + 'snow_puff_inside.png')
def box(a, b, up=True):
    f = {d: dict(uv=[a[0], 16 - b[1], b[0], 16 - a[1]], texture='#side') for d in ('north', 'south', 'east', 'west')}
    f['up'] = dict(uv=[a[0], a[2], b[0], b[2]], texture='#top')
    return {'from': a, 'to': b, 'faces': f}
wj('models/block/snow_puff.json', dict(parent='minecraft:block/block', textures=dict(particle=S + 'snow_puff_side', side=S + 'snow_puff_side', top=S + 'snow_puff_top'),
    elements=[box([3, 1, 3], [13, 8, 13]), box([4, 0, 4], [12, 9, 12]), box([2, 2, 4], [14, 7, 12]), box([4, 2, 2], [12, 7, 14]), box([5, 9, 5], [11, 10, 11])]))
walls = []
for d, a, b in (('z', [3, 0, 3], [13, 4, 3]), ('z', [3, 0, 13], [13, 4, 13]), ('x', [3, 0, 3], [3, 4, 13]), ('x', [13, 0, 3], [13, 4, 13])):
    face = dict(uv=[3, 12, 13, 16], texture='#husk')
    walls.append({'from': a, 'to': b, 'faces': {s: face for s in (('north', 'south') if d == 'z' else ('east', 'west'))}})
walls.append({'from': [3, 0, 3], 'to': [13, 0.2, 13], 'faces': {'up': dict(uv=[3, 3, 13, 13], texture='#inside')}})
wj('models/block/snow_puff_burst.json', dict(parent='minecraft:block/block', ambientocclusion=False, textures=dict(particle=S + 'snow_puff_side', husk=S + 'snow_puff_husk', inside=S + 'snow_puff_inside'), elements=walls))
wj('blockstates/snow_puff.json', dict(variants={'burst=false': dict(model=S + 'snow_puff'), 'burst=true': dict(model=S + 'snow_puff_burst')}))
# ---------- the rattle pod: dry stalks with round pods, which shake ----------
PEN = dict(s=hx('#6B4A22'), t=hx('#8E6830'), a=hx('#F0D08A'), b=hx('#D9A648'), c=hx('#B4532B'), d=hx('#7C1D15'))
PODS = ['.........bb.....', '........abbc....', '...bb...abdc....', '..abbc..bbbc....', '..abdc...cc.....', '..bbbc....s..bb.', '...cc.....s.abbc', '....s.bb.t..abdc', '....sabbct..bbbc', '....tabdcs...cc.',
    '....tbbbcs..s...', '.....tccs..t....', '.t...t.ts.ts..t.', '..tt.ttts.t.tt..', '....tststtst....', '......tsst......']
def pods(lean):
    im = new(); p = im.load()
    for y, row in enumerate(PODS):
        for x, c in enumerate(row):
            # The foot stands still, and the heads swing.
            nx = x + (lean if y < 7 else lean * (x + y) % 2 if y < 11 else 0)
            if c != '.' and 0 <= nx < 16: p[nx, y] = PEN[c]
    return im
pods(0).save(OUT + 'rattle_pod.png')
shake = new(16, 64)
for i, lean in enumerate((1, 0, -1, 0)): shake.paste(pods(lean), (0, 16 * i))
shake.save(OUT + 'rattle_pod_shaking.png'); open(OUT + 'rattle_pod_shaking.png.mcmeta', 'w').write('{"animation":{"frametime":1}}\n')
for n in ('', '_shaking'): wj(f'models/block/rattle_pod{n}.json', dict(parent='minecraft:block/cross', textures=dict(cross=S + 'rattle_pod' + n)))
wj('blockstates/rattle_pod.json', dict(variants={'shaking=false': dict(model=S + 'rattle_pod'), 'shaking=true': dict(model=S + 'rattle_pod_shaking')}))
wj('models/item/rattle_pod.json', dict(parent='minecraft:item/generated', textures=dict(layer0=S + 'rattle_pod')))
wj('items/rattle_pod.json', dict(model=dict(type='minecraft:model', model='spellbeasts:item/rattle_pod'))); wj('items/snow_puff.json', dict(model=dict(type='minecraft:model', model=S + 'snow_puff')))
