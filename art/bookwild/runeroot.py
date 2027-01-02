"""Paints the runeroot into the picture of the wild rock.   python3 art/bookwild/runeroot.py   (needs Pillow)"""
from pathlib import Path
from PIL import Image

BLOCKS = Path(__file__).resolve().parents[2] / 'extended/src/main/resources/assets/spellbeasts/textures/block'
WOOD = {'o': '#171011', '1': '#452820', '2': '#694034', '3': '#8A594A', '4': '#A87B66'}
# One letter for each pixel, 0 is the rock. It goes on from block to block upwards.
ROOT = """
000o12331o000000
000o12334o00ooo0
0000o1234oo123o0
ooo0o12331123o00
231o0o123333o000
1233oo12342o0000
o1234312331o0000
0oo123312331o000
000oo12o12341o00
00000oo0o1233oo0
0000000o1233431o
000000o12331o123
00000o12341o0oo1
0000o12331o0000o
000o12341o000000
000o12331o000000
"""

picture = Image.open(BLOCKS / 'pressed_paper.png').convert('RGBA')
for y, row in enumerate(ROOT.split()):
    for x, letter in enumerate(row):
        if letter != '0':
            picture.putpixel((x, y), tuple(bytes.fromhex(WOOD[letter][1:])) + (255,))
picture.save(BLOCKS / 'runeroot.png')
