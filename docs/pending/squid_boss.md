<!-- Delete this file once all of it is done. -->
# Father Fathom: what is still missing

- **Pictures.** `gradlew runClientGameTest -Pbeast=father_fathom` has not run yet, so nobody has seen him move in his arena. Look at the bright lines of the flood above all: only the game's client draws them, and no server test sees whether they lie where the wave has its gaps.
- **One way to aim ahead.** When the branch `boss-attacks-against-moving-players` is merged, `Fighter` has its own `ahead`, and `FatherFathom` won't compile with a second one. Remove `watchTarget`, `pace`, `watched`, `watchedAt`, `FASTEST` and `ahead` from it. The sweep gets the way of its target from `ahead(target, 1).subtract(target.position())`. The rain has to put its drops back onto the floor, because `Fighter.ahead` keeps the height of a jumping player.
- **Tests of the others** that share what changed: `boss_tests`, `anvilback` and `grandmother_shell` (the ring along the ground can now close in as well).
- **Sounds** are all vanilla ones, slowed down.