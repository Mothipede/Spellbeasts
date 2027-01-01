"""The Rune Wilds of Extended, each place as a small piece of land built from boxes, like the things in scenes.py."""
import numpy as np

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
    place.land(lambda x, z: 0, lambda x, z: (164, 40, 36) if (x - 4) ** 2 + (z - 4) ** 2 < 9 else (240, 236, 230) if (x * 3 + z * 7) % 9 < 6 else (176, 164, 154), (150, 138, 130))
    for x, z, high in ((10, 11, 7), (3, 12, 6), (11, 3, 6)):
        place.tree(x, z, (172, 150, 130), (232, 226, 218), high)
        for k, (a, b) in enumerate(((-1.2, -1.2), (1.6, -1.4), (-1.4, 1.2))):
            place.box(x + a, high - 3.6 + k * .5, z + b, .35, 2.4 - k * .5, .35, (236, 222, 200), 10)
    for x, z in ((1, 7), (7, 1), (7.5, 7)):
        for k, (a, b, high) in enumerate(((0, 0, 2.4), (.8, .2, 1.5), (-.7, .3, 1.2), (.2, .9, 1.7))):
            place.box(x + a, 0, z + b, .6, high * .6, .6, (206, 220, 230), 8)
            place.box(x + a + .15, high * .6, z + b + .15, .3, high * .4, .3, (232, 242, 248), 6)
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
    place = Place(7)
    place.land(lambda x, z: 0, lambda x, z: BLACK if 2 <= x + z * .2 and (x - 5) ** 2 + (z - 5) ** 2 < 16 else (212, 178, 104), (126, 92, 62))
    roof = (128, 30, 34)

    def house(x, z, wide, deep, holes):
        place.box(x, 0, z, wide, 1, deep, BLACK, 10)
        place.box(x + .1, 1, z + .1, wide - .2, 2.6, deep - .2, PALE, 10)
        for a in (0, wide - .5):
            for b in (0, deep - .5):
                place.box(x + a, 0, z + b, .5, 3.6, .5, BLACK, 8)
        place.box(x - .02, 3, z - .02, wide + .04, .5, deep + .04, BLACK, 8)
        place.box(x + wide / 2 - .7, 0, z - .03, 1.4, 2.4, .2, (26, 18, 20), 4)
        place.box(x - .03, 1.5, z + deep / 2 - .6, .2, 1.1, 1.2, (26, 18, 20), 4)
        steps = int(wide / 2 / .5) + 1
        for k in range(steps):
            long = deep + 1 if k not in holes else deep * .45
            place.box(x - .5 + k * .5, 3.5 + k * .75, z - .5 + deep + 1 - long, .6, .85, long, roof, 14, seed=k)
            place.box(x + wide - .1 - k * .5, 3.5 + k * .75, z - .5, .6, .85, deep + 1, roof, 14, seed=k)
            if k < steps - 1:
                place.box(x + .4 + k * .5, 3.5 + k * .75, z + .1, wide - .8 - k, .76, .3, PALE, 8)
        # The horns on the gable.
        place.box(x + wide / 2 - .2, 3.5 + steps * .75, z - .5, .4, 1.3, .4, BLACK, 8)
    house(8.5, 7.5, 5, 6, (1, 2))
    house(.8, 9, 4, 5, (2,))
    # The dry well that smoke comes out of, and the trapdoor.
    for a, b, wide, deep in ((3.4, 3.4, 3, .7), (3.4, 5.7, 3, .7), (3.4, 4.1, .7, 1.6), (5.7, 4.1, .7, 1.6)):
        place.box(a, 0, b, wide, .9, deep, (92, 80, 84), 12)
    place.box(9.4, 0, 2.6, 1.8, .2, 1.8, (128, 92, 66), 20)
    place.box(10.1, .2, 3.3, .4, .1, .4, (40, 30, 30), 4)
    place.tufts(24, (224, 190, 110), 1, [(5, 5), (10, 3)])
    place.draw(file, 36, 26)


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


LANDS = [red_forest, golden_plains, black_lakes, caves, white_grove, black_spires]
SITES = [ruins, arena, temple]
