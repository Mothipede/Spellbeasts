"""Paints the runesilver trident and mace, and the runeroot stick, bow and crossbow.   python3 art/runesilver/weapons.py   (needs Pillow)

Every weapon is made of shapes that are the same on both sides, with light from the top left."""
from pathlib import Path
from PIL import Image

TEXTURES = Path(__file__).resolve().parents[2] / 'extended/src/main/resources/assets/spellbeasts/textures'
# Light, middle, shadow, the edge in the light and the edge in the shadow.
COLORS = {
    'metal': ('FFFFFF', 'E7E2E0', 'C4BBBB', '8E8084', '4F4448'),
    'wood': ('734543', '603432', '452525', '2F2122', '1D0E10'),
    'red': ('E99BA1', 'C65B66', '96333F', '6B2530', '4A1820'),
    'string': ('96333F',) * 5,
}
PIXELS = [(x, y) for x in range(16) for y in range(16)]


def color(code):
    return tuple(bytes.fromhex(code)) + (255,)


def render(layers):
    """Layers are (material, pixels), and later ones lie on top."""
    at = {pixel: material for material, pixels in layers for pixel in pixels}
    picture = Image.new('RGBA', (16, 16))
    for x, y in PIXELS:
        if (x, y) in at:
            material = at[x, y]
            lit = at.get((x - 1, y)) != material or at.get((x, y - 1)) != material
            shaded = at.get((x + 1, y)) != material or at.get((x, y + 1)) != material
            picture.putpixel((x, y), color(COLORS[material][1 if lit == shaded else 0 if lit else 2]))
            continue
        solid = [[at[at_side] for at_side in sides if at.get(at_side, 'string') != 'string'] for sides in (((x - 1, y), (x, y - 1)), ((x + 1, y), (x, y + 1)))]
        if solid[0] or solid[1]:
            picture.putpixel((x, y), color(COLORS[(solid[0] or solid[1])[0]][4 if solid[0] else 3]))
    return picture


def staff(inside):
    """Pixels of something on a handle. u runs along it from the bottom left, v is how far beside it."""
    return {(x, y) for x, y in PIXELS if inside(x + 15 - y, abs(x + y - 15))}


def bowed(inside):
    """Pixels of a bow. p runs against the way the arrow flies, from the top left, q is how far beside the arrow."""
    return {(x, y) for x, y in PIXELS if inside(x + y, abs(x - y))}


def string(x, y, nock):
    """From the tip of a limb at (x, y) to where the middle of the string is pulled to, and the same on the other side."""
    steps = max(abs(x - nock), abs(y - nock))
    line = {(round(x + (nock - x) * i / steps), round(y + (nock - y) * i / steps)) for i in range(steps + 1)}
    return 'string', line | {(y, x) for x, y in line}


def trident():
    return render([
        ('wood', staff(lambda u, v: v == 0 and 1 <= u <= 17)),
        ('metal', staff(lambda u, v: v <= 5 and 13 <= u <= 15 or 4 + (u - 15) / 3 <= v <= 5.4 + (u - 15) / 3 and 15 <= u <= 22 or v <= 1 and 14 <= u <= 28 or 23 <= u <= 25 and v <= 2)),
        ('red', staff(lambda u, v: v <= 2 and 13 <= u <= 15))])


def mace():
    return render([
        ('wood', staff(lambda u, v: v == 0 and 3 <= u <= 16)),
        ('metal', staff(lambda u, v: v <= 1 and u <= 3)),
        ('metal', staff(lambda u, v: v <= 8 and abs(u - 19) <= 4)),
        ('red', staff(lambda u, v: 4 <= v <= 5 and abs(u - 19) <= 4))])


def stick():
    return render([
        ('wood', staff(lambda u, v: v == 0 and 4 <= u <= 26)),
        ('red', staff(lambda u, v: v == 0 and u in (9, 10, 15, 16, 21, 22)))])


def bow(pulled=None):
    """The grip lies further back than the limbs, as on old horn bows. The tips bend back when it is drawn."""
    bend = 0 if pulled is None else (.4, .8, 1.3)[pulled]

    def middle(q):
        return (9 - q * .5 if q <= 3 else 7.5 + (q - 3) ** 2 / 12) + bend * (q / 12) ** 2

    def limb(start, end, above=-1, below=1.6):
        return bowed(lambda p, q: middle(q) + above <= p <= middle(q) + below and start <= q <= end)
    nock = 8 if pulled is None else 10 + pulled
    picture = render([string(13, 3, nock), ('wood', limb(0, 12)), ('metal', limb(9, 12) | limb(0, 1)), ('red', limb(5, 7, -.4, .7))])
    if pulled is not None:
        # The arrow of the game.
        tail, head = nock - 1, pulled + 1
        for y in range(head + 1, tail + 1):
            picture.putpixel((y, y), color('281E0B'))
            picture.putpixel((y + 1, y), color('896727'))
        for pixel, shade in (((head, head - 1), 'FFFFFF'), ((head, head), 'B1B1B1'), ((head + 1, head), 'D8D8D8')):
            picture.putpixel(pixel, color(shade))
    return picture


# What lies on a loaded crossbow, pixel by pixel as in the game.
LOADED_COLORS = dict(a='FFFFFF', b='D8D8D8', c='969696', d='896727', e='6D4F18', f='543D12', g='45320D', h='D62A2A', i='B92929', j='992929',
                     k='841B1B', l='5C8189', m='6D1717', n='B2CCD1', o='F4F4F4', p='222530', q='2F364D', r='171A24')
ARROW = '''
................
................
..aa............
..abc...........
...cde..........
....edf.........
.....fdf........
......fdf.......
.......fdf......
........fdf.....
.........fef....
..........fg....
'''
FIREWORK = '''
hhij............
ihkl............
jmlnh...........
mkjiho..........
..jnonh.........
...lihp.........
....kpqp........
......pqp.......
.......pqp......
........pqr.....
.........rpr....
..........rp....
'''


def crossbow(nock=None, loaded=''):
    def middle(q):
        return 6 + q * q / 18
    line = string(13, 2, nock) if nock else ('string', bowed(lambda p, q: p == 15 and q <= 11))
    parts = [
        ('wood', bowed(lambda p, q: q <= 2 and 7 <= p <= 27)),
        ('metal', bowed(lambda p, q: middle(q) - 1 <= p <= middle(q) + 2.5 - q * .1 and q <= 12 or q == 0 and 10 <= p <= 25 or q <= 2 and 26 <= p <= 28)),
        ('red', bowed(lambda p, q: middle(q) <= p <= middle(q) + 1 and 5 <= q <= 8 or q <= 1 and 6 <= p <= 7))]
    picture = render([line] + parts)
    if nock:
        for pixel in line[1]:
            if sum(pixel) > 15:
                picture.putpixel(pixel, color(COLORS['string'][0]))
    for y, row in enumerate(loaded.split()):
        for x, letter in enumerate(row):
            if letter != '.':
                picture.putpixel((x, y), color(LOADED_COLORS[letter]))
    return picture


def trident_on_its_model():
    """The picture for RunesilverTridentModel. Each part is a box that is unfolded as the game does it."""
    picture = Image.new('RGBA', (32, 32))

    def box(left, top, width, height, depth, material, shade=lambda x, y: None):
        for y in range(depth + height):
            for x in range(2 * (depth + width)):
                if y < depth and not depth <= x < depth + 2 * width:
                    continue
                # Top and bottom, then the sides in the order left, front, right, back.
                side = -1 if y < depth else 0 if x < depth else 1 if x < depth + width else 2 if x < 2 * depth + width else 3
                code = shade(x, y - depth) or COLORS[material][{-1: 0, 0: 1, 1: 0, 2: 2, 3: 1}[side]]
                picture.putpixel((left + x, top + y), color(code))
    box(0, 0, 1, 25, 1, 'wood')
    box(4, 0, 5, 2, 1, 'metal')
    box(4, 4, 1, 5, 1, 'metal')
    box(9, 4, 1, 6, 1, 'metal')
    box(14, 4, 3, 1, 1, 'metal')
    box(14, 8, 2, 2, 2, 'red')
    return picture


def main():
    pictures = {
        'item/runesilver_trident': trident(), 'item/runesilver_mace': mace(), 'item/runeroot_stick': stick(),
        'item/runeroot_bow': bow(), 'item/runeroot_crossbow': crossbow(),
        'item/runeroot_crossbow_arrow': crossbow(12, ARROW), 'item/runeroot_crossbow_firework': crossbow(12, FIREWORK),
        'entity/runesilver_trident': trident_on_its_model(),
    }
    for step in range(3):
        pictures[f'item/runeroot_bow_pulling_{step}'] = bow(step)
        pictures[f'item/runeroot_crossbow_pulling_{step}'] = crossbow(9 + step * 3 // 2)
    for name, picture in pictures.items():
        picture.save(TEXTURES / f'{name}.png')


main()
