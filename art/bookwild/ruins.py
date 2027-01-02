"""The stones of the ruins, dungeons and arenas, with everything the game needs to know about them. python3 ruins.py <repo>

The Archivists build with black bricks, cut from the land's own rock. The people before them used a pale stone, and carved runes
into it that still glow."""
import json, os, random, re, sys
from even import blur, light, pick
from pal import *

RES = sys.argv[1] + '/extended/src/main/resources/'
A, D, B = RES + 'assets/spellbeasts/', RES + 'data/spellbeasts/', 'spellbeasts:block/'
STONE = ramp('#231B19 #2E2523 #3A2F2C #463A36 #56483F')
PALE = ramp('#B3A694 #C9BDAA #D9CEBC #E5DBCA #F0E8DA')
BRASS = ramp('#5E3F16 #85601F #B0842B #D3A83F #EDCB6C')
RUNE = ramp('#8A1016 #B31A1B #D62A22 #EE4431 #FF7C58')

def write(path, o):
    if '/recipe/' in path: o = {'type': o['type'], 'show_notification': False, **o}  # No pop-up.
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, 'w').write(json.dumps(o, indent=2) + '\n')

def bricks(seed, cracked=False, colors=STONE):
    """Two rows of long bricks with a light upper and left edge."""
    R = random.Random(seed); im = new(); p = im.load()
    grain = shapes(colors, seed, [(3, 1), (2, 1), (4, 1)], .2, (2, 2, 2, 2, 1), 2, .1).load()
    for y in range(16):
        for x in range(16):
            row, at = y // 8, (x + 8 * (y // 8)) % 16
            if y % 8 == 7 or at == 15: p[x, y] = colors[0]
            elif y % 8 == 0 or at == 0: p[x, y] = colors[4 if R.random() < .35 else 3]
            elif y % 8 == 6 or at == 14: p[x, y] = colors[1]
            else: p[x, y] = grain[x, y]
    if cracked:
        for x, y in ((R.randrange(3, 7), 1), (R.randrange(10, 13), 9), (R.randrange(1, 4), 10)):
            for _ in range(7):
                p[x % 16, y % 16] = colors[0]
                if p[(x + 1) % 16, y % 16] != colors[0]: p[(x + 1) % 16, y % 16] = colors[3]
                if R.random() < .75: y += 1
                x += R.choice((-1, 0, 1))
    return im

def smooth(seed, colors=STONE):
    """One cut stone, or one sheet of metal, with an edge all around."""
    im = shapes(colors, seed, [(3, 1), (4, 1), (2, 2)], .2, (2, 2, 2, 3), 2, .15); p = im.load()
    for i in range(16):
        p[i, 0] = p[0, i] = colors[4 if i % 5 else 3]
        p[i, 15] = p[15, i] = colors[0]
    for i in range(1, 15): p[i, 14] = p[14, i] = colors[1]
    return im

def glow(seed): return shapes(RUNE, seed, [(2, 2), (3, 2), (2, 3), (1, 2)], .4, (2, 2, 3), 2, .4)

def full(name, tiles, turns=(0,)):
    names = [name + ('' if i == 0 else f'_{i + 1}') for i in range(len(tiles))]
    for n, im in zip(names, tiles):
        im.save(A + f'textures/block/{n}.png')
        write(A + f'models/block/{n}.json', dict(parent='minecraft:block/cube_all', textures=dict(all=B + n)))
    write(A + f'blockstates/{name}.json', dict(variants={'': [dict(model=B + n, **({'y': t} if t else {})) for n in names for t in turns]}))
    finish(name)

def finish(name, drop=None):
    write(A + f'items/{name}.json', dict(model=dict(type='minecraft:model', model=B + name)))
    entry = dict(type='minecraft:item', name='spellbeasts:' + name)
    if name.endswith('_slab'):
        entry['modifier'] = [dict(type='minecraft:set_count', condition=dict(type='minecraft:match_block', blocks='spellbeasts:' + name, state=dict(type='double')), count=2)]
    write(D + f'loot_table/blocks/{name}.json', dict(type='minecraft:block', pools=[dict(condition=dict(type='minecraft:survives_explosion'), entries=[entry], rolls=1)], random_sequence='spellbeasts:blocks/' + name))

def stairs(name, of):
    skin = dict(bottom=B + of, top=B + of, side=B + of)
    for kind, parent in (('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')):
        write(A + f'models/block/{name}{kind}.json', dict(parent='minecraft:block/' + parent, textures=skin))
    state = open(A + 'blockstates/shelf_stairs.json').read().replace('shelf_stairs', name)
    open(A + f'blockstates/{name}.json', 'w').write(state)
    finish(name); recipe(name, of, ['#  ', '## ', '###'], 4)

def slab(name, of):
    skin = dict(bottom=B + of, top=B + of, side=B + of)
    write(A + f'models/block/{name}.json', dict(parent='minecraft:block/slab', textures=skin))
    write(A + f'models/block/{name}_top.json', dict(parent='minecraft:block/slab_top', textures=skin))
    write(A + f'blockstates/{name}.json', dict(variants={'type=bottom': dict(model=B + name), 'type=double': dict(model=B + of), 'type=top': dict(model=B + name + '_top')}))
    finish(name); recipe(name, of, ['###'], 6)

def wall(name, of):
    skin = dict(wall=B + of)
    for kind, parent in (('_post', 'template_wall_post'), ('_side', 'template_wall_side'), ('_side_tall', 'template_wall_side_tall'), ('_inventory', 'wall_inventory')):
        write(A + f'models/block/{name}{kind}.json', dict(parent='minecraft:block/' + parent, textures=skin))
    parts = [dict(apply=dict(model=B + name + '_post'), when=dict(up='true'))]
    for height, model in (('low', '_side'), ('tall', '_side_tall')):
        for i, side in enumerate(('north', 'east', 'south', 'west')):
            parts.append(dict(apply=dict(model=B + name + model, uvlock=True, **({'y': 90 * i} if i else {})), when={side: height}))
    write(A + f'blockstates/{name}.json', dict(multipart=parts))
    finish(name); recipe(name, of, ['###', '###'], 6)
    write(A + f'items/{name}.json', dict(model=dict(type='minecraft:model', model=B + name + '_inventory')))

def edged(name, of, colors):
    """The picture of a polished stone for its button. A button only shows the middle of it, where the edge of the stone isn't, so it gets one there:
    light above and on the left, a little darker below and on the right, like polished blackstone."""
    im = Image.open(A + f'textures/block/{of}.png').convert('RGBA'); p = im.load()
    for x in range(5, 11): p[x, 6] = colors[3 if x == 8 else 4]; p[x, 9] = colors[1]
    for y in range(6, 10): p[5, y] = colors[4 if y < 8 else 3]; p[10, y] = colors[1]
    p[10, 6] = p[5, 9] = colors[2]
    im.save(A + f'textures/block/{name}.png')
    return name

def button(name, of, skin=None):
    for kind in ('', '_pressed', '_inventory'):
        write(A + f'models/block/{name}{kind}.json', dict(parent='minecraft:block/button' + kind, textures=dict(texture=B + (skin or of))))
    looks = {}
    for face, x in (('floor', 0), ('wall', 90), ('ceiling', 180)):
        for i, side in enumerate(('north', 'east', 'south', 'west')):
            y = (90 * i + (180 if face == 'ceiling' else 0)) % 360
            for on in ('false', 'true'):
                looks[f'face={face},facing={side},powered={on}'] = dict(model=B + name + ('_pressed' if on == 'true' else ''), **({'x': x} if x else {}), **({'y': y} if y else {}), **({'uvlock': True} if x == 90 else {}))
    write(A + f'blockstates/{name}.json', dict(variants=looks))
    finish(name); make(name, of, dict(type='minecraft:crafting_shapeless', category='redstone', ingredients=['spellbeasts:' + of], result=dict(id='spellbeasts:' + name)))
    write(A + f'items/{name}.json', dict(model=dict(type='minecraft:model', model=B + name + '_inventory')))

def plate(name, of):
    for kind, parent in (('', 'up'), ('_down', 'down')):
        write(A + f'models/block/{name}{kind}.json', dict(parent='minecraft:block/pressure_plate_' + parent, textures=dict(texture=B + of)))
    write(A + f'blockstates/{name}.json', dict(variants={'powered=false': dict(model=B + name), 'powered=true': dict(model=B + name + '_down')}))
    finish(name); recipe(name, of, ['##'], 1, 'redstone')

def make(file, of, how):
    """A recipe, and the advancement that shows it in the recipe book as soon as a player has the material."""
    write(D + f'recipe/{file}.json', how)
    write(D + f'advancement/recipes/{file}.json', dict(parent='minecraft:recipes/root', criteria=dict(has_it=dict(trigger='minecraft:inventory_changed', conditions=dict(items=[dict(items=['spellbeasts:' + of])]))), rewards=dict(recipes=['spellbeasts:' + file])))

def recipe(name, of, pattern, count, category='building'):
    make(name, of, dict(type='minecraft:crafting_shaped', category=category, key={'#': 'spellbeasts:' + of}, pattern=pattern, result=dict(id='spellbeasts:' + name, count=count)))

def cut(name, *stones, count=1):
    """In the stonecutter, out of any of these."""
    for of in stones:
        make(f'{name}_from_{of}_stonecutting', of, dict(type='minecraft:stonecutting', ingredient='spellbeasts:' + of, result=dict(id='spellbeasts:' + name, count=count)))

def smelt(name, of):
    make(name, of, dict(type='minecraft:smelting', category='blocks', cookingtime=200, experience=.1, ingredient='spellbeasts:' + of, result=dict(id='spellbeasts:' + name)))

def tag(path, *names):
    path = RES + 'data/minecraft/tags/' + path + '.json'
    old = json.load(open(path))['values'] if os.path.exists(path) else []
    write(path, dict(values=old + [n for n in ('spellbeasts:' + n for n in names) if n not in old]))

full('black_bricks', [bricks(s) for s in (3, 7, 11)])
full('cracked_black_bricks', [bricks(s, True) for s in (4, 8, 15)])
full('smooth_black_stone', [smooth(5)])
stairs('black_brick_stairs', 'black_bricks')
slab('black_brick_slab', 'black_bricks')
full('pale_stone', pick(lambda s: rock(PALE, s)), (0, 90, 180, 270))
stairs('pale_stone_stairs', 'pale_stone')
slab('pale_stone_slab', 'pale_stone')
full('pale_stone_bricks', [bricks(s, colors=PALE) for s in (3, 7, 11)])
full('cracked_pale_stone_bricks', [bricks(s, True, PALE) for s in (4, 8, 15)])
stairs('pale_stone_brick_stairs', 'pale_stone_bricks')
slab('pale_stone_brick_slab', 'pale_stone_bricks')
full('smooth_pale_stone', [smooth(5, PALE)])
stairs('smooth_pale_stone_stairs', 'smooth_pale_stone')
slab('smooth_pale_stone_slab', 'smooth_pale_stone')
wall('black_brick_wall', 'black_bricks')
wall('pale_stone_wall', 'pale_stone')
wall('pale_stone_brick_wall', 'pale_stone_bricks')
wall('smooth_pale_stone_wall', 'smooth_pale_stone')
# The rock of the land (its old name is pressed_paper) and the smooth black stone have all that the pale one has. Only what isn't made of
# bricks has a button and a pressure plate, like in the game itself.
for name, of in (('wild_rock', 'pressed_paper'), ('smooth_black_stone', 'smooth_black_stone')):
    stairs(name + '_stairs', of); slab(name + '_slab', of); wall(name + '_wall', of)
PLAIN = {'wild_rock': ['pressed_paper'], 'smooth_black_stone': ['smooth_black_stone', 'pressed_paper', 'black_bricks'],
         'pale_stone': ['pale_stone'], 'smooth_pale_stone': ['smooth_pale_stone', 'pale_stone', 'pale_stone_bricks']}
for name, stones in PLAIN.items():
    button(name + '_button', stones[0], edged(name + '_button', name, PALE if 'pale' in name else STONE) if name.startswith('smooth') else None); plate(name + '_pressure_plate', stones[0])
    cut(name + '_button', *stones); cut(name + '_pressure_plate', *stones)
for name in ('wild_rock', 'smooth_black_stone'):
    for shape, count in (('stairs', 1), ('slab', 2), ('wall', 1)): cut(name + '_' + shape, *PLAIN[name], count=count)
full('old_rune', pick(glow), (0, 90))
full('brass', [smooth(6, BRASS)])
recipe('black_bricks', 'pressed_paper', ['##', '##'], 4)
recipe('smooth_black_stone', 'black_bricks', ['##', '##'], 4)
# Everything comes from the Bookwild's own rock, which burns pale.
smelt('cracked_black_bricks', 'black_bricks')
smelt('pale_stone', 'pressed_paper')
cut('black_bricks', 'pressed_paper', 'smooth_black_stone')
cut('smooth_black_stone', 'pressed_paper', 'black_bricks')
cut('black_brick_stairs', 'pressed_paper', 'black_bricks', 'smooth_black_stone')
cut('black_brick_slab', 'pressed_paper', 'black_bricks', 'smooth_black_stone', count=2)
cut('black_brick_wall', 'pressed_paper', 'black_bricks', 'smooth_black_stone')
cut('pale_stone_stairs', 'pale_stone')
cut('pale_stone_wall', 'pale_stone')
cut('pale_stone_slab', 'pale_stone', count=2)
recipe('pale_stone_bricks', 'pale_stone', ['##', '##'], 4)
recipe('smooth_pale_stone', 'pale_stone_bricks', ['##', '##'], 4)
smelt('cracked_pale_stone_bricks', 'pale_stone_bricks')
cut('pale_stone_bricks', 'pale_stone', 'smooth_pale_stone')
cut('smooth_pale_stone', 'pale_stone', 'pale_stone_bricks')
for shape, count in (('stairs', 1), ('slab', 2), ('wall', 1)):
    cut('pale_stone_brick_' + shape, 'pale_stone', 'pale_stone_bricks', 'smooth_pale_stone', count=count)
    cut('smooth_pale_stone_' + shape, 'pale_stone', 'pale_stone_bricks', 'smooth_pale_stone', count=count)
# Brass has no recipe: nobody knows how to make it any more, so it is only found in the observatory.
make('old_rune', 'pale_stone', dict(type='minecraft:crafting_shapeless', category='building', ingredients=['spellbeasts:pale_stone', 'minecraft:glowstone_dust', 'minecraft:red_dye'], result=dict(id='spellbeasts:old_rune')))

FULL = 'black_bricks cracked_black_bricks smooth_black_stone pale_stone old_rune brass pale_stone_bricks cracked_pale_stone_bricks smooth_pale_stone'.split()
SHAPES = ('wild_rock', 'black_brick', 'smooth_black_stone', 'pale_stone', 'pale_stone_brick', 'smooth_pale_stone')
STAIRS, SLABS, WALLS = ([name + end for name in SHAPES] for end in ('_stairs', '_slab', '_wall'))
BUTTONS, PLATES = ([name + end for name in PLAIN] for end in ('_button', '_pressure_plate'))
tag('block/mineable/pickaxe', 'pressed_paper', *PLATES, *FULL, *STAIRS, *SLABS, *WALLS)
tag('block/blocks_motion_no_leaves', *FULL, *STAIRS, *SLABS, *WALLS)
for kind in ('block', 'item'):
    tag(kind + '/stairs', *STAIRS)
    tag(kind + '/slabs', *SLABS)
    tag(kind + '/walls', *WALLS)
    tag(kind + '/stone_buttons', *BUTTONS)
tag('block/stone_pressure_plates', *PLATES)
# The rock is the cobblestone of its land: furnaces, brewing stands and stone tools can be made of it.
tag('item/stone_crafting_materials', 'pressed_paper'); tag('item/stone_tool_materials', 'pressed_paper')
