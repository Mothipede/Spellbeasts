# Shader packs

None is needed: the mod looks right without. With Iris, a pack paints its own sky and light over the game's. This is how the colosseum
and the Rune Wilds look with the most popular ones, tested on 1 January 2027 with Iris 1.12.5 for Minecraft 26.4.1.

The colosseum always keeps its own sky with the black hole. In the Rune Wilds the sky is the pack's, and some packs color it like the biome.

| Pack | Colosseum | Rune Wilds |
| --- | --- | --- |
| Solas 3.10 | good | good, golden sky |
| Complementary Reimagined 5.10.1 | good, a bit hazy far away | good, golden sky |
| Complementary Unbound 5.10.1 | good | good, warm sky |
| Rethinking Voxels beta 9 | good | good, golden sky |
| Mellow 3.5.1 | good | good, soft warm sky |
| Miniature 2.19 | good | good, plain golden sky |
| BSL 10.1.10 | good | blue sky. Golden with its setting Color > Atmosphere Color > Vanilla Sky |
| Sildur's Vibrant 2.03 Extreme | good | works, but blue and purple sky |
| Super Duper Vanilla 1.3.9 | works, blue shadows | works, but blue sky |
| AstraLex 93 | works, very bright | works, very bright with a pale sky |
| Bliss 3.0.0, Noble 1.9.9 | black shadows | black shadows, blue sky |
| MakeUp Ultra Fast 9.6c | very dark | very dark |
| Kappa 5.3, Nostalgia 5.1 | broken | broken |
| Photon 1.4 | not tested, doesn't start on the test machine | |
| Continuum | not tested: most of it doesn't support Iris, see continuum.graphics/faq | |

The test machine has no graphics card. What is wrong with Bliss, Noble, MakeUp, AstraLex, Kappa and Nostalgia is the same in the
Overworld there, so it doesn't come from the mod, and may well look right on a real one.

## Who has to support whom

- We can change what we hand to the packs: the sky color, fog color, sun and light of a dimension (`dimension_type` and `biome` files). Good packs
  use them. `LevelRendererMixin` also draws the colosseum's sky after the pack is done.
- Only the makers of a pack can change what it does with them, such as a blue sky that ignores the biome. They can add our dimensions
  `spellbeasts:colosseum` and `spellbeasts:bookwild` (the Rune Wilds) by name to the `dimension.properties` of the pack.

To take these pictures again: `-Pbeast=shader_packs`, explained in `ShaderPackPictures.java`.
