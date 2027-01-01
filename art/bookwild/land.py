"""What makes each biome its own kind of land: white ice, and where the landmarks of LandmarkFeature stand.
PYTHONDONTWRITEBYTECODE=1 python3 art/bookwild/land.py <repo>"""
import json, random, sys
from pal import *
R = sys.argv[1] + '/extended/src/main/resources/'; A = R + 'assets/spellbeasts/'; D = R + 'data/'; B = 'spellbeasts:block/'
ICE = ramp('#A9C6E6 #C4DAF0 #DCEAF8 #EEF6FD #FFFFFF')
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
                c = tip[1] if i >= long - 2 else tip[0] if i >= long - 4 else BLACK[4 if k == 0 else 2]
                p[max(0, min(15, int(x) - wide // 2 + k)), 15 - i] = c
    return im
thorns().save(A + 'textures/block/thorns.png')
write(A + 'models/block/thorns', {'parent': 'minecraft:block/cross', 'textures': {'cross': B + 'thorns'}})
# The bramble on the ground: a low bush, in four shapes that stand a little beside the middle of their block.
def bush(seed):
    """Arching black canes that bend back to the ground, with pale thorns, small dark red leaves and a few berries."""
    R = random.Random(seed); im = new(); p = im.load(); canes = []
    def dot(x, y, c, over=True):
        if 0 <= x < 16 and 0 <= y < 16 and (over or p[x, y][3] == 0): p[x, y] = c
    for end, high in ((-7, 7), (7, 8), (-4, 11), (4, 12), (R.choice((-2, 2)), 9)):
        end += R.choice((0, 0, 1 if end < 0 else -1)); high += R.choice((-1, 0, 1)); cane = []
        for i in range(41):
            t = i / 40; x = 7.5 + end * t ** .8; y = 15 - high * (1 - (1 - min(1, t * 1.55)) ** 2) + max(0, t - .62) ** 2 * 22
            c = (int(round(x)), int(round(y)))
            if c not in cane: cane.append(c)
        canes.append(cane)
    for cane in canes:
        for i, (x, y) in enumerate(cane): dot(x, y, BLACK[2 if i < len(cane) * .6 else 3])
    for cane in canes:
        for i in range(3 + R.randrange(2), len(cane), 4):
            x, y = cane[i]; side = R.choice((-1, 1))
            if y < 14: dot(x + side, y - 1, hx('#CDBB9C') if R.random() < .6 else hx('#8F7F6B'), False)
    leaf = [CRIMSON[0], CRIMSON[1], CRIMSON[2]]
    for cane in canes:
        for i in range(4, len(cane), 3):
            x, y = cane[i]
            if R.random() < .8 and y < 14:
                d = R.choice((-1, 1)); dot(x, y + 1, leaf[0], False); dot(x + d, y + 1, leaf[1]); dot(x + d, y, leaf[2] if R.random() < .6 else leaf[1], False); dot(x + 2 * d, y + 1, leaf[0], False)
    for x, y in R.sample([c for cane in canes for c in cane[len(cane) // 2:] if 1 < c[0] < 14 and c[1] < 12], 2):
        dot(x, y + 1, hx('#E0B04A')); dot(x, y + 2, hx('#9A6420'))
    for x in range(6, 10): dot(x, 15, BLACK[1])
    return im
def cross(name, texture, dx, dz):
    side = lambda a, b: {'from': [a[0] + dx, 0, a[1] + dz], 'to': [b[0] + dx, 16, b[1] + dz], 'rotation': {'origin': [8 + dx, 8, 8 + dz], 'axis': 'y', 'angle': 45, 'rescale': True}, 'shade': False,
        'faces': {f: {'uv': [0, 0, 16, 16], 'texture': '#cross'} for f in (('north', 'south') if a[1] == b[1] else ('west', 'east'))}}
    write(A + 'models/block/' + name, {'ambientocclusion': False, 'textures': {'particle': B + texture, 'cross': B + texture}, 'elements': [side((.8, 8), (15.2, 8)), side((8, .8), (8, 15.2))]})
bushes = []
for i, (seed, dx, dz) in enumerate(((0, -2.5, 1.5), (4, 2, 3), (8, 3, -2), (10, -1.5, -3))):
    k = 'bramble' + (f'_{i + 1}' if i else ''); bush(seed).save(A + f'textures/block/{k}.png'); cross(k, k, dx, dz)
    bushes += [{'model': B + k, **({'y': y} if y else {})} for y in (0, 90, 180, 270)]
write(A + 'blockstates/bramble', {'variants': {'facing=up': bushes, 'facing=down': {'model': B + 'thorns', 'x': 180}, 'facing=north': {'model': B + 'thorns', 'x': 90},
    'facing=east': {'model': B + 'thorns', 'x': 90, 'y': 90}, 'facing=south': {'model': B + 'thorns', 'x': 90, 'y': 180}, 'facing=west': {'model': B + 'thorns', 'x': 90, 'y': 270}}})

# The logs of the thorn trees: the bark of a black log, with a few teeny thorns on all four sides. Each is two flat pieces crossed at a slant, like grass.
# Few and small, and not drawn where a block covers that side, so that whole plains of these trees stay cheap.
def spikes():
    im = new(); p = im.load(); p[0, 0], p[1, 0] = hx('#7D6B59'), hx('#C4AF8D'); p[0, 1] = hx('#9A876C')
    return im
spikes().save(A + 'textures/block/log_spikes.png')
SPIKES = ((2, 1, 0), (1, 1, 1))  # How long and wide, and where in the texture.
def spike(side, across, up, size):
    """One spike on this side of the log: two elements."""
    long, wide, v = SPIKES[size]; far = side in ('east', 'south'); a, b = (16, 16 + long) if far else (-long, 0); alongX = side in ('east', 'west')
    at = lambda out, y: [out, y, across] if alongX else [across, y, out]
    out, back = [0, v, long, v + wide], [long, v, 0, v + wide]
    faces = {'south': out if far else back, 'north': back if far else out} if alongX else {'west': out if far else back, 'east': back if far else out}
    return [{'from': at(a, up - wide / 2), 'to': at(b, up + wide / 2), 'rotation': {'origin': at(a, up), 'axis': 'x' if alongX else 'z', 'angle': angle}, 'shade': False,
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
def nth(n, i): return n + (f'_{i + 1}' if i else '')
for i in range(4):
    side = B + nth('black_log_side', i); end = B + 'black_log_top'
    cube = {'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': {f: {'texture': '#end' if f in ('up', 'down') else '#side', 'cullface': f} for f in ('down', 'up', 'north', 'south', 'west', 'east')}}
    write(A + 'models/block/' + nth('thorny_black_log', i), {'parent': 'minecraft:block/block', 'textures': {'particle': side, 'side': side, 'end': end, 'spikes': B + 'log_spikes'}, 'elements': [cube] + thorny(30 + i)})
logs = json.load(open(A + 'blockstates/black_log.json')); write(A + 'blockstates/thorny_black_log', json.loads(json.dumps(logs).replace('block/black_log', 'block/thorny_black_log')))
write(A + 'items/thorny_black_log', {'model': {'type': 'minecraft:model', 'model': B + 'thorny_black_log'}})
loot = json.load(open(D + 'spellbeasts/loot_table/blocks/black_log.json')); write(D + 'spellbeasts/loot_table/blocks/thorny_black_log', json.loads(json.dumps(loot).replace('black_log', 'thorny_black_log')))
for tag in ('block/logs_that_burn', 'block/blocks_motion_no_leaves', 'item/logs_that_burn'): change(D + 'minecraft/tags/' + tag, lambda o: add(o['values'], 'spellbeasts:thorny_black_log'))
craft('thorny_black_log', ['spellbeasts:black_log', 'spellbeasts:bramble'], 'thorny_black_log', 1)
planks = json.load(open(D + 'spellbeasts/recipe/shelf_planks.json')); write(D + 'spellbeasts/recipe/shelf_planks_from_thorny_black_log', {**planks, 'ingredients': ['spellbeasts:thorny_black_log']})
write(D + 'spellbeasts/advancement/recipes/thorny_black_log', {'parent': 'minecraft:recipes/root', 'criteria': {'has_it': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': ['spellbeasts:thorny_black_log', 'spellbeasts:bramble']}]}}},
    'rewards': {'recipes': ['spellbeasts:thorny_black_log', 'spellbeasts:shelf_planks_from_thorny_black_log']}})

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
thin('quill_reeds', 4, 6); thin('red_lily_pads', 1, 7)
def rarer(o):
    for v in o['variants']['']: v['weight'] = 1 if v['model'].endswith('blossom') else 7
change(A + 'blockstates/red_lily_pad', rarer)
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
for biome, ground, first, last in (('golden_plains', ['cracked_earth', 'ribs'], ['thorn_trees'], []), ('paper_forest', [], ['giant_trees'], []), ('blank_page', ['frozen_pools'], ['ice_clumps'], ['snow_patches']),
        ('black_spires', ['lava_pools', 'lava_cracks', 'magma_cracks'], [], []), ('ink_fen', [], ['dead_lake_trees', 'giant_mushrooms'], [])):
    def put(o):
        s = lambda l: ['spellbeasts:' + n for n in l]; f = o['features']; old = lambda l: [n for n in l if n not in s(ground + first + last)]
        f[4] = old(f[4]) + s(ground); f[9] = s(first) + old(f[9]) + s(last)
    change(W + 'biome/' + biome, put)
def shore(o):
    for rule in o['sequence']:
        if rule.get('if_true', {}).get('biome_is') == 'spellbeasts:ink_fen': rule['then_run']['then_run']['result_state'] = 'minecraft:mud'; rule['then_run']['if_true']['invert']['anchor']['absolute'] = 41
change(W + 'material_rule/bookwild_top', shore)
