package dev.spellbeasts.mixin;

import dev.spellbeasts.beast.BeastEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.item.alchemy.PotionContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractThrownPotion.class)
abstract class AbstractThrownPotionMixin {
    /** The game tells only burning creatures about a splash of water, but some beasts care about any bottle. */
    @Inject(method = "affectEntitiesAround", at = @At("TAIL"))
    private void spellbeasts$onSplash(ServerLevel level, PotionContents potion, CallbackInfo info) {
        AbstractThrownPotion bottle = (AbstractThrownPotion) (Object) this;
        for (BeastEntity beast : level.getEntitiesOfClass(BeastEntity.class, bottle.getBoundingBox().inflate(4, 2, 4),
                beast -> beast.isAlive() && beast.distanceToSqr(bottle) < 16)) {
            beast.onSplash(potion);
        }
    }
}
