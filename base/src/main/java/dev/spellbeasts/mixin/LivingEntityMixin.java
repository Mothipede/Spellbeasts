package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.spellbeasts.beast.rimehare.RimePlate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    /** Players slide on the ice of a Rimehare as on any other. */
    @ModifyExpressionValue(method = "travelInAir", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getFriction()F"))
    private float spellbeasts$slideOnRime(float friction) {
        return (Object) this instanceof Player player && RimePlate.isUnder(player) ? Blocks.ICE.getFriction() : friction;
    }
}
