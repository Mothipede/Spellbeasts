"""Draft of the Bookwild's caves: three blocks in the style of the biomes. python3 art/bookwild/caves.py <repo>"""
import json, random, sys
from tex import *
from pal import *
A = sys.argv[1] + '/extended/src/main/resources/assets/spellbeasts/'
WAX = ramp('#4E1014 #701A1C #922726 #AF3A32 #C95645')
def save(im, n): im.save(A + f'textures/block/{n}.png')
def wj(p, o): open(A + p + '.json', 'w').write(json.dumps(o, indent=2) + '\n')
def pens(r): return {str(i): c for i, c in enumerate(r)}
def draw(rows, p):
    im = new(); q = im.load()
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != '.': q[x, y] = p[c]
    return im
# Wax that ran down and set: rounded drops, longer than wide, lit from the upper left.
wax = shapes(WAX, 21, [(3, 5), (3, 4), (2, 4), (4, 5), (2, 3)], .8, (2, 2, 2, 3), 1, .5)
save(wax, 'red_wax')
tip = ['..1223322211....', '..1233222211....', '..0123322110....', '...123221110....', '...123321110....', '...012321100....', '....12322110....', '....12321100....', '....01232110....', '.....1232110....',
       '.....1232100....', '.....0123110....', '......12310.....', '......12310.....', '......01210.....', '.......121......']
end = ['......12310.....', '......12310.....', '......12310.....', '......01210.....', '.......1210.....', '.......1210.....', '.......1210.....', '.......0110.....', '........11......', '........11......', '........1.......', '................', '........3.......', '.......1321.....', '........1.......', '................']
save(draw(tip, pens(WAX)), 'wax_spike_base'); save(draw(end, pens(WAX)), 'wax_spike_tip')
up = lambda im: im.transpose(Image.FLIP_TOP_BOTTOM)
stub = draw(end[:11] + ['................'] * 5, pens(WAX))
save(up(stub), 'wax_spike_up')
# A creeper in the red of the leaves: one thin stem, leaves in pairs.
V = dict(pens(CRIMSON), s=BLACK[2], t=BLACK[4])
vine = ['.......s........', '...33..s........', '..3421.ts.......', '..2210.s..33....', '....11ts.3421...', '.......s12210...', '.......s.110....', '......ts........', '..33..s.........', '.3421.s.........',
        '.22101st........', '..110..s..33....', '.......s.3421...', '.......ts2210...', '.......s..110...', '.......s........']
vtip = ['.......s........', '..33...s........', '.3421.ts........', '.2210.s...33....', '..11.1s..3421...', '......s112210...', '......ts..11....', '......343.......', '.....34p43......', '.....3pqp3......', '....24pwqp2.....', '.....3pqp3......', '.....24p42......', '......2.2.......', '................', '................']
V.update(p=hx('#F08A3C'), q=hx('#FFC062'), w=hx('#FFE9A8'))
save(draw(vine, V), 'crimson_vine'); save(draw(vtip, V), 'crimson_vine_tip')
B = 'spellbeasts:block/'
wj('models/block/red_wax', {'parent': 'minecraft:block/cube_all', 'textures': {'all': B + 'red_wax'}})
for n in ('wax_spike_base', 'wax_spike_tip', 'wax_spike_up', 'crimson_vine', 'crimson_vine_tip'):
    wj('models/block/' + n, {'parent': 'minecraft:block/cross', 'textures': {'cross': B + n}})
wj('blockstates/red_wax', {'variants': {'': {'model': B + 'red_wax'}}})
m = lambda n: {'model': B + n}
wj('blockstates/wax_spike', {'variants': {'hanging=true,tip=true': m('wax_spike_tip'), 'hanging=true,tip=false': m('wax_spike_base'), 'hanging=false,tip=true': m('wax_spike_up'), 'hanging=false,tip=false': m('wax_spike_up')}})
wj('blockstates/crimson_vine', {'variants': {'hanging=true,tip=true': m('crimson_vine_tip'), 'hanging=true,tip=false': m('crimson_vine'), 'hanging=false,tip=true': m('crimson_vine_tip'), 'hanging=false,tip=false': m('crimson_vine')}})
# Runesilver in the cave rock. A stand-in: the real one comes with the armor.
stone = rock(ROCK, 8); ore = stone.copy(); q = ore.load()
O = {'k': hx('#120D0D'), 'a': hx('#7A6F70'), 'b': hx('#B9B0AE'), 'c': hx('#F2EBE6'), 'r': hx('#FF4A38'), 'd': hx('#A81E22')}
for y, row in enumerate(['................', '..kk......kkk...', '.kcbk....kcbbk..', '.kbrak...kbrdak.', '..kadk...kkdakk.', '...kk......kk...', '................', '.....kkkk.......', '....kccbbk......', '....kbrrdak..kk.', '....kkbrdak.kcbk', '......kaakk.kbdk', '..kk...kk....kk.', '.kcbk...........', '.kbdk...........', '..kk............']):
    for x, c in enumerate(row):
        if c != '.': q[x, y] = O[c]
save(ore, 'runesilver_ore')
