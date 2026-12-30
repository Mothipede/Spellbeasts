package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.boss.oldcinder.LavaSwimming;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Lets whoever carries Old Cinder sprint and dive in lava. The three places are all that decide who may swim. */
@Mixin(Entity.class)
abstract class LavaSwimMixin {
    @Shadow
    public abstract boolean isInLava();

    @Shadow
    public abstract boolean isEyeInFluid(TagKey<Fluid> type);

    /** To go on swimming. */
    @ModifyReturnValue(method = "isInSwimmableLiquid", at = @At("RETURN"))
    private boolean spellbeasts$lavaIsSwimmable(boolean isInWater) {
        return isInWater || isInLava() && LavaSwimming.isAtHomeInLava((Entity) (Object) this);
    }

    /** To begin with it. */
    @ModifyReturnValue(method = "isEyeInFluid", at = @At("RETURN"))
    private boolean spellbeasts$eyesInLava(boolean isInside, TagKey<Fluid> type) {
        return isInside || type == FluidTags.SWIMMABLE && isInLava() && isEyeInFluid(FluidTags.LAVA)
                && LavaSwimming.isAtHomeInLava((Entity) (Object) this);
    }

    /** The feet have to be in it as well. */
    @ModifyExpressionValue(method = "updateSwimming", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/material/FluidState;is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean spellbeasts$feetInLava(boolean isInWater) {
        return isInWater || isInLava() && LavaSwimming.isAtHomeInLava((Entity) (Object) this);
    }
}
