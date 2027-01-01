# Art

Every creature is one text file and one small painter class. The kit turns them into textures and preview pictures, and the build uses it to write their Java for the game. It needs a JDK 25 and nothing else.

| Where | What |
|---|---|
| `art/models/<id>.model` | Parts, boxes, legs and animations. Those of Extended are in `art/models/extended` |
| `art/beasts/<Name>.java` | The painter: colours, markings and looks |
| `art/items.icons` | Item icons, block and particle textures and the journal's small pictures, drawn with letters |
| `art/runesilver/` | The blocks, items and armor of runesilver, and the netherite upgrade to match, drawn with letters in `runesilver.txt`. `python3 art/runesilver/paint.py` makes the textures; it needs Pillow |
| `art/bestiary/` | The drawings, maps, paper, ribbons and handwriting of the bestiary. They are drawn after the models: see below |
| `art/mod.icons` | The picture of the mod for lists, drawn the same way; `run.ps1 items` makes it too |
| `art/kit/` | The tools |
| `art/sounds/listen.py` | Makes a sound of the mod as the game would play it, to hear or measure it: see `docs/SOUND.md` |
| `art/contact_sheet.png` | Every creature, by day and night |

## Run it
```
art\run.ps1 Emberwolf              paint, draw the previews
art\run.ps1 Emberwolf lunge snap   the same, but only these animations on the frame sheet, larger
art\run.ps1 Emberwolf lunge:12-20    eight frames between two ticks
art\run.ps1 Emberwolf lunge from=-40   seen from 40 degrees to its right
art\run.ps1 items                  only the item icons
art\run.ps1 all                    everything, the item icons and the contact sheet
```
It writes into the base mod, `base/`, or into `extended/` if the file is there already. So move a new picture of Extended there once:
- `<mod>/src/main/resources/assets/spellbeasts/textures/entity/<id>/*.png`
- `<mod>/src/main/resources/assets/spellbeasts/textures/item/*.png`, `block/` and `particle/` from `art/items.icons`, and `build/art/items.png` to look at.
- `<mod>/src/main/resources/assets/spellbeasts/textures/gui/sprites/journal/`: `<id>.png`, a painted head made from the model (or what `head()` names in the painter), the open book, and the small pictures from `art/items.icons`.
- `build/art/<id>_views.png`, `_anims.png`, `_textures.png` and `_warnings.png` to look at. They are not committed. The last one shows every wind-up from 10 blocks away as a black shape and at night: if two look alike, rework one.

It prints `FLICKER` for faces that would fight for the same place (z-fighting). A finished creature prints none.

The build itself writes `<Name>Shape.java` (`createLayer()`) and `<Name>Animations.java` (`WALK`, `LUNGE` ...) from every model file, into `build/generated/models` of its mod. They are not in the repository, so a change in a model is in the game after the next build.

## The bestiary
```
javac -d build/art/classes art/kit/*.java art/beasts/*.java
java -cp build/art/classes kit.Poses art/bestiary/poses.txt build/art/poses     large pictures of every beast in its pose, about a minute
python3 art/bestiary/paint.py                                                   all textures of the book, a few seconds; needs Pillow, numpy and fontTools
```
A new beast gets a line in `art/bestiary/poses.txt`, and its four texts in `base/src/main/lang/bestiary.json`. `hand.py` is how the pen draws, `scenes.py` has the things that are no beasts, and `build/art/bestiary.png` shows everything at once. Places of the Rune Wilds are in `wilds.py`. A curse beast gets its pose there too, and its name goes into `IN_EXTENDED` in `paint.py`, so that its drawing lands in Extended; its five texts are in `extended/src/main/lang/bestiary_wilds.json`. The handwriting is Kalam and Caveat, both free under the Open Font License, which is in `art/bestiary/fonts/`.

## The model file
Pixels, 16 to a block. **y points up, the ground is 0, the creature looks towards -z, its left is +x.** Pivots and boxes are absolute, as if no part were turned. Turns are the game's own, in degrees: `rx+` tips a nose down and swings a foot back, `ry+` turns the face to its right, `rz+` swings a foot to its right (and a head to its left).

```
model emberwolf
class Emberwolf dev.spellbeasts.client.beast.emberwolf
texture 128 64

part whole 0 0 0                      # name, pivot, then turns if any
  part neck 0 14 -6 -8 0 0            # indent = belongs to
    box neck -2.5 10.6 -11 5 5 6      # name, low corner x y z, width height length
    box mane_mid 0 14 -12 0 9 11      # a size of 0 makes a flat sheet, for fur, feathers and flames
  part arm_l 2.6 11.5 -3.4
    ...
  mirror arm_l                        # makes arm_r and everything in it, with the same texture area
                                      # a part rare_3 in there becomes rare_15 on the other side
leg front_l arm_l shin_l paw_l        # hip, knee and foot, so feet can be planted
                                      # "splay" after it: a leg that reaches out sideways, see web_spider.model
```
Box options: `grow=0.1` (puffs the box up without touching the texture), `like=other` (same texture area), `flip`. Give every creature a part `whole` around everything, so that attacks can move the body while the feet stay.

Texture places are worked out by the kit. Painters use box names.

A file whose first line is `uses long_thunder` takes shape and movements from that model and adds textures and movements of its own. No second shape class is written: the game draws the new textures on `LongThunderShape`, and can play `LongThunderAnimations` too.

## Animations
Times are ticks. `marks` are wind-up, active and recovery from `docs/FIGHTS.md`.
```
anim lunge 40 marks=14,8,18
  neck rot 0:0,0,0 10:14,0,0 16:-4,0,0/l 40:0,0,0      # tick:x,y,z; "/l" snaps there in a straight line
  whole pos ...   mane scale ...                        # pixels with y up; factors
  tail wave rot 0,10,0 phase=0.1 bias=-6,0,0 times=2    # a sine, for loops
  ear_r same ear_l shift=20                             # the other side, mirrored, later
  head hold 0:0,0,0 14:10,0,0                           # turns counted in the world: stays level while the body tips
  foot front_l,front_r stay                             # planted, whatever the body does
  foot back_l path 0:0,0,0 14:0,0,0 16:0,1,5/l ...      # where the foot goes, from its resting place
  foot front_l step stride=9 lift=3 phase=0.5 duty=0.55 # a walking step
```
When several looks share a model, `look=guard` after the length says who makes the movement. `over=walk` marks one that is played on top of another.

Waves and steps can be kept to a part of an animation with `from=24 to=52`. Such a wave adds to the part's other line, and a foot can have both a `path` and `from=24 to=52 times=4 stride=9`: that is how an attack holds a run.

One `walk` cycle covers `stride / duty` pixels. Play it at that speed and feet don't slide.

## The painter
Copy `beasts/Emberwolf.java` and add its name to `beasts/All.java`. `fill("body,leg_*:front+top", p -> colour)` colours boxes; the pixel `p` knows its place, and `p.tone()` gives the light a painter would start from. Pick colours from a `Ramp` and add a `Pattern` in a small dose. `stamp` and `flanks` draw by hand with letters. `fringe` gives flat sheets a ragged end of hair. `light` paints the glow layer, and a pen `"#base/#glow"` paints both.

Style: 16 pixels to a block. Four or five tones to a colour, light from above, one glowing accent. Clusters and strokes, not noise. Flat sheets have ragged ends. It must be known by its black shape.

## In the game
- Draw the base texture with the normal entity cutout, and the glow file with the vanilla `eyes` render type. No shaders of our own.
- A beast that lights up for its attacks overrides `flare(state)` in its renderer: with `"flare"` it glows with `<id>_flare_glow`, and `_rare`, `_b` and `_rare_b` go in front of the word. Paint them as looks of their own. The Gravemare and the Stitchnewt do this.
- Files ending in `_0` to `_3` are frames of the same glow: show frame `(age / 3) % 4`.
- A beast whose light changes in the fight has a second glow file with another ending, like `_silk` or `_hot`. Its renderer names the ending in `glowEnding(state)`; every look of that beast needs the file.
- `death` lies down by itself, so turn off the vanilla flip (`getFlipDegrees` 0). Leave the glow out while `deathTime > 0`: the eyes go dark.
- `sleep` goes with the textures `<id>_asleep` and `<id>_asleep_glow` (eyes shut, light turned down). Without such a glow file, draw no glow. The Anvilback has neither: its head is inside the shell.
- `eat` is the 40-tick loop for bait. The Bramblehorn and its hinds use `graze`.
- Turn `neck` or `head` for looking, on top of the animation.
- The journal is 292 x 180. Both pages of `book` (or `book_gold`) are free from 14 to 134 and from 158 to 278 across, and from 12 to 164 down. Heads are 22 x 22, five to a row 24 pixels apart. `print` is white, to be tinted. `tab` and `tab_open` stretch to any size.
- `spawn_egg`, `beast_essence` and `beast_book_eye` are grey and take the beast's colour from `CustomModelData` colour 0.
