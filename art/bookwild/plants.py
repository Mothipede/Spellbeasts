"""The saplings and the Ghostpetal of the Rune Wilds. PYTHONDONTWRITEBYTECODE=1 python3 art/bookwild/plants.py <repo>

The saplings are built like the game's own: a little trunk down the middle, two or three branches, and leaves that hang on them
with gaps in between. Only the colours are those of the trees they grow into."""
import sys
from pal import *
A = sys.argv[1] + '/extended/src/main/resources/assets/spellbeasts/textures/block/'

def paint(name, rows, pens):
    im = new(); p = im.load()
    for y, row in enumerate(rows, 16 - len(rows)):
        assert len(row) == 16, (name, row)
        for x, c in enumerate(row):
            if c != '.': p[x, y] = pens[c]
    im.save(A + name + '.png')

def wood(dark, middle, light): return dict(k=hx(dark), m=hx(middle), l=hx(light))
def leaves_of(r): return dict(zip('abcde', r))
DARK, PALE = wood('#211A18', '#3A2E2A', '#5A483F'), wood('#9A8D7C', '#C2B6A2', '#E3D9C7')

# Broad and round, like the trees of the Red Forest.
paint('crimson_sapling', [
    '......cd........',
    '....bcdecbcd....',
    '...cdcbdcbcded..',
    '..bcdbmcdcbdcb..',
    '..abcakmbdcab...',
    '.cd.bcdmkb.cde..',
    'cdedcbcmmmkdcdb.',
    '.bcdkkbmkbcbcb..',
    '..ab.bkmkcdba...',
    '...cdcbmkbcd....',
    '...bcb.mk.ab....',
    '....a.lmk.......',
    '......lmk.......',
    '......lmkk......'], leaves_of(CRIMSON) | DARK)
# Higher, with leaves in layers that hang at their ends, like the thorny trees of the plains.
paint('golden_sapling', [
    '.......de.......',
    '......cdec......',
    '.....bcdcbd.....',
    '....cdbcmced....',
    '...bdcbmkbcdb...',
    '...a.bcmdcb.a...',
    '....cdbckbdc....',
    '..cdecdcmcdedc..',
    '.bdcbkkmkbkcbdb.',
    '.a.abcdmkdcba.a.',
    '...cdcbmkbcdc...',
    '...ab..mk..ba...',
    '......lmk.......',
    '......lmkk......'], leaves_of(GILT) | DARK)
# Slim and upright like a young birch, with cream leaves. Their shaded sides are grey, or it would be one white blot.
paint('paper_sapling', [
    '.......d........',
    '......cec.......',
    '......dcdb......',
    '.....cdbec......',
    '....bdcdcdb.....',
    '....acemdbca....',
    '....cdbkecd.....',
    '...cdecmbdec....',
    '...bcbdkcbcdb...',
    '..cdcaemkdcba...',
    '..bdebcmkbdec...',
    '...ab.bmlcab....',
    '.......mk.......',
    '......lmk.......',
    '......lmkk......'], dict(zip('abcde', ramp('#9C9388 #BDB4A6 #D9D1C3 #EEE8DC #FFFDF7'))) | wood('#4A403A', '#7D7064', '#A89A89'))
# The Ghostpetal is no real flower: pointed petals, violet in their shade, closed round a heart that looks like a coal.
paint('white_lily', [
    '.......f........',
    '......fef.......',
    '..f...fef...f...',
    '..ef..fdf..fe...',
    '..fef.edf.fef...',
    '...fefedefef....',
    'f...eehrhee...f.',
    'fe.cedrhrdec.ef.',
    '.fedfcdrdcfdef..',
    '..ceedfcfdeec...',
    '....ccdddcc.....',
    '.......s........',
    '..u....s...u....',
    '..tu..ss..ut....',
    '...tt.st.tt.....',
    '.....sst........'], dict(f=hx('#FFFFFF'), e=hx('#E6E1F2'), d=hx('#BFB6D8'), c=hx('#8F84B0'), h=hx('#FF8A5C'), r=hx('#D62A22'), s=hx('#6E6A78'), t=hx('#8C8799'), u=hx('#B5B0C0')))
