"""Fallen leaves in the colours of our trees: python3 litter.py <repo> <game's client jar>

They are the game's own leaf litter in every way. Only the colour is ours, and the client gives it to them: see
BookwildClientModule. So there are no pictures here, only the files that the game needs for each block."""
import json, os, sys, zipfile

RES = sys.argv[1] + '/extended/src/main/resources/'
game = zipfile.ZipFile(sys.argv[2])
COLORS = dict(crimson=0xD23A33, white=0xFFFBF4, golden=0xF2B93C)  # The same as in BookwildClientModule.

def write(path, text):
    os.makedirs(os.path.dirname(RES + path), exist_ok=True)
    open(RES + path, 'w').write(json.dumps(text, indent=2) + '\n')

def read(path): return json.loads(game.read(path))

write('assets/spellbeasts/models/item/litter.json', dict(parent='minecraft:item/generated', textures=dict(layer0='minecraft:block/leaf_litter')))
for name, color in COLORS.items():
    name += '_litter'
    write(f'assets/spellbeasts/blockstates/{name}.json', read('assets/minecraft/blockstates/leaf_litter.json'))
    write(f'assets/spellbeasts/items/{name}.json', dict(model=dict(type='minecraft:model', model='spellbeasts:item/litter', tints=[dict(type='minecraft:constant', value=color - 0x1000000)])))
    drops = game.read('data/minecraft/loot_table/blocks/leaf_litter.json').decode()
    write(f'data/spellbeasts/loot_table/blocks/{name}.json', json.loads(drops.replace('minecraft:leaf_litter', 'spellbeasts:' + name).replace('minecraft:blocks/leaf_litter', 'spellbeasts:blocks/' + name)))
for tag in ('inside_step_sound_blocks', 'replaceable', 'replaceable_by_mushrooms', 'replaceable_by_trees', 'washed_away_by_fluids'):
    path = f'data/minecraft/tags/block/{tag}.json'
    values = json.load(open(RES + path))['values'] if os.path.exists(RES + path) else []
    write(path, dict(values=values + [n for n in (f'spellbeasts:{c}_litter' for c in COLORS) if n not in values]))
