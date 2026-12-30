package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.power.PowerEvents;
import dev.spellbeasts.power.Targets;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FishingHook.class)
abstract class FishingHookMixin {
    @Shadow
    private Entity hookedIn;

    /** Nothing but its trick moves a boss. */
    @WrapWithCondition(method = "retrieve", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/projectile/FishingHook;pullEntity(Lnet/minecraft/world/entity/Entity;)V"))
    private boolean spellbeasts$pulls(FishingHook hook, Entity hooked) {
        return !(hooked instanceof Boss);
    }

    /** A rod has pulled a creature in. */
    @Inject(method = "retrieve", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/world/entity/projectile/FishingHook;pullEntity(Lnet/minecraft/world/entity/Entity;)V"))
    private void spellbeasts$onReel(ItemStack rod, CallbackInfoReturnable<Integer> info) {
        if (hookedIn instanceof LivingEntity creature && ((FishingHook) (Object) this).getOwner() instanceof ServerPlayer player) {
            if (creature instanceof BeastEntity beast && !beast.isHelper()) {
                beast.onReeled(player);
            }
            // Cows, pets and calm beasts are pulled as in vanilla: nobody hooks them to do them harm.
            if (creature instanceof Player ? Targets.mayHarm(player, creature) : Targets.isHostile(creature)) {
                PowerEvents.onGuard(player, rod, creature);
            }
        }
    }
}
