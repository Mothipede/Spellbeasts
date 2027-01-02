"""Things that are no creatures, built from a few boxes and seen the same way as a creature in kit.Poses: colour, faces and depth."""
import os

import numpy as np
from PIL import Image

SIZE = 620
TEXTURES = os.path.join(os.path.dirname(__file__), '../../extended/src/main/resources/assets/spellbeasts/textures')


def speckled(colour, seed, amount=18, cell=1):
    """A plain colour with the unevenness of stone or wood, sixteen pixels to a block."""
    spots = np.random.default_rng(seed).random((64, 64))

    def paint(u, v):
        n = spots[(v * 16 // cell).astype(int) % 64, (u * 16 // cell).astype(int) % 64]
        return np.array(colour, float) + ((n * 4).astype(int) / 3. - .5)[..., None] * 2 * amount
    return paint


def bricks(colour, seed):
    stone = speckled(colour, seed)

    def paint(u, v):
        row = (v * 4).astype(int)
        gap = ((v * 16).astype(int) % 4 == 3) | (((u * 16).astype(int) + row % 2 * 4) % 8 == 7)
        return np.where(gap[..., None], np.array(colour, float) * .5, stone(u, v))
    return paint


def broad_bricks(colour, seed):
    """Bricks that can still be seen on a small drawing: two rows to a block."""
    stone = speckled(colour, seed)

    def paint(u, v):
        row = (v * 2).astype(int)
        gap = (v * 2 % 1 > .76) | ((u + row % 2 * .5) % 1 > .88)
        # The upper edge of a brick catches the light, which keeps dark ones apart.
        bright = v * 2 % 1 < .24
        return np.where(gap[..., None], np.array(colour, float) * .2, np.where(bright[..., None], np.array(colour, float) * 2.1, stone(u, v)))
    return paint


def set_apart(paint):
    """With a dark line along the edges of every block."""
    def lined(u, v):
        edge = np.maximum(abs(u % 1 - .5), abs(v % 1 - .5)) > .44
        return np.where(edge[..., None], paint(u, v) * .45, paint(u, v))
    return lined


class Lean:
    """Tips a box up at the back by so many degrees, round a line from left to right at this height and depth."""

    def __init__(self, angle, y, z):
        a = np.radians(angle)
        self.pivot = np.array([0, y, z])
        self.turned = np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]])

    def place(self, points):
        return (points - self.pivot) @ self.turned + self.pivot

    def undo(self, points):
        return (points - self.pivot) @ self.turned.T + self.pivot


def draw(boxes, turn, tip, file, glowing=(), shaded=()):
    """boxes: (low corner, high corner, paint), in blocks, with y up, and a Lean for those that don't stand straight. turn and tip in degrees, as in poses.txt. The boxes of these numbers glow, or lie in the shadow of others."""
    t, p = np.radians(turn), np.radians(tip)
    right = np.array([-np.cos(t), 0, np.sin(t)])
    up = np.array([np.sin(t) * np.sin(p), np.cos(p), np.cos(t) * np.sin(p)])
    ahead = np.array([np.sin(t) * np.cos(p), -np.sin(p), np.cos(t) * np.cos(p)])
    corners = np.array([[(b[i >> k & 1][k]) for k in range(3)] for b in boxes for i in range(8)], float)
    for n, box in enumerate(boxes):
        if len(box) > 3:
            corners[n * 8:n * 8 + 8] = box[3].place(corners[n * 8:n * 8 + 8])
    xs, ys = corners @ right, corners @ up
    scale = SIZE / max(np.ptp(xs), np.ptp(ys))
    w, h = int(np.ptp(xs) * scale) + 20, int(np.ptp(ys) * scale) + 20
    py, px = np.mgrid[0:h, 0:w]
    x, y = (px - 10) / scale + xs.min(), ys.max() - (py - 10) / scale
    start = x[..., None] * right + y[..., None] * up - 40 * ahead
    nearest = np.full((h, w), 1e9)
    colour, faces, depth = np.zeros((h, w, 4), 'u1'), np.zeros((h, w, 3), 'u1'), np.zeros((h, w, 3), 'u1')
    straight_ahead = ahead
    for n, (low, high, paint, *lean) in enumerate(boxes):
        # Only the part of the picture that the box can be in.
        own = corners[n * 8:n * 8 + 8]
        own_x, own_y = (own @ right - xs.min()) * scale + 10, (ys.max() - own @ up) * scale + 10
        part = slice(max(0, int(own_y.min()) - 1), int(own_y.max()) + 2), slice(max(0, int(own_x.min()) - 1), int(own_x.max()) + 2)
        box_start, box_nearest, ahead = start[part], nearest[part], straight_ahead
        if lean:
            box_start, ahead = lean[0].undo(box_start), ahead @ lean[0].turned.T
        for axis in range(3):
            plane = low[axis] if ahead[axis] > 0 else high[axis]
            far = (plane - box_start[..., axis]) / ahead[axis]
            at = box_start + far[..., None] * ahead
            hit = far < box_nearest
            for other in range(3):
                if other != axis:
                    hit &= (at[..., other] >= low[other]) & (at[..., other] < high[other])
            if not hit.any():
                continue
            u, v = (at[..., 2], -at[..., 1]) if axis == 0 else (at[..., 0], at[..., 2]) if axis == 1 else (at[..., 0], -at[..., 1])
            colour[part][hit, :3] = paint(u[hit], v[hit]).clip(0, 255)
            colour[part][hit, 3] = 255
            faces[part][hit] = (axis + (128 if n in glowing else 0), (n + 1) % 256, 40 if n in shaded else (60, 205, 130)[axis])
            away = ((far[hit] - 20) * 400000).astype(int) & 0xFFFFFF
            depth[part][hit] = np.stack([away >> 16, away >> 8 & 255, away & 255], -1)
            nearest[part][hit] = far[hit]
    for name, a in (('colour', colour), ('faces', faces), ('depth', depth)):
        Image.fromarray(a).save(f'{file}_{name}.png')


def block(x, y, z, paint):
    return (x, y, z), (x + 1, y + 1, z + 1), paint


def old_door(file):
    """A broken arch of brass and stone with a door that stands open, and light behind it."""
    stone, brass, wood = bricks((104, 100, 98), 1), speckled((176, 134, 62), 2), speckled((96, 64, 40), 3, 14)
    light = speckled((250, 232, 170), 4, 6)
    boxes = [block(x, 0, 0, stone) for x in (-3, -2, 2, 3)] + [block(x, y, 0, stone) for x in (-2, 2) for y in (1, 2, 3)]
    boxes += [block(-1, 4, 0, stone), block(0, 4, 0, brass), block(1, 4, 0, stone), block(-2, 4, 0, brass), block(3, 1, 0, stone), block(-3, 0, -1, stone)]
    boxes += [((-1, 0, .6), (2, 4, .7), light), ((1.8, 0, -1.9), (2, 3.9, 0), wood), ((1.7, 1.7, -1.7), (1.8, 2, -1.5), brass)]
    boxes += [((-3.6, 0, -2.4), (-2.9, .5, -1.7), brass), ((3.3, 0, -1.6), (4, .6, -.9), stone), ((-1, -.2, -2.4), (2, 0, 1), stone)]
    shining = next(i for i, box in enumerate(boxes) if box[2] is light)
    draw(boxes, 28, 14, file, glowing=(shining,))
    # Whoever only heard of it draws the empty arch.
    draw(boxes[:shining] + boxes[shining + 1:], 28, 14, file + '_heard')


def texture(name):
    return np.asarray(Image.open(f'{TEXTURES}/{name}.png').convert('RGBA'))


def keystone(x, z):
    """A keystone of Extended with its key turned. Its runes are the ones from the game, but larger, so that they can be read on a small drawing."""
    along = z in (0, 4)
    stone, band, plate = speckled((46, 35, 33), 21, 5), np.array((128, 114, 106)), np.array((98, 88, 84))
    rune = texture('block/keystone_north_open' if along else 'block/keystone_west_open')[5:12, 5:10]
    red, cream, dark = np.array((232, 52, 32)), np.array((255, 228, 190)), np.array((44, 34, 33))

    def side(u, v):
        u, v = u % 1, v % 1
        column, row = ((u - .14) / .72 * 5), ((v - .2) / .74 * 7)
        inside = (column >= 0) & (column < 5) & (row >= 0) & (row < 7)
        mark = rune[row.astype(int).clip(0, 6), column.astype(int).clip(0, 4)]
        return np.where((inside & (mark[..., 3] > 0))[..., None], np.array((255, 92, 52)), np.where((v < .13)[..., None], band, stone(u, v)))

    def top(u, v):
        u, v = u % 1 - .5, v % 1 - .5
        far = np.hypot(u, v)
        across, lengthways = (u, v) if along else (v, u)
        face = np.where((far < .46)[..., None], dark, stone(u + 1, v + 1))
        face = np.where((far < .42)[..., None], red, face)
        face = np.where((far < .31)[..., None], plate, face)
        # The slot points at the portal.
        return np.where(((abs(across) < .1) & (abs(lengthways) < .31))[..., None], cream, face)
    return [((x, 0, z), (x + 1, .99, z + 1), side), ((x, .99, z), (x + 1, 1, z + 1), top)]


def old_portal(file):
    """The ring around the portal of Extended, sunk into the ground, with a keystone in the middle of each side and something red in the corners."""
    red = set_apart(speckled((158, 34, 28), 13, 26, 2))
    stone, brick = set_apart(speckled((36, 31, 39), 11, 10)), broad_bricks((36, 31, 39), 11)
    sky, shine = texture('block/bookwild_portal')[..., :3], speckled((196, 52, 36), 16, 40)

    def deep(u, v):
        size = sky.shape[1]
        return sky[((v - 1) / 3 * size).astype(int).clip(0, size - 1), ((u - 1) / 3 * size).astype(int).clip(0, size - 1)].astype(float)
    boxes, glowing = [], []
    for x in range(5):
        for z in range(5):
            if 0 < x < 4 and 0 < z < 4:
                continue
            if 2 in (x, z):
                glowing += [len(boxes), len(boxes) + 1]
                boxes += keystone(x, z)
            else:
                boxes.append(((x, 0, z), (x + 1, 1, z + 1), red if x in (0, 4) and z in (0, 4) else brick))
    glowing.append(len(boxes))
    boxes.append(((1, .5, 1), (4, .75, 4), deep))
    for low, high in (((1, .5, 1), (4, .95, 1.07)), ((1, .5, 3.93), (4, .95, 4)), ((1, .5, 1), (1.07, .95, 4)), ((3.93, .5, 1), (4, .95, 4))):
        glowing.append(len(boxes))
        boxes.append((low, high, shine))
    # What time has done to it, and the key that somebody left behind.
    boxes += [((3.2, 0, -1.1), (3.9, .5, -.5), stone), ((.9, 0, -.9), (1.3, .3, -.5), stone)]
    # White with red in it, like the Rune Key in the game.
    white, red_stone = speckled((244, 240, 236), 17, 8), speckled((222, 40, 34), 18, 6)
    # It stands in the middle of its slot, and its flat side runs along with that.
    boxes += [((2.46, 1, .41), (2.54, 1.8, .59), white), ((2.44, 1.15, .47), (2.56, 1.7, .53), red_stone), ((2.46, 1.8, .12), (2.54, 2.5, .88), white), ((2.44, 1.98, .34), (2.56, 2.32, .66), red_stone)]
    draw(boxes, 42, 34, file, glowing)


def enchanting_table(file):
    """Red cloth on dark stone, with a diamond in each corner, and an open book in the middle."""
    dark, cloth, gem = speckled((38, 30, 52), 5, 10), speckled((150, 42, 40), 6, 10), speckled((96, 214, 196), 7, 14)
    boxes = [((0, 0, 0), (1, .6, 1), dark), ((0, .6, 0), (1, .75, 1), cloth)]
    for x in (0, .78):
        for z in (0, .78):
            boxes.append(((x - .01, .55, z - .01), (x + .23, .77, z + .23), gem))
    # The book: a thick cover that shows all round, and two blocks of pages with the fold between them.
    leather, paper = speckled((116, 58, 30), 8, 8), speckled((240, 228, 198), 9, 6)

    def written(u, v):
        """Short lines of writing across both pages, with a margin."""
        out, row, across = paper(u, v), ((v - .32) * 10).astype(int), abs(u - .5)
        ink = ((v - .32) * 10 % 1 < .45) & (v > .32) & (row < 4) & (across > .05) & (across < .24 - .05 * (row % 3 == 2))
        return np.where(ink[..., None], (182, 154, 120), out)
    table = len(boxes)
    boxes += [((.14, .75, .21), (.86, .775, .79), leather)]
    boxes += [((.20, .775, .27), (.49, .82, .73), written), ((.51, .775, .27), (.80, .82, .73), written),
              ((.484, .775, .27), (.516, .821, .73), speckled((70, 46, 32), 10, 4))]
    # The sides of the book are so thin that hatching would only make them a dark band, so it gets none.
    draw(boxes, 45, 34, file, glowing=range(table, len(boxes)))


def mask(file):
    """
    The iron mask that every Archivist wears, in its hood, close up. No boxes here: every pixel has its place on the face, as the angle
    to the side and the height, and from that come its relief, its colour and how much sun it gets.
    """
    w, h, scale = 560, 620, 250
    py, px = np.mgrid[0:h, 0:w]
    x, y = (px - w / 2) / scale, (h * .44 - py) / scale
    # The face is a little smaller than the hood, and in the middle of it.
    u, v = (x - .03) / .88, (y + .01) / .88
    turn = np.radians(20)
    angle = np.degrees(np.arcsin((u / .82).clip(-1, 1)) + turn)
    side = abs(angle)
    relief, colour = np.full((h, w), -9.), np.zeros((h, w, 3))
    glows, in_shadow = np.zeros((h, w), bool), np.zeros((h, w), bool)
    grain = lambda colour, seed, amount, cell=1: speckled(colour, seed, amount, cell)(px / 130, py / 130)
    iron, light, dark, rust = grain((124, 130, 136), 21, 11), grain((172, 177, 180), 23, 9), np.full((h, w, 3), (36, 33, 38.)), grain((142, 92, 62), 24, 14)
    cloth, red = grain((78, 70, 90), 25, 7, 2), grain((146, 48, 45), 26, 9, 2)

    def put(where, height, paint, shadow=False, glow=False):
        relief[where] = (height if np.isscalar(height) else height[where])
        colour[where] = paint[where]
        in_shadow[where], glows[where] = shadow, glow

    # The hood: as square as the heads in the game, with its corners cut off a little, and wide where it falls on the shoulders.
    top, foot = .98, -1.3
    half = .74 + .24 * ((top - y) / .24).clip(0, 1) + .16 * ((-.55 - y) / .7).clip(0, 1) ** 1.5
    off = x - .05
    ragged = .035 * np.sin(x * 23) + .02 * np.sin(x * 51)
    hood = (abs(off) < half) & (y < top) & (y > foot + ragged)
    fold = .025 * np.sin(off * 19 + y * 2.5) * (y < .1)
    put(hood, -.42 * (off / half) ** 2 + fold, cloth)
    across, along = abs(x + .03), abs(y + .06)

    def square(wide, high, cut):
        return (across < wide) & (along < high) & (across + along < wide + high - cut)
    hem = hood & square(.84, .88, .10)
    put(hem, .06 + 0 * x, red)
    inside = square(.72, .76, .06)
    put(inside, -.5 + 0 * x, dark, shadow=True)

    # The plate, which narrows to the chin.
    chin = -.98 + .0062 * (side - 20).clip(0, 99) + .010 * (side - 42).clip(0, 99)
    plate = (side < 60) & (v < .70 - .0016 * side) & (v > chin) & (abs(u) < .80)
    bent = .82 * np.cos(np.radians(angle) - turn) - .82
    put(plate, bent, iron)
    worn = plate & (speckled((0, 0, 0), 31, 1, 2)(px / 420, py / 420)[..., 0] + .9 * (angle / 60) - .9 * v > 1.05) & (angle > 26)
    put(worn, bent, rust)
    # Two cheek plates, each with a seam beside it.
    put(plate & (abs(side - 33 - 9 * (v + .1)) < 1.1) & (v < -.06), bent - .05, dark)
    put(plate & (v > .40) & (abs(v - .44) < .012), bent - .05, dark)
    brow = .20 + .0024 * side
    put(plate & (v > brow) & (v < brow + .15), bent + .09, light)
    slit = plate & (side < 52) & (v < brow) & (v > -.08 + .0006 * side)
    put(slit, bent - .12, dark, shadow=True)
    put(slit & (side < 46) & (v < brow - .075) & (v > -.025 + .0006 * side), bent - .10, grain((252, 214, 110), 27, 10), glow=True)
    put(plate & (side < 5.5 + 5 * (-.1 - v).clip(0, 1)) & (v < -.08) & (v > -.52), bent + .08, light)
    put(plate & (side < 4.5) & (v > brow + .1), bent + .07, light)
    put(plate & (side < 25) & (v < -.72), bent + .08, light)
    for at in (16, 25):
        put(plate & (abs(side - at) < 2.6) & (v < -.27 - .004 * at) & (v > -.60 + .003 * at), bent - .07, dark)
    for at, high in ((53, .56), (53, -.20), (44, -.55), (14, .56), (18, -.84)):
        for way in (-1, 1):
            far = np.hypot(np.radians(angle - way * at) * .82, v - high)
            put(plate & (far < .045), bent + .05 + .05 * np.sqrt((1 - (far / .045) ** 2).clip(0, 1)), light)

    shape = relief > -9
    # The sun stands at the upper left. What lies deep between raised parts gets less of it.
    smooth = np.where(shape, relief, 0)
    for _ in range(3):
        smooth = (smooth + np.roll(smooth, 2, 0) + np.roll(smooth, -2, 0) + np.roll(smooth, 2, 1) + np.roll(smooth, -2, 1)) / 5
    slope_y, slope_x = np.gradient(smooth, 1 / scale)
    sun = (.42 * slope_x + .50 * -slope_y * -1 + .62) / np.sqrt(1 + slope_x ** 2 + slope_y ** 2)
    sun = np.where(in_shadow, .12, (sun * .9).clip(0, 1))
    away = ((2 - relief) * 400000).astype(int)
    picture, faces = np.zeros((h, w, 4), 'u1'), np.zeros((h, w, 3), 'u1')
    picture[..., :3], picture[..., 3] = colour.clip(0, 255), shape * 255
    faces[..., 0], faces[..., 2] = glows * 128, sun * 255
    depth = np.stack([away >> 16, away >> 8 & 255, away & 255], -1).astype('u1')
    for name, a in (('colour', picture), ('faces', faces), ('depth', depth)):
        Image.fromarray(a).save(f'{file}_{name}.png')
