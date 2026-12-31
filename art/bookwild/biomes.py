"""Draft of five biomes. python3 biomes.py <repo>: writes textures, models and worldgen."""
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
save(bark(BLACK, 2), 'black_log_side'); save(birch(WHITE, BLACK[2], 4), 'paper_log_side')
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
