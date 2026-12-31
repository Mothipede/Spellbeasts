package dev.spellbeasts.bookwild;

import net.minecraft.world.level.block.LilyPadBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** A lily pad for the black lakes. Vanilla's constructor isn't public; the ink itself is in the tag of fluids that carry pads. */
public class RedLilyPadBlock extends LilyPadBlock {
    public RedLilyPadBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }
}
