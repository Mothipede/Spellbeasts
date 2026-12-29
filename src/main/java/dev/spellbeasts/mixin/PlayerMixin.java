package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.spellbeasts.beast.Breakout;
import dev.spellbeasts.beast.clinger.Grip;
import dev.spellbeasts.beast.hushmoth.HushmothPower;
import dev.spellbeasts.beast.kitefox.KitefoxPower;
import dev.spellbeasts.power.PowerEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class PlayerMixin {
    /** Remembers the charge and the target of an attack, which the damage itself doesn't tell. */
    @WrapMethod(method = "attack")
    private void spellbeasts$aroundAttack(Entity target, Operation<Void> original) {
        if ((Object) this instanceof ServerPlayer player) {
            PowerEvents.aroundAttack(player, target, () -> original.call(target));
        } else {
            original.call(target);
        }
    }

    @ModifyExpressionValue(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;canCriticalAttack(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean spellbeasts$onCritical(boolean critical) {
        if ((Object) this instanceof ServerPlayer) {
            PowerEvents.attackIsCritical(critical);
        }
        return critical;
    }

    @ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
    private float spellbeasts$onExhaustion(float amount) {
        return (Object) this instanceof ServerPlayer player ? PowerEvents.exhaustion(player, amount) : amount;
    }

    /** The last moment at which a dead player still has their things. */
    @Inject(method = "dropEquipment", at = @At("HEAD"))
    private void spellbeasts$beforeDrop(ServerLevel level, CallbackInfo info) {
        if ((Object) this instanceof ServerPlayer player) {
            Grip.beforeDeath(player);
            Breakout.onDeath(player);
        }
    }

    /** Off the ground a tool with a Kitefox digs faster. The client asks this too, to show how far the cracks are. */
    @ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"))
    private float spellbeasts$digOffTheGround(float speed) {
        return KitefoxPower.digOffTheGround((Player) (Object) this, speed);
    }

    /** Steps with a Hushmoth in the armour can be heard, but make no vibrations. */
    @ModifyReturnValue(method = "getMovementEmission", at = @At("RETURN"))
    private Entity.MovementEmission spellbeasts$silentSteps(Entity.MovementEmission emission) {
        return emission == Entity.MovementEmission.ALL && HushmothPower.stepsSilently((Player) (Object) this)
                ? Entity.MovementEmission.SOUNDS : emission;
    }
}
