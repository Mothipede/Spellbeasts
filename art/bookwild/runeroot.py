"""The bark of the runeroot and the glow of its veins.   python3 art/bookwild/runeroot.py   (needs Pillow)"""
import math
from pathlib import Path
from PIL import Image

BLOCKS = Path(__file__).resolve().parents[2] / 'extended/src/main/resources/assets/spellbeasts/textures/block'
# The same colors as the handles of runesilver tools, and the red of its edges.
BARK = ['#170B0D', '#231012', '#2F1A1B', '#452525', '#603432']
VEIN, BRIGHT = '#B8323F', '#F0606A'

def color(text):
    return tuple(bytes.fromhex(text[1:])) + (255,)

def twisted(y, where):
    """How far the strands have moved sideways at this height. It meets itself after 16 pixels, so the bark runs on from block to block."""
    return where + 2.2 * math.sin(2 * math.pi * y / 16) + 0.8 * math.sin(4 * math.pi * y / 16 + 1)

side, side_glow = (Image.new('RGBA', (16, 16)) for _ in range(2))
for y in range(16):
    for x in range(16):
        across = (x - twisted(y, 0)) % 16
        strand = across % 5.34 / 5.34
        shade = 0 if strand < 0.16 else 4 if 0.3 < strand < 0.5 else 3 if strand < 0.68 else 2 if strand < 0.85 else 1
        # Worn places, so that the strands aren't smooth.
        if shade > 1 and (x * 7 + y * 11 + x * y * 3) % 9 == 0:
            shade -= 1
        side.putpixel((x, y), color(BARK[shade]))
        # A long vein runs in one gap and a short one in the next.
        if strand < 0.3 and (across < 5 and y not in (2, 3, 4) or 5 < across < 7 and 8 < y < 14):
            vein = color(BRIGHT if strand < 0.16 else VEIN)
            side.putpixel((x, y), vein)
            side_glow.putpixel((x, y), vein)
for name, picture in {'runeroot': side, 'runeroot_glow': side_glow}.items():
    picture.save(BLOCKS / f'{name}.png')
