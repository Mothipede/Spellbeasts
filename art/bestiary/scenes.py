"""Things that are no creatures, built from a few boxes and seen the same way as a creature in kit.Poses: colour, faces and depth."""
import numpy as np
from PIL import Image

SIZE = 620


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
        return np.where(gap[..., None], np.array(colour, float) * .3, stone(u, v))
    return paint


def stars(colour, star, seed):
    """Lights in the dark, each two sixteenths of a block wide."""
    deep, lights = speckled(colour, seed, 8), np.random.default_rng(seed + 1).random((64, 64)) < .07

    def paint(u, v):
        return np.where(lights[(v * 8).astype(int) % 64, (u * 8).astype(int) % 64][..., None], np.array(star, float), deep(u, v))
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
        for axis in range(3):
            plane = low[axis] if ahead[axis] > 0 else high[axis]
            far = (plane - start[..., axis]) / ahead[axis]
            at = start + far[..., None] * ahead
            hit = far < nearest
            for other in range(3):
                if other != axis:
                    hit &= (at[..., other] >= low[other]) & (at[..., other] < high[other])
            if not hit.any():
                continue
            u, v = (at[..., 2], -at[..., 1]) if axis == 0 else (at[..., 0], at[..., 2]) if axis == 1 else (at[..., 0], -at[..., 1])
            colour[hit, :3] = paint(u[hit], v[hit]).clip(0, 255)
            colour[hit, 3] = 255
            faces[hit] = (axis + (128 if n in glowing else 0), (n + 1) % 256, (60, 205, 130)[axis])
            away = ((far[hit] - 20) * 400000).astype(int) & 0xFFFFFF
            depth[hit] = np.stack([away >> 16, away >> 8 & 255, away & 255], -1)
            nearest[hit] = far[hit]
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


def old_portal(file):
    """The ring around the portal of Extended, sunk into the ground, with a keyhole in the middle of each side and something red in the corners."""
    stone, lock, red = (set_apart(speckled(*one)) for one in (((62, 58, 64), 11, 16), ((96, 88, 92), 12, 12), ((158, 34, 28), 13, 26, 2)))
    brick = broad_bricks((78, 70, 76), 11)
    hole = speckled((18, 13, 16), 14, 3)
    deep, shine, brass = stars((40, 8, 12), (255, 120, 96), 15), speckled((255, 112, 70), 16, 20), speckled((206, 164, 76), 17, 12)
    boxes, glowing = [], []
    for x in range(5):
        for z in range(5):
            if 0 < x < 4 and 0 < z < 4:
                continue
            paint = red if x in (0, 4) and z in (0, 4) else lock if 2 in (x, z) else brick
            boxes.append(((x, 0, z), (x + 1, 1, z + 1), paint))
            if paint is lock:
                # The slot runs along the ring, but points at the portal where the key is in.
                wide, long = (.36, .1) if z == 4 else (.1, .36)
                boxes += [((x + .5 - wide, 1, z + .5 - long), (x + .5 + wide, 1.03, z + .5 + long), hole)]
    glowing.append(len(boxes))
    boxes.append(((1, .5, 1), (4, .75, 4), deep))
    for low, high in (((1, .5, 1), (4, .95, 1.07)), ((1, .5, 3.93), (4, .95, 4)), ((1, .5, 1), (1.07, .95, 4)), ((3.93, .5, 1), (4, .95, 4))):
        glowing.append(len(boxes))
        boxes.append((low, high, shine))
    # What time has done to it, and the key that somebody left behind.
    boxes += [((-.9, 0, 1.4), (-.3, .45, 2), stone), ((3.2, 0, -1.1), (3.9, .5, -.5), stone), ((1.1, 0, -.9), (1.5, .3, -.5), stone), ((5.3, 0, 2.9), (5.8, .4, 3.4), stone)]
    boxes += [((2.45, 1, .3), (2.55, 1.55, .4), brass), ((2.3, 1.55, .28), (2.7, 1.85, .42), brass)]
    draw(boxes, 32, 36, file, glowing)


def enchanting_table(file):
    """Red cloth on dark stone, with a diamond in each corner."""
    dark, cloth, gem = speckled((38, 30, 52), 5, 10), speckled((150, 42, 40), 6, 10), speckled((96, 214, 196), 7, 14)
    boxes = [((0, 0, 0), (1, .6, 1), dark), ((0, .6, 0), (1, .75, 1), cloth)]
    for x in (0, .78):
        for z in (0, .78):
            boxes.append(((x - .01, .55, z - .01), (x + .23, .77, z + .23), gem))
    boxes += [((.3, .9, .3), (.72, .96, .7), speckled((120, 60, 34), 8, 8)), ((.33, .96, .32), (.50, 1.02, .68), speckled((238, 226, 196), 9, 8)),
              ((.52, .96, .32), (.69, 1.02, .68), speckled((238, 226, 196), 9, 8))]
    draw(boxes, 42, 28, file)
