package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.lair.LairKeeper;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The chest of a lair stays locked while the beast lives. */
@Mixin(RandomizableContainerBlockEntity.class)
abstract class LairChestMixin implements RandomizableContainer {
    @ModifyReturnValue(method = "canOpen", at = @At("RETURN"))
    private boolean spellbeasts$onlyOnceBeaten(boolean canOpen) {
        return canOpen && !LairKeeper.isShut(this);
    }

    /** What is in it is only decided here, so a hopper or a second chest next to it finds nothing before. */
    @Override
    public void unpackLootTable(@Nullable Player player) {
        if (!LairKeeper.isShut(this)) {
            RandomizableContainer.super.unpackLootTable(player);
        }
    }
}
