"""Things that are no creatures, built from a few boxes and seen the same way as a creature in kit.Poses: colour, faces and depth."""
import os

import numpy as np
from PIL import Image

SIZE = 620
BLOCKS = os.path.join(os.path.dirname(__file__), '../../extended/src/main/resources/assets/spellbeasts/textures/block')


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


def draw(boxes, turn, tip, file, glowing=()):
    """boxes: (low corner, high corner, paint), in blocks, with y up. turn and tip in degrees, as in poses.txt."""
    t, p = np.radians(turn), np.radians(tip)
    right = np.array([-np.cos(t), 0, np.sin(t)])
    up = np.array([np.sin(t) * np.sin(p), np.cos(p), np.cos(t) * np.sin(p)])
    ahead = np.array([np.sin(t) * np.cos(p), -np.sin(p), np.cos(t) * np.cos(p)])
    corners = np.array([[(b[i >> k & 1][k]) for k in range(3)] for b in boxes for i in range(8)], float)
    xs, ys = corners @ right, corners @ up
    scale = SIZE / max(np.ptp(xs), np.ptp(ys))
    w, h = int(np.ptp(xs) * scale) + 20, int(np.ptp(ys) * scale) + 20
    py, px = np.mgrid[0:h, 0:w]
    x, y = (px - 10) / scale + xs.min(), ys.max() - (py - 10) / scale
    start = x[..., None] * right + y[..., None] * up - 40 * ahead
    nearest = np.full((h, w), 1e9)
    colour, faces, depth = np.zeros((h, w, 4), 'u1'), np.zeros((h, w, 3), 'u1'), np.zeros((h, w, 3), 'u1')
    for n, (low, high, paint) in enumerate(boxes):
        # Only the part of the picture that the box can be in.
        own = corners[n * 8:n * 8 + 8]
        own_x, own_y = (own @ right - xs.min()) * scale + 10, (ys.max() - own @ up) * scale + 10
        part = slice(max(0, int(own_y.min()) - 1), int(own_y.max()) + 2), slice(max(0, int(own_x.min()) - 1), int(own_x.max()) + 2)
        box_start, box_nearest = start[part], nearest[part]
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
            faces[part][hit] = (axis + (128 if n in glowing else 0), (n + 1) % 256, (60, 205, 130)[axis])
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
    return np.asarray(Image.open(f'{BLOCKS}/{name}.png').convert('RGBA'))


def keystone(x, z):
    """A keystone of Extended with its key turned. Its runes are the ones from the game, but larger, so that they can be read on a small drawing."""
    along = z in (0, 4)
    stone, band, plate = speckled((46, 35, 33), 21, 5), np.array((128, 114, 106)), np.array((98, 88, 84))
    rune = texture('keystone_north_open' if along else 'keystone_west_open')[5:12, 5:10]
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
    sky, shine = texture('bookwild_portal')[..., :3], speckled((196, 52, 36), 16, 40)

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
    boxes += [((.26, .75, .28), (.74, .79, .72), speckled((120, 60, 34), 8, 8)), ((.29, .79, .31), (.495, .86, .69), speckled((238, 226, 196), 9, 8)),
              ((.505, .79, .31), (.71, .86, .69), speckled((238, 226, 196), 9, 8))]
    draw(boxes, 42, 28, file)
