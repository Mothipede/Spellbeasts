"""The Rune Wilds of Extended, each place as a small piece of land built from boxes, like the things in scenes.py."""
import json
import os

import numpy as np
from PIL import Image

import scenes
from scenes import speckled

SIZE = 15
BLACK = (46, 38, 42)
PALE = (222, 214, 200)
RUNE_RED = (208, 42, 32)
# The rune on a standing stone, in parts of its side: left, top, right, bottom.
RUNE = [(.28, .25, .72, .31), (.28, .25, .38, .6), (.62, .25, .72, .6), (.28, .44, .72, .5), (.45, .5, .55, .72)]


class Place:
    """A square of land. Near to whoever looks are low x and low z, and the right side is that of low x."""

    def __init__(self, seed):
        self.boxes, self.glowing = [], []
        self.rng = np.random.default_rng(seed)

    def box(self, x, y, z, wide, high, deep, colour, amount=14, glows=False, seed=0):
        if glows:
            self.glowing.append(len(self.boxes))
        paint = colour if callable(colour) else speckled(colour, int(abs(x * 7 + z * 13 + y * 3)) + seed, amount, 2)
        self.boxes.append(((x, y, z), (x + wide, y + high, z + deep), paint))

    def land(self, height, colour, below=None, size=SIZE):
        """height(x, z) says how high the land is there, colour(x, z) what it looks like."""
        for x in range(size):
            for z in range(size):
                h = height(x, z)
                if h is None:
                    continue
                self.box(x, -2, z, 1, 2 + h - .35, 1, below or BLACK, 10)
                self.box(x, h - .35, z, 1, .35, 1, colour(x, z), 12)

    def tufts(self, count, colour, height=.8, taken=()):
        for _ in range(count):
            x, z = self.rng.uniform(.4, SIZE - .6, 2)
            if all(abs(x - a) > 1.2 or abs(z - b) > 1.2 for a, b in taken):
                for k in range(3):
                    self.box(x + k * .22, 0, z + (k % 2) * .2, .14, height * self.rng.uniform(.6, 1.2), .14, colour, 20)

    def tree(self, x, z, trunk, leaves, high=5, flat=False):
        self.box(x, 0, z, 1, high, 1, trunk, 10)
        if flat:
            self.box(x - 2.5, high - .2, z - 2, 6, 1, 5, leaves, 24)
            self.box(x - 1.5, high + .8, z - 1, 4, .8, 3, leaves, 24, seed=2)
            self.box(x + 1, high - 1.6, z, 1.6, .7, .7, trunk, 10)
        else:
            self.box(x - 1.6, high - 1.4, z - 1.6, 4.2, 2, 4.2, leaves, 26)
            self.box(x - 2.1, high - .8, z - .8, 5.2, 1.2, 2.6, leaves, 26, seed=1)
            self.box(x - .9, high + .6, z - .9, 2.8, 1.2, 2.8, leaves, 26, seed=2)

    def standing_stone(self, x, z, high=5, broken=0, runes=True):
        """With a red rune on the side that one sees."""
        stone = speckled(PALE, int(x * 5 + z), 10, 2)

        def paint(u, v):
            across, down = (u - x) / 2, (v + high) / high
            mark = np.zeros(np.shape(u), bool)
            for left, top, right, low in RUNE if runes else ():
                mark |= (across >= left) & (across < right) & (down >= top) & (down < low)
            return np.where(mark[..., None], np.array(RUNE_RED), stone(u, v))
        self.box(x, 0, z, 2, high, 1, paint)
        if broken:
            self.box(x, high, z, 1, broken, 1, stone)

    def draw(self, file, turn=38, tip=28):
        scenes.draw(self.boxes, turn, tip, file, self.glowing)


def red_forest(file):
    place = Place(1)
    place.land(lambda x, z: 0 if x + z < 20 else .5, lambda x, z: (150, 34, 30) if (x * 3 + z * 5) % 11 else (112, 40, 34), (78, 44, 40))
    for x, z, high in ((10, 11, 7), (3, 11, 6), (11, 4, 6), (5, 5, 5)):
        place.tree(x, z, BLACK, (186, 36, 34), high)
    place.box(1, 0, 2.5, 4, .9, .9, (62, 50, 52))
    place.tufts(26, (206, 62, 48), .9)
    place.draw(file)


def golden_plains(file):
    place = Place(2)
    place.land(lambda x, z: 0, lambda x, z: (212, 178, 104) if (x * 5 + z * 3) % 13 else (168, 88, 60), (126, 92, 62))
    for x, z, high in ((10, 10, 5), (3, 11, 4), (11, 3, 3.6)):
        place.tree(x, z, (116, 92, 70), (212, 168, 62), high, flat=True)
    # The ribs of something huge.
    for i in range(4):
        for side in (0, 1):
            place.box(4 + i * 1.3, 0, 4.2 + side * 2.6, .4, 1.6 + .5 * (i % 3), .4, PALE, 8)
            place.box(4 + i * 1.3, 1.6 + .5 * (i % 3), 4.5 + side * 1.6, .4, .4, 1, PALE, 8)
    place.tufts(55, (224, 190, 110), 1.3, [(6, 5)])
    place.draw(file)


def black_lakes(file):
    place = Place(3)

    def is_shore(x, z):
        return x + z > 17 + 1.6 * np.sin(x * .9) or x < 2 and z > 9
    place.land(lambda x, z: .8 if x + z > 20 else .4 if is_shore(x, z) else 0, lambda x, z: (206, 170, 98) if x + z > 20 else (98, 86, 80) if is_shore(x, z) else (24, 18, 20), (70, 60, 58))
    for x, z, high in ((11, 10, 6),):
        place.box(x, 0, z, 1, high + .8, 1, PALE, 10)
        place.box(x - 2, high - 1.4, z, 2, .8, .8, PALE, 10)
        place.box(x - 2, high - .6, z, .8, 1.4, .8, PALE, 10)
        place.box(x + 1, high - 2.6, z, 1.4, .8, .8, PALE, 10)
    place.tree(5, 14, (116, 92, 70), (212, 168, 62), 4, flat=True)
    for x, z, colour in ((3, 3, 1), (7, 2, 0), (5, 6, 1), (1, 6, 1), (9, 4, 1), (3, 8, 0), (11, 1, 1)):
        place.box(x, 0, z, 1, .08, .8, (190, 42, 36) if colour else PALE, 8)
        if not colour:
            place.box(x + .3, .08, z + .2, .4, .4, .4, PALE, 8)
    for x, z in ((2, 5), (6, 4), (10, 2.4), (8, 7), (1, 1)):
        place.box(x, 0, z, 1.8, .03, .12, (150, 140, 134), 4, glows=True)
    place.draw(file)


def caves(file):
    place = Place(4)
    rock = (98, 78, 82)
    place.land(lambda x, z: 0 if (x * 7 + z * 3) % 10 else .4, lambda x, z: (134, 36, 32) if (x * 2 + z * 3) % 7 < 3 else rock, rock)
    for i in range(SIZE):
        place.box(i, 0, SIZE - 1, 1, 7 + 1.6 * np.sin(i * 1.1), 1, rock, 16, seed=i)
        place.box(SIZE - 1, 0, i, 1, 7 + 1.6 * np.cos(i * .9), 1, rock, 16, seed=i)
        # The roof, torn open so that one can look in.
        deep = 2 + int(2 * abs(np.sin(i * 1.7)))
        place.box(i, 7.5, SIZE - 1 - deep, 1, 1.4, deep, rock, 14, seed=i)
    for x, z, high in ((4, 9, 3), (9, 5, 3.6), (11, 10, 4.4), (2, 4, 1.6), (6, 3, 1.4)):
        place.box(x, 0, z, 1.4, high * .5, 1.4, (140, 116, 116), 12)
        place.box(x + .35, high * .5, z + .35, .7, high * .5, .7, (140, 116, 116), 12)
    for x, z, low in ((3, 12.4, 3), (6.5, 12, 4.4), (9, 12.6, 2.4), (12, 11.6, 3.8), (1, 12.6, 4.8)):
        for k in range(int((7.5 - low) / .9)):
            place.box(x + .1 * (k % 2), low + k * .9, z, .5, .6, .5, (255, 104, 62) if k % 2 else (206, 44, 36), 10, glows=True)
    place.tufts(24, (206, 62, 48), .8)
    place.draw(file, 42, 24)


def white_grove(file):
    place = Place(5)
    place.land(lambda x, z: 0, lambda x, z: (240, 236, 230) if (x * 3 + z * 7) % 9 < 6 else (176, 164, 154), (150, 138, 130))
    for x, z, high in ((10, 11, 7), (3, 12, 6), (11, 3, 6)):
        place.tree(x, z, (172, 150, 130), (232, 226, 218), high)
        for k, (a, b) in enumerate(((-1.2, -1.2), (1.6, -1.4), (-1.4, 1.2))):
            place.box(x + a, high - 3.6 + k * .5, z + b, .35, 2.4 - k * .5, .35, (236, 222, 200), 10)
    for x, z in ((1, 7), (7, 1), (7.5, 7)):
        for k, (a, b, high) in enumerate(((0, 0, 2.4), (.8, .2, 1.5), (-.7, .3, 1.2), (.2, .9, 1.7))):
            place.box(x + a, 0, z + b, .6, high * .6, .6, (206, 220, 230), 8)
            place.box(x + a + .15, high * .6, z + b + .15, .3, high * .4, .3, (232, 242, 248), 6)
    # One of the great ice spikes, a little thinner with every step.
    for k, (wide, high) in enumerate(((3, 1.6), (2.4, 1.8), (1.8, 1.8), (1.2, 1.6), (.6, 1.4))):
        place.box(4.5 - wide / 2, sum((1.6, 1.8, 1.8, 1.6, 1.4)[:k]), 4.5 - wide / 2, wide, high, wide, (186 + k * 11, 210 + k * 8, 232 + k * 4), 10, seed=k)
    place.tufts(10, (246, 222, 212), .7)
    place.draw(file)


def black_spires(file):
    place = Place(6)
    stone = (116, 102, 106)
    place.land(lambda x, z: .4 * ((x * 5 + z * 3) % 4 == 0), lambda x, z: (255, 122, 42) if z == 4 and 2 < x < 10 else (150, 36, 32) if (x * 2 + z * 5) % 9 < 2 else stone, stone)
    for x, z, wide, high in ((8, 9, 5, 14), (2, 10, 4, 10), (11, 3.4, 3.4, 8), (1, 6, 2.4, 4.6)):
        y, shift = 0, 0
        for step in range(5):
            part = wide * (1 - step / 5.6)
            tall = high * (.34, .25, .18, .13, .1)[step]
            place.box(x + shift + (wide - part) / 2, y, z + (wide - part) / 2, part, tall, part, stone, 16, seed=step)
            if step == 3:
                place.box(x + shift + (wide - part) / 2 - .05, y + tall - .3, z + (wide - part) / 2 - .05, part + .1, .35, part + .1, (160, 36, 32), 14)
            y += tall
            shift += .18
    place.draw(file, 38, 24)


def ruins(file):
    """The black hall with its tower, after ChapelRuin.java: seen from the side that was torn open, so that one looks in."""
    place = Place(7)
    brick, smooth, sand = (100, 87, 94), (76, 65, 72), (212, 178, 104)
    wide, long, high, bay = 16, 25, 13, 6
    middle, tower = wide / 2, long + 6.5

    def left(x, z):
        """How high the walls still are: less and less towards the place where they were struck."""
        return .4 + .55 * np.hypot(x + 3, z - 12) + place.rng.uniform(-1, 1)

    def arch(x):
        return high + 7.5 * (1 - (abs(x - middle) / middle) ** 1.8)

    for x in range(-6, wide + 3, 2):
        for z in range(-3, long + 14, 2):
            place.box(x, -3, z, 2, 2.6, 2, BLACK, 10)
            place.box(x, -.4, z, 2, .4, 2, sand if (x * 3 + z * 5) % 13 else (168, 88, 60), 12)
    place.box(0, 0, 0, wide, .2, long + 2, smooth, 12)
    place.box(middle - 1.5, .2, -2, 3, .2, long + 8, (196, 40, 38), 10)
    # The far wall still stands, with its pointed windows.
    for z in range(long):
        part = z % bay
        if 2 <= part <= 4:
            top = 10.5 if part == 3 else 9.5
            place.box(wide, 0, z, 1, 3, 1, brick)
            place.box(wide, top, z, 1, high - top, 1, brick)
        else:
            place.box(wide - (part == 0) * .6, 0, z, 1 + (part == 0) * .6, high + .6 * (part == 0), 1, smooth if part == 0 else brick)
    for z in range(long):
        tall = min(high, left(0, z))
        part = z % bay
        if 2 <= part <= 4 and tall > 3:
            place.box(0, 0, z, 1, 3, 1, brick)
            if tall > 11:
                place.box(0, 10, z, 1, tall - 10, 1, brick)
        else:
            place.box(0, 0, z, 1, tall, 1, brick)
    # The front with its gate.
    for x in range(1, wide):
        tall = min(arch(x), left(x, 0) + 1)
        if abs(x + .5 - middle) < 2.6:
            if tall > 9:
                place.box(x, 9, 0, 1, tall - 9, 1, smooth)
        else:
            place.box(x, 0, 0, 1, tall, 1, brick)
    # Ribs that hold nothing anymore, longer towards the tower.
    for z, until in ((6, 11), (12, 8), (18, 5), (24, 1)):
        for x in range(wide, until, -1):
            low = arch(x)
            place.box(x - .2, low - .8, z, 1.2, max(1.2, arch(x - 1) - low + 1.2), 1, smooth, 10)
    # The tower, torn off slantwise, with the marks of three claws.
    for x in range(-8, 9):
        for z in range(-8, 9):
            far = np.hypot(x, z)
            if not 5.2 <= far <= 7.2 or abs(x) <= 2 and z < 0:
                continue
            tall = 19.5 + 1.15 * x + .35 * z + place.rng.uniform(-1.4, 1.4)
            at = -3 < z < 4 and x < 0
            y = 0
            for claw in (4, 8.5) if at else ():
                low = claw - .55 * z
                place.box(middle + x, y, tower + z, 1, max(.1, min(low, tall) - y), 1, brick)
                y = low + 2.3
            if tall > y:
                place.box(middle + x, y, tower + z, 1, tall - y, 1, brick)
    for points in (((6.4, 22, 1), (8.2, 27, 1.4), (7, 32, 1), (4.4, 36, .4)), ((3, 20, 6), (4.4, 25, 7.2), (3.4, 29, 6.4), (1, 32, 5))):
        for (ax, ay, az), (bx, by, bz) in zip(points, points[1:]):
            for t in np.linspace(0, 1, 6, endpoint=False):
                place.box(middle + ax + (bx - ax) * t, ay + (by - ay) * t, tower + az + (bz - az) * t, 1.5, 1.4, 1.5, smooth, 10)
    # What fell, and a horn of the tower.
    for _ in range(20):
        x, z = place.rng.uniform(-5, 3), place.rng.uniform(3, 16)
        size = place.rng.uniform(.8, 2)
        place.box(x, 0, z, size, size * .7, size, smooth if size > 1.4 else brick)
    for i in range(9):
        place.box(-4.5 - .1 * i, 0, 19 + i * 1.3, 1.7 - i * .1, 1.5 + (.25 * (i - 6) if i > 6 else 0), 1.5, smooth, 10)
    place.draw(file, 62, 27)


def arena(file):
    place = Place(8)
    half, steps = 9.5, 3
    for x in range(21):
        for z in range(21):
            far = np.hypot(x - 10, z - 10)
            if far > half + .6:
                continue
            if far > half - steps:
                high = .8 + .8 * int(far - half + steps)
                place.box(x, -1.6, z, 1, 1.6 + high, 1, PALE, 9)
            else:
                ring = abs(far - 3.4) < .5
                mark = x == 10 and abs(z - 10) < 2.3 or abs(x - z) < .5 and abs(x - 10) < 2.3 or far > 4 and abs(far - 5.3) < .7 and (x == 10 or z == 10)
                place.box(x, -1.6, z, 1, 1.6, 1, RUNE_RED if mark else PALE if ring else BLACK, 10, glows=mark)
    for angle, high, broken in ((15, 6, 1), (45, 7, 0), (75, 6, .6), (-20, 5, 0), (110, 5, 1)):
        a = np.radians(angle)
        place.standing_stone(10 + 10.6 * np.cos(a) - 1, 10 + 10.6 * np.sin(a) - .5, high, broken)
    place.draw(file, 42, 34)


def temple(file):
    place = Place(9)
    size, terraces = 21, 5
    for k in range(terraces):
        edge, y = k * 1.9, k * 2.3
        place.box(edge, y, edge, size - 2 * edge, 1.8, size - 2 * edge, PALE, 9)
        place.box(edge - .15, y + 1.8, edge - .15, size - 2 * edge + .3, .5, size - 2 * edge + .3, BLACK, 8)
        for a in (edge, size - edge - .8):
            place.box(a, y + 2.3, edge, .8, .5, .8, BLACK, 8)
            place.box(a + .15, y + 2.8, edge + .15, .5, .7, .5, (255, 156, 52), 20, glows=True)
    top = terraces * 2.3
    for k in range(24):
        place.box(size / 2 - 1.7, 0, -2.6 + k * .47, 3.4, top * (k + 1) / 24, .5, (236, 230, 218), 6)
    for side in (-2.4, 1.7):
        for k in range(12):
            place.box(size / 2 + side, 0, -2.8 + k * .94, .7, top * (k + 1) / 12 + .5, .95, BLACK, 8)
    low = terraces * 1.9 - 1.5
    for a in (low, size - low - 1):
        for b in (low, size - low - 1):
            place.box(a, top, b, 1, 2.4, 1, PALE, 9)
            place.box(a - .1, top + 2.4, b - .1, 1.2, .5, 1.2, BLACK, 8)
    place.box(size / 2 - 1, top, size / 2 - .5, 2, 1.1, 1.4, (255, 176, 76), 20, glows=True)
    place.standing_stone(2.4, -2, 5)
    place.standing_stone(size - 4.6, -2, 5)
    place.draw(file, 36, 22)


def prayer(file):
    """The altar on the temple with all six tablets: the model and the pictures of the game itself, so that its stone and runes are the same."""
    assets = os.path.join(scenes.BLOCKS, '../..')
    with open(f'{assets}/models/block/altar.json') as model:
        elements = json.load(model)['elements']

    def picture(name):
        return np.asarray(Image.open(f'{assets}/textures/{name}.png').convert('RGBA')).astype(float)

    def painted(name):
        # The pictures are three blocks wide, and the block in the middle begins at 16.
        dots = picture(f'block/{name}')[..., :3]
        return lambda u, v: dots[np.floor(32 - v * 16).astype(int) % 48, np.floor(32 - u * 16).astype(int) % 48]

    def turned(low, high):
        """Whoever reads it stands on the south side in the game, and at low z here."""
        return tuple((16 - high[k] if k != 1 else low[k]) / 16 for k in range(3)), tuple((16 - low[k] if k != 1 else high[k]) / 16 for k in range(3))

    slant = next(element['rotation'] for element in elements if 'rotation' in element)
    lean = scenes.Lean(slant['angle'], slant['origin'][1] / 16, 1 - slant['origin'][2] / 16)
    boxes, glowing = [], []
    for element in elements:
        low, high = element['from'], element['to']
        own = (lean,) if 'rotation' in element else ()
        top = element['faces']['up']['texture'][1:]
        boxes.append((*turned(low, high), painted('altar_' + element['faces']['north']['texture'][1:]), *own))
        if top == 'top':
            boxes.append((*turned((low[0], high[1], low[2]), (high[0], high[1] + .02, high[2])), painted('altar_top'), *own))
            plate = high[1]
    for i, land in enumerate(('red_forest', 'golden_plains', 'black_lakes', 'caves', 'white_grove', 'black_spires')):
        stone, runes = picture(f'item/altar/tablet_{land}'), picture(f'item/altar/runes_{land}')
        # How far a tablet lies from the middle, as in AltarRenderer.java.
        x, z = -16 + (i % 3 - 1) * 4, -16 + (-3 if i < 3 else 3)
        for v, u in zip(*np.nonzero(stone[..., 3])):
            is_rune = runes[v, u, 3] > 0
            colour = np.array((232, 40, 30)) if is_rune else stone[v, u, :3]
            if is_rune:
                glowing.append(len(boxes))
            boxes.append((*turned((x + u, plate, z + v), (x + u + 1, plate + 1 + .12 * is_rune, z + v + 1)), lambda a, b, c=colour: np.broadcast_to(c, (*a.shape, 3)), lean))
    scenes.draw(boxes, 24, 29, file, glowing)


LANDS = [red_forest, golden_plains, black_lakes, caves, white_grove, black_spires]
SITES = [ruins, arena, temple, prayer]
