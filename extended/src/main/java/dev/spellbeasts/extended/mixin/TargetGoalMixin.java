package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.beast.graverat.GraveRatModule;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TargetGoal.class)
abstract class TargetGoalMixin {
    @Shadow
    @Final
    protected Mob mob;

    /** Whoever smells of rat is also followed from farther away, or mobs would forget them the moment they notice them. */
    @ModifyReturnValue(method = "getFollowDistance", at = @At("RETURN"))
    private double spellbeasts$followsRatStink(double distance) {
        LivingEntity target = mob.getTarget();
        return target == null ? distance : GraveRatModule.noticed(target, distance);
    }
}
