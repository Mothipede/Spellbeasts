"""Drafts of the Bookwild's land, until moth has picked one. python3 art/bookwild/looks.py <1|2|3> <repo> writes the textures, models and worldgen of one look."""
import json, os, random, sys
from PIL import Image

look, repo = int(sys.argv[1]), sys.argv[2]
RES = repo + '/extended/src/main/resources/'
A, D = RES + 'assets/spellbeasts/', RES + 'data/spellbeasts/'
def hx(s): return tuple(int(s[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
def ramp(s): return [hx(c) for c in s.split()]

CRIMSON = ramp('#3F0B12 #651419 #8C2022 #B03029 #CF4A38')
GILT = ramp('#5A3710 #87571A #B17C28 #D0A040 #E8C468')
WHITE = ramp('#8F8270 #B5A890 #D0C5AE #E4DAC6 #F3ECDC')
LOOKS = {
 1: dict(turf='#7B5839 #8E6845 #9F7850 #AF885D #C09A6E', worn='#4A2A1E #613626 #78432C #8E5234 #A8683F', soil='#3F2A1C #553A27 #6A4A32 #7F5B3F #94704F',
    grass='#6A4A28 #8C6634 #AD8443 #C9A259 #DEBE7A', fern='#3F0B12 #651419 #8C2022 #B03029 #CF4A38', ribbon='#7A5524 #A67C34 #CFA950 #E8CB7C #F3DE93',
    page='#B49B72 #C6AE84 #D3BD95 #DCC8A3 #E3D1AF', trunk=dict(rubric='ink', gilt='ink', page='ink'), mix=[('rubric', .68), ('gilt', .2)], rest='page', cliff='rubric', fen='page',
    dim=dict(sky='#a08474', fog='#d6a878', light='#ffe2bd', sun='#99ff8a45'), forest=('#a5806c', '#d9a06c'), shelf=('#8f7468', '#cf9d6c'), fenw=('#6b5450', '#94776a'), blank=('#c4a888', '#dcc39c')),
 2: dict(turf='#201B1B #2A2423 #352D2C #403735 #4C423F', worn='#171213 #231A1A #2F2220 #6B2416 #D9541E', soil='#171313 #211B1A #2C2423 #372E2B #463A36',
    grass='#3B1216 #5E191C #862423 #A9332B #CC4E3A', fern='#2A2224 #453A3A #655655 #87746F #AD998F', ribbon='#3F0B12 #651419 #8C2022 #B03029 #CF4A38',
    page='#6B605B #7C706A #8B7F78 #978A82 #A2958C', trunk=dict(rubric='paper', gilt='paper', page='paper'), mix=[('page', .62), ('rubric', .33)], rest='gilt', cliff='page', fen='page',
    dim=dict(sky='#4a2524', fog='#8a4034', light='#ffd3bd', sun='#b3ff5a30'), forest=('#4a2524', '#8a4235'), shelf=('#432423', '#7c3d32'), fenw=('#33201f', '#5a3530'), blank=('#6b4a44', '#9a6d60')),
 3: dict(turf='#3B4A25 #4A5A2D #5A6B35 #6B7B3E #7D8C49', worn='#54502A #6C6231 #857439 #9D8742 #B59D52', soil='#33271A #483724 #5D4830 #725A3D #886E4C',
    grass='#35451F #4C5F2A #667A35 #819445 #A0AF5C', fern='#2B3D22 #3C5430 #527043 #6C8A55 #8CA76E', ribbon='#3F0B12 #651419 #8C2022 #B03029 #CF4A38',
    page='#C2B48E #CFC29C #D9CDA9 #E0D5B4 #E6DDC0', trunk=dict(rubric='paper', gilt='paper', page='paper'), mix=[('gilt', .45), ('rubric', .45)], rest='page', cliff='gilt', fen='rubric',
    dim=dict(sky='#c4b190', fog='#dccb9c', light='#fff0d2', sun='#80ffb765'), forest=('#c0b592', '#dccb9c'), shelf=('#a8a088', '#d9c08f'), fenw=('#77775f', '#a39e80'), blank=('#d0c8a8', '#e2d6b2'))}
L = LOOKS[look]
C = {k: ramp(v) for k, v in L.items() if isinstance(v, str) and v.startswith('#')}

# ---------- textures ----------
def new(w=16, h=16): return Image.new('RGBA', (w, h))
def save(im, name):
    im.save(A + 'textures/block/' + name + '.png')
def ground(r, seed, streak=3, weights=(2, 5, 7, 4, 1)):
    """Vanilla's kind of ground: short dashes in near tones, tiling."""
    R = random.Random(seed); im = new(); p = im.load()
    for y in range(16):
        for x in range(16): p[x, y] = r[2]
    for _ in range(170):
        t = R.choices(range(5), weights)[0]; x, y, n = R.randrange(16), R.randrange(16), R.randint(1, streak)
        for i in range(n): p[(x + i) % 16, y] = r[t]
    return im
turf = ground(C['turf'], 5, 2)
save(turf, 'paper_turf_top')
if look == 2:   # char with a few embers left in the cracks
    worn = ground(C['worn'], 9, 3, (5, 6, 5, 0, 0)); p = worn.load(); R = random.Random(4)
    for _ in range(5):
        x, y = R.randrange(16), R.randrange(16)
        for i in range(R.randint(2, 4)):
            p[x % 16, y % 16] = C['worn'][4 if i == 1 else 3]; x += R.choice((0, 1)); y += R.choice((0, 1))
else: worn = ground(C['worn'], 9, 3, (3, 5, 6, 4, 2))
save(worn, 'worn_turf_top')
soil = ground(C['soil'], 21, 3); p = soil.load(); R = random.Random(8)
for _ in range(7):  # shreds of paper in the earth
    x, y = R.randrange(15), R.randrange(6, 16); p[x, y] = C['soil'][4]; p[x + 1, y] = C['soil'][3]
save(soil, 'paper_soil')
save(ground(C['soil'], 40, 7, (4, 7, 5, 2, 0)), 'pressed_paper')   # only for the drafts: the steps of the hills
for top, name in ((turf, 'paper_turf_side'), (worn, 'worn_turf_side')):
    side = soil.copy(); p, q = side.load(), top.load(); r = C['turf' if top is turf else 'worn']
    for x, h in enumerate([4, 3, 3, 5, 4, 2, 3, 4, 5, 3, 3, 4, 2, 4, 5, 3]):
        for y in range(h): p[x, y] = q[x, y]
        p[x, h - 1] = r[1]; p[x, h] = C['soil'][0]
    save(side, name)
def leaves(r, seed):
    """Leaves shaped like folded scraps, each turned its own way: light on top, dark below, with gaps between them."""
    R = random.Random(seed); im = new(); p = im.load(); taken = {}
    shapes_ = [((1, 0, 0), (2, 0, 0), (0, 1, 0), (1, 1, 0), (2, 1, -1), (0, 2, -1), (1, 2, -2)), ((0, 0, 0), (1, 0, 0), (0, 1, 0), (1, 1, -1), (2, 1, -1), (1, 2, -2), (2, 2, -2)),
               ((1, 0, 1), (0, 1, 0), (1, 1, 0), (2, 1, -1), (1, 2, -2)), ((0, 0, 0), (1, 0, 0), (0, 1, -1), (1, 1, -1))]
    spots = []
    for _ in range(4000):
        x, y = R.randrange(16), R.randrange(16)
        if all(max(min(abs(x - a), 16 - abs(x - a)), min(abs(y - b), 16 - abs(y - b))) > 2 for a, b in spots): spots.append((x, y))
    for x, y in spots + [(R.randrange(16), R.randrange(16)) for _ in range(5)]:
        t = R.choice((2, 3, 3, 3, 4))
        for dx, dy, c in R.choice(shapes_): p[(x + dx) % 16, (y + dy) % 16] = r[max(0, min(4, t + c))]
    for y in range(16):      # half of the gaps are shade, the rest is open
        for x in range(16):
            if p[x, y][3] == 0 and R.random() < .4: p[x, y] = r[0]
    return im
for n, r, s in (('page', WHITE, 3), ('rubric', CRIMSON, 4), ('gilt', GILT, 5)): save(leaves(r, s), n + '_leaves')
INK = ramp('#120E0D #1D1715 #292120 #372D29 #473A34')
def log(r, seed, pale):
    R = random.Random(seed); im = new(); p = im.load()
    if pale:   # white bark with worn lines of writing, like a birch
        for y in range(16):
            for x in range(16): p[x, y] = r[3]
        for _ in range(46):
            x, y, t = R.randrange(16), R.randrange(16), R.choice((2, 2, 4, 4))
            for i in range(R.randint(2, 5)): p[(x + i) % 16, y] = r[t]
        for x, y, s in ((2, 2, '### ##'), (9, 3, '## #'), (6, 7, '#### ##'), (0, 11, '## ###'), (10, 12, '### ##')):
            for i, c in enumerate(s):
                if c == '#': p[(x + i) % 16, y] = INK[4] if i % 3 else INK[2]
        for y in range(16): p[0, y] = r[2]; p[15, y] = r[1] if y % 5 else r[2]
    else:
        for x in range(16):
            t = R.choice((1, 2, 2, 3)); 
            for y in range(16):
                if R.random() < .22: t = R.choice((0, 1, 2, 2, 3, 4))
                p[x, y] = r[t]
    return im
save(log(WHITE, 2, True), 'paper_log_side'); save(log(INK, 6, False), 'ink_log_side')
def rings(edge, r):
    im = new(); p = im.load()
    for y in range(16):
        for x in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5)); p[x, y] = edge if d > 7 else r[3 if int(d) % 2 else 2] if d > 1 else INK[2]
    return im
save(rings(WHITE[2], WHITE), 'paper_log_top'); save(rings(INK[1], ramp('#4A2620 #5C3027 #743F32 #8B5141 #A06452')), 'ink_log_top')
# The Blank Page keeps its idea, one empty sheet, but no longer glares.
save(ground(C['page'], 31, 5, (0, 2, 9, 6, 1)), 'page_block_top')
side = ground(C['page'], 32, 6, (0, 2, 9, 5, 1)); p = side.load()
for y in (3, 7, 11, 15):
    for x in range(16): p[x, y] = C['page'][0]
save(side, 'page_block_side')

def blades(r, seed, n, low, high, tip=None, h=16):
    """Grass: curved blades from the ground, dark at the foot."""
    R = random.Random(seed); im = new(16, h); p = im.load()
    for i in range(n):
        x = 1.5 + 13 * i / (n - 1) + R.uniform(-.6, .6); lean = (x - 7.5) * .05 + R.uniform(-.1, .1); tall = R.randint(low, high)
        for k in range(tall):
            cx = int(round(x + lean * k * k / 7)); 
            if 0 <= cx < 16: p[cx, h - 1 - k] = (tip if tip and k >= tall - 2 else r[min(4, 1 + k * 4 // tall)] if i % 2 else r[min(3, k * 4 // tall)])
    return im
save(blades(C['grass'], 3, 11, 5, 11), 'page_grass')
tall = blades(C['grass'], 7, 11, 13, 28, WHITE[3], 32)
save(tall.crop((0, 0, 16, 16)), 'tall_page_grass_top'); save(tall.crop((0, 16, 16, 32)), 'tall_page_grass_bottom')
def stamp(name, rows, **pens):
    im = new(); p = im.load(); y0 = 16 - len(rows)
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != '.': p[x, y0 + y] = pens[c]
    save(im, name)
f = C['fern']; F = dict(a=f[0], b=f[1], c=f[2], d=f[3], e=f[4])
stamp('rubric_fern', [
 '.......e........', '......ede.......', '......dcd.......', '...e..ecd..e....', '..ede.dcc.eded..', '.edccd.c.dccde..', '.dcbbcdcdcbbcd..', 'ed...bccccb...de', 'd..ee.bcb.ee...d',
 '..edccdccdccde..', '.edcbbcccbbbcde.', '.dc....bb....cd.', '.d....abba....d.', '.......bb.......', '.......ab.......'], **F)
S = dict(s=C['grass'][1], t=C['grass'][2], u=C['grass'][3])
stamp('page_lily', ['....ff....ff....', '...feef..feef...', '...ffeeffeeff...', '....fgeeeegf....', '..fffeeggeefff..', '..feegegggeeef..', '...ffeeggeeff...', '....feg.sgef....', '....ff..s.ff....', '........s.......', '..uu....s.......', '...tt..st..uu...', '....ts.s..tt....', '.....sss.ts.....', '.......sss......'], f=WHITE[4], e=WHITE[3], g=GILT[3], **S)
stamp('gilt_bell', ['.....sss........', '....s...ss......', '...hg.....s.....', '..hggk...hgg....', '..ggkk..hggkk...', '.hgggkk.gggkk...', '.g.gk.k.g.gk.k..', '...w.....w.s....', '......s....s....', '.......s..s.....', '..uu...s.s......', '...tt..ss..uu...', '....ts.s..tt....', '.....sss.ts.....', '.......sss......'], h=GILT[4], g=GILT[3], k=GILT[1], w=WHITE[4], **S)
stamp('wax_bloom', ['......cdd.......', '....dcbdec......', '...deccdbcd.....', '...cdbeedcc.....', '...dcbdccbd.....', '....ccbbcc......', '......bab.......', '..uu...s........', '...tts.s.uu.....', '.....sstts......', '.......ts.......', '.......s........', '.......s........'], **{k: v for k, v in zip('abcde', CRIMSON)}, **S)
r = C['ribbon']; im = new(); p = im.load()
for x0, n in ((3, 15), (9, 11)):   # two bookmark ribbons with swallowtail ends
    for y in range(n):
        w = 1 if (y // 4) % 2 else 0
        for i in range(4): 
            if y >= n - 2 and i in (1, 2) or (y == n - 3 and i == 1 and False): continue
            p[x0 + w + i, y] = r[(1, 3, 3, 2)[i] + (1 if y % 8 == 4 and i in (1, 2) else 0)]
save(im, 'bookmark_ribbon')
def litter(r, seed, page):
    R = random.Random(seed); im = new(); p = im.load()
    for q in range(4):
        for _ in range(3 if page else 6):
            w, h = (R.randint(3, 4), R.randint(2, 3)) if page else (2, R.randint(1, 2)); x, y = q % 2 * 8 + R.randint(0, 8 - w), q // 2 * 8 + R.randint(0, 8 - h)
            t = R.choice((2, 3, 3, 4))
            for i in range(w * h): p[x + i % w, y + i // w] = r[t - (1 if i // w == h - 1 and h > 1 else 0)]
            if page: p[x + 1, y] = r[1]
    return im
save(litter(WHITE, 3, True), 'loose_pages'); save(litter(CRIMSON, 6, False), 'rubric_litter'); save(litter(GILT, 9, False), 'gilt_litter')

# ---------- models ----------
def wj(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True); json.dump(obj, open(path, 'w'), indent=2); open(path, 'a').write('\n')
B = 'spellbeasts:block/'
def model(n, parent, **t): wj(A + f'models/block/{n}.json', dict(parent='minecraft:block/' + parent, textures={k: B + v for k, v in t.items()}))
def state(n, **v): wj(A + f'blockstates/{n}.json', dict(variants=v))
for n in ('rubric_leaves', 'gilt_leaves'): model(n, 'leaves', all=n); state(n, **{'': dict(model=B + n)})
model('ink_log', 'cube_column', side='ink_log_side', end='ink_log_top')
state('ink_log', **{'axis=y': dict(model=B + 'ink_log'), 'axis=x': dict(model=B + 'ink_log', x=90, y=90), 'axis=z': dict(model=B + 'ink_log', x=90)})
model('worn_turf', 'cube_bottom_top', top='worn_turf_top', side='worn_turf_side', bottom='paper_soil')
state('worn_turf', **{'': [dict(model=B + 'worn_turf', y=y) if y else dict(model=B + 'worn_turf') for y in (0, 90, 180, 270)]})
for n in ('rubric_fern', 'page_lily', 'gilt_bell', 'bookmark_ribbon'): model(n, 'cross', cross=n); state(n, **{'': dict(model=B + n)})
for h, v in (('lower', 'bottom'), ('upper', 'top')): model('tall_page_grass_' + v, 'cross', cross='tall_page_grass_' + v)
state('tall_page_grass', **{'half=lower': dict(model=B + 'tall_page_grass_bottom'), 'half=upper': dict(model=B + 'tall_page_grass_top')})
for n in ('loose_pages', 'rubric_litter', 'gilt_litter'):
    parts = []
    for s in range(1, 5): model(f'{n}_{s}', f'template_leaf_litter_{s}', texture=n)
    for f_, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        for s in range(1, 5):
            a = dict(model=B + f'{n}_{s}'); 
            if y: a['y'] = y
            parts.append(dict(apply=a, when=dict(facing=f_, segment_amount=str(s))))
    wj(A + f'blockstates/{n}.json', dict(multipart=parts))

# ---------- worldgen ----------
S_ = 'spellbeasts:'
def st(n, **p): return dict(id=S_ + n, properties=p) if p else dict(id=S_ + n)
def lit(n, lo, hi): return dict(type='minecraft:weighted', entries=[dict(data=st(n, facing=f, segment_amount=str(s)), weight=1) for f in ('north', 'east', 'south', 'west') for s in range(lo, hi + 1)])
G = D + 'worldgen/'
shapes = {k: json.load(open(G + f'feature/paper_tree{k}.json')) for k in ('', '_tall', '_flat', '_bare', '_small')}
LITTER = dict(page='loose_pages', rubric='rubric_litter', gilt='gilt_litter')
def tree(leaf, k):
    t = json.loads(json.dumps(shapes[k])); t['trunk_provider']['id'] = S_ + L['trunk'][leaf] + '_log'; t['foliage_provider']['id'] = S_ + leaf + '_leaves'
    t['decorators'] = [dict(type='minecraft:place_on_ground', block_state_provider=lit(LITTER[leaf], 1, 3), height=2, radius=4, tries=34 if leaf != 'page' else 12)]
    if k in ('', '_flat', '_small'): t['decorators'].append(dict(type='minecraft:attached_to_leaves', block_provider=st('bookmark_ribbon'), directions=['down'], exclusion_radius_xz=1, exclusion_radius_y=0, probability=.05, required_empty_blocks=2))
    return t
plain = lambda f: dict(feature=S_ + f, placement=[])
for leaf in ('page', 'rubric', 'gilt'):
    for k in shapes: wj(G + f'feature/{leaf}_leaf_tree{k}.json', tree(leaf, k))
    b = tree(leaf, '_small'); b['decorators'] = []; b['minimum_size'] = dict(type='minecraft:two_layers_feature_size', limit=0, upper_size=0)
    b['trunk_placer'] = dict(type='minecraft:straight_trunk_placer', base_height=1, height_rand_a=0, height_rand_b=0); b['foliage_placer'] = dict(type='minecraft:bush_foliage_placer', height=2, offset=1, radius=2)
    wj(G + f'feature/{leaf}_bush.json', b)
    wj(G + f'feature/{leaf}_leaf_trees.json', dict(type='minecraft:random_selector', default=plain(f'{leaf}_leaf_tree_small'), features=[
        dict(chance=.4, feature=plain(f'{leaf}_leaf_tree')), dict(chance=.3, feature=plain(f'{leaf}_leaf_tree_tall')), dict(chance=.45, feature=plain(f'{leaf}_leaf_tree_flat'))]))
# Chances of a selector are asked one after the other, so later ones are scaled up.
mixed, left = [], 1.0
for leaf, share in L['mix']: mixed.append(dict(chance=round(share / left, 3), feature=plain(leaf + '_leaf_trees'))); left -= share
wj(G + 'feature/bookwild_trees.json', dict(type='minecraft:random_selector', default=plain(L['rest'] + '_leaf_trees'), features=mixed))
def patch(name, entries, count, tries, spread, rare=0):
    wj(G + f'feature/{name}.json', dict(type='minecraft:simple_block', to_place=dict(type='minecraft:weighted', entries=[dict(data=e, weight=w) for e, w in entries])))
    wj(G + f'placed_feature/{name}.json', dict(feature=S_ + name, placement=[dict(type='minecraft:rarity_filter', chance=rare) if rare else dict(type='minecraft:count', count=count),
        dict(type='minecraft:in_square'), dict(type='minecraft:heightmap', heightmap='MOTION_BLOCKING_NO_LEAVES'), dict(type='minecraft:biome'), dict(type='minecraft:count', count=tries),
        dict(type='minecraft:offset', **{a: dict(type='minecraft:trapezoid', min=-s, max=s, plateau=0) for a, s in (('x', spread), ('y', 2), ('z', spread))}),
        dict(type='minecraft:block_predicate_filter', predicate=dict(type='minecraft:all_of', predicates=[dict(type='minecraft:matching_block_tag', tag='minecraft:air'), dict(type='minecraft:would_survive', state=S_ + 'page_grass')]))]))
patch('bookwild_grass', [(st('page_grass'), 14), (st('rubric_fern'), 3), (st('tall_page_grass', half='lower'), 3)], 5, 26, 7)
patch('bookwild_flowers', [(st('wax_bloom'), 3), (st('page_lily'), 3), (st('gilt_bell'), 2)], 0, 16, 5, 2)
patch('bookwild_lilies', [(st('page_lily'), 1)], 0, 22, 4, 4)
patch('scattered_pages', [(st('loose_pages', facing=f, segment_amount=str(s)), 1) for f in ('north', 'east', 'south', 'west') for s in (1, 2, 3)], 1, 9, 4)
surv = json.load(open(G + 'placed_feature/forest_trees.json'))
def placed(name, feat, count): 
    q = json.loads(json.dumps(surv)); q['feature'] = S_ + feat
    if count: q['placement'][0] = dict(type='minecraft:count', count=count)
    wj(G + f'placed_feature/{name}.json', q)
placed('forest_trees', 'bookwild_trees', 0); placed('cliff_trees', L['cliff'] + '_leaf_tree_small', 1); placed('fen_trees', L['fen'] + '_leaf_tree_bare', 1)
main = L['mix'][0][0]; placed('forest_bushes', main + '_bush', 1); q = json.load(open(G + 'placed_feature/forest_bushes.json')); q['placement'][0] = dict(type='minecraft:rarity_filter', chance=2); wj(G + 'placed_feature/forest_bushes.json', q)
def biome(n, colours, veg):
    p = G + f'biome/{n}.json'; b = json.load(open(p)); a = b['attributes']
    a['minecraft:visual/sky_color'], a['minecraft:visual/fog_color'] = colours; a.pop('minecraft:visual/sky_light_color', None)
    if veg:
        while len(b['features']) < 10: b['features'].append([])
        b['features'][9] = [S_ + v for v in veg]
    wj(p, b)
biome('paper_forest', L['forest'], ['forest_trees', 'forest_bushes', 'bookwild_flowers', 'bookwild_lilies', 'bookwild_grass', 'scattered_pages', 'inkcaps'])
biome('shelf_cliffs', L['shelf'], ['cliff_trees', 'bookwild_flowers', 'bookwild_grass', 'scattered_pages', 'inkcaps'])
biome('ink_fen', L['fenw'], ['fen_trees', 'quill_reeds', 'bookwild_grass', 'scattered_pages', 'inkcaps_dense'])
biome('blank_page', L['blank'], None)
p = D + 'dimension_type/bookwild.json'; d = json.load(open(p)); a = d['attributes']; v = 'minecraft:visual/'
a[v + 'sky_color'], a[v + 'fog_color'], a[v + 'sky_light_color'], a[v + 'sunrise_sunset_color'] = L['dim']['sky'], L['dim']['fog'], L['dim']['light'], L['dim']['sun']
wj(p, d)
def block(b): return dict(type='minecraft:block', result_state=S_ + b)
wj(G + 'material_rule/bookwild_top.json', dict(type='minecraft:sequence', sequence=[
  dict(type='minecraft:condition', if_true=dict(type='minecraft:biome', biome_is=S_ + 'ink_fen'), then_run=dict(type='minecraft:condition',
    if_true=dict(type='minecraft:not', invert=dict(type='minecraft:y_above', anchor=dict(absolute=44), surface_depth_multiplier=0, add_stone_depth=False)), then_run=block('worn_turf'))),
  dict(type='minecraft:condition', if_true=dict(type='minecraft:noise_threshold', noise=S_ + 'bookwild/patches', min_threshold=.28, max_threshold=2.0), then_run=block('worn_turf')), block('paper_turf')]))
# ---------- tags ----------
def tag(path, *names):
    p = RES + 'data/minecraft/tags/block/' + path + '.json'; t = json.load(open(p))
    for n in names:
        if S_ + n not in t['values']: t['values'].append(S_ + n)
    wj(p, t)
tag('supports_vegetation', 'worn_turf'); tag('blocks_motion_no_leaves', 'worn_turf', 'ink_log')
tag('washed_away_by_fluids', 'tall_page_grass', 'rubric_fern', 'page_lily', 'gilt_bell', 'loose_pages', 'rubric_litter', 'gilt_litter')
tag('logs_that_burn', 'ink_log'); tag('leaves', 'rubric_leaves', 'gilt_leaves')
