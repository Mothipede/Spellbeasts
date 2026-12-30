package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.hammer.TieredBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AnvilBlock.class)
abstract class AnvilBlockMixin {
    /** Anvils of tier 1 never wear, neither from use nor from falling. */
    @ModifyReturnValue(method = "damage", at = @At("RETURN"))
    private static @Nullable BlockState spellbeasts$neverWear(@Nullable BlockState worn, BlockState state) {
        return TieredBlock.ANVIL.tier() >= 1 ? state : worn;
    }
}
