"""How the biomes were first made, from the resources at commit 15ad9bb3. Do not run it on newer files: caves, plains and items were changed by hand since. Its painters are still good for new textures."""
import json, os, random, sys
from pal import *
repo = sys.argv[1]; RES = repo + '/extended/src/main/resources/'; A, D = RES + 'assets/spellbeasts/', RES + 'data/spellbeasts/'; G = D + 'worldgen/'; S_ = 'spellbeasts:'
def save(im, n): im.save(A + f'textures/block/{n}.png')
def load(p): return json.load(open(p))
def wj(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True); json.dump(obj, open(path, 'w'), indent=2); open(path, 'a').write('\n')
# ---------- textures ----------
gold, mossy, earth = turf(GOLD, 3), moss(MOSS, 5), soil(SOIL, 4)
save(gold, 'paper_turf_top'); save(side(gold, earth, GOLD, 2, SOIL[0]), 'paper_turf_side'); save(earth, 'paper_soil')
save(mossy, 'crimson_moss_top'); save(side(mossy, earth, MOSS, 7, SOIL[0]), 'crimson_moss_side'); save(rock(ROCK, 8), 'pressed_paper')
save(leaves(CRIMSON, 6), 'crimson_leaves'); save(leaves(GILT, 12), 'golden_leaves'); save(leaves(WHITE, 9, .22), 'page_leaves')
save(bark(BLACK, 2), 'black_log_side'); save(oak([hx('#A0927F'), hx('#B8AB97'), *ramp('#CFC4B1 #DED4C3 #EAE2D3')], 5), 'paper_log_side')
def rings(edge, r, core):
    im = new(); p = im.load()
    for y in range(16):
        for x in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5)); p[x, y] = edge if d > 7 else core if d < 1 else r[1 if int(d) % 2 else 2]
    return im
WOOD = ramp('#6B3A2E #7F4838 #925743'); save(rings(BLACK[1], WOOD, WOOD[0]), 'black_log_top'); save(rings(WHITE[1], WHITE[1:], WHITE[0]), 'paper_log_top')
def blades(r, seed, n, low, high, h=16):
    """Grass in tufts: each blade is one pixel wide, dark at the foot and light at the tip."""
    R = random.Random(seed); im = new(16, h); p = im.load()
    order = list(range(n)); R.shuffle(order)
    for i in order:
        x = 1 + 14 * i / (n - 1); lean = (x - 7.5) * .07; tall = R.randint(low, high) - int(abs(x - 7.5) * .35)
        for k in range(tall):
            cx = int(round(x + lean * (k / tall) ** 2 * 6))
            if 0 <= cx < 16: p[cx, h - 1 - k] = r[min(4, int(k * 5 / tall))] if i % 3 else r[min(3, int(k * 4 / tall))]
    return im
GG = ramp('#765428 #916C35 #AE8646 #C8A25E #DFC081'); RG = ramp('#4A1015 #6A191C #8C2625 #AC3830 #C9533F')
save(blades(GG, 4, 10, 7, 12), 'page_grass'); save(blades(RG, 11, 9, 6, 11), 'crimson_grass')
t = blades(GG, 7, 9, 19, 29, 32); save(t.crop((0, 0, 16, 16)), 'tall_golden_grass_top'); save(t.crop((0, 16, 16, 32)), 'tall_golden_grass_bottom')
def stamp(name, rows, **pens):
    im = new(); p = im.load(); y0 = 16 - len(rows)
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != '.': p[x, y0 + y] = pens[c]
    save(im, name)
F = dict(zip('abcde', RG))
stamp('crimson_fern', ['.......e........', '......ede.......', '......dcd.......', '...e..ecd..e....', '..ede.dcc.eded..', '.edccd.c.dccde..', '.dcbbcdcdcbbcd..', 'ed...bccccb...de', 'd..ee.bcb.ee...d',
 '..edccdccdccde..', '.edcbbcccbbbcde.', '.dc....bb....cd.', '.d....abba....d.', '.......bb.......', '.......ab.......'], **F)
S = dict(s=GG[0], t=GG[1], u=GG[2])
stamp('white_lily', ['....ff....ff....', '...feef..feef...', '...ffeeffeeff...', '....fgeeeegf....', '..fffeeggeefff..', '..feegegggeeef..', '...ffeeggeeff...', '....feg.sgef....', '....ff..s.ff....', '........s.......', '..uu....s.......', '...tt..st..uu...', '....ts.s..tt....', '.....sss.ts.....', '.......sss......'], f=WHITE[4], e=WHITE[3], g=GILT[3], **S)
stamp('golden_bell', ['.....sss........', '....s...ss......', '...hg.....s.....', '..hggk...hgg....', '..ggkk..hggkk...', '.hgggkk.gggkk...', '.g.gk.k.g.gk.k..', '...w.....w.s....', '......s....s....', '.......s..s.....', '..uu...s.s......', '...tt..ss..uu...', '....ts.s..tt....', '.....sss.ts.....', '.......sss......'], h=GILT[4], g=GILT[3], k=GILT[1], w=WHITE[4], **S)
stamp('wax_bloom', ['......cdd.......', '....dcbdec......', '...deccdbcd.....', '...cdbeedcc.....', '...dcbdccbd.....', '....ccbbcc......', '......bab.......', '..uu...s........', '...tts.s.uu.....', '.....sstts......', '.......ts.......', '.......s........', '.......s........'], **dict(zip('abcde', CRIMSON)), **S)
CAP = dict(k=CRIMSON[0], s=CRIMSON[1], l=CRIMSON[2], v=hx('#FF8A4A'), w=hx('#FFD08A'), p=WHITE[1], q=WHITE[2])
stamp('inkcap', ['......lls.......', '.....lsvsk......', '....lwsssvk.....', '....lsssssk.....', '...lsvsswssk....', '...sskpqksvk....', '...v.kpqk.k.ll..', '...v..pq..vlsvk.', '......pq...sskk.', '......pq...vpq..', '......pq....pq..', '.....ppqq...pq..'], **CAP)
# Reeds: thin golden stalks with dark heads.
reed = new(16, 32); p = reed.load(); H = BLACK
for x, foot, top, lean in ((4, 31, 9, -1), (8, 31, 3, 0), (11, 31, 12, 1), (6, 31, 17, -1)):
    for y in range(top, foot + 1):
        cx = x + (lean if y < top + 9 else 0); p[cx, y] = GG[4 if y < top + 4 else 3 if y < 22 else 1 + (y % 5 > 1)]
        if top + 1 <= y <= top + 6: p[cx, y] = hx('#6B3A26'); p[cx + 1, y] = hx('#4A261A')
for x0, d in ((7, -1), (9, 1), (5, -1), (11, 1)):
    for k in range(9 + x0 % 3): p[max(0, min(15, x0 + d * (k * k // 22))), 31 - k] = GG[min(3, k // 3)]
save(reed.crop((0, 0, 16, 16)), 'quill_reed_top'); save(reed.crop((0, 16, 16, 32)), 'quill_reed_bottom')
R = random.Random(6); im = new(); p = im.load()
for q in range(4):
    for _ in range(4):
        x, y = q % 2 * 8 + R.randint(0, 5), q // 2 * 8 + R.randint(0, 5); t = R.choice((2, 3, 3, 4)); p[x, y] = p[x + 1, y] = CRIMSON[t]; p[x + R.choice((0, 1)), y + 1] = CRIMSON[t - 1]
save(im, 'crimson_litter')
# Black water, warm instead of violet.
for n in ('ink_still', 'ink_flow'):
    im = Image.open(A + f'textures/block/{n}.png').convert('RGBA'); p = im.load(); M = {'#25213A': '#1F1815', '#1B1826': '#1B1512', '#16141D': '#181210', '#121018': '#15100E'}; M = {hx(k): hx(v) for k, v in M.items()}
    for y in range(im.height):
        for x in range(im.width): p[x, y] = M.get(p[x, y], p[x, y])
    save(im, n)
# ---------- models ----------
B = S_ + 'block/'
def model(n, parent, **t): wj(A + f'models/block/{n}.json', dict(parent='minecraft:block/' + parent, textures={k: B + v for k, v in t.items()}))
def state(n, **v): wj(A + f'blockstates/{n}.json', dict(variants=v))
for n in ('crimson_leaves', 'golden_leaves'): model(n, 'leaves', all=n); state(n, **{'': dict(model=B + n)})
model('black_log', 'cube_column', side='black_log_side', end='black_log_top')
state('black_log', **{'axis=y': dict(model=B + 'black_log'), 'axis=x': dict(model=B + 'black_log', x=90, y=90), 'axis=z': dict(model=B + 'black_log', x=90)})
model('crimson_moss', 'cube_bottom_top', top='crimson_moss_top', side='crimson_moss_side', bottom='paper_soil')
turns = lambda n: {'': [dict(model=B + n, y=y) if y else dict(model=B + n) for y in (0, 90, 180, 270)]}
state('crimson_moss', **turns('crimson_moss'))
for n in ('crimson_grass', 'crimson_fern', 'white_lily', 'golden_bell'): model(n, 'cross', cross=n); state(n, **{'': dict(model=B + n)})
for v in ('bottom', 'top'): model('tall_golden_grass_' + v, 'cross', cross='tall_golden_grass_' + v)
state('tall_golden_grass', **{'half=lower': dict(model=B + 'tall_golden_grass_bottom'), 'half=upper': dict(model=B + 'tall_golden_grass_top')})
parts = []
for s in range(1, 5): model(f'crimson_litter_{s}', f'template_leaf_litter_{s}', texture='crimson_litter')
for f_, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
    for s in range(1, 5): parts.append(dict(apply=dict(model=B + f'crimson_litter_{s}', **({'y': y} if y else {})), when=dict(facing=f_, segment_amount=str(s))))
wj(A + 'blockstates/crimson_litter.json', dict(multipart=parts))
# ---------- the shape of the land ----------
DF = G + 'density_function/bookwild/'; DN = S_ + 'bookwild/'; T = 'minecraft:'
def op(t, l, r): return dict(type=T + t, left=l, right=r)
def noise(n, xz=1.0): return dict(type=T + 'noise', noise=DN + n, xz_scale=xz, y_scale=0.0)
def clamp(i, lo=0.0, hi=1.0): return dict(type=T + 'clamp', min=lo, max=hi, input=i)
def ramp_(i, start, over): return clamp(op('mul', op('add', i, -start), round(1 / over, 3)))
def cache(i): return dict(type=T + 'cache', input=i)
wj(G + 'noise/bookwild/kind.json', dict(base_octave=-8, base_amplitude=1.0, octave_count=1)); wj(G + 'noise/bookwild/spires.json', dict(base_octave=-5, base_amplitude=1.0, octave_count=2))
wj(DF + 'kind.json', cache(noise('kind')))
n = noise('spires', 1.15)
# Broad feet, then steep needles whose height changes from one to the next.
spires = op('add', op('add', 49.0, op('mul', noise('crumple', .7), 5.0)), op('add', op('mul', ramp_(n, .02, .3), 7.0), op('mul', ramp_(n, .24, .16), op('add', 26.0, op('mul', noise('crumple', 1.6), 34.0)))))
grove = op('add', 54.0, op('mul', noise('crumple', .6), 5.0))
wj(DF + 'far_land.json', cache(dict(type=T + 'lerp', alpha=ramp_(DN + 'kind', .0, .08), first=grove, second=spires)))
g = load(DF + 'ground.json'); inner = g['input']['first']; assert inner['second'] == 54.0; inner['second'] = DN + 'far_land'; inner['alpha']['input']['left']['right'] = -0.1; inner['alpha']['input']['right'] = 14.0
wj(DF + 'ground.json', g)
c = load(DF + 'crumple.json'); c['input']['left']['right'] = -9.0; c['input']['right']['right'] = 4.0; wj(DF + 'crumple.json', c)
ns = load(G + 'noise_settings/bookwild.json'); ns['noise_router']['temperature'] = DN + 'kind'; wj(G + 'noise_settings/bookwild.json', ns)
dim = load(D + 'dimension/bookwild.json'); bs = dim['generator']['settings'] and dim['generator']['biome_source']['biomes']; out = []
for b in bs:
    q = b['parameters']; q['temperature'] = [-2, 2]
    for i in (0, 1):
        if q['erosion'][i] == .27: q['erosion'][i] = .13
    if b['biome'].endswith('blank_page'):
        s = json.loads(json.dumps(b)); s['biome'] = S_ + 'black_spires'; s['parameters']['temperature'] = [0.0, 2]; q['temperature'] = [-2, 0.0]; out.append(s)
    out.append(b)
dim['generator']['biome_source']['biomes'] = out; wj(D + 'dimension/bookwild.json', dim)
# ---------- what the ground is made of ----------
def block(b): return dict(type=T + 'block', result_state=S_ + b)
def when(c, r): return dict(type=T + 'condition', if_true=c, then_run=r)
def biome_is(b): return dict(type=T + 'biome', biome_is=S_ + b)
def above(y): return dict(type=T + 'y_above', anchor=dict(absolute=y), surface_depth_multiplier=0, add_stone_depth=False)
def patch_(lo, hi=3.0): return dict(type=T + 'noise_threshold', noise=DN + 'patches', min_threshold=lo, max_threshold=hi)
seq = lambda *r: dict(type=T + 'sequence', sequence=list(r))
wj(G + 'material_rule/bookwild_top.json', seq(when(biome_is('black_spires'), seq(when(dict(type=T + 'steep'), block('pressed_paper')), when(patch_(-.15), block('crimson_moss')), block('pressed_paper'))), when(biome_is('blank_page'), block('crimson_moss')),
    when(biome_is('ink_fen'), when(dict(type=T + 'not', invert=above(42)), block('pressed_paper'))), block('paper_turf')))
m = load(G + 'material_rule/bookwild.json'); s = m['sequence']; i = next(i for i, r in enumerate(s) if 'blank_page' in json.dumps(r)); s[i] = when(biome_is('black_spires'), when(dict(type=T + 'not', invert='minecraft:on_floor'), block('pressed_paper')))
wj(G + 'material_rule/bookwild.json', json.loads(json.dumps(m).replace('minecraft:mud', S_ + 'pressed_paper')))
# ---------- trees and plants ----------
def st(n, **p): return dict(id=S_ + n, properties=p) if p else dict(id=S_ + n)
litter = dict(type=T + 'weighted', entries=[dict(data=st('crimson_litter', facing=f, segment_amount=str(s)), weight=1) for f in ('north', 'east', 'south', 'west') for s in (1, 2, 3)])
shapes_ = {k: load(G + f'feature/paper_tree{k}.json') for k in ('', '_flat', '_small', '_bare')}
def tree(leaf, log, k):
    t = json.loads(json.dumps(shapes_['' if k in ('_big', '_grand') else k])); t['trunk_provider']['id'] = S_ + log; t['foliage_provider']['id'] = S_ + leaf
    if k in ('_big', '_grand'):
        t['minimum_size'] = dict(type=T + 'two_layers_feature_size', limit=0, upper_size=0, min_clipped_height=4)
        t['trunk_placer'] = dict(type=T + 'fancy_trunk_placer', base_height=5 if k == '_big' else 12, height_rand_a=7 if k == '_big' else 8, height_rand_b=0); t['foliage_placer'] = dict(type=T + 'fancy_foliage_placer', height=4, offset=4, radius=2)
    if leaf == 'crimson_leaves': t['decorators'] = [dict(type=T + 'place_on_ground', block_state_provider=litter, height=2, radius=5, tries=60)]
    return t
plain = lambda f: dict(feature=S_ + f, placement=[])
for c, leaf, log in (('white', 'page_leaves', 'paper_log'), ('crimson', 'crimson_leaves', 'black_log'), ('golden', 'golden_leaves', 'black_log')):
    for k in ('', '_flat', '_small', '_bare', '_big', '_grand'): wj(G + f'feature/{c}_tree{k}.json', tree(leaf, log, k))
def pick(n, default, *f): wj(G + f'feature/{n}.json', dict(type=T + 'random_selector', default=plain(default), features=[dict(chance=ch, feature=plain(x)) for ch, x in f]))
pick('red_forest_trees', 'crimson_tree_small', (.45, 'crimson_tree'), (.5, 'crimson_tree_big'), (.35, 'crimson_tree_flat'))
pick('white_grove_trees', 'white_tree_big', (.75, 'white_tree_grand'))
surv = load(G + 'placed_feature/forest_trees.json')
def placed(name, feat, first):
    q = json.loads(json.dumps(surv)); q['feature'] = S_ + feat; q['placement'][0] = first; wj(G + f'placed_feature/{name}.json', q)
cnt = lambda n: dict(type=T + 'count', count=n); rare = lambda n: dict(type=T + 'rarity_filter', chance=n)
q = load(G + 'placed_feature/quill_reeds.json'); q['placement'][0] = cnt(5); wj(G + 'placed_feature/quill_reeds.json', q)
placed('forest_trees', 'red_forest_trees', cnt(6)); placed('white_grove_trees', 'white_grove_trees', cnt(5)); placed('cliff_trees', 'crimson_tree_small', cnt(1)); placed('fen_trees', 'golden_tree_flat', cnt(1)); placed('spire_trees', 'crimson_tree_flat', cnt(1))
def patch(name, entries, first, tries, spread):
    wj(G + f'feature/{name}.json', dict(type=T + 'simple_block', to_place=dict(type=T + 'weighted', entries=[dict(data=e, weight=w) for e, w in entries])))
    wj(G + f'placed_feature/{name}.json', dict(feature=S_ + name, placement=[first, dict(type=T + 'in_square'), dict(type=T + 'heightmap', heightmap='MOTION_BLOCKING_NO_LEAVES'), dict(type=T + 'biome'), cnt(tries),
        dict(type=T + 'offset', **{a: dict(type=T + 'trapezoid', min=-s, max=s, plateau=0) for a, s in (('x', spread), ('y', 2), ('z', spread))}),
        dict(type=T + 'block_predicate_filter', predicate=dict(type=T + 'all_of', predicates=[dict(type=T + 'matching_block_tag', tag='minecraft:air'), dict(type=T + 'would_survive', state=S_ + 'page_grass')]))]))
patch('golden_grass', [(st('page_grass'), 6), (st('tall_golden_grass', half='lower'), 1)], cnt(4), 26, 7)
patch('crimson_grass', [(st('crimson_grass'), 9), (st('crimson_fern'), 1)], cnt(3), 24, 7)
patch('forest_ferns', [(st('crimson_fern'), 1)], rare(2), 14, 5)
patch('red_flowers', [(st('wax_bloom'), 1)], rare(3), 16, 4); patch('white_lilies', [(st('white_lily'), 1)], rare(2), 18, 5); patch('golden_bells', [(st('golden_bell'), 1)], rare(2), 14, 5)
def biome(n, sky, fog, veg, local, base=None):
    b = load(G + f'biome/{base or n}.json'); a = b['attributes']; a['minecraft:visual/sky_color'], a['minecraft:visual/fog_color'] = sky, fog; a.pop('minecraft:visual/sky_light_color', None); a.pop('minecraft:visual/cloud_color', None)
    b['effects']['water_color'] = '#1d1513'
    if n != 'shelf_cliffs': a.pop('minecraft:visual/ambient_particles', None)
    while len(b['features']) < 10: b['features'].append([])
    b['features'][4] = [S_ + v for v in local]; b['features'][9] = [S_ + v for v in veg]; wj(G + f'biome/{n}.json', b)
biome('black_spires', '#8e6153', '#b98465', ['spire_trees', 'crimson_grass'], ['way_out'], 'paper_forest')
biome('paper_forest', '#b58d74', '#dbad80', ['forest_trees', 'red_flowers', 'forest_ferns', 'golden_grass'], ['way_out'])
biome('blank_page', '#a68d83', '#cfb3a4', ['white_grove_trees', 'white_lilies', 'crimson_grass'], ['way_out'])
biome('ink_fen', '#8a7461', '#b59a78', ['fen_trees', 'quill_reeds', 'golden_bells', 'golden_grass'], ['way_out', 'ink_chests'])
biome('shelf_cliffs', '#957a6b', '#cf9f72', ['cliff_trees', 'red_flowers', 'golden_grass'], ['cliff_finds', 'way_out'])
p = D + 'dimension_type/bookwild.json'; d = load(p); a = d['attributes']; v = 'minecraft:visual/'
a[v + 'sky_color'], a[v + 'fog_color'], a[v + 'sky_light_color'], a[v + 'sunrise_sunset_color'], a[v + 'water_fog_color'] = '#a5836f', '#d6a878', '#ffe6c8', '#80ff9a55', '#0a0706'
wj(p, d)
def tag(path, *names):
    p = RES + 'data/minecraft/tags/block/' + path + '.json'; t = load(p); t['values'] += [S_ + n for n in names if S_ + n not in t['values']]; wj(p, t)
tag('supports_vegetation', 'crimson_moss'); tag('blocks_motion_no_leaves', 'crimson_moss', 'black_log'); tag('logs_that_burn', 'black_log'); tag('leaves', 'crimson_leaves', 'golden_leaves')
tag('washed_away_by_fluids', 'tall_golden_grass', 'crimson_grass', 'crimson_fern', 'white_lily', 'golden_bell', 'crimson_litter')
# ========== richer plants ==========
def strands(r, seed):
    """Hanging strands: thin threads with small leaves at the sides. The body tiles downwards, the tip runs out at different heights."""
    R = random.Random(seed); body, tip = new(), new(); b, t = body.load(), tip.load()
    for x, end, tone in ((2, 7, 1), (4, 13, 2), (7, 10, 3), (9, 15, 2), (12, 9, 1), (13, 12, 3)):
        leaf = R.randrange(4); d = R.choice((-1, 1))
        for y in range(16):
            for p, last in ((b, 16), (t, end)):
                if y >= last: continue
                p[x, y] = r[tone] if y % 4 != leaf else r[max(0, tone - 1)]
                if y % 4 == leaf and y < last - 1: s = d if y // 4 % 2 else -d; p[x + s, y] = r[min(4, tone + 1)]; p[x + s, y + 1] = r[tone]
                if y == last - 1 and last < 16: p[x, y] = r[min(4, tone + 1)]
    return body, tip
HANG = dict(crimson_strands=(CRIMSON, 3), white_strands=(WHITE, 5), golden_strands=(GILT, 9))
for n, (r, seed) in HANG.items():
    for im, k in zip(strands(r, seed), ('', '_tip')): save(im, n + k); model(n + k, 'cross', cross=n + k)
    state(n, **{'tip=false': dict(model=B + n), 'tip=true': dict(model=B + n + '_tip')})
# A tall fern: arched fronds on both sides of a dark stem.
im = new(16, 32); p = im.load()
# Fronds spring from a leaning stem, rise a little, then droop. Each is light on top with darker leaflets hanging under it.
stem = lambda y: 7 + round(1.4 * ((31 - y) / 26) ** 2)
for y in range(8, 32): p[stem(y), y] = RG[0 if y > 24 else 1]
for y0, side_, n, lift in ((28, 1, 5, 2), (26, -1, 6, 2), (23, 1, 7, 3), (20, -1, 7, 3), (17, 1, 6, 3), (14, -1, 6, 3), (12, 1, 5, 3), (9, -1, 4, 2), (8, 1, 4, 3)):
    for k in range(n):
        t = k / (n - 1); x = stem(y0) + side_ * (k + 1); y = round(y0 - 4 * lift * t * (.95 - t) - .6)
        if not 0 <= x < 16: continue
        p[x, y] = RG[4 if k == n - 1 else 3 if .2 < t else 2]
        if 0 < k < n - 1 and y + 1 < 32: p[x, y + 1] = RG[2]
        if 0 < k < n - 1 and k % 2 and y + 2 < 32: p[x, y + 2] = RG[1]
p[stem(8), 7] = RG[3]; p[stem(8), 6] = RG[4]
save(im.crop((0, 0, 16, 16)), 'tall_crimson_fern_top'); save(im.crop((0, 16, 16, 32)), 'tall_crimson_fern_bottom')
for v in ('bottom', 'top'): model('tall_crimson_fern_' + v, 'cross', cross='tall_crimson_fern_' + v)
state('tall_crimson_fern', **{'half=lower': dict(model=B + 'tall_crimson_fern_bottom'), 'half=upper': dict(model=B + 'tall_crimson_fern_top')})
E_ = dict(k=BLACK[1], l=BLACK[2], m=BLACK[4], r=CRIMSON[1], o=hx('#D9532B'), y=hx('#FF9A45'), w=hx('#FFE0A0'))
stamp('ember_bloom', ['.......r........', '......ror.......', '..r...oyo...r...', '.ror.royor.ror..', '.oyo.rowyo.oyo..', '.rwor.owo.rowr..', '..oy..kwk..yo...', '..kk...l...kk...', '...l...l...l....', '...ml..lk.lm....', '....ml.l.lm.....', '..k..lkllk..k...', '..lk..mll..kl...', '...lkkllkkkl....', '....kklllkk.....'], **E_)
# Pads on the black water, one in four with a blossom.
im = new(); p = im.load(); M_ = MOSS; R = random.Random(3)
for y in range(16):
    for x in range(16):
        dx, dy = x - 7.5, y - 7.5; d = (dx * dx + dy * dy) ** .5
        if d > 7.4 or (dx > 0 and abs(dy) < dx * .28): continue
        vein = min(abs(dx - dy), abs(dx + dy), abs(dx) if dy else 9) < .8 and d > 1.5
        p[x, y] = M_[4] if 6.3 < d and dx + dy < 0 else M_[1] if d > 6.3 else M_[2] if vein else M_[3] if R.random() < .8 else M_[4]
save(im, 'red_lily_pad')
stamp('red_lily_blossom', ['.......f........', '..f...fef...f...', '..ef..fef..fe...', '..eef.eee.fee...', '...eefegefee....', '....eeggeee.....', '.....deged......'], f=WHITE[4], e=WHITE[3], d=WHITE[1], g=GILT[3])
pad = dict(up=dict(uv=[0, 0, 16, 16], texture='#pad'), down=dict(uv=[0, 16, 16, 0], texture='#pad'))
def el(a, b, faces, turn=None): return dict(**{'from': a, 'to': b}, faces=faces, shade=False, **(dict(rotation=dict(origin=[8, 8, 8], axis='y', angle=turn, rescale=True)) if turn else {}))
blossom = {f: dict(uv=[0, 0, 16, 16], texture='#blossom') for f in ('north', 'south')}
flat = [el([0, .25, 0], [16, .25, 16], pad)]
wj(A + 'models/block/red_lily_pad.json', dict(ambientocclusion=False, textures=dict(particle=B + 'red_lily_pad', pad=B + 'red_lily_pad'), elements=flat))
wj(A + 'models/block/red_lily_pad_blossom.json', dict(ambientocclusion=False, textures=dict(particle=B + 'red_lily_pad', pad=B + 'red_lily_pad', blossom=B + 'red_lily_blossom'),
    elements=flat + [el([0.8, 0.25, 8], [15.2, 16.25, 8], blossom, a) for a in (45, -45)]))
state('red_lily_pad', **{'': [dict(model=B + 'red_lily_pad' + s, weight=w, **({'y': y} if y else {})) for s, w in (('', 3), ('_blossom', 1)) for y in (0, 90, 180, 270)]})
for n, r in (('crimson_sapling', CRIMSON), ('golden_sapling', GILT)):
    stamp(n, ['......bc........', '....bcddc.......', '...bcdedcb......', '...abcdcdcb.....', '..bcdbccdeda....', '..acdcbacdcb....', '...abccscbba....', '.....abssa......', '.......s........', '......ss........', '.......s........', '.......sk.......', '......kss.......'], **dict(zip('abcde', r)), s=BLACK[3], k=BLACK[2])
for n in ('ember_bloom', 'crimson_sapling', 'golden_sapling'): model(n, 'cross', cross=n)
state('ember_bloom', **{'': dict(model=B + 'ember_bloom')})
for n in ('crimson_sapling', 'golden_sapling'): state(n, **{'': dict(model=B + n)})
# ---------- where the new plants grow ----------
def bush(c, leaf, log):
    t = tree(leaf, log, '_small'); t['decorators'] = []; t['minimum_size'] = dict(type=T + 'two_layers_feature_size', limit=0, upper_size=0)
    t['trunk_placer'] = dict(type=T + 'straight_trunk_placer', base_height=1, height_rand_a=0, height_rand_b=0); t['foliage_placer'] = dict(type=T + 'bush_foliage_placer', height=2, offset=1, radius=2); wj(G + f'feature/{c}_bush.json', t)
for c, leaf, log in (('white', 'page_leaves', 'paper_log'), ('crimson', 'crimson_leaves', 'black_log'), ('golden', 'golden_leaves', 'black_log')): bush(c, leaf, log)
for c, log in (('black', 'black_log'), ('white', 'paper_log')):
    wj(G + f'feature/fallen_{c}_tree.json', dict(type=T + 'fallen_tree', log_length=dict(type=T + 'uniform', min_inclusive=4, max_inclusive=7), stump_decorators=[], trunk_provider=st(log, axis='y'),
        log_decorators=[dict(type=T + 'attached_to_logs', directions=['up'], probability=.35, block_provider=litter)]))
def hang(name, leaf, count, longest):
    wj(G + f'feature/{name}.json', dict(type=T + 'block_column', direction='down', allowed_placement=dict(type=T + 'matching_block_tag', tag='minecraft:air'), prioritize_tip=True,
        layers=[dict(height=dict(type=T + 'uniform', min_inclusive=0, max_inclusive=longest), provider=st(name, tip='false')), dict(height=1, provider=st(name, tip='true'))]))
    wj(G + f'placed_feature/{name}.json', dict(feature=S_ + name, placement=[cnt(count), dict(type=T + 'in_square'), dict(type=T + 'height_range', height=dict(type=T + 'uniform', min_inclusive=dict(absolute=52), max_inclusive=dict(absolute=88))),
        dict(type=T + 'environment_scan', direction_of_search='up', max_steps=8, allowed_search_condition=dict(type=T + 'matching_block_tag', tag='minecraft:air'), target_condition=dict(type=T + 'matching_blocks', blocks=S_ + leaf)),
        dict(type=T + 'offset', x=0, y=-1, z=0), dict(type=T + 'biome')]))
hang('crimson_strands', 'crimson_leaves', 34, 2); hang('white_strands', 'page_leaves', 60, 4); hang('golden_strands', 'golden_leaves', 60, 3)
patch('tall_ferns', [(st('tall_crimson_fern', half='lower'), 1)], cnt(1), 12, 5); patch('ember_blooms', [(st('ember_bloom'), 1)], cnt(1), 9, 5)
wj(G + 'feature/red_lily_pads.json', dict(type=T + 'simple_block', to_place=st('red_lily_pad')))
wj(G + 'placed_feature/red_lily_pads.json', dict(feature=S_ + 'red_lily_pads', placement=[cnt(2), dict(type=T + 'in_square'), dict(type=T + 'heightmap', heightmap='WORLD_SURFACE_WG'), dict(type=T + 'biome'), cnt(12),
    dict(type=T + 'offset', x=dict(type=T + 'trapezoid', min=-6, max=6, plateau=0), y=0, z=dict(type=T + 'trapezoid', min=-6, max=6, plateau=0)),
    dict(type=T + 'block_predicate_filter', predicate=dict(type=T + 'all_of', predicates=[dict(type=T + 'matching_block_tag', tag='minecraft:air'), dict(type=T + 'would_survive', state=S_ + 'red_lily_pad')]))]))
for c in ('crimson', 'white', 'golden'): placed(f'{c}_bushes', f'{c}_bush', cnt(1))
placed('sparse_bushes', 'crimson_bush', rare(2)); placed('fallen_black_trees', 'fallen_black_tree', rare(3)); placed('fallen_white_trees', 'fallen_white_tree', rare(3)); placed('fen_trees', 'golden_tree_flat', cnt(2)); placed('dead_trees', 'crimson_tree_bare', rare(2))
def grow(n, *v):
    b = load(G + f'biome/{n}.json'); b['features'][9] = [S_ + x for x in v]; wj(G + f'biome/{n}.json', b)
# Every biome lists the plants it shares with another in the same order; the game asks for that.
grow('paper_forest', 'forest_trees', 'fallen_black_trees', 'crimson_bushes', 'crimson_strands', 'red_flowers', 'tall_ferns', 'forest_ferns', 'inkcaps', 'golden_grass')
grow('blank_page', 'white_grove_trees', 'fallen_white_trees', 'white_bushes', 'white_strands', 'white_lilies', 'tall_ferns', 'crimson_grass')
grow('black_spires', 'spire_trees', 'dead_trees', 'sparse_bushes', 'crimson_strands', 'ember_blooms', 'crimson_grass')
grow('ink_fen', 'fen_trees', 'golden_bushes', 'golden_strands', 'red_lily_pads', 'quill_reeds', 'golden_bells', 'inkcaps_dense', 'golden_grass')
grow('shelf_cliffs', 'cliff_trees', 'sparse_bushes', 'crimson_strands', 'red_flowers', 'tall_ferns', 'golden_grass')
b = load(G + 'biome/ink_fen.json'); b['attributes']['minecraft:visual/fog_end_distance'] = 230.0; wj(G + 'biome/ink_fen.json', b)
q = load(G + 'placed_feature/quill_reeds.json'); q['placement'][0] = cnt(8); wj(G + 'placed_feature/quill_reeds.json', q)
# Brambles: black runners that arch over each other, with pale thorns and a few red berries. The poison cap: a black cap with toxic green spots that glow.
im = new(); p = im.load(); R = random.Random(8)
for x0, x1, top, tone in ((0, 9, 7, 1), (6, 15, 5, 2), (2, 13, 10, 3), (9, 15, 11, 1), (0, 6, 11, 2), (4, 11, 2, 2)):
    mid = (x0 + x1) / 2; last = None
    for x in range(x0, x1 + 1):
        y = int(round(top + (15 - top) * ((x - mid) / (mid - x0)) ** 2))
        for v in range(min(y, last if last is not None else y), max(y, last if last is not None else y) + 1): p[x, min(15, v)] = BLACK[tone]
        if (x - x0) % 3 == 1:
            up = max(0, y - 1); p[x, up] = hx('#8E7A66')
            if x % 2: p[x, max(0, up - 1)] = hx('#C9B79C')
        last = y
for x, y in ((4, 8), (11, 6), (7, 11), (13, 12), (2, 12)): p[x, y] = CRIMSON[3]; p[x, y + 1] = CRIMSON[1]
save(im, 'bramble')
stamp('poison_cap', ['......kll.......', '....kklylkk.....', '...kyllllykk....', '...klllyllkk....', '..kkyllllllyk...', '..kgkkkkkkkgk...', '..g..wpqp..g....', '.....wpqp.......', '..kk..pq........', '.klyk.pq...kk...', '.kgkk.pq..kylk..', '..wq..pqp.kkgk..', '..wq.wpqp..wq...', '..wq.wpqq..wq...'], k=BLACK[1], l=BLACK[3], y=hx('#8CFF4A'), g=hx('#4FC22E'), w=WHITE[1], p=WHITE[2], q=WHITE[0])
for n in ('bramble', 'poison_cap'): state(n, **{'': dict(model=B + n)})
model('bramble', 'cross', cross='bramble'); model('poison_cap', 'cross_emissive', cross='poison_cap', cross_emissive='poison_cap_glow')
glow = Image.open(A + 'textures/block/poison_cap.png').convert('RGBA'); q = glow.load()
for y in range(16):
    for x in range(16):
        if q[x, y][1] < q[x, y][0] + 60: q[x, y] = (0, 0, 0, 0)
save(glow, 'poison_cap_glow')
patch('brambles', [(st('bramble'), 1)], cnt(1), 12, 4); patch('few_brambles', [(st('bramble'), 1)], rare(3), 10, 4); patch('poison_caps', [(st('poison_cap'), 1)], rare(2), 10, 4)
patch('plains_grass', [(st('page_grass'), 3), (st('tall_golden_grass', half='lower'), 2)], cnt(7), 32, 7)
placed('plains_trees', 'golden_tree_flat', rare(4)); placed('plains_bushes', 'golden_bush', rare(3))
# The golden plains: open grass with a lone tree here and there, on the half of the far forest that is next to the white grove.
biome('golden_plains', '#a98d68', '#dcb880', [], ['way_out'], 'paper_forest')
dim = load(D + 'dimension/bookwild.json'); bs = dim['generator']['biome_source']['biomes']; i = next(i for i, b in enumerate(bs) if b['parameters']['humidity'] == [-.2, 2])
q = json.loads(json.dumps(bs[i])); q['biome'] = S_ + 'golden_plains'; q['parameters']['temperature'] = [-2, 0.0]; bs[i]['parameters']['temperature'] = [0.0, 2]; bs.insert(i, q); wj(D + 'dimension/bookwild.json', dim)
grow('paper_forest', 'forest_trees', 'fallen_black_trees', 'crimson_bushes', 'crimson_strands', 'red_flowers', 'tall_ferns', 'forest_ferns', 'inkcaps', 'poison_caps', 'brambles', 'golden_grass')
grow('blank_page', 'white_grove_trees', 'fallen_white_trees', 'white_bushes', 'white_strands', 'white_lilies', 'tall_ferns', 'poison_caps', 'few_brambles', 'crimson_grass')
grow('black_spires', 'spire_trees', 'dead_trees', 'sparse_bushes', 'crimson_strands', 'ember_blooms', 'brambles', 'crimson_grass')
grow('ink_fen', 'fen_trees', 'golden_bushes', 'golden_strands', 'red_lily_pads', 'quill_reeds', 'golden_bells', 'inkcaps_dense', 'poison_caps', 'golden_grass')
grow('golden_plains', 'plains_trees', 'plains_bushes', 'golden_strands', 'golden_bells', 'few_brambles', 'plains_grass')
q = load(G + 'placed_feature/page_nooks.json'); q['placement'][0] = rare(9); wj(G + 'placed_feature/page_nooks.json', q)
# Something to walk towards: boulders on the plains, and now and then a spot where an Archivist sat and read.
wj(G + 'feature/boulder.json', dict(type=T + 'block_blob', can_place_on=dict(type=T + 'matching_blocks', blocks=[S_ + 'paper_turf', S_ + 'paper_soil', S_ + 'pressed_paper']), state=st('pressed_paper')))
wj(G + 'placed_feature/boulders.json', dict(feature=S_ + 'boulder', placement=[rare(5), dict(type=T + 'in_square'), dict(type=T + 'heightmap', heightmap='WORLD_SURFACE_WG'), dict(type=T + 'biome')]))
for n, extra in (('golden_plains', ['boulders', 'page_nooks']), ('paper_forest', ['page_nooks']), ('blank_page', ['page_nooks']), ('black_spires', ['page_nooks']), ('ink_fen', ['page_nooks'])):
    b = load(G + f'biome/{n}.json'); b['features'][4] += [S_ + e for e in extra]; wj(G + f'biome/{n}.json', b)
# ---------- items, drops, recipes, tags ----------
FLAT = ['crimson_grass', 'crimson_fern', 'white_lily', 'golden_bell', 'crimson_litter', 'red_lily_pad', 'ember_bloom', 'bramble', 'poison_cap', 'crimson_sapling', 'golden_sapling']; CUBES = ['black_log', 'crimson_moss', 'crimson_leaves', 'golden_leaves']
FLAT_AS = {**{n: n for n in FLAT}, **{n: n + '_tip' for n in HANG}, 'tall_golden_grass': 'tall_golden_grass_top', 'tall_crimson_fern': 'tall_crimson_fern_top'}
for n, t in FLAT_AS.items(): wj(A + f'models/item/{n}.json', dict(parent='minecraft:item/generated', textures=dict(layer0=B + t))); wj(A + f'items/{n}.json', dict(model=dict(type=T + 'model', model=S_ + 'item/' + n)))
for n in CUBES: wj(A + f'items/{n}.json', dict(model=dict(type=T + 'model', model=B + n)))
L = D + 'loot_table/blocks/'
def loot(n, like, **swap):
    s = open(L + like + '.json').read().replace(S_ + 'blocks/' + like, S_ + 'blocks/' + n).replace('"' + S_ + like + '"', '"' + S_ + n + '"')
    for a, c in swap.items(): s = s.replace('"' + S_ + a + '"', '"' + S_ + c + '"')
    wj(L + n + '.json', json.loads(s))
for n in ('black_log', 'white_lily', 'golden_bell', 'red_lily_pad', 'ember_bloom', 'bramble', 'poison_cap', 'crimson_sapling', 'golden_sapling'): loot(n, 'wax_bloom')
for n in ('crimson_grass', 'crimson_fern', *HANG): loot(n, 'page_grass')
loot('crimson_moss', 'paper_turf')
for c in ('crimson', 'golden'):
    loot(c + '_leaves', 'page_leaves', paper_sapling=c + '_sapling'); t = load(L + c + '_leaves.json'); ch = t['pools'][0]['entries'][0]['children']; ch[:] = [x for x in ch if x['name'] != 'minecraft:paper']; wj(L + c + '_leaves.json', t)
for n in ('tall_golden_grass', 'tall_crimson_fern'):
    loot(n, 'quill_reed'); t = load(L + n + '.json'); t['pools'][0]['condition']['terms'][0] = 'minecraft:tool/can_shear'; wj(L + n + '.json', t)
t = json.loads(open(L + 'wax_bloom.json').read().replace('wax_bloom', 'crimson_litter')); e = t['pools'][0]['entries'][0]
e['modifiers' if False else 'functions'] = [dict(function=T + 'set_count', add=False, count=float(k), condition=dict(type=T + 'match_block', blocks=S_ + 'crimson_litter', state=dict(segment_amount=str(k)))) for k in (2, 3, 4)]; wj(L + 'crimson_litter.json', t)
def recipe(n, give, out, count=1, cat='misc'): wj(D + f'recipe/{n}.json', dict(type=T + 'crafting_shapeless', category=cat, ingredients=[S_ + give], result=dict(id=T + out, count=count)))
def know(item, *recipes): wj(D + f'advancement/recipes/{item}.json', json.loads(open(D + 'advancement/recipes/wax_bloom.json').read().replace(S_ + 'wax_bloom', S_ + item).replace('"' + S_ + 'red_dye_from_wax_bloom"', ', '.join('"' + S_ + r + '"' for r in recipes))))
recipe('planks_from_black_log', 'black_log', 'dark_oak_planks', 4, 'building'); recipe('white_dye_from_white_lily', 'white_lily', 'white_dye'); recipe('yellow_dye_from_golden_bell', 'golden_bell', 'yellow_dye'); recipe('orange_dye_from_ember_bloom', 'ember_bloom', 'orange_dye')
know('black_log', 'planks_from_black_log'); know('white_lily', 'white_dye_from_white_lily'); know('golden_bell', 'yellow_dye_from_golden_bell'); know('ember_bloom', 'orange_dye_from_ember_bloom')
tag('washed_away_by_fluids', 'tall_crimson_fern', 'ember_bloom', 'bramble', 'poison_cap', 'crimson_sapling', 'golden_sapling', *HANG)
p = RES + 'data/minecraft/tags/fluid/supports_lily_pad.json'; wj(p, dict(values=[S_ + 'ink']))
p = RES + 'data/minecraft/tags/item/logs_that_burn.json'; t = load(p); t['values'].append(S_ + 'black_log'); wj(p, t)
