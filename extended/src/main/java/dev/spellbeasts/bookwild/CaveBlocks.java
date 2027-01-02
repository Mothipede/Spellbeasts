package dev.spellbeasts.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.util.ModBlocks;
import dev.spellbeasts.util.ModSounds;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** What only the caves of the Bookwild have. Everything else in them comes from the land above or from the game itself. */
public final class CaveBlocks {
    /** Somewhere between stone and slime. Which sound is for what is in {@code data/spellbeasts/block_sound_set/wax.json}. */
    private static final ResourceKey<BlockSoundSet> WAX = ResourceKey.create(Registries.BLOCK_SOUND_SET, Spellbeasts.id("wax"));

    public static final Block RED_WAX = ModBlocks.register("red_wax", Block::new, BlockBehaviour.Properties.of()
        .mapColor(MapColor.COLOR_RED).strength(0.6F).sound(WAX));
    /** Stalactites and stalagmites, of the crimson rock and of the black rock. */
    public static final Block RED_SPIKE = ModBlocks.register("red_spike", SpikeBlock::new, spike(MapColor.COLOR_RED).strength(0.6F).sound(WAX));
    public static final Block BLACK_SPIKE = ModBlocks.register("black_spike", SpikeBlock::new, spike(MapColor.COLOR_BLACK).strength(1.0F).sound(BlockSoundSets.POINTED_DRIPSTONE));
    /** The bud at the end of each string glows. */
    public static final Block CRIMSON_VINE = ModBlocks.register("crimson_vine", HangingBlock::new, thin()
        .lightLevel(state -> state.getValue(HangingBlock.TIP) ? 14 : 0).sound(BlockSoundSets.WEEPING_VINES));

    /** Wild rock with runeroot in it, as hard as runesilver ore: it needs a netherite or runesilver pickaxe. */
    public static final Block ROOTED_ROCK = ModBlocks.register("rooted_rock", RootedRockBlock::new, BlockBehaviour.Properties.of()
        .mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().strength(50.0F, 1200.0F).sound(BlockSoundSets.STEM));
    /** What comes out of the rooted rock. It can be put on walls, and it makes bows and crossbows that hold as much as runesilver. It breaks like planks: quickly with an axe, slowly with anything else. */
    public static final Block RUNEROOT = ModBlocks.register("runeroot", RunerootBlock::new, BlockBehaviour.Properties.of()
        .mapColor(MapColor.COLOR_BROWN).noCollision().noOcclusion().strength(2.0F, 3.0F).sound(BlockSoundSets.STEM).pushReaction(PushReaction.POPPED));

    private CaveBlocks() {
    }

    /** Also loads this class, and that registers the fields above. */
    static void register() {
        List.of("break", "step", "place", "hit", "fall").forEach(what -> ModSounds.register("block.wax." + what));
    }

    private static BlockBehaviour.Properties spike(MapColor colour) {
        return BlockBehaviour.Properties.of().mapColor(colour).noOcclusion().dynamicShape().pushReaction(PushReaction.POPPED);
    }

    private static BlockBehaviour.Properties thin() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).noCollision().noOcclusion().instabreak().pushReaction(PushReaction.POPPED);
    }
}
