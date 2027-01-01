package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.hushmoth.Forgetting;
import dev.spellbeasts.beast.hushmoth.HushmothPower;
import dev.spellbeasts.beast.gonecat.BadLuck;
import dev.spellbeasts.beast.graverat.GraveRatModule;
import dev.spellbeasts.beast.lureangler.LureAnglerModule;
import dev.spellbeasts.beast.paleadder.PaleAdderModule;
import dev.spellbeasts.power.PowerEvents;
import dev.spellbeasts.power.PowerTargets;
import dev.spellbeasts.runesilver.OwnValues;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @Shadow
    public int damageCooldownTime;

    /** The damage of the last hit, after shield and powers. */
    @Shadow
    protected float lastHurt;

    /** Lets the powers of weapons change damage before shields and armour. Fabric's event can only allow or refuse it. */
    @WrapMethod(method = "hurtServer")
    private boolean spellbeasts$aroundHurt(ServerLevel level, DamageSource source, float damage, Operation<Boolean> original) {
        return PowerEvents.aroundHurt((LivingEntity) (Object) this, level, source, damage, spellbeasts$counts(source, damage), original);
    }

    /** Whether the game will count this hit. Right after another one it only does if this one is stronger. */
    @Unique
    private boolean spellbeasts$counts(DamageSource source, float damage) {
        boolean tooSoon = damageCooldownTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN);
        return damage > (tooSoon ? lastHurt : 0);
    }

    /** A player's attack is over, also one that hit nobody. */
    @Inject(method = "postPiercingAttack", at = @At("TAIL"))
    private void spellbeasts$afterAttack(CallbackInfo info) {
        if ((Object) this instanceof ServerPlayer player) {
            PowerEvents.afterAttack(player);
        }
    }

    /**
     * Armour powers. After the shield, so that a blocked blow doesn't use them up; and before the game compares this hit
     * with the last one, or their protection would be gone when two hits come quickly.
     */
    @Inject(method = "hurtServer", cancellable = true, at = @At(value = "FIELD",
            target = "Lnet/minecraft/tags/DamageTypeTags;IS_FREEZING:Lnet/minecraft/tags/TagKey;"))
    private void spellbeasts$onHurt(ServerLevel level, DamageSource source, float unused, CallbackInfoReturnable<Boolean> info,
                                    @Local(argsOnly = true) LocalFloatRef damage) {
        if (spellbeasts$counts(source, damage.get()) && (Object) this instanceof ServerPlayer player) {
            damage.set(PowerEvents.onHurt(player, source, damage.get()));
            if (damage.get() <= 0) {
                info.setReturnValue(false);
            }
        }
    }

    /** A shield has stopped a blow. If a friend struck it by accident, nothing happens to them. */
    @Inject(method = "blockUsingItem", at = @At("TAIL"))
    private void spellbeasts$onBlock(ServerLevel level, LivingEntity attacker, DamageSource source, float damage,
                                     boolean fullyBlocked, CallbackInfo info) {
        if ((Object) this instanceof ServerPlayer player && PowerTargets.mayHarm(player, attacker)) {
            PowerEvents.onGuard(player, player.getUseItem(), attacker);
        }
    }

    /** A mob can't attack a player it has forgotten, nor a golem a helper. This also makes them drop the target they have. */
    @Inject(method = "canAttack", at = @At("HEAD"), cancellable = true)
    private void spellbeasts$leavesAlone(LivingEntity target, CallbackInfoReturnable<Boolean> info) {
        boolean isGolemAndHelper = (Object) this instanceof AbstractGolem && target instanceof BeastEntity beast && beast.isHelper();
        if (isGolemAndHelper || Forgetting.hasForgotten((LivingEntity) (Object) this, target)) {
            info.setReturnValue(false);
        }
    }

    /** Whoever an adder has bitten heals badly. */
    @ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true)
    private float spellbeasts$openWounds(float amount) {
        return PaleAdderModule.healing((LivingEntity) (Object) this, amount);
    }

    /** Mobs notice a player with a Hushmoth in the armour later, and one who smells of rat sooner. */
    @ModifyReturnValue(method = "getVisibilityPercent", at = @At("RETURN"))
    private double spellbeasts$noticeRange(double visibility) {
        double seen = GraveRatModule.noticed((LivingEntity) (Object) this, visibility);
        return (Object) this instanceof Player player ? seen * HushmothPower.noticeRange(player) : seen;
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

    /** The game never lets enchantments block more than 80%. Runesilver with Protection past IV goes further. */
    @WrapOperation(method = "getDamageAfterMagicAbsorb", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterMagicAbsorb(FF)F"))
    private float spellbeasts$protectionLimit(float damage, float protection, Operation<Float> original) {
        LivingEntity self = (LivingEntity) (Object) this;
        return original.call(damage, protection) - (self.level() instanceof ServerLevel level ? OwnValues.blockedPastLimit(level, self, damage, protection) : 0);
    }
}
