# Draft textures, models and blockstates for three looks of the Bookwild's caves. Run from the root: python3 art/bookwild/drafts/caves.py
import os, json, math
from PIL import Image
R='extended/src/gametest/resources/assets/spellbeasts_draft'
for d in ['textures/block','models/block','blockstates']: os.makedirs(f'{R}/{d}',exist_ok=True)
def hx(s): s=s.lstrip('#'); return tuple(int(s[i:i+2],16) for i in (0,2,4))+(255,)
def ramp(*a): return [hx(x) for x in a]
def n(x,y,s=0):
    h=(x*374761393+y*668265263+s*1274126177)&0xffffffff; h=((h^h>>13)*1274126177)&0xffffffff
    return ((h^h>>16)&0xffff)/65535
def sm(x,y,size,s=0,sy=None):
    sy=sy or size; cx=16//size; cy=16//sy; fx=x/size; fy=y/sy; x0=int(fx); y0=int(fy); tx=fx-x0; ty=fy-y0
    g=lambda i,j:n(i%cx,j%cy,s)
    return (g(x0,y0)*(1-tx)+g(x0+1,y0)*tx)*(1-ty)+(g(x0,y0+1)*(1-tx)+g(x0+1,y0+1)*tx)*ty
class T:
    def __init__(s,name): s.name=name; s.p={}
    def __setitem__(s,k,v): s.p[(k[0]%16,k[1]%16)]=v
    def fill(s,f):
        for y in range(16):
            for x in range(16):
                c=f(x,y)
                if c: s.p[(x,y)]=c
        return s
    def stamp(s,pens,rows):
        for y,r in enumerate(rows):
            for x,c in enumerate(r):
                if c in pens: s.p[(x,y)]=pens[c]
        return s
    def save(s):
        im=Image.new('RGBA',(16,16)); 
        for k,v in s.p.items(): im.putpixel(k,v)
        im.save(f'{R}/textures/block/{s.name}.png')
def J(p,o): json.dump(o,open(f'{R}/{p}.json','w'))
D='spellbeasts_draft:block/'
def state(b,models): J('blockstates/'+b,{"variants":{"":models if len(models)>1 else models[0]}})
def cube(b,glow=False,top=None,side=None):
    side=side or b; top=top or side
    f=lambda t0,t1,extra={}:{k:dict({"texture":t1 if k in('up','down') else t0,"cullface":k},**extra) for k in('north','south','east','west','up','down')}
    t={"particle":D+side,"s":D+side,"t":D+top}; el=[{"from":[0,0,0],"to":[16,16,16],"faces":f('#s','#t')}]
    if glow: t['g']=D+b+'_glow'; el.append({"from":[0,0,0],"to":[16,16,16],"shade":False,"light_emission":15,"faces":f('#g','#g')})
    J('models/block/'+b,{"parent":"minecraft:block/block","textures":t,"elements":el})
    state(b,[{"model":D+b}] if (top!=side or glow) else [{"model":D+b},{"model":D+b,"y":90},{"model":D+b,"y":180}])
def cross(b,glow=False):
    m={"parent":"minecraft:block/cross","textures":{"cross":D+b}}
    if glow:
        m["textures"]["g"]=D+b+"_glow"; m["textures"]["particle"]=D+b
        def el(t,**k):
            r=lambda:{"origin":[8,8,8],"axis":"y","angle":45,"rescale":True}
            return [dict({"from":[0.8,0,8],"to":[15.2,16,8],"rotation":r(),"shade":False,"faces":{"north":{"uv":[0,0,16,16],"texture":t},"south":{"uv":[0,0,16,16],"texture":t}}},**k),
                    dict({"from":[8,0,0.8],"to":[8,16,15.2],"rotation":r(),"shade":False,"faces":{"west":{"uv":[0,0,16,16],"texture":t},"east":{"uv":[0,0,16,16],"texture":t}}},**k)]
        m={"textures":m["textures"],"ambientocclusion":False,"elements":el("#cross")+el("#g",light_emission=15)}
    J('models/block/'+b,m); state(b,[{"model":D+b}])
pick=lambda r,v:r[max(0,min(len(r)-1,int(v*len(r))))]

# ---- A: the binding
LEA=ramp('#3A0C10','#4E1215','#65191A','#7B2220','#8F2E28')
def leather(name,dark=0,seed=1):
    t=T(name)
    def f(x,y):
        v=.25+.4*sm(x,y,8,seed)+.25*sm(x,y,4,seed+1)-dark
        c=n(x,y,seed+2)
        if c>.9: v-=.25      # pores
        elif c<.07: v+=.2
        return pick(LEA,v)
    return t.fill(f)
leather('leather').save(); leather('worn_leather',.2,7).save()
BLK=ramp('#0E0B0C','#171213','#221A1B','#30262629'[:7],'#443536')
rib=T('rib').fill(lambda x,y: pick(BLK,.2+.35*math.sin(math.pi*((y%8)+.5)/8)+.2*n(x//2,y,3)))
for x in range(16):
    rib[x,7]=BLK[0]; rib[x,15]=BLK[0]
rib.save()
g=ramp('#7A5524','#B0853A','#D9B95C','#F3DE93')
gt=T('gilt_rib'); gt.p=dict(rib.p)
gt.stamp({'a':g[0],'b':g[1],'c':g[2],'d':g[3]},["","bbccdccbbbccdccb","","","......cdb.......",".....c..bb......","....d.cd.cb.....","...c.d..c.cb....","....c.cb.bb.....",".....b..ba......","......bba.......","","","bbccdccbbbccdccb",""]); gt.save()
TH=ramp('#6E5A45','#97805F','#BFA682','#DCC8A4','#EFE2C6')
T('thread').fill(lambda x,y: pick(TH,.15+.75*(((x+y)%8)/8) if (x+y)%8 else 0)).save()
RT=ramp('#430A0E','#6B1216','#97201F','#C23A2E','#DD5C46')
T('red_thread').fill(lambda x,y: pick(RT,.15+.75*(((x+y)%8)/8) if (x+y)%8 else 0)).save()
GL=ramp('#8A3A0E','#B65A14','#DE8420','#F6B040','#FFDA7C')
T('glue').fill(lambda x,y: pick(GL,.05+.95*(.6*sm(x,y,8,31)+.4*sm(x,y,4,32)))).save()
FL=ramp('#3B2A22','#4F3A2D','#66503C','#7C664C','#94805F')
T('lint').fill(lambda x,y: pick(FL,.6*sm(x,y,4,41)+.4*n(x,y,42))).save()
rb=T('ribbon')
for y in range(16):
    o=round(1.2*math.sin(y/16*2*math.pi))
    for i in range(5): rb[5+o+i,y]=RT[[1,2,3,3,1][i] if (y//4)%2 else [1,2,4,3,2][i]]
rb.save()
rt=T('ribbon_tip'); rt.p={k:v for k,v in rb.p.items() if k[1]<9 or (k[1]<13 and not(6<=k[0]-round(1.2*math.sin(k[1]/16*2*math.pi))<=8 and k[1]>9))}; rt.save()
p={'a':TH[0],'b':TH[1],'c':TH[2],'d':TH[4],'r':RT[2],'s':RT[3]}
T('frayed_thread').stamp(p,["","","",".d..........c...","..c...s....c....","..c..s.....c..d.","...b.s..d..b..c.","d..b..r.c.b...c.",".c.b..r.c.b..b..",".c..b.r.b.b.sb..","..b.b.r.b..rb...","..b.a.a.b.a.ra..","...ba.a.a.a.a...","...aaa.aabaaa...","....a.aa.aa.....","....aaaaaaa....."]).save()
G={'k':BLK[1],'l':BLK[3],'a':g[0],'b':g[1],'c':g[2],'d':g[3],'s':TH[1],'t':TH[2]}
T('giltcap').stamp(G,["","","",".....kbbk.......","...kbcddcbk.....","..kbcddddcbk....","..abccddccba....","..kaabbbbaak....","....k.st.k......","......st........","......st...bcb..",".....sst..bcdcb.",".....st...aabaa.",".....st.....t...",".....st....st...","....sstt...st..."]).save()
T('giltcap_glow').stamp({'c':g[2],'d':g[3]},["","","","","....bcddcb......","....cddddc......",".....cddc.......","","","","...........c....","..........cdc..."]).save()
cube('leather');cube('worn_leather');cube('rib');cube('gilt_rib');cube('thread');cube('red_thread');cube('glue');cube('lint')
cross('ribbon');cross('ribbon_tip');cross('frayed_thread');cross('giltcap',True)

# ---- B: the burnt archive
CH=ramp('#141011','#211A1A','#302626','#40332F','#54433C')
def strata(name,r,seed,lo=.1,hi=.8):
    rows=[n(0,y,seed) for y in range(16)]
    return T(name).fill(lambda x,y: pick(r,lo+(hi-lo)*(.7*rows[y]+.3*n(x//3,y,seed+1)) if (y%4) else .02))
strata('char_page',CH,51).save()
SI=ramp('#2A1C15','#46301F','#6A4C30','#927049','#B8976A','#D2B98C')
sp=strata('singed_page',SI,55,.3,1.0)
for x in range(16):
    d=int(3+3*sm(x,3,4,56))
    for y in range(16-d,16): sp[x,y]=pick(CH,n(x,y,57)*.8)
    if 15-d>=0: sp[x,15-d]=SI[0]
sp.save()
EM=ramp('#5A130C','#96240F','#D2441A','#FF7A2A','#FFC060')
eb=strata('ember_page',CH,51); eg=T('ember_page_glow')
y=6
for x in range(16):
    y=6+round(2.5*math.sin(x/16*2*math.pi)+1.2*math.sin(x/16*6*math.pi))
    for dy,c in ((0,3 if n(x,1,60)>.35 else 4),(1,2),(-1,1)):
        if dy==0 or n(x,dy+5,61)>.3: eg[x,y+dy]=EM[c]
    y2=13+round(1.3*math.sin(x/16*4*math.pi+1))
    if 3<x<13: eg[x,y2]=EM[2 if n(x,2,62)>.4 else 3]
eb.save();eg.save()
AS=ramp('#4A4442','#5C5553','#6E6764','#827A76','#989088')
T('ash').fill(lambda x,y: pick(AS,.1+.5*sm(x,y,8,71)+.4*n(x,y,72))).save()
P={'a':AS[0],'b':AS[2],'c':AS[4],'k':CH[1],'l':CH[3],'e':EM[2],'f':EM[3],'g':EM[4],'r':EM[1]}
T('ash_fern').stamp(P,["","","......c...c.....","..c...b..cb.....","...b.cb..b...c..","..cb.b..bb.cb...","...bb.b.b..b....",".c..b.bbb.bb.c..","..b.ab.b.ab.b...","..bb.a.bab.bb...","....ba.ab.a.....",".b...aaaaab.....","..ba..aaa..ab...","...aa.aaa.a.....",".....aaaaa......","......aaa......."]).save()
em=["","",".......f........","....r.fgf.r.....","....erfgfre.....",".....efgfe......","...k.kegek.k....","....kkkekkk.....","......kkk.......","...l...k........","....lk.k..l.....",".....kkk.lk.....",".......kkk......",".......k........",".......k........","......kkk......."]
T('ember_bloom').stamp(P,em).save(); T('ember_bloom_glow').stamp({k:P[k] for k in 'refg'},em).save()
cv=["......k.........","......kk........",".......k........","....l..k........",".....l.kk.......","......lkk.l.....",".......kkl......",".......k........","......kk........","......k.........","...l..k.........","....l.kk........",".....lkk........",".......k..l.....",".......k.l......","......kkl......."]
T('cinder_vine').stamp(P,cv).save()
ct=["......k.........","......kk........","....l..k........",".....l.k.l......","......lkl.......",".......k........","......kek.......","......efe.......",".....efgfe......",".....efgfe......","......efe.......",".......r........","",""]
T('cinder_tip').stamp(P,ct).save(); T('cinder_tip_glow').stamp({k:P[k] for k in 'refg'},ct).save()
for b in ('char_page','singed_page'): cube(b)
cube('ember_page',True);cube('ash');cross('ash_fern');cross('ember_bloom',True);cross('cinder_vine');cross('cinder_tip',True)

# ---- C: the wax wells
IK=ramp('#120D0E','#1D1617','#2A2021','#3A2B2B','#523B36')
def ink(x,y):
    v=.1+.55*sm(x,y,8,81,4)+.2*n(x//2,y,82)
    if n(x//3,y,83)>.93: v=1
    return pick(IK,v)
T('dried_ink').fill(ink).save()
ls=T('letter_ink').fill(ink); lg=T('letter_ink_glow')
LT=ramp('#A8381F','#E0632F','#FFA95A')
gl=[["xxx",".x.",".x.","xx."],["x.x","xxx","x.x","x.x"],["xx.","x.x","xx.","x.."],["xxx","x..","xx.","xxx"],[".xx","x..","..x","xx."],["x..","x..","x..","xxx"]]
for row,(yy) in enumerate((2,9)):
    for i in range(4):
        q=gl[int(n(i,row,90)*6)%6]
        if i==2 and row==1: continue
        for j,r in enumerate(q):
            for k,c in enumerate(r):
                if c=='x': lg[i*4+k,yy+j]=LT[1 if n(i*4+k,yy+j,91)>.3 else 2]; 
ls.save();lg.save()
WX=ramp('#4A0C10','#6E1417','#93201F','#B63229','#D24E3C')
T('red_wax').fill(lambda x,y: pick(WX,.15+.45*sm(x,y,4,95,16)+.25*sm(x,y,8,96)+(.25 if x in(3,10) else 0))).save()
IV=ramp('#8E7350','#B59668','#D3B887','#E8D3A6','#F6E8C6')
T('candle_wax').fill(lambda x,y: pick(IV,.2+.45*sm(x,y,4,97,16)+.2*sm(x,y,8,98)+(.25 if x in(5,12) else 0))).save()
Pf={'r':hx('#D2441A'),'o':hx('#F88A28'),'y':hx('#FFD060'),'w':hx('#FFF4C8'),'k':IK[1]}
fl=["","",".......o........",".......oo.......","......oyo.......","......oyyo......",".....oyyyo......",".....oywyyo.....",".....oywwyo.....",".....oywwyo.....",".....royyyr.....","......royr......",".......k........",".......k........",".......k........",".......k........"]
T('wick').stamp(Pf,fl).save();T('wick_glow').stamp({k:Pf[k] for k in 'royw'},fl).save()
dr=["....kkkkkkkk....","....klkkkkkk....","....klkkkkk.....",".....lkkkkk.....",".....lkkkk......",".....klkkk......","......lkk.......","......lkk.......","......kkk.......","......kk........",".......k........",".......k........",".......k........","","......k.........",""]
T('ink_drip').stamp({'k':IK[1],'l':IK[4]},dr).save()
wd=[r.replace('k','c').replace('l','d') for r in dr]
T('wax_drip').stamp({'c':WX[2],'d':WX[4]},wd).save()
q={'w':IV[4],'v':IV[2],'u':IV[0],'r':WX[3],'s':WX[1]}
T('red_quill').stamp(q,["...........rr...","..........rrr...",".........rrsr...",".........rsr....","........rrsr....",".......rrsr.....",".......rsrr.....","......rrsr......","......rsrr......",".....rrsr.......",".....rsr........","......s.........",".....w..........",".....v..........","....w...........","....u..........."]).save()
cp={'k':IK[2],'l':IK[4],'r':WX[3],'s':WX[4],'o':LT[1],'v':IV[1],'u':IV[0]}
c=["","","",".......kkk......",".....kkokkk.....","....kkkkkokk....","....kokkkkkk....","....okkokkoo....","....o..uv..o....",".......uv.......",".......uv..kk...","..kkk..uv.kokk..",".kokok.uv.kkko..",".o.u...uv..u....","...u...uv..u....","...u..uuv..u...."]
T('red_inkcap').stamp(cp,c).save();T('red_inkcap_glow').stamp({'o':LT[1]},c).save()
cube('dried_ink');cube('letter_ink',True);cube('red_wax');cube('candle_wax');cross('wick',True);cross('ink_drip');cross('wax_drip');cross('red_quill');cross('red_inkcap',True)
m=json.load(open(f'{R}/models/block/wick.json'))
for e in m['elements']:
    e['from']=[(-3 if v==0.8 else v) for v in e['from']]; e['to']=[(19 if v==15.2 else 22 if v==16 else v) for v in e['to']]
    e['rotation']['rescale']=False
J('models/block/wick',m)

# ---- the ore in each stone. Placeholder: the armour thread draws the real one.
O={'k':hx('#0A0809'),'a':hx('#6F6A70'),'b':hx('#A8A3A6'),'c':hx('#E9E5E2'),'r':hx('#FF4A34'),'q':hx('#A81E1C')}
o=["","...kkk.....kk...","..kbcbk...kbck..","..kcrbak..kark..","..kbrrak...kk...","...karak........","....kkk....kk...","..........kcbk..",".kk......kcrbak.",".kbk.....kbrrak.","kcrak.....karak.","kbrak......kkk..",".kak.....k......","..k.....kck.....",".......kark.....","........kk......"]
for b,src in (('leather',None),('char_page',None),('dried_ink',None)):
    im=Image.open(f'{R}/textures/block/{b}.png'); t=T('ore_'+b); t.fill(lambda x,y: im.getpixel((x,y))); t.stamp(O,o); t.save()
    T('ore_'+b+'_glow').stamp({'r':O['r']},o).save(); cube('ore_'+b,True)
fs=sorted(os.listdir(f'{R}/textures/block')); W=Image.new('RGB',(10*105,(len(fs)//10+1)*105),(90,90,90))
for i,f in enumerate(fs):
    im=Image.open(f'{R}/textures/block/{f}').resize((96,96),0); W.paste(im,(i%10*105,i//10*105),im)
W.save('build/art/cave_drafts.png'); print(' '.join(f[:-4] for f in fs))
