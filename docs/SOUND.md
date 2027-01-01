# Sound

moth is an audiophile. A sound must say what really happens there, with its weight.

## Rules
1. **What moves, what it is made of, what it hits.** Before you pick a sound, name these three. No chimes, dings, note blocks, amethyst, beacon, experience or enchanting sounds, unless a bell or glass is really there.
2. **The game's own recordings**, lower or higher and several at once. No files of our own, except for the voices of the Archivists (rule 11), the shapeshifters (rule 8) and the beam of the Quiet One (rule 12). Never copy the game's files into the repository: they are Mojang's.
3. **A heavy moment has three parts:** a low body (`entity.ravager.step`, `item.mace.smash_ground`), something in the middle that lets you hear it on small speakers too (`entity.goat.ram_impact`, the ground, stone, ice, chains), and what comes after, 2 to 15 ticks later (debris, a second foot, breath).
4. **A small moment is one quiet sound.** Not everything needs layers.
5. **The wind-up is quieter and lower than the blow**, so that there is room for it.
6. **A voice is the nearest real animal**, moved to the size of the body: down to 0.5 for a boss. Mix in a second one so that you don't hear "a cow".
7. A player hears a step, a shot or a hit hundreds of times: at least two takes, or an event that has several.

8. **Shapeshifters whisper in runic**, a language that nobody knows: almost only breath, with a thin note inside, out of several throats and out of an empty hall. Never a word one understands, and never a pillager, vindicator or evoker. The whispers are our own files, calculated by `art/sounds/voices.py`. **The Founder has no words**, only breath and grunts, each in two or three voices.
9. **No ambient sounds and no rustling pages** in the Rune Wilds. The lands are quiet, as the game's own are.
10. Our stone blocks use the game's sounds for stone, our woods those for wood. Only wax has its own: solid and dull, a candle and dry mud brick with a little resin, never slime or honey (`data/spellbeasts/block_sound_set/wax.json`). The game plays a block's sounds lower than they are written: breaking and placing at 0.8, hitting at 0.5, falling at 0.75.
11. **The Archivists have their own voices**, because the game's sound like fighting a pillager. Never use a vindicator, pillager, evoker or illusioner for them. `art/sounds/voices.py` calculates them, and moth likes the Guard's grunts best: breath and gravel in a big throat behind metal. The others have the same throat in other sizes. The Scribe is a little higher and softer, never shrill. The Keymaster breathes heavily and is strong and slow, but on the ground: no clicks of a breathing machine, no stacked notes, no deep bass.
12. **A beam is a powerful thing**: a blast with weight, air that is torn open, and a soft "psht" on top, drawn out as a smooth "bzz". Never a beep, a buzz or a note block. `art/sounds/beams.py` calculates the one of the Quiet One.

## Write it down
`<mod>/src/main/sounds/<id>.json`, one event for each moment. Every event needs a subtitle in `lang`.
```json
"beast.razorback.crash": {"subtitle": "subtitles.spellbeasts.beast.razorback.crash",
    "sounds": [{"name": "minecraft:entity.goat.ram_impact", "type": "event", "pitch": 0.49}, {"name": "minecraft:entity.goat.ram_impact", "type": "event", "pitch": 0.51}],
    "layers": [{"name": "minecraft:item.mace.smash_ground", "pitch": 0.7, "volume": 0.8}, {"name": "ground", "pitch": 0.5},
               {"name": "ground", "pitch": 0.7, "volume": 0.7, "after": 7}]}
```
- `sounds` is the game's own list: it plays **one** of them. `"type": "event"` is needed there.
- `layers` is ours (`SoundLayers`): **all** of them play as well, `after` that many ticks. They have no subtitle and are always names of events, without `type`.
- `"ground"` is the sound of breaking the block below: sand in the desert, stone in a cave. Only as a layer. Grass and sand are quiet, so they often come two or three times.
- Pitch in the code, in `sounds` and in the event itself are multiplied, then kept between 0.5 and 2. So don't go below 0.5.
- A volume above 1 in the code only means that it is heard farther away: 16 blocks times the volume. It makes nothing louder.
- Only the client plays layers. Without them the first sound is still there, so put the most important one into `sounds`.
- A tuned sound, such as the notes of a song, has one pitch and no layers that ring.

## Listen and measure
```
python3 art/sounds/listen.py get                                       the game's sounds, once, 90 MB, into build/
python3 art/sounds/listen.py out.wav "beast.open" "wait 0.5" "beast.razorback.crash volume=1.5 ground=sand"
python3 art/sounds/listen.py measure razorback                         length, peak, loudness, share of low and high tones
gradlew :base:runClientGameTest -Pbeast=clip_razorback                 films a fight; +open behind the name makes it stagger
python3 art/sounds/listen.py film base/build/run/clientGameTest/screenshots clip_razorback out.mp4      the film with every sound that the game played
```
Add `now` to the last one to hear the same fight with the sounds as they are now, without filming again. The next run overwrites the pictures and `base/build/pictures/<clip>.sounds`: copy both into one folder to keep them.

A loud blow measures about -8 to -13 dB with a peak below 1, a voice -15 to -22, something small -25. Numbers find what is too quiet, too long or clipping. They don't tell whether it is good, so let moth listen.

## Hear all of them
`art/sounds/gallery.py` films every sound of our own, one after the other, in front of whoever makes it and with its name on it. How to use it is at its top. After you change a sound, film only that one.
