package dev.spellbeasts.bookwild;

import dev.spellbeasts.util.ModBlocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** What only the caves of the Bookwild have. Everything else in them comes from the land above or from the game itself. */
public final class CaveBlocks {
    public static final Block RED_WAX = ModBlocks.register("red_wax", Block::new, BlockBehaviour.Properties.of()
        .mapColor(MapColor.COLOR_RED).strength(0.6F).sound(BlockSoundSets.CANDLE));
    public static final Block WAX_SPIKE = ModBlocks.register("wax_spike", HangingBlock::new, thin().sound(BlockSoundSets.CANDLE));
    /** The bud at the end of each string glows. */
    public static final Block CRIMSON_VINE = ModBlocks.register("crimson_vine", HangingBlock::new, thin()
        .lightLevel(state -> state.getValue(HangingBlock.TIP) ? 11 : 0).sound(BlockSoundSets.WEEPING_VINES));

    private CaveBlocks() {
    }

    /** Does nothing itself: calling it loads this class, and that registers the fields above. */
    static void register() {
    }

    private static BlockBehaviour.Properties thin() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).noCollision().noOcclusion().instabreak().pushReaction(PushReaction.POPPED);
    }
}
