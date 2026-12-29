<!-- What Nine Swords still needs. Take a line out when it is done, and delete the file with the last one. -->
# Nine Swords: what is still missing

- **Nothing has been compiled yet:** the build was closed for a release test. Start with `compileGametestJava compileClientJava`.
- **No test has run** and nobody has seen it in the game. All numbers are guesses until `-Ptests=nine_swords*` has run. Put the lengths of the whole fights into `docs/FIGHTS.md`; the goal is 1:20 to 3:30.
- **Long Thunder** shares its lines with it now (`FloorLine`, once `StormLine`), so `-Ptests=long_thunder*` has to run again, and somebody has to look at its lines once.
- **Against a running player:** `RunningPlayerTests` comes with the branch `boss-attacks-against-moving-players`. Add Nine Swords there in the three ways of running, and `cross` for the gallop: whoever runs on is hit, whoever turns back when it has begun to run isn't.
- **Pictures** in its arena: loose hilt, blades in the ground, rings and lines on the brown floor.
- **Sounds** are the game's own pig, slowed down, and iron. It should get a voice of its own from the generator of `own-creature-sounds`.
- **No place in the world yet.** The key only comes from the command and the Creative menu.
- When it is merged with Slow Winter, one sentence in `docs/SPEC.md` has to name both as bosses without a hammer.