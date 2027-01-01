package dev.spellbeasts.mixin;

import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A fixed frame can't be knocked off or turned. */
@Mixin(ItemFrame.class)
public interface ItemFrameAccessor {
    @Accessor("fixed")
    void spellbeasts$setFixed(boolean fixed);
}
