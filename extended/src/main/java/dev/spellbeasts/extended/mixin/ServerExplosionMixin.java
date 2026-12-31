package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.boss.ArenaRules;
import dev.spellbeasts.colosseum.ColosseumModule;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps explosions from taking a boss's arena apart in the middle of a fight, and the colosseum at any time. */
@Mixin(ServerExplosion.class)
abstract class ServerExplosionMixin {
    @Shadow
    @Final
    private ServerLevel level;

    @ModifyReturnValue(method = "calculateExplodedPositions", at = @At("RETURN"))
    private List<BlockPos> spellbeasts$spareArenas(List<BlockPos> exploded) {
        ArenaRules.spare(level, exploded);
        if (level.dimension() == ColosseumModule.DIMENSION) {
            exploded.clear();
        }
        return exploded;
    }
}
