package dev.spellbeasts.extended.mixin;

import dev.spellbeasts.colosseum.ColosseumModule;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** At the colosseum nothing grows, melts or spreads, so that nothing is left over when an island blows up. */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @ModifyVariable(method = "tickChunk", at = @At("HEAD"), argsOnly = true)
    private int spellbeasts$nothingGrows(int randomTicks) {
        return ((ServerLevel) (Object) this).dimension() == ColosseumModule.DIMENSION ? 0 : randomTicks;
    }
}
