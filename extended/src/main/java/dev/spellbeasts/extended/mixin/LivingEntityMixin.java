package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.spellbeasts.beast.gonecat.BadLuck;
import dev.spellbeasts.beast.graverat.GraveRatModule;
import dev.spellbeasts.beast.lureangler.LureAnglerModule;
import dev.spellbeasts.beast.paleadder.PaleAdderModule;
import dev.spellbeasts.bookwild.CaveSpores;
import dev.spellbeasts.runesilver.OwnValues;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    /** Whoever an adder has bitten heals badly. */
    @ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true)
    private float spellbeasts$openWounds(float amount) {
        return PaleAdderModule.healing((LivingEntity) (Object) this, amount);
    }

    /** Mobs notice one who smells of rat sooner. */
    @ModifyReturnValue(method = "getVisibilityPercent", at = @At("RETURN"))
    private double spellbeasts$noticeRange(double visibility) {
        return GraveRatModule.noticed((LivingEntity) (Object) this, visibility);
    }

    /** Whoever an angler has bitten runs out of air sooner. */
    @ModifyReturnValue(method = "decreaseAirSupply", at = @At("RETURN"))
    private int spellbeasts$shortBreath(int left, @Local(argsOnly = true) int before) {
        return before - LureAnglerModule.airLost((LivingEntity) (Object) this, before - left);
    }

    /** Whoever a black cat has scratched sometimes gets nothing from what they kill. */
    @Inject(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V",
            at = @At("HEAD"), cancellable = true)
    private void spellbeasts$badLuck(ServerLevel level, DamageSource source, boolean killedByPlayer, CallbackInfo info) {
        if (BadLuck.spoilsKill(level, (LivingEntity) (Object) this, source.getEntity())) {
            info.cancel();
        }
    }

    /** Whoever chokes on the toxic air of the caves can't eat their way out of it. */
    @ModifyReturnValue(method = "canHealNaturally", at = @At("RETURN"))
    private boolean spellbeasts$notWhileChoking(boolean can) {
        return can && !((Object) this instanceof Player player && CaveSpores.isChoking(player));
    }

    /** The game never lets enchantments block more than 80%. Runesilver with Protection past IV goes further. */
    @WrapOperation(method = "getDamageAfterMagicAbsorb", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterMagicAbsorb(FF)F"))
    private float spellbeasts$protectionLimit(float damage, float protection, Operation<Float> original) {
        LivingEntity self = (LivingEntity) (Object) this;
        return original.call(damage, protection) - (self.level() instanceof ServerLevel level ? OwnValues.blockedPastLimit(level, self, damage, protection) : 0);
    }
}
