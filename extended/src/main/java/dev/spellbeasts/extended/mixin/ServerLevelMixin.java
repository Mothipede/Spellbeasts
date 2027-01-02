package dev.spellbeasts.extended.mixin;

import dev.spellbeasts.colosseum.ColosseumModule;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** At the colosseum nothing grows, melts or spreads, so that nothing is left over when an island blows up. */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @ModifyVariable(method = "tickChunk", at = @At("HEAD"), argsOnly = true)
    private int spellbeasts$nothingGrows(int randomTicks) {
        return ((ServerLevel) (Object) this).dimension() == ColosseumModule.DIMENSION ? 0 : randomTicks;
    }

    /**
     * Once something stirs the falls of the water island, they would run on down through the void and spread. This way they end where
     * they were built to end.
     */
    @Inject(method = "tickFluid", at = @At("HEAD"), cancellable = true)
    private void spellbeasts$waterStaysInPlace(BlockPos pos, Fluid fluid, CallbackInfo info) {
        if (((ServerLevel) (Object) this).dimension() == ColosseumModule.DIMENSION) {
            info.cancel();
        }
    }
}
