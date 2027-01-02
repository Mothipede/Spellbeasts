"""The chapter about runesilver in the bestiary of Extended: the ore in its wall, the runeroot, and the table where gear is upgraded."""
import math

import numpy as np

import scenes
from scenes import speckled

ROCK = ['pressed_paper', 'pressed_paper_1', 'pressed_paper_2', 'pressed_paper_3']


def block(name, brighter=1.0):
    """The sides of a block as they are in the game."""
    picture = scenes.texture(f'block/{name}')[:16, :16, :3].astype(float) * brighter

    def paint(u, v):
        return picture[(v % 1 * 16).astype(int) % 16, (u % 1 * 16).astype(int) % 16]
    return paint


def cube(x, y, z, paint):
    return (x, y, z), (x + 1, y + 1, z + 1), paint


def rock(x, y, z):
    return cube(x, y, z, block(ROCK[(x * 5 + y * 3 + z * 7) % 4], 1.5))


def runesilver(file):
    """Ore in a piece of cave wall, close up. Its crystals stand out of the stone."""
    picture = scenes.texture('block/runesilver_ore')[..., :3].astype(float)
    wall = block('pressed_paper_1', 1.25)
    boxes = [((-.12, -.12, 0), (1.1, 1.06, .6), wall), ((-.3, -.12, .2), (1.3, .7, .7), wall), ((.72, -.12, -.16), (1.1, .08, 0), wall)]
    stone = len(boxes)
    # What is lighter or redder than the stone around it is crystal.
    for row in range(16):
        for column in range(16):
            colour = picture[row, column]
            is_red = colour[0] - colour[2] > 60
            if colour.mean() > 125 or is_red:
                x, y = 1 - (column + 1) / 16, 1 - (row + 1) / 16
                boxes.append(((x, y, -.1), (x + 1 / 16, y + 1 / 16, 0), lambda u, v, colour=colour: np.broadcast_to(colour, (*np.shape(u), 3))))
    scenes.draw(boxes, 24, 16, file, glowing=range(stone, len(boxes)))


def runeroot(file):
    """Strands that come out of the ceiling, wind around each other, and part again over the floor. Their veins glow."""
    bark, vein = speckled((92, 56, 52), 3, 12, 2), speckled((226, 74, 84), 5, 12)
    boxes, veins, steps = [], [], 8
    for strand in range(4):
        for up in range(6 * steps + 1):
            y = up / steps
            far = .5 + (2.3 if strand % 2 else 1.7) * min((abs(y - 3) / 3) ** 2, 1.1)
            angle = .6 + strand * math.pi / 2 + y * .42
            half = (.84 - .1 * abs(y - 3)) / 2
            x, z = math.cos(angle) * far, math.sin(angle) * far
            boxes.append(((x - half, y, z - half), (x + half, y + 1.1 / steps, z + half), bark))
            # A vein on the side that one sees, with gaps in it.
            if (up + strand * 5) % 15 < 10:
                veins.append(((x - .05 + .12 * math.sin(y * 3), y, z - half - .03), (x + .07 + .12 * math.sin(y * 3), y + 1.1 / steps, z - half), vein))
    for x in range(-3, 3):
        for z in range(-3, 3):
            if (x, z) not in ((-3, 2), (2, -3), (-3, -3), (2, 2)):
                boxes.append(((x, -.6, z), (x + 1, 0, z + 1), block(ROCK[(x + z) % 4], 1.6)))
            if -3 < x < 2 and z > -2:
                boxes.append(((x, 6, z), (x + 1, 6.6, z + 1), block(ROCK[(x + z) % 4], 1.6)))
    scenes.draw(boxes + veins, 30, 14, file, glowing=range(len(boxes), len(boxes) + len(veins)))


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
