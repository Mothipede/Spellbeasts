package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.lair.LairKeeper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The chest of a lair stays locked while the beast lives, and that of a camp while there are Binders. */
@Mixin(RandomizableContainerBlockEntity.class)
abstract class LairChestMixin implements RandomizableContainer {
    @ModifyReturnValue(method = "canOpen", at = @At("RETURN"))
    private boolean spellbeasts$onlyOnceBeaten(boolean canOpen, Player player) {
        if (!canOpen || !LairKeeper.isShut(this)) {
            return canOpen;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.level().playSound(null, getBlockPos(), SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1, 1);
        }
        return false;
    }

    /** What is in it is only decided here, so a hopper or a second chest next to it finds nothing before. */
    @Override
    public void unpackLootTable(@Nullable Player player) {
        if (!LairKeeper.isShut(this)) {
            RandomizableContainer.super.unpackLootTable(player);
        }
    }
}
