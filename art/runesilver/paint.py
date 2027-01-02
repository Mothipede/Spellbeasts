"""Paints the blocks, items and armor of runesilver, and what is made of runeroot, from runesilver.txt, and the netherite upgrade to match.   python3 art/runesilver/paint.py   (needs Pillow)"""
from pathlib import Path
from PIL import Image

here = Path(__file__).resolve().parent
assets = here.parents[1] / 'extended/src/main/resources/assets'
pens = {}
after_picture = True
lines = iter((here / 'runesilver.txt').read_text().splitlines())
for line in lines:
    word, *rest = line.split() or ['#']
    if word == 'pens':
        # The first pens after a picture start a new set of colors.
        if after_picture:
            pens, after_picture = {}, False
        pens.update(zip(rest[::2], rest[1::2]))
    elif word == 'picture':
        after_picture = True
        width, height = int(rest[1]), int(rest[2])
        picture = Image.new('RGBA', (width, height))
        for y in range(height):
            for x, letter in enumerate(next(lines)):
                if letter != '.':
                    picture.putpixel((x, y), tuple(bytes.fromhex(pens[letter][1:])) + (255,))
        # 'minecraft:' in front of a name replaces a picture of the game itself.
        namespace, _, name = rest[0].rpartition(':')
        file = assets / (namespace or 'spellbeasts') / f'textures/{name}.png'
        file.parent.mkdir(parents=True, exist_ok=True)
        picture.save(file)
