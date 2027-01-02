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


def crystal(colour):
    return colour.mean() > 125 or colour[0] - colour[2] > 60


def bark(colour):
    return colour[0] - colour[2] > 22 and colour.mean() > 60


def in_the_wall(file, name, is_it, high, out, brighter=1.0):
    """So many blocks of it above each other in a piece of cave wall. What isn't stone in the picture of the block stands out of the wall."""
    picture = scenes.texture(f'block/{name}')[:16, :, :3].astype(float)
    wall = block('pressed_paper_1', 1.25)
    boxes = [((-.12, -.12, 0), (1.1, high + .06, .6), wall), ((-.3, -.12, .2), (1.3, high - .3, .7), wall), ((.72, -.12, -.16), (1.1, .08, 0), wall)]
    stone = len(boxes)
    for row in range(16 * high):
        for column in range(16):
            colour = picture[row % 16, column]
            if is_it(colour):
                x, y = 1 - (column + 1) / 16, high - (row + 1) / 16
                boxes.append(((x, y, -out), (x + 1 / 16, y + 1 / 16, 0), lambda u, v, colour=colour * brighter: np.broadcast_to(colour, (*np.shape(u), 3))))
    scenes.draw(boxes, 24, 16, file, glowing=range(stone, len(boxes)))


def runesilver(file):
    in_the_wall(file, 'runesilver_ore', crystal, 1, .1)


def runeroot(file):
    in_the_wall(file, 'runeroot', bark, 2, .16, 1.25)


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
