"""Paints the runeroot into the wild rock and writes its models.   python3 art/bookwild/runeroot.py   (needs Pillow)

Every side of the block has a root of its own. Blocks of runeroot on top of each other share one long root, so there is a
picture for a block with no runeroot above and below it ("one"), and for the top, the middle and the bottom of a long root."""
import json
import math
from pathlib import Path
from PIL import Image

ASSETS = Path(__file__).resolve().parents[2] / 'extended/src/main/resources/assets/spellbeasts'
ROCK = Image.open(ASSETS / 'textures/block/pressed_paper.png').convert('RGB')
PARTS = {'one': (False, False), 'top': (False, True), 'middle': (True, True), 'bottom': (True, False)}


def color(code):
    return tuple(bytes.fromhex(code))


WOOD = [color('3d2822'), color('573a30'), color('74503f'), color('927056')]  # from dark to light
LIT_ROCK, SHADED_ROCK, DEEP_ROCK = color('4d3f3a'), color('2a2220'), color('211a19')
# Each strand is a line of (x, y, width). It comes out of the rock thick and ends as a hair. Long roots cross from block to block at x = 8.
SIDES = [{
    'top': [[(6.2, 1.8, 1.6), (6.8, 4.5, 3.4), (9, 9, 4), (8, 16.5, 3)], [(7, 7, 2), (4.5, 9, 1.4), (3.5, 13, .9)], [(4.5, 9, .9), (2, 9.5, .9)], [(9.5, 9, 2), (12.3, 11.5, 1.1), (13, 14.5, .9)]],
    'middle': [[(8, -.5, 3), (6.5, 4, 3.6), (9, 10, 3.6), (8, 16.5, 3)], [(7, 4, 2), (4, 6.5, 1.4), (2.5, 10.5, .9)], [(4, 6.5, .9), (1.8, 6, .9)], [(9, 9, 2), (12, 10.5, 1.2), (13.5, 13.5, .9)], [(7.6, 1.5, 1.4), (11, 3.5, 1.1), (13, 3.2, .9)]],
    'bottom': [[(8, -.5, 3), (9, 4, 3.4), (7.5, 8, 2), (8.5, 11, 1.4), (8, 14, .9)], [(9, 4, 2), (12, 7, 1.3), (12.5, 11, .9)], [(7.5, 7.5, 1.6), (4.5, 10, 1.1), (4, 13, .9)], [(12, 7, .9), (14, 7.5, .9)]],
    'one': [[(6, 1.8, 1.6), (7.2, 5, 3.6), (8.8, 8.5, 2.8), (8, 11, 1.6), (8.8, 14.5, .9)], [(7.2, 5.5, 2), (4.5, 8, 1.3), (3, 12, .9)], [(8.8, 8, 1.8), (11.8, 10, 1.2), (12.5, 13, .9)], [(4.5, 8, .9), (2, 7.5, .9)], [(8, 4, 1.3), (11, 4.5, .9), (12.5, 6.5, .9)]],
}, {
    'top': [[(10.2, 1.5, 1.6), (9.6, 4.5, 3.6), (7.5, 10, 3.6), (8, 16.5, 3)], [(7.8, 9, 2), (4.8, 10.5, 1.3), (3, 14, .9)], [(9.5, 5.5, 1.8), (12.5, 8, 1.1), (13, 11.5, .9)]],
    'middle': [[(8, -.5, 3), (9.8, 5, 3.6), (8, 11, 3.2), (8, 16.5, 3)], [(9.5, 5, 2), (12.5, 8, 1.3), (12.8, 12.5, .9)], [(8.5, 2, 1.6), (5, 4, 1.1), (3.5, 7.5, .9)], [(7.5, 11, 1.4), (4.5, 13.3, .9)]],
    'bottom': [[(8, -.5, 3), (6.8, 3.5, 3.4), (8.2, 7.5, 2.2), (7, 11.5, 1.3), (7.2, 14.5, .9)], [(7, 3.5, 2), (4, 6, 1.2), (3.2, 10.5, .9)], [(8.2, 7, 1.7), (11.3, 9, 1.1), (12, 13, .9)], [(4, 6, .9), (2, 5.5, .9)]],
    'one': [[(9.8, 1.5, 1.6), (9, 4.5, 3.6), (7.2, 8.5, 2.8), (7.8, 11.5, 1.5), (7, 14.5, .9)], [(8.6, 5.5, 2), (11.8, 7.5, 1.2), (13, 11.5, .9)], [(7.2, 8.5, 1.8), (4.4, 10, 1.1), (3.5, 13.5, .9)], [(11.8, 7.5, .9), (14, 7, .9)]],
}]
SIDES += [{part: [[(16 - x, y, width) for x, y, width in strand] for strand in strands] for part, strands in side.items()} for side in SIDES]


def wood(strands):
    """Which pixels are wood: how light each one is, and which of them are thick enough to stand out of the rock."""
    light, thick = {}, set()
    for strand in reversed(strands):
        for (x0, y0, w0), (x1, y1, w1) in zip(strand, strand[1:]):
            length = math.hypot(x1 - x0, y1 - y0)
            across = ((y1 - y0) / length, (x0 - x1) / length)
            if sum(across) < 0:
                across = (-across[0], -across[1])
            steps = int(max(abs(x1 - x0), abs(y1 - y0)) * 6) + 1
            for step in range(steps + 1):
                x, y, width = (a + (b - a) * step / steps for a, b in ((x0, x1), (y0, y1), (w0, w1)))
                if width <= 1.2:
                    pixel = math.floor(x), math.floor(y)
                    if min(pixel) >= 0 and max(pixel) < 16:
                        light[pixel] = max(light.get(pixel, 0), 2 if width > 1.05 else 1)
                    continue
                for px in range(max(0, int(x) - 3), min(16, int(x) + 4)):
                    for py in range(max(0, int(y) - 3), min(16, int(y) + 4)):
                        dx, dy = px + .5 - x, py + .5 - y
                        side = dx * across[0] + dy * across[1]
                        if abs(dy * across[0] - dx * across[1]) <= .5 and abs(side) <= width / 2:
                            shade = 3 if side < -width * .17 else 0 if side > width * .25 else 2
                            light[px, py] = shade if width > 2 else min(shade, 2) or 1
                            thick.add((px, py))
    return light, thick


def paint(light):
    picture = ROCK.copy()

    def rock(x, y, shade):
        if 0 <= x < 16 and 0 <= y < 16 and (x, y) not in light:
            picture.putpixel((x, y), shade)
    for x, y in light:
        rock(x - 1, y, LIT_ROCK if y % 3 else SHADED_ROCK)
    for x, y in light:
        rock(x, y + 1, SHADED_ROCK)
        rock(x + 1, y, DEEP_ROCK)
    for pixel, shade in light.items():
        picture.putpixel(pixel, WOOD[shade])
    return picture


def boxes(thick):
    """The thick pixels as few boxes: (left, top, right, bottom)."""
    left = set(thick)
    while left:
        x, y = min(left, key=lambda pixel: (pixel[1], pixel[0]))
        right, low = x, y + 1
        while (right, y) in left:
            right += 1
        while all((i, low) in left for i in range(x, right)) and (x - 1, low) not in left and (right, low) not in left:
            low += 1
        left -= {(i, j) for i in range(x, right) for j in range(y, low)}
        yield x, y, right, low


def model(number, drawn):
    """A block of rock, with the thick wood of every side one pixel in front of it."""
    def uv(side, x0, y0, x1, y1):
        return [side * 4 + x0 / 4, number * 4 + y0 / 4, side * 4 + x1 / 4, number * 4 + y1 / 4]
    names = ['north', 'east', 'south', 'west']
    cube = {name: {'uv': uv(side, 0, 0, 16, 16), 'texture': '#root', 'cullface': name} for side, name in enumerate(names)}
    cube |= {name: {'uv': [0, 0, 16, 16], 'texture': '#rock', 'cullface': name} for name in ('up', 'down')}
    elements = [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': cube}]
    for side, name in enumerate(names):
        for x0, y0, x1, y1 in boxes(drawn[side][1]):
            # Seen from outside, x runs to the west on the north side, to the north on the east side, and so on.
            start, end = {
                'north': ((16 - x1, -1), (16 - x0, 0)), 'south': ((x0, 16), (x1, 17)),
                'east': ((16, 16 - x1), (17, 16 - x0)), 'west': ((-1, x0), (0, x1)),
            }[name]
            faces = {
                name: uv(side, x0, y0, x1, y1), 'up': uv(side, x0, y0, x1, y0 + 1), 'down': uv(side, x0, y1 - 1, x1, y1),
                names[side - 3]: uv(side, x0, y0, x0 + 1, y1), names[side - 1]: uv(side, x1 - 1, y0, x1, y1),
            }
            elements.append({'from': [start[0], 16 - y1, start[1]], 'to': [end[0], 16 - y0, end[1]], 'faces': {face: {'uv': at, 'texture': '#root'} for face, at in faces.items()}})
    return {'parent': 'minecraft:block/block', 'textures': {'root': 'spellbeasts:block/runeroot', 'rock': 'spellbeasts:block/pressed_paper', 'particle': 'spellbeasts:block/pressed_paper'}, 'elements': elements}


def main():
    sheet = Image.new('RGB', (64, 64))
    variants = {}
    for number, (part, (above, below)) in enumerate(PARTS.items()):
        drawn = [wood(side[part]) for side in SIDES]
        for side, (light, _) in enumerate(drawn):
            sheet.paste(paint(light), (side * 16, number * 16))
        name = 'runeroot' if part == 'one' else f'runeroot_{part}'
        (ASSETS / f'models/block/{name}.json').write_text(json.dumps(model(number, drawn)) + '\n')
        variants[f'down={str(below).lower()},up={str(above).lower()}'] = {'model': f'spellbeasts:block/{name}'}
    sheet.save(ASSETS / 'textures/block/runeroot.png')
    (ASSETS / 'blockstates/runeroot.json').write_text(json.dumps({'variants': variants}, indent=2) + '\n')


main()
