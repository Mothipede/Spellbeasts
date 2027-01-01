# Shader packs

None is needed: the mod looks right without. With Iris, a pack paints its own sky and light over the game's. We tried the most popular
ones in the colosseum and the Rune Wilds on 1 January 2027, with Iris 1.12.5 for Minecraft 26.4.1.

The colosseum always keeps its own sky with the black hole. In the Rune Wilds the sky is the pack's, and the best packs color it like the biome.

## Recommended

1. **Solas** 3.10: the best looking by far.
2. **Miniature** 2.19: very close to how the game looks without shaders.
3. **BSL** 10.1.10, with its setting Color > Atmosphere Color > Vanilla Sky turned on. Without it the Rune Wilds get a blue sky.
4. **Complementary Unbound** 5.10.1: a little foggy far away in the colosseum.
5. **Rethinking Voxels** beta 9: the far side of the arena is pale when seen from the gate, but fine from inside.

Moth still has to look at these, which also color the sky of the Rune Wilds like the biome:

- **RenderPearl** 2.8.0 beta 4 and **Clarity** 1.1.4: closest to the game without shaders.
- **Vanilla Plus** 3.3: soft shadows and blocky clouds.
- **Visual Vibrance** 0.3.5a: warm Rune Wilds, but a rather dark colosseum.

## Work, but not recommended

| Pack | Why |
| --- | --- |
| Complementary Reimagined 5.10.1 | everything far away in the colosseum is faded and foggy |
| Mellow 3.5.1, Sildur's Vibrant 2.03, Super Duper Vanilla 1.3.9, I Like Vanilla 1.5.0b, RedHat 34.3.1, Shrimple 0.12 | sky too blue in the Rune Wilds |
| DrDestens 2.1.5 | dark purple sky in the Rune Wilds |
| Lux V1 1.3 | blue sky, and a black square where the sun is |
| Pegasus 0.8.1 | everything orange, with black clouds |
| AstraLex 93, Pastel 1.200 | much too bright |
| Insanity 1.650, Spooklementary 2.0.4 | horror packs: dark and foggy on purpose |

## Wrong on our test machine

It has no graphics card. What is wrong with these is the same in the Overworld there, so it doesn't come from the mod, and they may look right elsewhere.

- Bliss 3.0.0 and Noble 1.9.9 have black shadows, and MakeUp Ultra Fast 9.6c is very dark.
- Kappa 5.3 and Nostalgia 5.1 are broken.
- Photon 1.4 doesn't start, and Bloop 1.8.0 alpha 3 crashes while it starts.
- Continuum isn't tested: most of it doesn't support Iris, see continuum.graphics/faq.

## Who has to support whom

- We can change what we hand to the packs: the sky color, fog color, sun and light of a dimension (`dimension_type` and `biome` files). Good packs
  use them. `LevelRendererMixin` also draws the colosseum's sky after the pack is done.
- Only the makers of a pack can change what it does with them, such as a blue sky that ignores the biome. They can add our dimensions
  `spellbeasts:colosseum` and `spellbeasts:bookwild` (the Rune Wilds) by name to the `dimension.properties` of the pack.

To take the pictures again: `-Pbeast=shader_packs`, explained in `ShaderPackPictures.java`.
