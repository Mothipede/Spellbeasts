"""The chapter about runesilver in the bestiary of Extended: the ore and the runeroot in the walls of the caves, and the table where gear is upgraded."""
import numpy as np

import scenes
from scenes import speckled

def block(name, brighter=1.0):
    """The sides of a block as they are in the game."""
    picture = scenes.texture(f'block/{name}')[:16, :16, :3].astype(float) * brighter

    def paint(u, v):
        return picture[(v % 1 * 16).astype(int) % 16, (u % 1 * 16).astype(int) % 16]
    return paint


def in_the_wall(file, picture, is_it, out, brighter=1.0):
    """One or more blocks of it above each other in a piece of cave wall. What is_it says yes to stands out of the wall."""
    high = len(picture) // 16
    wall = block('pressed_paper_1', 1.25)
    boxes = [((-.12, -.12, 0), (1.1, high + .06, .6), wall), ((-.3, -.12, .2), (1.3, high - .3, .7), wall), ((.72, -.12, -.16), (1.1, .08, 0), wall)]
    stone = len(boxes)
    for row, column in np.argwhere(is_it(picture.astype(float))):
        colour = picture[row, column, :3] * brighter
        x, y = 1 - (column + 1) / 16, high - (row + 1) / 16
        boxes.append(((x, y, -out), (x + 1 / 16, y + 1 / 16, 0), lambda u, v, colour=colour: np.broadcast_to(colour, (*np.shape(u), 3))))
    scenes.draw(boxes, 24, 16, file, glowing=range(stone, len(boxes)))


def runesilver(file):
    def crystal(p):
        return p[..., :3].mean(-1) > 100
    in_the_wall(file, scenes.texture('block/runesilver_ore')[:16], crystal, .1)


def long_root(name):
    """The top and the bottom of a long root. The pictures of roots have one drawing in each column, and below the single block the top, the middle and the bottom of a long one."""
    picture = scenes.texture(f'block/{name}')[:, 32:48]
    return np.concatenate([picture[16:32], picture[48:64]])


def runeroot(file):
    """Painted flat in the rock, as in the game."""
    in_the_wall(file, long_root('rooted_rock'), lambda p: np.full(p.shape[:2], True), .01, 1.05)


def runeroot_for_sketch(file):
    """A sketch has only lines, so here it stands out of the rock."""
    in_the_wall(file, long_root('runeroot'), lambda p: p[..., 3] > 0, .16)


def upgrade(file):
    """A smithing table with the upgrade lying on it."""
    wood, dark = speckled((128, 84, 56), 4, 14), speckled((72, 58, 62), 5, 12)
    picture = scenes.texture('item/runesilver_upgrade')
    solid = np.argwhere(picture[..., 3] > 0)
    boxes = [((0, 0, 0), (1, .78, 1), wood), ((-.02, .78, -.02), (1.02, 1, 1.02), dark)]
    for x in (-.01, .87):
        for z in (-.01, .87):
            boxes.append(((x, 0, z), (x + .14, .78, z + .14), dark))
    for row, column in solid:
        colour = np.array(picture[row, column, :3], float) * 1.35
        # Its upper end points away from whoever looks.
        x, z = .98 - column * .06, .98 - row * .06
        boxes.append(((x - .06, 1, z - .06), (x, 1.17, z), lambda u, v, colour=colour: np.broadcast_to(colour, (*np.shape(u), 3))))
    scenes.draw(boxes, 30, 38, file)


DRAWINGS = [runesilver, runeroot, upgrade]
# What the sketch of an undiscovered one is made from, where it isn't the same.
SKETCHES = {runeroot: runeroot_for_sketch}
