package dev.spellbeasts.bookwild;

import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** A small plant that only needs soil under it. Vanilla's own class for that is abstract, so this makes it usable. */
public class PaperPlantBlock extends VegetationBlock {
    public PaperPlantBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }
}
