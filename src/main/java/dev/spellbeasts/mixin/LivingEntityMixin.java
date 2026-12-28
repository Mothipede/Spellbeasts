package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.spellbeasts.power.PowerEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @Shadow
    public int damageCooldownTime;

    /** Lets powers change damage before shields and armour. Fabric's own event can only allow or refuse it. */
    @WrapMethod(method = "hurtServer")
    private boolean spellbeasts$aroundHurt(ServerLevel level, DamageSource source, float damage, Operation<Boolean> original) {
        // The same test the game makes to decide whether the last hit was too recent.
        boolean tooSoon = damageCooldownTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN);
        return PowerEvents.aroundHurt((LivingEntity) (Object) this, level, source, damage, tooSoon, original);
    }

    /** A shield has stopped a blow. */
    @Inject(method = "blockUsingItem", at = @At("TAIL"))
    private void spellbeasts$onBlock(ServerLevel level, LivingEntity attacker, DamageSource source, float damage,
                                     boolean fullyBlocked, CallbackInfo info) {
        if ((Object) this instanceof ServerPlayer player) {
            PowerEvents.onGuard(player, player.getUseItem(), attacker);
        }
    }
}
