"""
Draws everything one sees in the bestiary, into the textures of the base mod. Needs Pillow and numpy.

    java -cp build/art/classes kit.Poses art/bestiary/poses.txt build/art/poses     after every change to a beast
    python3 art/bestiary/paint.py

After that, build/art/bestiary.png shows all drawings at once.
"""
import json
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

import metal
import scenes
import wilds
from hand import FADED, INK, PAPER, RED, Pose, blend, inked, moved, noise, open_book, rough

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..', '..')
ASSETS = os.path.join(ROOT, 'base/src/main/resources/assets/spellbeasts')
POSES = os.path.join(ROOT, 'build/art/poses')
LEATHER = ((38, 9, 10), (82, 20, 22), (118, 38, 36))

# The sizes that BestiaryScreen counts on.
DRAWING = (128, 98)
SMALL = (34, 30)
PERSON = (128, 150)
IN_THE_AIR = {'bat', 'goldwing', 'hushmoth', 'lure_angler', 'quiet_one', 'squid'}
IN_EXTENDED = {'bloat_leech', 'bone_vulture', 'clinger', 'glutton_hound', 'gone_cat', 'grave_rat', 'grudge_goat', 'horn_snail', 'lure_angler', 'pale_adder'}
# Only for the lore pages.
IN_LORE = {'catcher', 'guard', 'scribe', 'keymaster', 'shapeshifter', 'shapeshifter_lakes', 'shapeshifter_caves'}


def save(image, path):
    path = os.path.join(ASSETS, 'textures', path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    image.save(path, optimize=True)


def place(sheet, image, x, y, size):
    """In the middle of its place, standing on the lower edge."""
    sheet.alpha_composite(image, (x + (size[0] - image.width) // 2, y + size[1] - image.height))


# Beasts

def beast(name, seed, to=None):
    """One picture with four places: the rough one, the finished one, the rare one and the small one."""
    pose, on_ground = Pose(f'{POSES}/{name}'), name not in IN_THE_AIR
    sheet = Image.new('RGBA', (256, 200))
    size = pose.size_within(*DRAWING)
    place(sheet, rough(pose, size, seed, on_ground), 0, 0, DRAWING)
    place(sheet, inked(pose, size, seed, on_ground), 128, 0, DRAWING)
    if os.path.exists(f'{POSES}/{name}_rare_colour.png'):
        rare = Pose(f'{POSES}/{name}_rare')
        place(sheet, inked(rare, rare.size_within(*DRAWING), seed, on_ground), 0, 100, DRAWING)
    place(sheet, inked(pose, pose.size_within(*SMALL), seed, False, step=.2), 128, 100, SMALL)
    (to or save)(sheet, f'gui/bestiary/beast/{name}.png')
    return sheet


# The lore pages: the rough drawing on the left, the finished one on the right

def lore():
    scenes.old_door(f'{POSES}/old_door')
    scenes.mask(f'{POSES}/mask')
    pages = {1: [('mask', 118, 134, 5, 8)],
             # Each of the three has a part of the picture to himself, because they get their colours one by one: see ArchivistDrawing.
             2: [('catcher', 58, 76, 0, 0), ('guard', 68, 92, 60, 30), ('scribe', 58, 72, 0, 78)],
             3: [('old_door', 126, 120, 1, 14)], 4: [('keymaster', 126, 146, 1, 2)]}
    for seed, (page, people) in enumerate(pages.items(), 4):
        sheet = Image.new('RGBA', (2 * PERSON[0], PERSON[1]))
        for name, width, height, x, y in people:
            pose = Pose(f'{POSES}/{name}')
            size = pose.size_within(width, height)
            heard = Pose(f'{POSES}/{name}_heard') if name == 'old_door' else pose
            place(sheet, rough(heard, size, seed, name != 'mask'), x, y, (width, height))
            place(sheet, inked(pose, size, seed, name != 'mask', step={'old_door': .25, 'mask': .12}.get(name, .07), shake=.5 if name == 'mask' else 1.0), PERSON[0] + x, y, (width, height))
        save(sheet, f'gui/bestiary/lore/{page}.png')
        yield sheet


# The chapter that Extended adds: its drawing, and its ribbon beside that

EXTENDED = os.path.join(ROOT, 'extended/src/main/resources/assets/spellbeasts/textures/gui/bestiary')


def save_extended(image, name):
    path = f'{EXTENDED}/{name}.png'
    os.makedirs(os.path.dirname(path), exist_ok=True)
    image.save(path, optimize=True)


def portal():
    scenes.old_portal(f'{POSES}/old_portal')
    pose = Pose(f'{POSES}/old_portal')
    size = pose.size_within(126, 130)
    sheet = Image.new('RGBA', (144, 2 * PERSON[1]))
    place(sheet, inked(pose, size, 9, False, .2, clear=True), 0, 8, (128, 130))
    # Below it what stands there until the page is found.
    place(sheet, rough(pose, size, 9, False), 0, PERSON[1] + 8, (128, 130))
    ribbon_strips(sheet, PERSON[0], ['.#####.', '#.....#', '#.#.#.#', '#..#..#', '#.#.#.#', '#.....#', '.#####.'], (112, 52, 84))
    save_extended(sheet, 'portal')
    return sheet


def save_extended_beast(image, path):
    save_extended(image, path.removeprefix('gui/bestiary/').removesuffix('.png'))


def wild_place(draw):
    """The same four places as on the sheet of a beast, without a rare one."""
    name = draw.__name__
    draw(f'{POSES}/{name}')
    pose = Pose(f'{POSES}/{name}')
    sheet = Image.new('RGBA', (256, 200))
    size = pose.size_within(*DRAWING)
    # The ruin is the largest of them, and so the steps in it are larger too.
    step = {'ruins': 1.6, 'prayer': .09}.get(name, .5)
    # The altar is small, and its runes have to be read.
    hand = dict(clear=True, shake=.3, thick=.97) if name == 'prayer' else {}
    place(sheet, rough(pose, size, 3, False), 0, 0, DRAWING)
    place(sheet, inked(pose, size, 3, False, step=step, **hand), 128, 0, DRAWING)
    place(sheet, inked(pose, pose.size_within(*SMALL), 3, False, step=step * 4, **hand), 128, 100, SMALL)
    save_extended(sheet, f'wilds/{name}')
    return sheet


def shapeshifters():
    """Three of them for their own page, with the same four places. Those in White shows one alone."""
    sheet = Image.new('RGBA', (256, 200))
    # The two behind stand a little further away.
    for name, height, x, y in (('shapeshifter_lakes', 78, 2, 4), ('shapeshifter_caves', 78, 80, 2), ('shapeshifter', 88, 36, 10)):
        pose = Pose(f'{POSES}/{name}')
        size = pose.size_within(54, height)
        place(sheet, rough(pose, size, 12), x, y, (48, height))
        place(sheet, inked(pose, size, 12), 128 + x, y, (48, height))
        place(sheet, inked(pose, pose.size_within(15, height // 3), 12, False, step=.2), 128 + x // 4, 100 + y // 4, (13, height // 3))
    save_extended(sheet, 'wilds/shapeshifter')
    alone = beast('shapeshifter', 12, lambda image, path: save_extended(image, 'wilds/those_in_white'))
    return [sheet, alone]


def metals():
    """For the chapter about runesilver, with the same four places as the lands. fine is for the rough ones, and step for the finished ones."""
    sheets = []
    for draw, fine, step in zip(metal.DRAWINGS, (.35, .35, .5), (.1, .13, .1)):
        name = draw.__name__
        draw(f'{POSES}/{name}')
        pose = sketch = Pose(f'{POSES}/{name}')
        if draw in metal.SKETCHES:
            metal.SKETCHES[draw](f'{POSES}/{name}_sketch')
            sketch = Pose(f'{POSES}/{name}_sketch')
        size = pose.size_within(*DRAWING)
        sheet = Image.new('RGBA', (256, 200))
        place(sheet, rough(sketch, size, 3, False, fine), 0, 0, DRAWING)
        place(sheet, inked(pose, size, 3, False, step=step, shake=.3, clear=True), 128, 0, DRAWING)
        place(sheet, inked(pose, pose.size_within(*SMALL), 3, False, step=step * 4), 128, 100, SMALL)
        save_extended(sheet, f'metal/{name}')
        sheets.append(sheet)
    return sheets


def wilds_and_curses():
    """The ribbons of all chapters of Extended but the portal lie in one picture, 16 apart."""
    ribbon = Image.new('RGBA', (48, 96))
    ribbon_strips(ribbon, 0, ['..#....', '.##..#.', '.##.##.', '###.##.', '######.', '#######', '#######'], (142, 78, 38))
    ribbon_strips(ribbon, 16, ['.#####.', '#######', '#..#..#', '#######', '.##.##.', '.#####.', '.#.#.#.'], (52, 66, 54))
    ribbon_strips(ribbon, 32, ['...#...', '..###..', '.##.##.', '.#...#.', '.##.##.', '..###..', '...#...'], (168, 164, 168), (142, 30, 34))
    save_extended(ribbon, 'ribbons_extended')
    return [wild_place(draw) for draw in wilds.LANDS + wilds.SITES] + shapeshifters()


# The book

ICONS = [
    ['..#.#..', '..#.#..', '#.....#', '#.###.#', '.#####.', '.#####.', '..#.#..'],
    ['...#...', '...#...', '..###..', '#######', '..###..', '...#...', '...#...'],
    ['#######', '#..#..#', '#.##..#', '#..##.#', '#..#..#', '#######', '.#...#.'],
    ['..###..', '.#...#.', '.#...#.', '..###..', '...#...', '...##..', '...##..'],
    ['#.....#', '.#...#.', '..#.#..', '...#...', '..#.#..', '.#...#.', '#.....#'],
    ['..###..', '.#...#.', '....##.', '...#...', '...#...', '.......', '...#...']]
CLOTH = [(122, 44, 38), (84, 62, 112), (44, 84, 104), (58, 58, 62), (74, 98, 52), (160, 118, 46)]


def ribbon(sheet, x, y, length, icon, cloth, thread):
    """A strip of cloth, 13 wide, with a cut end at the top."""
    draw = ImageDraw.Draw(sheet)
    for j in range(length):
        for i in range(13):
            if j < 6 - abs(i - 6):
                continue
            shade = blend(cloth, (255, 235, 200), .18) if i == 2 else blend(cloth, (0, 0, 0), .35) if i in (0, 12) else blend(cloth, (0, 0, 0), .10 if (i + j) % 3 == 0 else 0)
            draw.point((x + i, y + j), fill=shade)
    for j, row in enumerate(icon):
        for i, mark in enumerate(row):
            if mark == '#':
                draw.point((x + 3 + i, y + 8 + j), fill=thread)


def ribbon_strips(sheet, x, icon, cloth, thread=(240, 222, 182)):
    """One below the other: closed, closed and lit, and open, which lies on the page."""
    draw = ImageDraw.Draw(sheet)
    ribbon(sheet, x, 0, 26, icon, cloth, thread)
    ribbon(sheet, x, 27, 26, icon, blend(cloth, (255, 226, 170), .55), (255, 255, 255) if sum(thread) > 400 else thread)
    ribbon(sheet, x, 54, 39, icon, cloth, thread)
    # Cut off straight, with a shadow on the paper.
    draw.line((x, 92, x + 12, 92), fill=blend(cloth, (0, 0, 0), .45))
    draw.line((x + 1, 93, x + 13, 93), fill=(70, 45, 20, 90))
    draw.line((x + 13, 82, x + 13, 92), fill=(70, 45, 20, 90))


def ribbons():
    sheet = Image.new('RGBA', (96, 96))
    for n, (icon, cloth) in enumerate(zip(ICONS, CLOTH)):
        ribbon_strips(sheet, n * 16, icon, cloth)
    save(sheet, 'gui/bestiary/ribbons.png')


def shape(rows):
    return np.array([[mark == 'x' for mark in row] for row in rows])


QUESTION = ['..xxxxx...', '.xx...xx..', 'xx.....xx.', 'x......xx.', '.......xx.', '......xx..', '.....xx...', '....xx....', '....x.....', '....x.....', '..........', '....xx....',
            '...xxxx...', '....xx....']


def question(size):
    """A question mark drawn with the pen, hatched, for everything that isn't known yet."""
    small = Image.fromarray(shape(QUESTION).astype('u1') * 255)
    mark = np.pad(np.asarray(small.resize((10 * size * 2, 14 * size * 2), Image.BICUBIC).resize((10 * size, 14 * size))) > 110, 3)
    h, w = mark.shape
    press = noise(w, h, 8, 4)
    ys, xs = np.mgrid[0:h, 0:w]
    edge = mark & ~(moved(mark, 1, 0, False) & moved(mark, -1, 0, False) & moved(mark, 0, 1, False) & moved(mark, 0, -1, False))
    out = np.zeros((h, w, 4), 'u1')
    out[edge & (press > .2) | mark & ((xs + ys) % 4 == 0) | moved(edge, 2, 1, False) & ~mark & (press > .6)] = (*FADED, 255)
    return Image.fromarray(out)


def marks():
    """Small things that the pen draws: see the places in BestiaryScreen."""
    sheet = Image.new('RGBA', (160, 64))
    draw = ImageDraw.Draw(sheet)
    for x, colour, is_ticked in ((0, FADED, False), (16, INK, True)):
        y = 4
        for a, b in (((0, 1), (0, 7)), ((0, 7), (6, 7)), ((6, 7), (7, 1)), ((7, 1), (1, 0))):
            draw.line((x + a[0], y + a[1], x + b[0], y + b[1]), fill=colour)
        if is_ticked:
            draw.line([(x + 2, y + 3), (x + 3, y + 5), (x + 4, y + 5), (x + 9, y - 2)], fill=RED)
            draw.line([(x + 2, y + 4), (x + 3, y + 6)], fill=RED)
    # The line under a title.
    for x in range(140):
        draw.point((x, 16 + (1 if (x // 13) % 3 == 1 else 0)), fill=INK)
    # Arrows that turn the page, and the same with the mouse on them.
    for x, colour in ((0, blend(FADED, INK, .35)), (20, RED)):
        draw.line([(x + 1, 27), (x + 6, 26), (x + 15, 27)], fill=colour)
        draw.line([(x + 15, 27), (x + 10, 22)], fill=colour)
        draw.line([(x + 15, 27), (x + 11, 32), (x + 10, 32)], fill=colour)
        back = sheet.crop((x, 20, x + 18, 34)).transpose(Image.FLIP_LEFT_RIGHT)
        sheet.paste(back, (x + 40, 20))
    sheet.alpha_composite(question(2), (96, 18))
    save(sheet, 'gui/bestiary/marks.png')


def torn():
    """The rest of a page that somebody tore out, along the fold."""
    sheet = Image.new('RGBA', (48, 194))
    wide, fine = noise(200, 210, 5, 8), noise(200, 210, 3, 2)
    for y in range(194):
        edge = int(8 + wide[y, 10] * 16 + fine[y, 5] * 5)
        for x in range(edge - 3, edge + 3):
            sheet.putpixel((x, y), (150, 122, 82, 255) if x >= edge else (246, 234, 205, 255))
    save(sheet, 'gui/bestiary/torn.png')


# Maps: one painted map for each land, in the order of BeastGroup

WATER = (118, 164, 178)
# colour of the land, of its water, how much of it is water, the sign on the land
LANDS = [((218, 202, 150), WATER, .88, 'palm'), ((172, 184, 112), WATER, .34, 'grass'), ((134, 160, 96), WATER, .32, 'tree'), ((146, 150, 98), (112, 138, 120), .44, 'reed'),
         ((226, 230, 228), (150, 186, 204), .36, 'pine'), ((170, 166, 156), WATER, 0, 'peak'), ((224, 190, 126), (196, 132, 84), .34, 'dune'), ((96, 146, 80), WATER, .34, 'palm'),
         ((208, 196, 172), WATER, 0, 'stone'), ((164, 154, 190), (62, 84, 112), 0, 'crystal'), ((150, 64, 58), (224, 122, 46), .40, 'flame')]


def sign(draw, kind, x, y):
    strokes = {
        'grass': [((0, 0), (-1, -3)), ((1, 0), (1, -3)), ((2, 0), (3, -3))],
        'reed': [((0, 0), (0, -5)), ((2, 0), (2, -4)), ((4, 0), (5, -5))],
        'tree': [((1, 1), (1, -2)), ((-1, -2), (3, -2)), ((-2, -3), (-1, -6)), ((-1, -6), (3, -6)), ((4, -5), (3, -2))],
        'pine': [((1, 1), (1, -7)), ((-2, -1), (1, -4)), ((1, -4), (4, -1)), ((-1, -4), (1, -7)), ((1, -7), (3, -4))],
        'peak': [((-4, 1), (1, -6)), ((1, -6), (6, 1)), ((1, -6), (2, -2)), ((-1, -3), (1, -2))],
        'dune': [((-4, 0), (0, -2)), ((0, -2), (5, 0)), ((1, -1), (2, 0))],
        'palm': [((1, 1), (2, -5)), ((2, -5), (-2, -4)), ((2, -5), (6, -4)), ((2, -5), (0, -7)), ((2, -5), (4, -7))],
        'stone': [((-2, 0), (-1, -3)), ((-1, -3), (2, -3)), ((2, -3), (4, 0)), ((-2, 0), (4, 0))],
        'crystal': [((0, 0), (-1, -4)), ((-1, -4), (1, -7)), ((1, -7), (3, -4)), ((3, -4), (2, 0)), ((1, -7), (1, 0))],
        'flame': [((0, 0), (-2, -3)), ((-2, -3), (1, -7)), ((1, -7), (1, -4)), ((1, -4), (4, -5)), ((4, -5), (2, 0))]}[kind]
    for a, b in strokes:
        draw.line((x + a[0], y + a[1], x + b[0], y + b[1]), fill=INK)


def mountains(draw, taken, w, h):
    """Side by side and one behind the other, so that hardly any flat ground is left. Those further down stand in front."""
    rng = np.random.default_rng(12)
    spots = [(x + int(rng.integers(-5, 6)) + (11 if row % 2 else 0), y + int(rng.integers(-3, 4))) for row, y in enumerate(range(24, h + 20, 13)) for x in range(4, w + 20, 23)]
    # Small ones close to the way, in front of which nothing may stand.
    for x, foot, high, wide in sorted(((x, y, int(rng.integers(18, 27)), int(rng.integers(13, 17))) for x, y in spots), key=lambda m: m[1]):
        while any(p - wide - 2 < x < p + wide + 4 and foot - high - 5 < q < foot + 3 for p, q in taken):
            high, wide = high - 2, wide - 1
            if high < 7:
                break
        if high < 7:
            continue
        tip, left, right = (x + int(rng.integers(-2, 3)), foot - high), (x - wide, foot), (x + wide, foot)
        fold = [tip, (tip[0] + 3, foot - high * 3 // 4), (tip[0], foot - high // 2), (tip[0] + 3, foot - high // 4), (tip[0] + 1, foot)]
        draw.polygon([left, *fold], fill=(192, 184, 168))
        draw.polygon([*fold, right], fill=(146, 138, 130))
        for k in range(1, wide // 3):
            # The pen strokes of the side in the shade.
            x0, y0 = tip[0] + 3 + (right[0] - tip[0]) * k * 3 / wide, tip[1] + high * k * 3 / wide + 2
            draw.line((x0 - 1, y0, x0 - 3, min(foot - 1, y0 + high // 4)), fill=(88, 80, 78))
        if high > 14:
            def down(side, part):
                return tip[0] + (side[0] - tip[0]) * part, tip[1] + high * part
            draw.polygon([tip, down(left, .36), (tip[0] - 1, tip[1] + high * .26), (tip[0] + 1, tip[1] + high * .42), down(right, .3)], fill=(244, 242, 234))
        draw.line([left, tip, right], fill=INK)


def land_map(number, w=126, h=92):
    land, water, much, kind = LANDS[number]
    seed = (29, 21, 34, 41, 52, 63, 7, 85, 91, 103, 5)[number]
    # The sea has small islands instead of wide land.
    height = noise(w, h, 17 if number == 0 else 30, seed) * .8 + noise(w, h, 13, 4 + number) * .2
    edge = np.quantile(height, much)
    wet = height < edge
    strength = noise(w, h, 9, 7)[..., None] * .25 + .62
    a = np.zeros((h, w, 4), 'u1')
    a[..., 3] = 255
    a[..., :3] = (np.where(wet[..., None], np.array(water, float), np.array(land, float)) * strength + PAPER * (1 - strength)).clip(0, 255)
    shallow = wet & (height > edge - .05)
    a[shallow, :3] = a[shallow, :3] * .5 + np.array(blend(water, (255, 255, 240), .5)) * .5
    shore = wet & ~(moved(wet, 1, 0, True) & moved(wet, 0, 1, True) & moved(wet, -1, 0, True) & moved(wet, 0, -1, True))
    a[shore] = (*INK, 255)
    image = Image.fromarray(a)
    draw = ImageDraw.Draw(image)
    way = [(int(16 + 72 * i / 64), int(74 - 50 * i / 64 + 5 * np.sin(i / 64 * 7))) for i in range(0, 64, 6)]
    signs = [(88, 22)] + way[::2]
    if kind == 'peak':
        mountains(draw, signs[:1] + way, w, h)
    rng = np.random.default_rng(number + 3)
    for _ in range(0 if kind == 'peak' else 400):
        x, y = int(rng.integers(9, w - 12)), int(rng.integers(11, h - 8))
        if any(abs(x - p) < 17 and abs(y - q) < 12 for p, q in signs) or len(signs) > 26:
            continue
        around = wet[max(0, y - 6):y + 4, max(0, x - 5):x + 8]
        if around.all():
            draw.line([(x - 3, y), (x - 1, y - 1), (x + 1, y), (x + 3, y - 1), (x + 5, y)], fill=blend(water, (20, 20, 30), .5))
        elif not around.any():
            sign(draw, kind, x, y)
        else:
            continue
        signs.append((x, y))
    for x, y in way:
        draw.line((x, y, x + 3, y - 2), fill=RED)
    for k in (0, 1):
        draw.line((84 + k, 18, 92 + k, 26), fill=RED)
        draw.line((92 + k, 18, 84 + k, 26), fill=RED)
    draw.rectangle((0, 0, w - 1, h - 1), outline=INK)
    draw.rectangle((2, 2, w - 3, h - 3), outline=(150, 122, 86))
    return image


# What lies under the ground: colour of the rock
ROCK = {8: (112, 102, 94), 9: (64, 57, 82)}
# The halls and the tunnels between them: x, y and how wide a hall is, then which halls a tunnel joins
HALLS = {8: ([(-4, 80, 3), (26, 70, 7), (22, 44, 5), (54, 52, 7), (90, 22, 10), (78, 74, 9), (112, 58, 6), (54, 24, 6), (16, 16, 6), (130, 40, 3), (48, 82, 4), (106, 82, 4)],
             [(0, 1), (1, 2), (1, 3), (3, 4), (3, 5), (5, 6), (6, 4), (2, 7), (7, 4), (2, 8), (7, 8), (6, 9), (1, 10), (10, 5), (5, 11), (3, 7)]),
         9: ([(-4, 66, 3), (30, 60, 8), (64, 50, 6), (92, 22, 12), (100, 70, 11), (48, 20, 9), (14, 26, 6), (58, 80, 7), (130, 50, 3), (20, 84, 4), (66, 4, 3)],
             [(0, 1), (1, 2), (2, 3), (2, 4), (1, 6), (5, 3), (6, 5), (1, 7), (7, 4), (4, 8), (2, 5), (9, 1), (9, 7), (10, 5), (4, 3)])}
# The way on the map, from hall to hall
WAY = {8: [0, 1, 3, 4], 9: [0, 1, 2, 3]}
POOL = {8: 5, 9: 4}


def cave_map(number, w=126, h=92):
    """Seen from above like the others, but everything is rock except the tunnels."""
    land, water, _, kind = LANDS[number]
    halls, tunnels = HALLS[number]
    py, px = np.mgrid[0:h, 0:w]
    rough = noise(w, h, 9, number) * 5 - 2.5
    bend = noise(w, h, 24, number + 50) * 20 - 10
    bx, by = px + bend, py + noise(w, h, 24, number + 60) * 20 - 10
    way_in = np.full((h, w), 1e9)
    for a, b in tunnels:
        (ax, ay, _), (cx, cy, _) = halls[a], halls[b]
        along = (((bx - ax) * (cx - ax) + (by - ay) * (cy - ay)) / ((cx - ax) ** 2 + (cy - ay) ** 2)).clip(0, 1)
        way_in = np.minimum(way_in, np.hypot(bx - ax - along * (cx - ax), by - ay - along * (cy - ay)) - 2.7)
    for x, y, size in halls:
        way_in = np.minimum(way_in, np.hypot((bx - x) * .8, by - y) - size)
    is_open = way_in + rough * .45 < 0
    strength = noise(w, h, 9, 7)[..., None] * .25 + .68
    a = np.zeros((h, w, 4), 'u1')
    a[..., 3] = 255
    a[..., :3] = (np.where(is_open[..., None], np.array(land, float), np.array(ROCK[number], float)) * strength + PAPER * (1 - strength)).clip(0, 255)
    # Short strokes of the pen make the rock, thick along the walls and few further in.
    deep_in = way_in + rough * .45
    stroke = ((px + py) % 5 == 0) & (((px - py) // 7 + number) % 3 > 0) & ~is_open & (deep_in < 7 + rough * 2)
    a[stroke, :3] = blend(ROCK[number], (10, 8, 12), .5)
    wall = ~is_open & (moved(is_open, 1, 0, False) | moved(is_open, 0, 1, False) | moved(is_open, -1, 0, False) | moved(is_open, 0, -1, False))
    # The tunnels lie lower than the rock, so their upper walls throw a shadow.
    shade = is_open & ~wall & (moved(~is_open, 0, 1, False) | moved(~is_open, 0, 2, False))
    a[shade, :3] = a[shade, :3] * .72
    x, y, size = halls[POOL[number]]
    pool = is_open & (np.hypot((bx - x - 1) * .8, (by - y - 1) * 1.3) < size - 3.5)
    a[pool, :3] = a[pool, :3] * .2 + np.array(water) * .8
    shore = pool & ~(moved(pool, 1, 0, True) & moved(pool, 0, 1, True) & moved(pool, -1, 0, True) & moved(pool, 0, -1, True))
    a[wall | shore] = (*INK, 255)
    image = Image.fromarray(a)
    draw = ImageDraw.Draw(image)
    def spot(x, y):
        """Where this point of the plan ended up, now that the tunnels are crooked."""
        at = np.hypot(bx - x, by - y).argmin()
        return int(at % w), int(at // w)

    route = WAY[number]
    way = []
    for a, b in zip(route, route[1:]):
        (ax, ay, _), (cx, cy, _) = halls[a], halls[b]
        steps = max(2, int(np.hypot(cx - ax, cy - ay) / 7.5))
        way += [spot(ax + (cx - ax) * i / steps, ay + (cy - ay) * i / steps) for i in range(steps)]
    goal = spot(*halls[route[-1]][:2])
    way = [p for p in way if np.hypot(p[0] - goal[0], p[1] - goal[1]) > 8]
    floor = is_open & ~pool & ~wall
    signs = [goal, *way]
    rng = np.random.default_rng(number + 3)
    for _ in range(3000):
        x, y = int(rng.integers(8, w - 10)), int(rng.integers(11, h - 7))
        if floor[y - 8:y + 3, x - 3:x + 6].all() and all(abs(x - p) > 7 or abs(y - q) > 8 for p, q in signs):
            sign(draw, kind, x, y)
            signs.append((x, y))
    for x, y in way:
        draw.line((x - 1, y + 1, x + 1, y), fill=RED)
    x, y = goal
    for k in (0, 1):
        draw.line((x - 4 + k, y - 4, x + 4 + k, y + 4), fill=RED)
        draw.line((x + 4 + k, y - 4, x - 4 + k, y + 4), fill=RED)
    draw.rectangle((0, 0, w - 1, h - 1), outline=INK)
    draw.rectangle((2, 2, w - 3, h - 3), outline=(150, 122, 86))
    return image


def maps():
    sheet = Image.new('RGBA', (512, 288))
    for number in range(len(LANDS)):
        sheet.alpha_composite((cave_map if number in ROCK else land_map)(number), (number % 4 * 128, number // 4 * 96))
    scenes.enchanting_table(f'{POSES}/enchanting_table')
    table = Pose(f'{POSES}/enchanting_table')
    place(sheet, inked(table, table.size_within(104, 80), 4, False, .08, shake=0), 384, 192, (128, 96))
    save(sheet, 'gui/bestiary/maps.png')
    return sheet


# Handwriting

LETTERS = ''.join(chr(c) for c in [*range(33, 127), *range(161, 384)]) + '“”„‘’…–—'
# Between two letters it moves the second one up to the first. Nobody types it: see Pen.
CLOSER = '\ue000'
SMALL_G = ['..xxx', '.x..x', '.x..x', '..xxx', '...x.', '...x.', 'xxx..']
HANDS = {'handwriting': ('kalam', 12, 4), 'handwriting_title': ('caveat', 19, 6), 'handwriting_heading': ('caveat', 16, 5), 'handwriting_small': ('caveat', 13, 3)}


def handwriting():
    """Turns the pen's letters into pixels. A letter that the hand doesn't know is left to the font of the game."""
    from fontTools.ttLib import TTFont
    for name, (file, size, space) in HANDS.items():
        path = f'{HERE}/fonts/{file}.ttf'
        known = TTFont(path).getBestCmap()
        font = ImageFont.truetype(path, size)
        letters = [c for c in LETTERS if ord(c) in known and font.getmask(c).getbbox()]
        letters += ['\0'] * (-len(letters) % 16)
        ascent, descent = font.getmetrics()
        cell, high = size + 8, ascent + descent
        sheet = Image.new('RGBA', (16 * cell, len(letters) // 16 * high))
        for i, letter in enumerate(letters):
            if letter == '\0':
                continue
            one = Image.new('1', (cell + 10, high))
            ImageDraw.Draw(one).text((5, 0), letter, font=font, fill=1)
            if size == 13 and letter == 'g':
                # This small, the font's own looks like an s.
                top = one.getbbox()[1]
                one = Image.new('1', one.size)
                for y, row in enumerate(SMALL_G):
                    for x, mark in enumerate(row):
                        one.putpixel((5 + x, top + y), mark == 'x')
            left = one.getbbox()[0]
            if file == 'kalam' and letter in 'ij':
                # This small, the dot runs into the letter.
                dot = one.getbbox()[1]
                ImageDraw.Draw(one).line((0, dot + 1, one.width, dot + 1), fill=0)
            white = Image.new('RGBA', one.size, (255, 255, 255, 255))
            sheet.paste(white.crop((left, 0, left + cell, high)), (i % 16 * cell, i // 16 * high), one.crop((left, 0, left + cell, high)))
        save(sheet, f'font/{name}.png')
        rows = [''.join(letters[i:i + 16]) for i in range(0, len(letters), 16)]
        providers = [{'type': 'space', 'advances': {' ': space, CLOSER: -1}},
                     {'type': 'bitmap', 'file': f'spellbeasts:font/{name}.png', 'height': high, 'ascent': ascent, 'chars': rows},
                     {'type': 'reference', 'id': 'minecraft:default'}]
        os.makedirs(f'{ASSETS}/font', exist_ok=True)
        with open(f'{ASSETS}/font/{name}.json', 'w') as out:
            json.dump({'providers': providers}, out, indent=2, ensure_ascii=True)
            out.write('\n')


def main():
    names = [line.split()[0] for line in open(f'{HERE}/poses.txt') if line.strip() and not line.startswith('#')]
    save(open_book(316, 204, LEATHER), 'gui/bestiary/book.png')
    ribbons()
    marks()
    torn()
    handwriting()
    sheets = [maps(), *lore()]
    portal()
    places = wilds_and_curses() + metals()
    if 'quick' not in sys.argv:
        sheets += [beast(name, seed, save_extended_beast if name in IN_EXTENDED else None) for seed, name in enumerate(names) if name not in IN_LORE]
    sheets += places
    look = Image.new('RGBA', (6 * 260, 300 + (len(sheets) // 6 + 1) * 204), (228, 210, 172, 255))
    look.alpha_composite(sheets[0], (0, 0))
    for i, sheet in enumerate(sheets[1:]):
        look.alpha_composite(sheet, (520 + i * 260, 0) if i < 4 else ((i - 4) % 6 * 260, 300 + (i - 4) // 6 * 204))
    look.convert('RGB').save(os.path.join(ROOT, 'build/art/bestiary.png'))


if __name__ == '__main__':
    main()
