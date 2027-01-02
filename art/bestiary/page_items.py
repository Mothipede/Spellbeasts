"""
Draws the lore pages as items: the same torn page with a wax seal, each with a small drawing of what it tells about.

    python3 art/bestiary/page_items.py
"""
import json
import os

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
COLOURS = {'#': (74, 56, 42), 'i': (134, 138, 144), 'y': (236, 184, 64), 'r': (160, 46, 42), 'b': (150, 106, 52), 'w': (255, 255, 255), 's': (150, 140, 128), 'd': (110, 88, 128)}
PAPER = (240, 232, 208)

# Eight pixels wide and seven high, above two lines of writing.
DRAWINGS = {
    'base': {
        # The mask in its hood, a tent, a door with light behind it, and the key of the Keymaster.
        '1': ['.######.', '##iiii##', '#iiiiii#', '#yyyyyy#', '#iiiiii#', '##iiii##', '#.####.#'],
        '2': ['...##...', '..#rr#..', '..#rr#..', '.#rrrr#.', '.#r##r#.', '#rr##rr#', '#rr##rr#'],
        '3': ['.bbbbbb.', 'bb####bb', 'b#yyyy#b', 'b#yyyy#b', 'b#yyyy#b', 'b#yyyy#b', 'b#yyyy#b'],
        '4': ['........', '.###....', '#yyy####', '#y#yyyyy', '#yyy#y#y', '.###.#.#', '........'],
    },
    'extended': {
        # The ring of the portal with its light, and a lock on each side.
        'portal': ['###ii###', '#rrrrrr#', '#ryyyyr#', 'iryyyyri', '#ryyyyr#', '#rrrrrr#', '###ii###'],
        'those_in_white': ['..####..', '.#wwww#.', '.#w##w#.', '.#wwww#.', '#wwwwww#', '#wwwwww#', '#wwwwww#'],
        'ruins': ['###.....', '.ss.....', '.##..#..', '.ss.###.', '.##..ss#', '.ss#.##.', '########'],
        'arenas': ['.#.##.#.', '#......#', '...rr...', '#.rrrr.#', '...rr...', '#......#', '.#.##.#.'],
        'temple': ['...##...', '...rr...', '..####..', '..ssss..', '.######.', '.ssssss.', '########'],
        'prayer': ['.######.', '#sssrss#', '#srsrrs#', '#ssrrss#', '#sssrss#', '#sssrss#', '########'],
    },
}


def main():
    look = Image.new('RGBA', (10 * 18, 18), (139, 139, 139, 255))
    at = 0
    for mod, drawings in DRAWINGS.items():
        assets = f'{ROOT}/{mod}/src/main/resources/assets/spellbeasts'
        blank = Image.open(f'{ROOT}/base/src/main/resources/assets/spellbeasts/textures/item/lore_page.png').convert('RGBA')
        for x in range(4, 12):
            for y in range(2, 10):
                blank.putpixel((x, y), (*PAPER, 255))
        for folder in ('textures/item', 'models/item', 'items'):
            os.makedirs(f'{assets}/{folder}/lore_page', exist_ok=True)
        for name, rows in drawings.items():
            page = blank.copy()
            for y, row in enumerate(rows):
                for x, c in enumerate(row):
                    if c != '.':
                        page.putpixel((4 + x, 2 + y), (*COLOURS[c], 255))
            page.save(f'{assets}/textures/item/lore_page/{name}.png')
            model = f'spellbeasts:item/lore_page/{name}'
            for folder, content in (('models/item', {'parent': 'minecraft:item/generated', 'textures': {'layer0': model}}),
                                    ('items', {'model': {'type': 'minecraft:model', 'model': model}})):
                with open(f'{assets}/{folder}/lore_page/{name}.json', 'w') as out:
                    json.dump(content, out, indent=2)
                    out.write('\n')
            look.alpha_composite(page, (at * 18 + 1, 1))
            at += 1
    os.makedirs(f'{ROOT}/build/art', exist_ok=True)
    look.resize((look.width * 10, look.height * 10), 0).save(f'{ROOT}/build/art/lore_pages.png')


if __name__ == '__main__':
    main()
