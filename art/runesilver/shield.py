"""Paints the runesilver shield and writes its models.   python3 art/runesilver/shield.py   (needs Pillow)

The shield is as big as the game's own, so that it covers the same when it is raised. Its left half is drawn below with letters, the right
half is the same the other way round, and the light comes from the top left. Capital letters stand out from the shield by a pixel."""
import json
import sys
from pathlib import Path
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'bookwild'))
import runeroot  # noqa: E402

ASSETS = Path(__file__).resolve().parents[2] / 'extended/src/main/resources/assets/spellbeasts'
# m runesilver, w dark wood, o root, r red. Light, middle and shadow.
COLORS = {
    'm': ('FFFFFF', 'E7E2E0', 'A99FA0'),
    'w': ('603432', '4F2A2A', '3A1E1F'),
    'o': ('A98468', '8A684F', '5E4033'),
    'r': ('E99BA1', 'C65B66', '96333F'),
}
LOOKS = {
    'root on planks': '''
mmmmmm
mrmmmm
mmwwww
mwwwww
mwwwww
mwwwww
mwwwww
mwwwww
mwwwww
mwwwww
mwwwww
mwwwww
mwwwww
mwwwww
mwwwww
mwwwww
mwwwww
mwwwww
mwwwww
mmwwww
mrmmmm
mmmmmm''',
    'silver in a frame of root': '''
.ooooo
oommmm
ommmmm
ommrrr
ommrmm
ommrmm
ommrmm
ommrmm
ommrmm
ommrmR
ommrRR
ommrRR
ommrmR
ommrmm
ommrmm
ommrmm
oommrm
.ommmr
.oommm
..oomm
...oom
....oo''',
    'roots from a boss': '''
..mmmm
.mmwwm
mmwowm
mwwowm
mwoowm
mwowwm
mwoowm
mwwoom
mwwwMM
mmmMMM
mmmMRR
mmmMRR
mmmMMM
mwwwMM
mwwoom
mwoowm
mwowwm
mwoowm
mwwowm
mmwowm
.mmwwm
..mmmm''',
}
# Roots that don't fit in letters: lines of (x, y, width), as in runeroot.py.
STRANDS = {'root on planks': [[(6, 21, 3), (5.2, 17, 3.4), (6.8, 12, 3.2), (5.6, 7.5, 2.4), (6.4, 4.5, 1.6), (6, 2.5, .9)], [(5.4, 16.5, 2), (3, 14.5, 1.3), (2.5, 11.5, .9)],
                              [(6.8, 12.5, 2), (9.2, 10, 1.3), (9.5, 7, .9)], [(5.8, 8.5, 1.6), (3.4, 6.5, 1.1), (3.2, 4, .9)], [(5.4, 18, 1.8), (8.6, 16.5, 1.1), (9.5, 14, .9)]]}
LOOK = 'root on planks'
WIDTH, HEIGHT, SHEET = 12, 22, 32


def color(code):
    return tuple(bytes.fromhex(code)) + (255,)


def letters(look):
    return {(x, y): letter for y, half in enumerate(LOOKS[look].split()) for x, letter in enumerate(half + half[::-1]) if letter != '.'}


def root(look):
    """The painter of the runeroot only does 16 rows, so this is the upper part and the lower part."""
    light = {}
    for down in (0, HEIGHT - 16):
        light |= {(x, y + down): shade for (x, y), shade in runeroot.wood([[(x, y - down, width) for x, y, width in strand] for strand in STRANDS.get(look, [])]).items()}
    return light


def paint(look):
    """The front lies at the top left of the sheet, the back beside it, and the handle beside that."""
    front = letters(look)
    sheet = Image.new('RGBA', (SHEET, SHEET))
    for (x, y), letter in front.items():
        material = letter.lower()

        def differs(dx, dy):
            return front.get((x + dx, y + dy), '.').lower() != material
        lit, shaded = differs(-1, 0) or differs(0, -1), differs(1, 0) or differs(0, 1)
        if material == 'w':
            # Planks, with the shadow of what lies on them.
            shade = 2 if differs(-1, 0) or differs(0, -1) else x % 3 // 2
        else:
            shade = 1 if lit == shaded else 0 if lit else 2
        sheet.putpixel((x, y), color(COLORS[material][shade]))
        rim = any((x + dx, y + dy) not in front for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)))
        sheet.putpixel((WIDTH * 2 - 1 - x, y), color(COLORS['m'][2] if rim else COLORS['w'][1 + (x % 3 == 2)]))
    for (x, y), shade in root(look).items():
        sheet.putpixel((x, y), runeroot.WOOD[shade] + (255,))
        if (x + 1, y) not in root(look) and front[x + 1, y] == 'w':
            sheet.putpixel((x + 1, y), color('231012'))
    for x in range(8):
        for y in range(6):
            sheet.putpixel((WIDTH * 2 + x, y), color(COLORS['o'][2 if y in (0, 5) else 1]))
    return sheet


def uv(x0, y0, x1, y1):
    return [value * 16 / SHEET for value in (x0, y0, x1, y1)]


def box(x0, y0, x1, y1, back, front, sides):
    """Part of the shield between two pixels of its front. The edges have the colours of the pixels beside them."""
    left, top = x0 - WIDTH / 2, HEIGHT / 2 - y0
    faces = {'south': uv(x0, y0, x1, y1), 'north': uv(2 * WIDTH - x1, y0, 2 * WIDTH - x0, y1), 'west': uv(x0, y0, x0 + 1, y1), 'east': uv(x1 - 1, y0, x1, y1),
             'up': uv(x0, y0, x1, y0 + 1), 'down': uv(x0, y1 - 1, x1, y1)}
    return {'from': [left, HEIGHT / 2 - y1, back], 'to': [left + x1 - x0, top, front], 'faces': {face: {'uv': faces[face], 'texture': '#shield'} for face in faces if face in sides}}


def boxes(pixels, back, front, sides):
    """Boxes that fill these pixels: rows below each other that are as wide are one box."""
    runs, made = {}, []
    for y in range(HEIGHT + 1):
        row = [x for x in range(WIDTH) if (x, y) in pixels]
        here = {(x, next(end for end in range(x, WIDTH + 1) if end not in row)) for x in row if x - 1 not in row}
        made += [box(x0, start, x1, y, back, front, sides) for (x0, x1), start in runs.items() if (x0, x1) not in here]
        runs = {run: runs.get(run, y) for run in here}
    return made


def model(look, texture):
    front = letters(look)
    handle = {'from': [-1, -3, -5], 'to': [1, 3, 1], 'faces': {face: {'uv': uv(24, 0, 24 + width, height), 'texture': '#shield'}
              for face, width, height in (('north', 2, 6), ('east', 6, 6), ('west', 6, 6), ('up', 2, 6), ('down', 2, 6))}}
    everywhere = ('south', 'north', 'west', 'east', 'up', 'down')
    return {'parent': 'minecraft:item/shield', 'textures': {'shield': texture, 'particle': texture},
            'elements': boxes(front, 1, 2, everywhere) + boxes({at for at, letter in front.items() if letter.isupper()}, 2, 3, everywhere[:1] + everywhere[2:]) + [handle]}


def write(look, name):
    paint(look).save(ASSETS / f'textures/item/{name}.png')
    for suffix in ('', '_blocking'):
        (ASSETS / f'models/item/{name}{suffix}.json').write_text(json.dumps(model(look, f'spellbeasts:item/{name}') | {'parent': f'minecraft:item/shield{suffix}'}, indent=2) + '\n')


if __name__ == '__main__':
    write(LOOK, 'runesilver_shield')
