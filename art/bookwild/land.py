"""What makes each biome its own kind of land: white ice, and where the landmarks of LandmarkFeature stand.
PYTHONDONTWRITEBYTECODE=1 python3 art/bookwild/land.py <repo>"""
import json, random, sys
from pal import *
R = sys.argv[1] + '/extended/src/main/resources/'; A = R + 'assets/spellbeasts/'; D = R + 'data/'; B = 'spellbeasts:block/'
ICE = ramp('#B4AEA9 #CFCAC5 #E2DEDA #F0EDEA #FFFFFF')
def write(path, o): open(path + '.json', 'w').write(json.dumps(o, indent=2, ensure_ascii=False) + '\n')
def change(path, f): o = json.load(open(path + '.json')); f(o); write(path, o)
def add(values, *new): values += [n for n in new if n not in values]

# White ice: smooth, with a few slanting glints. Several tiles, so that no glint repeats in rows.
def ice(seed):
    r = random.Random(seed); im = shapes(ICE, seed, [(5, 3), (6, 2), (4, 4)], .15, (2, 2, 3), 2, .15); p = im.load()
    for _ in range(3):
        x, y = r.randrange(16), r.randrange(16)
        for i in range(r.randint(2, 5)): p[(x + i) % 16, (y - i) % 16] = ICE[4]
    return im
tiles = even(ice, 4)
for i, t in enumerate(tiles):
    k = 'white_ice' + (f'_{i + 1}' if i else ''); t.save(A + f'textures/block/{k}.png'); write(A + 'models/block/' + k, {'parent': 'minecraft:block/cube_all', 'textures': {'all': B + k}})
write(A + 'blockstates/white_ice', {'variants': {'': [{'model': B + 'white_ice' + (f'_{i + 1}' if i else ''), **({'y': y} if y else {})} for i in range(4) for y in (0, 90, 180, 270)]}})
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
write(A + 'blockstates/bramble', {'variants': {'facing=up': {'model': B + 'bramble'}, 'facing=down': {'model': B + 'thorns', 'x': 180}, 'facing=north': {'model': B + 'thorns', 'x': 90},
    'facing=east': {'model': B + 'thorns', 'x': 90, 'y': 90}, 'facing=south': {'model': B + 'thorns', 'x': 90, 'y': 180}, 'facing=west': {'model': B + 'thorns', 'x': 90, 'y': 270}}})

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
landmark('dead_tree', 'dead_lake_trees', rarity=4)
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
