"""Paints the model of the runesilver trident.   python3 art/runesilver/trident.py   (needs Pillow)

It reads the bars from RunesilverTridentModel.java, so a bar that moves there keeps its paint. "python3 art/runesilver/trident.py look.png"
also draws the model from a few sides, without starting the game."""
import math
import re
import sys
from pathlib import Path
from PIL import Image

EXTENDED = Path(__file__).resolve().parents[2] / 'extended/src'
MODEL = EXTENDED / 'client/java/dev/spellbeasts/client/bookwild/RunesilverTridentModel.java'
TEXTURE = EXTENDED / 'main/resources/assets/spellbeasts/textures/entity/runesilver_trident.png'
BAR = re.compile(r' (bar|pair)\(trident, "(\w+)", ([^)]*)\);')
# From light to dark.
SILVER = ['FFFFFF', 'EFEBE9', 'DAD3D2', 'BFB5B6', '9C9094', '75686D']
WOOD = ['7E4E4B', '66393A', '522C2E', '3F2124', '2D171A']
LEATHER = ['C65B66', 'A63F4B', '85303B', '64222C', '461820']
STONE = ['FFD3D6', 'F0808A', 'D24552', 'A22A38', '741A27']


def bars():
    for kind, name, numbers in BAR.findall(MODEL.read_text()):
        u, v, x, y, lean, *size = [float(number) for number in numbers.split(',')]
        for side in (1, -1) if kind == 'pair' else (1,):
            yield name, side, int(u), int(v), x * side, y, math.radians(lean * side), [int(one) for one in size[:3]], size[3:]


def shade(name, side, x, y, width, height):
    """The color of one pixel of one side of a bar. On bars in pairs, x runs from the middle of the trident outwards on the front."""
    wide = side in ('front', 'back')
    if side == 'back':
        x = width - 1 - x
    if name == 'wood':
        # Long grain, and darker below the metal and the grip.
        start = {'front': 0, 'right': 3, 'back': 5, 'left': 8}.get(side, 0)
        grain = [1, 1, 2, 1, 2, 2, 1, 3, 2, 1, 1][(y + start * 2) % 11]
        return WOOD[min(4, grain + (y in (4, 15)) + (not wide))]
    if name == 'grip':
        # A strap that winds around the handle.
        turn = (y + {'left': 0, 'front': 1, 'right': 2, 'back': 3}.get(side, 0)) % 3
        return LEATHER[[1, 2, 4][turn]]
    if name == 'stone':
        return STONE[{'front': 1, 'back': 1, 'top': 0}.get(side, 3)]
    if name.endswith('ring'):
        return LEATHER[{'top': 0, 'bottom': 4}.get(side, 1 if wide else 2)]
    if name == 'pommel':
        return SILVER[{'top': 2, 'bottom': 5}.get(side, (1 if y == 0 else 3) + (not wide))]
    if name == 'collar':
        return SILVER[{'top': 2, 'bottom': 5}.get(side, [4, 1, 2, 3][y] + (not wide))]
    if name == 'heart':
        if not wide:
            return SILVER[{'top': 1, 'bottom': 5}.get(side, [2, 3, 4][min(y, 2)])]
        return SILVER[[[1, 0, 2], [1, 4, 3], [3, 4, 5]][y][x]]
    if side == 'top':
        return SILVER[3 if name in ('arm', 'elbow') else 0]
    if side == 'bottom':
        return SILVER[4]
    if name == 'neck':
        return SILVER[[4, 5, 4, 3][y]]
    if name.endswith('point'):
        return SILVER[0 if wide else 1]
    if name == 'ridge':
        if wide and y == 4:
            return STONE[2]
        return SILVER[[0, 0, 1, 1, 2, 3][y] + (not wide)]
    if name == 'blade':
        # A bright edge outside, and darker towards the ridge.
        if not wide:
            return SILVER[0 if y < 5 else 1]
        return SILVER[[[0, 0], [1, 0], [2, 0], [3, 0], [3, 1], [4, 1], [4, 2]][y][x]]
    if name == 'barb':
        return SILVER[[4, 2, 0][y] if wide else 1]
    if name == 'arm':
        return SILVER[[1, 2, 4][y] + (not wide)]
    if name == 'elbow':
        return SILVER[[2, 1, 2][y] + (not wide)]
    if name == 'prong':
        return SILVER[[0, 1, 1, 2, 3][y] + (not wide)]
    if name == 'tip':
        return SILVER[0 if wide else 1]
    raise ValueError(f'no paint for {name}')


def unfold(u, v, width, height, depth):
    """Where each side of a box is in the picture, as the game unfolds it."""
    return {'top': (u + depth, v, width, depth), 'bottom': (u + depth + width, v, width, depth), 'right': (u, v + depth, depth, height),
            'front': (u + depth, v + depth, width, height), 'left': (u + depth + width, v + depth, depth, height), 'back': (u + 2 * depth + width, v + depth, width, height)}


def paint():
    picture, owner = Image.new('RGBA', (32, 32)), {}
    for name, _, u, v, _, _, _, size, _ in bars():
        for side, (left, top, w, h) in unfold(u, v, *size).items():
            for x in range(w):
                for y in range(h):
                    pixel = left + x, top + y
                    if owner.setdefault(pixel, name) != name:
                        raise ValueError(f'{name} and {owner[pixel]} share the pixel {pixel}')
                    picture.putpixel(pixel, tuple(bytes.fromhex(shade(name, side, x, y, w, h))) + (255,))
    return picture


def look(picture, turn, tilt, scale, size, middle):
    """The model as seen from one side, with about the light of the game."""
    out, near = Image.new('RGB', size, '#4a4a4e'), {}
    for name, mirrored, u, v, base_x, base_y, lean, (width, height, depth), (wider, higher, deeper) in bars():
        low = -width / 2 - wider, -height - higher, -depth / 2 - deeper
        high = width / 2 + wider, higher, depth / 2 + deeper

        def seen(x, y, z):
            """Leans the bar, puts it in its place and turns all of it."""
            x, y = base_x + x * math.cos(lean) - y * math.sin(lean), base_y + x * math.sin(lean) + y * math.cos(lean) - middle
            x, z = x * math.cos(turn) + z * math.sin(turn), -x * math.sin(turn) + z * math.cos(turn)
            return x, y * math.cos(tilt) - z * math.sin(tilt), y * math.sin(tilt) + z * math.cos(tilt)
        for side, (left, top, w, h) in unfold(u, v, width, height, depth).items():
            light = {'top': 1, 'bottom': .5, 'front': .85, 'back': .85}.get(side, .65)
            steps_x, steps_y = int((w + .8) * scale * 1.5), int((h + .8) * scale * 1.5)
            for i in range(steps_x):
                for j in range(steps_y):
                    a, b = (i + .5) / steps_x, (j + .5) / steps_y
                    # The left side of a front that isn't mirrored lies at low x.
                    along_x, along_y = low[0] + (a if side != 'back' else 1 - a) * (high[0] - low[0]), low[1] + b * (high[1] - low[1])
                    along_z = low[2] + (a if side == 'left' else 1 - a) * (high[2] - low[2])
                    at = {'front': (along_x, along_y, low[2]), 'back': (along_x, along_y, high[2]), 'left': (high[0], along_y, along_z),
                          'right': (low[0], along_y, along_z), 'top': (along_x, low[1], low[2] + b * (high[2] - low[2])),
                          'bottom': (along_x, high[1], low[2] + b * (high[2] - low[2]))}[side]
                    x, y, z = seen(at[0] * mirrored, at[1], at[2])
                    pixel = int(size[0] / 2 + x * scale), int(size[1] / 2 + y * scale)
                    if 0 <= pixel[0] < size[0] and 0 <= pixel[1] < size[1] and z < near.get(pixel, 1e9):
                        near[pixel] = z
                        color = picture.getpixel((left + int(a * w), top + int(b * h)))
                        out.putpixel(pixel, tuple(int(part * light) for part in color[:3]))
    return out


if __name__ == '__main__':
    texture = paint()
    texture.save(TEXTURE)
    if len(sys.argv) > 1:
        sheet = Image.new('RGB', (1500, 820))
        sheet.paste(look(texture, 0, 0, 20, (260, 820), 8), (0, 0))
        sheet.paste(look(texture, .6, .25, 36, (480, 820), -1), (260, 0))
        sheet.paste(look(texture, -.9, -.35, 36, (480, 820), -1), (740, 0))
        sheet.paste(texture.resize((256, 256), 0).convert('RGB'), (1232, 0))
        sheet.paste(look(texture, math.pi / 2, 0, 20, (280, 560), 2), (1220, 260))
        sheet.save(sys.argv[1])
