"""What makes each biome its own kind of land: white ice, and where the landmarks of LandmarkFeature stand.
PYTHONDONTWRITEBYTECODE=1 python3 art/bookwild/land.py <repo>"""
import json, math, random, sys
from even import logs
from pal import *
R = sys.argv[1] + '/extended/src/main/resources/'; A = R + 'assets/spellbeasts/'; D = R + 'data/'; B = 'spellbeasts:block/'
ICE = ramp('#A9C6E6 #C4DAF0 #DCEAF8 #EEF6FD #FFFFFF')
SUN = ramp('#4A3321 #694A31 #8B6846 #A8845B #C39F72')  # The wood of the golden trees: the black bark, bleached by the sun.
def write(path, o): open(path + '.json', 'w').write(json.dumps(o, indent=2, ensure_ascii=False) + '\n')
def change(path, f): o = json.load(open(path + '.json')); f(o); write(path, o)
def add(values, *new): values += [n for n in new if n not in values]

# White ice: the game's own ice, under a thin cover of snow. Streaks run up to the right, and here and there one glints.
def ice(seed):
    r = random.Random(seed); noise = [[r.random() for _ in range(16)] for _ in range(16)]; im = new(); p = im.load()
    # Long and a little wide, so that it looks brushed on and not hatched.
    streak = {(x, y): sum(noise[(y - i + j) % 16][(x + i) % 16] * (2 if j in (0, 1) else 1) for i in range(5) for j in range(-1, 3)) for y in range(16) for x in range(16)}
    for at, spot in enumerate(sorted(streak, key=streak.get)): p[spot] = ICE[1 if at < 18 else 2 if at < 88 else 3 if at < 205 else 4]
    x, y = r.randrange(16), r.randrange(16)
    for i in range(4): p[(x + i) % 16, (y - i) % 16] = ICE[4]; p[(x + i) % 16, (y - i + 1) % 16] = ICE[1]
    return im
tiles = even(ice, 4)
for i, t in enumerate(tiles):
    k = 'white_ice' + (f'_{i + 1}' if i else ''); t.save(A + f'textures/block/{k}.png'); write(A + 'models/block/' + k, {'parent': 'minecraft:block/cube_all', 'textures': {'all': B + k}})
write(A + 'blockstates/white_ice', {'variants': {'': [{'model': B + 'white_ice' + (f'_{i + 1}' if i else ''), **({'y': y} if y else {})} for i in range(4) for y in (0, 180)]}})
# The points: clear facets, light on the left and shaded on the right.
def point(thick):
    im = new(); p = im.load(); a, b, end = ((1, 5, 12), (5, 8, 16), (8, 11, 16))[thick]
    for y in range(end):
        w = max(1, round(a + (b - a) * y / end)); x0 = 8 - (w + 1) // 2
        for i in range(w):
            f = (i + .5) / w; p[x0 + i, y] = ICE[4 if f < .22 else 3 if f < .5 else 2 if f < .8 else 1]
    return im
states = {}
for t in range(3):
    im = point(t)
    up = new(); up.paste(im, (0, 16 - (12, 16, 16)[t]))
    for hang in (True, False):
        k = f'white_ice_spike_{"down" if hang else "up"}_{t}'; (up.transpose(1) if hang else up).save(A + f'textures/block/{k}.png')
        write(A + 'models/block/' + k, {'parent': 'minecraft:block/pointed_dripstone', 'textures': {'cross': B + k}}); states[f'hanging={str(hang).lower()},thick={t}'] = {'model': B + k}
write(A + 'blockstates/white_ice_spike', {'variants': states})
write(A + 'models/item/white_ice_spike', {'parent': 'minecraft:item/generated', 'textures': {'layer0': B + 'white_ice_spike_up_0'}})
for n, m in (('white_ice', B + 'white_ice'), ('white_ice_spike', 'spellbeasts:item/white_ice_spike')):
    write(A + 'items/' + n, {'model': {'type': 'minecraft:model', 'model': m}})
    write(D + 'spellbeasts/loot_table/blocks/' + n, {'type': 'minecraft:block', 'pools': [{'condition': {'type': 'minecraft:survives_explosion'}, 'entries': [{'type': 'minecraft:item', 'name': 'spellbeasts:' + n}], 'rolls': 1}], 'random_sequence': 'spellbeasts:blocks/' + n})
change(D + 'minecraft/tags/block/mineable/pickaxe', lambda o: add(o['values'], 'spellbeasts:white_ice', 'spellbeasts:white_ice_spike'))
change(D + 'minecraft/tags/block/blocks_motion_no_leaves', lambda o: add(o['values'], 'spellbeasts:white_ice'))
def craft(name, what, result, count): write(D + 'spellbeasts/recipe/' + name, {'type': 'minecraft:crafting_shapeless', 'category': 'building', 'ingredients': what, 'result': {'id': 'spellbeasts:' + result, **({'count': count} if count > 1 else {})}})
craft('white_ice', ['spellbeasts:white_ice_spike'] * 4, 'white_ice', 1); craft('white_ice_spike', ['spellbeasts:white_ice'], 'white_ice_spike', 4)

write(D + 'spellbeasts/advancement/recipes/white_ice', {'parent': 'minecraft:recipes/root', 'criteria': {'has_ice': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': ['spellbeasts:white_ice', 'spellbeasts:white_ice_spike']}]}}},
    'rewards': {'recipes': ['spellbeasts:white_ice', 'spellbeasts:white_ice_spike']}})

# Brambles also grow out of the thorn trees: long points with pale tips, thick at the wood.
def thorns():
    im = new(); p = im.load(); tip = [hx('#8C7355'), hx('#D8C3A0')]
    for x0, lean, long in ((8, 0, 14), (4, -.22, 10), (12, .24, 11), (10, .1, 6)):
        for i in range(long):
            x = x0 + lean * i; wide = 3 if i < 2 else 2 if i < long * .55 else 1
            for k in range(wide):
                c = tip[1] if i >= long - 2 else tip[0] if i >= long - 4 else SUN[4 if k == 0 else 2]
                p[max(0, min(15, int(x) - wide // 2 + k)), 15 - i] = c
    return im
thorns().save(A + 'textures/block/thorns.png')
write(A + 'models/block/thorns', {'parent': 'minecraft:block/cross', 'textures': {'cross': B + 'thorns'}})
# The bramble on the ground: only sticks and thorns, in two tall shapes of up to a block and a half and two low ones, each a little beside the middle of its block.
STICK = ramp('#17110F #251B18 #362922 #4A3930 #5F4C3F'); THORN = ramp('#77624E #CDB994')
def sticks(seed, high, wide=24, size=32):
    """A bare bush: a few crooked sticks with air between them, and long pale thorns, now on one side and now on the other."""
    R = random.Random(seed); im = new(size, size); p = im.load(); floor = size - 1; wood = {}; taken = {}
    near = lambda c, r: [(c[0] + i, c[1] + j) for i in range(-r, r + 1) for j in range(-r, r + 1)]
    def grow(x, y, angle, long, depth):
        """One stick. It stops before it runs into another one."""
        path = [(round(x), round(y))]; turn = 0
        while len(path) < long:
            if turn <= 0: angle += R.choice((-1, 1)) * R.uniform(.15, .5); angle = max(-1.35, min(1.35, angle)); turn = R.randint(3, 5)
            x += math.sin(angle) * .34; y -= math.cos(angle) * .34; c = (round(x), round(y))
            if c == path[-1]: continue
            if not (2 <= c[0] < wide - 2 and floor - high + 1 <= c[1] <= floor): break
            if len(path) > (2 if depth else 4) and any(q in wood and q not in path for q in near(c, 2)): break
            path.append(c); turn -= 1
        for c in path: wood.setdefault(c, depth)
        sticks.append((path, depth))
    sticks = []; starts = [(-.95, .8), (-.35, 1), (.3, 1.05), (1, .8)]; R.shuffle(starts)
    for a, l in starts: grow(wide / 2 - .5 + a * 2.2, floor, a * .8, int(high * l), 0)
    for path, _ in list(sticks):
        for part, way in ((.35, 1), (.6, -1)):
            i = int(len(path) * part)
            if 3 < i < len(path) - 2:
                (x, y), (u, v) = path[i], path[i - 2]; grow(x, y, math.atan2(x - u, v - y) + way * R.choice((-1, 1)) * R.uniform(.8, 1.1), R.randint(5, 9), 1)
    for (x, y), d in wood.items():
        light = (x - 1, y) not in wood and (x - 1, y + 1) not in wood
        p[x, y] = STICK[(3 if light else 2) + d] if y < floor - 3 else STICK[2 if light else 1]
    for path, d in sticks:
        side = R.choice((-1, 1))
        for i in range(2, len(path), 3):
            x, y = path[i]; u, v = path[max(0, i - 2)]; a = math.atan2(x - u, v - y); side = -side
            for s in (side, -side):
                q = [(round(x + math.sin(a + s * 1.25) * k), round(y - math.cos(a + s * 1.25) * k)) for k in (1, 2.1)]
                if all(0 <= c[0] < wide and 0 <= c[1] < floor and c not in wood and c not in taken for c in q) and not any(c in taken for c in near(q[1], 1)):
                    for c, t in zip(q, THORN): p[c] = t; taken[c] = 1
                    break
        x, y = path[-1]
        if len(path) > 4 and y < floor - 2: p[x, y] = THORN[1]
    return im
def cross(name, dx, dz):
    """24 pixels wide and high, out of the lower left of a texture of 32."""
    side = lambda a, b: {'from': [a[0] + dx, 0, a[1] + dz], 'to': [b[0] + dx, 24, b[1] + dz], 'rotation': {'origin': [8 + dx, 8, 8 + dz], 'axis': 'y', 'angle': 45}, 'shade_direction_override': 'up',
        'faces': {f: {'uv': [0, 4, 12, 16], 'texture': '#cross'} for f in (('north', 'south') if a[1] == b[1] else ('west', 'east'))}}
    write(A + 'models/block/' + name, {'ambientocclusion': False, 'textures': {'particle': B + name, 'cross': B + name}, 'elements': [side((-4, 8), (20, 8)), side((8, -4), (8, 20))]})
bushes = []
for i, (seed, high, dx, dz) in enumerate(((17, 23, -1.5, 1.5), (21, 23, 2, 1), (2, 17, 3, -2), (20, 17, -1.5, -3))):
    k = 'bramble' + (f'_{i + 1}' if i else ''); sticks(seed, high).save(A + f'textures/block/{k}.png'); cross(k, dx, dz)
    bushes += [{'model': B + k, **({'y': y} if y else {})} for y in (0, 90, 180, 270)]
def bend(path):
    """The tall right branch of the first bush was too straight, and the end of the low one too thick, so these are drawn by hand."""
    im = Image.open(path).convert('RGBA'); p = im.load(); ink = {'.': (0, 0, 0, 0), 'a': p[19, 12], 'b': p[18, 13], 'c': p[19, 15], 'd': p[19, 14]}
    for y, row in enumerate(('.....a', '....b.', '..cd..', '.ac...', 'a.c..a', '.bcdb.', '...c..', '...cda', '.a..c.', '..b.cb', '.a.cd.', '..bd..'), 12):
        for x, k in enumerate(row, 16): p[x, y] = ink[k]
    p[19, 29] = ink['b']; im.save(path)
bend(A + 'textures/block/bramble.png')
sticks(5, 15, 16, 16).save(A + 'textures/item/bramble.png')
write(A + 'models/item/bramble', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'spellbeasts:item/bramble'}})
write(A + 'blockstates/bramble', {'variants': {'facing=up,on_wood=false': bushes, 'facing=up,on_wood=true': {'model': B + 'thorns'}, 'facing=down': {'model': B + 'thorns', 'x': 180}, 'facing=north': {'model': B + 'thorns', 'x': 90},
    'facing=east': {'model': B + 'thorns', 'x': 90, 'y': 90}, 'facing=south': {'model': B + 'thorns', 'x': 90, 'y': 180}, 'facing=west': {'model': B + 'thorns', 'x': 90, 'y': 270}}})

logs(A + 'textures/block/')
# The golden trees: the drawing of the black logs in the colors of sun-bleached wood.
def nth(n, i): return n + (f'_{i + 1}' if i else '')
def tint(im, old, new):
    p = im.load(); to = dict(zip(old, new))
    for y in range(16):
        for x in range(16): p[x, y] = to.get(p[x, y], p[x, y])
    return im
def texture(n): return Image.open(A + f'textures/block/{n}.png').convert('RGBA')
for i in range(4):
    tint(texture(nth('black_log_side', i)), BLACK, SUN).save(A + f'textures/block/{nth("bleached_log_side", i)}.png')
    write(A + 'models/block/' + nth('bleached_log', i), {'parent': 'minecraft:block/cube_column', 'textures': {'side': B + nth('bleached_log_side', i), 'end': B + 'bleached_log_top'}})
tint(texture('black_log_top'), [BLACK[1], *ramp('#6B3A2E #7F4838 #925743')], [SUN[1], *ramp('#9C774E #BD9664 #D8B280')]).save(A + 'textures/block/bleached_log_top.png')
def like_black_log(name):
    """Everything a log needs besides its models. What can be made of it is in woods.py."""
    swap = lambda o: json.loads(json.dumps(o).replace('black_log', name)); load = lambda path: json.load(open(path + '.json'))
    write(A + 'blockstates/' + name, swap(load(A + 'blockstates/black_log'))); write(A + 'items/' + name, {'model': {'type': 'minecraft:model', 'model': B + name}})
    write(D + 'spellbeasts/loot_table/blocks/' + name, swap(load(D + 'spellbeasts/loot_table/blocks/black_log')))
    for tag in ('block/logs_that_burn', 'block/blocks_motion_no_leaves', 'item/logs_that_burn'): change(D + 'minecraft/tags/' + tag, lambda o: add(o['values'], 'spellbeasts:' + name))
def learn(name, items, recipes): write(D + 'spellbeasts/advancement/recipes/' + name, {'parent': 'minecraft:recipes/root', 'criteria': {'has_it': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': ['spellbeasts:' + n for n in items]}]}}},
    'rewards': {'recipes': ['spellbeasts:' + n for n in recipes]}})
like_black_log('bleached_log')

# The logs of the thorn trees: the bark of a bleached log, with a few teeny thorns on all four sides. Each is two flat pieces crossed at a slant, like grass.
# Few and small, and not drawn where a block covers that side, so that whole plains of these trees stay cheap.
def spikes():
    im = new(); p = im.load(); p[0, 0], p[1, 0] = SUN[0], hx('#D8C3A0'); p[0, 1] = hx('#C4AF8D')
    return im
spikes().save(A + 'textures/block/log_spikes.png')
SPIKES = ((2, 1, 0), (1, 1, 1))  # How long and wide, and where in the texture.
def spike(side, across, up, size):
    """One spike on this side of the log: two elements."""
    long, wide, v = SPIKES[size]; far = side in ('east', 'south'); a, b = (16, 16 + long) if far else (-long, 0); alongX = side in ('east', 'west')
    at = lambda out, y: [out, y, across] if alongX else [across, y, out]
    out, back = [0, v, long, v + wide], [long, v, 0, v + wide]
    faces = {'south': out if far else back, 'north': back if far else out} if alongX else {'west': out if far else back, 'east': back if far else out}
    return [{'from': at(a, up - wide / 2), 'to': at(b, up + wide / 2), 'rotation': {'origin': at(a, up), 'axis': 'x' if alongX else 'z', 'angle': angle}, 'shade_direction_override': 'up',
        'faces': {f: {'uv': uv, 'texture': '#spikes', 'cullface': side} for f, uv in faces.items()}} for angle in (45, -45)]
def thorny(seed):
    R = random.Random(seed); all = []
    for side in ('north', 'east', 'south', 'west'):
        taken = []
        for size in (0, 0, 1):
            for _ in range(80):
                x, y = R.randrange(2, 15), R.randrange(1, 16)
                if all_far(taken, x, y): taken.append((x, y)); all += spike(side, x, y, size); break
    return all
def all_far(taken, x, y): return all(abs(x - a) + abs(y - b) > 6 and abs(x - a) > 1 and abs(y - b) > 1 for a, b in taken)
for i in range(4):
    side = B + nth('bleached_log_side', i); end = B + 'bleached_log_top'
    cube = {'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': {f: {'texture': '#end' if f in ('up', 'down') else '#side', 'cullface': f} for f in ('down', 'up', 'north', 'south', 'west', 'east')}}
    write(A + 'models/block/' + nth('thorny_bleached_log', i), {'parent': 'minecraft:block/block', 'textures': {'particle': side, 'side': side, 'end': end, 'spikes': B + 'log_spikes'}, 'elements': [cube] + thorny(30 + i)})
like_black_log('thorny_bleached_log'); craft('thorny_bleached_log', ['spellbeasts:bleached_log', 'spellbeasts:bramble'], 'thorny_bleached_log', 1)
learn('thorny_bleached_log', ['thorny_bleached_log', 'bramble'], ['thorny_bleached_log'])

# Leaves one can look through, nearly as much as through the game's own oak: the drawing stays, but its gaps grow into the shade around them.
def airy(im, gaps=72):
    p = im.load(); every = [(x, y) for y in range(16) for x in range(16)]; light = lambda c: sum(p[c][:3]); is_gap = lambda x, y: p[x % 16, y % 16][3] == 0
    while sum(is_gap(*c) for c in every) < gaps:
        beside = lambda x, y: sum(is_gap(x + i, y + j) for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        x, y = min((c for c in every if not is_gap(*c)), key=lambda c: (light(c) - 45 * min(2, beside(*c)), (c[0] * 7 + c[1] * 11) % 17)); p[x, y] = (0, 0, 0, 0)
    return im
for leaf in ('crimson_leaves', 'golden_leaves', 'page_leaves'):
    for i in range(4): f = A + f'textures/block/{nth(leaf, i)}.png'; airy(Image.open(f).convert('RGBA')).save(f)

W = D + 'spellbeasts/worldgen/'
def placed(name, feature, rarity=0, count=0, more=(), heightmap='WORLD_SURFACE_WG'):
    write(W + 'placed_feature/' + name, {'feature': feature, 'placement': [*([{'type': 'minecraft:rarity_filter', 'chance': rarity}] if rarity else []), *([{'type': 'minecraft:count', 'count': count}] if count else []),
        {'type': 'minecraft:in_square'}, {'type': 'minecraft:heightmap', 'heightmap': heightmap}, {'type': 'minecraft:biome'}, *more]})
def landmark(kind, name, spacing=0, **where): write(W + 'feature/' + kind, {'type': 'spellbeasts:landmark', 'kind': kind, **({'spacing': spacing} if spacing else {})}); placed(name, 'spellbeasts:' + kind, **where)
landmark('cracked_earth', 'cracked_earth', spacing=8)
landmark('ribs', 'ribs', rarity=60)
landmark('thorn_tree', 'thorn_trees', rarity=6)
landmark('frozen_pool', 'frozen_pools', rarity=2)
landmark('ice_clump', 'ice_clumps', rarity=2)
landmark('snow', 'snow_patches', rarity=2)
landmark('lava_pool', 'lava_pools', rarity=3)
landmark('lava_crack', 'lava_cracks', rarity=4)
landmark('magma_crack', 'magma_cracks', rarity=2)
landmark('dead_tree', 'dead_lake_trees', rarity=2)
# Plants in loose groups, like berry bushes: no two of them touch, not even at a corner, so they never stand in a row.
def groups(name, plant, tries, spread, **often):
    alone = [{'type': 'minecraft:matching_blocks', 'offset': [x, y, z], 'blocks': 'spellbeasts:' + plant} for y in (-1, 0, 1) for x in (-1, 0, 1) for z in (-1, 0, 1) if x or z]
    wide = lambda n: {'type': 'minecraft:trapezoid', 'min': -n, 'max': n, 'plateau': 0}
    placed(name, 'spellbeasts:' + name, heightmap='MOTION_BLOCKING_NO_LEAVES', more=[{'type': 'minecraft:count', 'count': tries}, {'type': 'minecraft:offset', 'x': wide(spread), 'y': wide(2), 'z': wide(spread)},
        {'type': 'minecraft:block_predicate_filter', 'predicate': {'type': 'minecraft:all_of', 'predicates': [{'type': 'minecraft:matching_block_tag', 'tag': 'minecraft:air'}, {'type': 'minecraft:would_survive', 'state': 'spellbeasts:page_grass'},
            {'type': 'minecraft:not', 'predicate': {'type': 'minecraft:any_of', 'predicates': alone}}]}}], **often)
groups('brambles', 'bramble', 14, 5, rarity=2); groups('few_brambles', 'bramble', 12, 5, rarity=4); groups('poison_caps', 'poison_cap', 9, 7, rarity=2)
# Fewer reeds on the shore and fewer pads on the oil.
def thin(name, places, tries):
    def f(o): a = [q for q in o['placement'] if q['type'] == 'minecraft:count']; a[0]['count'], a[1]['count'] = places, tries
    change(W + 'placed_feature/' + name, f)
thin('quill_reeds', 9, 8); thin('red_lily_pads', 1, 7)
write(W + 'feature/boulder', {'type': 'spellbeasts:landmark', 'kind': 'boulder'})
# Reeds stand on the beach of the oil and nowhere else.
def on_mud(o):
    all_of = o['placement'][-1]['predicate']['predicates']; all_of[:] = [p for p in all_of if p.get('blocks') != 'minecraft:mud'] + [{'type': 'minecraft:matching_blocks', 'offset': [0, -1, 0], 'blocks': 'minecraft:mud'}]
change(W + 'placed_feature/quill_reeds', on_mud)
def rarer(o):
    for v in o['variants']['']: v['weight'] = 1 if v['model'].endswith('blossom') else 7
change(A + 'blockstates/red_lily_pad', rarer)
def golden(o): o['trunk_provider']['id'] = 'spellbeasts:thorny_bleached_log'; o['decorators'] = [d for d in o['decorators'] if d['type'] != 'spellbeasts:thorny_ends'] + [{'type': 'spellbeasts:thorny_ends'}]
change(W + 'feature/golden_tree_flat', golden)
change(W + 'feature/golden_bush', lambda o: o['trunk_provider'].update(id='spellbeasts:bleached_log'))
# The giant trees: two blocks thick, like in a jungle.
tree = json.load(open(W + 'feature/crimson_tree_grand.json'))
tree['trunk_placer'] = {'type': 'minecraft:mega_jungle_trunk_placer', 'base_height': 14, 'height_rand_a': 3, 'height_rand_b': 9}
tree['foliage_placer'] = {'type': 'minecraft:jungle_foliage_placer', 'height': 2, 'offset': 0, 'radius': 2}
tree['minimum_size'] = {'type': 'minecraft:two_layers_feature_size', 'lower_size': 1, 'upper_size': 2}
tree['decorators'][0].update(radius=7, tries=110)
write(W + 'feature/crimson_tree_giant', tree)
placed('giant_trees', 'spellbeasts:crimson_tree_giant', rarity=2, heightmap='OCEAN_FLOOR', more=[{'type': 'minecraft:block_predicate_filter', 'predicate': {'type': 'minecraft:would_survive', 'state': 'spellbeasts:crimson_sapling'}}])
mushroom = {'type': 'minecraft:huge_red_mushroom', 'can_place_on': {'type': 'minecraft:matching_blocks', 'blocks': ['minecraft:mud', 'spellbeasts:paper_turf']}}
sides = lambda **o: {k: o.get(k, 'true') for k in ('down', 'east', 'north', 'south', 'up', 'west')}
mushroom['cap_provider'] = {'id': 'minecraft:red_mushroom_block', 'properties': sides(down='false')}; mushroom['stem_provider'] = {'id': 'minecraft:mushroom_stem', 'properties': sides(down='false', up='false')}
write(W + 'feature/giant_mushroom', mushroom)
placed('giant_mushrooms', 'spellbeasts:giant_mushroom', rarity=5, more=[{'type': 'minecraft:block_predicate_filter', 'predicate': {'type': 'minecraft:matching_blocks', 'offset': [0, -1, 0], 'blocks': ['minecraft:mud', 'spellbeasts:paper_turf']}}])
# Ground first, trees next, and snow last.
for biome, ground, first, last in (('golden_plains', ['cracked_earth', 'ribs'], ['thorn_trees'], []), ('paper_forest', [], ['giant_trees'], []), ('blank_page', ['frozen_pools'], [], ['ice_clumps', 'snow_patches']),
        ('black_spires', ['lava_pools', 'lava_cracks', 'magma_cracks'], [], []), ('ink_fen', [], ['dead_lake_trees', 'giant_mushrooms'], [])):
    def put(o):
        s = lambda l: ['spellbeasts:' + n for n in l]; f = o['features']; old = lambda l: [n for n in l if n not in s(ground + first + last)]
        f[4] = old(f[4]) + s(ground); f[9] = s(first) + old(f[9]) + s(last)
    change(W + 'biome/' + biome, put)
def shore(o):
    for rule in o['sequence']:
        if rule.get('if_true', {}).get('biome_is') == 'spellbeasts:ink_fen': rule['then_run']['then_run']['result_state'] = 'minecraft:mud'; rule['then_run']['if_true']['invert']['anchor']['absolute'] = 41
change(W + 'material_rule/bookwild_top', shore)
# The ground: red moss under the red trees, and mostly bare black rock in the spires, with moss in patches.
def ground(o):
    for rule in o['sequence']:
        place = rule.get('if_true', {}).get('biome_is')
        if place == 'spellbeasts:black_spires': rule['then_run']['sequence'][1]['if_true']['min_threshold'] = 0.12
change(W + 'material_rule/bookwild_top', ground)
# White stone deep in the rock, in patches as big as those of diorite. It shows in caves, but never on the surface or in the spires:
# below everything one walks on, and well below the beds of the lakes.
write(W + 'feature/pale_stone_patch', {'type': 'minecraft:ore', 'discard_chance_on_air_exposure': 0.0, 'size': 64, 'targets': [{'state': 'spellbeasts:pale_stone', 'target': {'predicate_type': 'minecraft:block_match', 'block': 'spellbeasts:pressed_paper'}}]})
write(W + 'placed_feature/pale_stone_deep', {'feature': 'spellbeasts:pale_stone_patch', 'placement': [{'type': 'minecraft:count', 'count': 1}, {'type': 'minecraft:in_square'},
    {'type': 'minecraft:height_range', 'height': {'type': 'minecraft:uniform', 'min_inclusive': {'absolute': 4}, 'max_inclusive': {'absolute': 30}}},
    {'type': 'minecraft:surface_relative_threshold_filter', 'heightmap': 'OCEAN_FLOOR_WG', 'max_inclusive': -10}, {'type': 'minecraft:biome'}]})
for place in ('black_spires', 'blank_page', 'golden_plains', 'ink_fen', 'paper_forest'):
    def stones(o):
        o['features'][6] = ['spellbeasts:pale_stone_deep']
        o['effects']['dry_foliage_color'] = '#8A5A34'  # Brown leaves, and not the olive that the game works out for this land.
        if place == 'paper_forest': o['features'][9] = ['spellbeasts:crimson_grass' if f == 'spellbeasts:golden_grass' else f for f in o['features'][9]]
    change(W + 'biome/' + place, stones)
# Fallen leaves: under each kind of tree twice as many in its own color as brown ones.
def litter(own, *trees):
    def f(o):
        size = {'height': 2, 'radius': 7, 'tries': 110} if o['trunk_placer']['type'] == 'minecraft:mega_jungle_trunk_placer' else {'height': 2, 'radius': 5, 'tries': 60}
        o['decorators'] = [d for d in o['decorators'] if d['type'] != 'minecraft:place_on_ground'] + [{'type': 'minecraft:place_on_ground', 'block_state_provider': {'type': 'minecraft:weighted', 'entries': [
            {'data': {'id': leaf, 'properties': {'facing': side, 'segment_amount': str(n)}}, 'weight': often} for leaf, often in ((own, 2), ('minecraft:leaf_litter', 1)) for side in ('north', 'east', 'south', 'west') for n in (1, 2, 3)]}, **size}]
    for tree in trees: change(W + 'feature/' + tree, f)
litter('spellbeasts:crimson_litter', *['crimson_tree' + kind for kind in ('', '_bare', '_big', '_flat', '_giant', '_grand', '_small')])
litter('spellbeasts:white_litter', 'white_tree_big', 'white_tree_grand')
litter('spellbeasts:golden_litter', 'golden_tree_flat')
# Trees right beside the oil are dead, whatever kind grows in that biome. Bushes stay off the mud.
for trees in ('fen_trees', 'forest_trees', 'giant_trees', 'plains_trees', 'spire_trees', 'white_grove_trees', 'dead_trees'):
    def mortal(o):
        if not isinstance(o['feature'], dict): o['feature'] = {'type': 'spellbeasts:living_or_dead_tree', 'living': o['feature']}
    change(W + 'placed_feature/' + trees, mortal)
off_mud = {'type': 'minecraft:block_predicate_filter', 'predicate': {'type': 'minecraft:not', 'predicate': {'type': 'minecraft:matching_blocks', 'offset': [0, -1, 0], 'blocks': 'minecraft:mud'}}}
change(W + 'placed_feature/golden_bushes', lambda o: add(o['placement'], off_mud))
# The White Grove: a cold, stony floor of snow, gravel, white ice and pits of powder snow. Only the ice flowers grow on it, and a little moss is left.
for noise in ('frost', 'grit'): write(W + 'noise/bookwild/' + noise, {'base_octave': -4, 'base_amplitude': 1.0, 'octave_count': 2})
def where(noise, low, high, block): return {'type': 'minecraft:condition', 'if_true': {'type': 'minecraft:noise_threshold', 'noise': 'spellbeasts:bookwild/' + noise, 'min_threshold': low, 'max_threshold': high}, 'then_run': block_of(block)}
def block_of(block): return {'type': 'minecraft:block', 'result_state': block}
def grove(*rules): return {'type': 'minecraft:condition', 'if_true': {'type': 'minecraft:biome', 'biome_is': 'spellbeasts:blank_page'}, 'then_run': {'type': 'minecraft:sequence', 'sequence': list(rules)}}
POWDER = where('frost', -3.0, -0.42, 'minecraft:powder_snow')
def is_grove(rule): return rule.get('if_true', {}) == grove()['if_true'] if isinstance(rule, dict) and isinstance(rule.get('if_true'), dict) else False
def cold_top(o):
    for rule in o['sequence']:
        if rule.get('if_true', {}).get('biome_is') == ['spellbeasts:blank_page', 'spellbeasts:paper_forest']: rule['if_true']['biome_is'] = 'spellbeasts:paper_forest'
    o['sequence'] = [grove(POWDER, where('frost', 0.42, 3.0, 'spellbeasts:white_ice'), where('patches', 0.55, 3.0, 'spellbeasts:crimson_moss'), where('grit', 0.25, 3.0, 'minecraft:gravel'),
        block_of('minecraft:snow_block'))] + [r for r in o['sequence'] if not is_grove(r)]
change(W + 'material_rule/bookwild_top', cold_top)
def cold_under(o):
    under = next(r for r in o['sequence'] if isinstance(r, dict) and r.get('if_true') == 'minecraft:under_floor')['then_run']
    under['sequence'] = [grove(POWDER, block_of('minecraft:gravel'))] + [r for r in under['sequence'] if not is_grove(r)]
change(W + 'material_rule/bookwild', cold_under)
def cold_biome(o):
    gone = ['spellbeasts:' + n for n in ('white_bushes', 'tall_ferns', 'poison_caps', 'few_brambles', 'crimson_grass')]
    o['features'][9] = [f for f in o['features'][9] if f not in gone]
change(W + 'biome/blank_page', cold_biome)
landmark('frozen_pool', 'frozen_pools'); landmark('ice_clump', 'ice_clumps')
FROZEN = ['minecraft:snow_block', 'minecraft:gravel', 'spellbeasts:white_ice']
write(D + 'spellbeasts/tags/block/frozen_ground', {'values': FROZEN})
def on_cold(o):
    for p in o['placement']:
        if p['type'] == 'minecraft:block_predicate_filter' and 'paper_sapling' in json.dumps(p): p['predicate'] = {'type': 'minecraft:matching_blocks', 'offset': [0, -1, 0], 'blocks': FROZEN[:2] + ['spellbeasts:crimson_moss', 'spellbeasts:paper_soil', 'minecraft:mud']}
for trees in ('white_grove_trees', 'fallen_white_trees'): change(W + 'placed_feature/' + trees, on_cold)
change(W + 'placed_feature/white_lilies', lambda o: [p['predicate']['predicates'][1].update(state='spellbeasts:white_lily') for p in o['placement'] if p['type'] == 'minecraft:block_predicate_filter'])
