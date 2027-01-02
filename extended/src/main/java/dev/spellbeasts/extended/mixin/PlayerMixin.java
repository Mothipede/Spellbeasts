package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.colosseum.ColosseumModule;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class PlayerMixin {
    /** Both sides ask this before a block breaks, so in the colosseum there aren't even cracks. */
    @ModifyReturnValue(method = "blockActionRestricted", at = @At("RETURN"))
    private boolean spellbeasts$breakNothingInColosseum(boolean restricted, Level level, BlockPos pos, GameType mode) {
        return restricted || ColosseumModule.isUntouchable(level, (Player) (Object) this);
    }

    /** Asked for buckets and everything else that chooses its own place. */
    @ModifyReturnValue(method = "mayUseItemAt", at = @At("RETURN"))
    private boolean spellbeasts$pourNothingInColosseum(boolean allowed) {
        Player player = (Player) (Object) this;
        return allowed && !ColosseumModule.isUntouchable(player.level(), player);
    }
}
