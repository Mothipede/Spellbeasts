package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.spellbeasts.vanillaboss.VanillaBosses;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

/** Applied after the mixins with the usual priority, and so around them: whatever a mod does with the damage then sees all of it. */
@Mixin(value = LivingEntity.class, priority = 1100)
abstract class VanillaBossDamageMixin {
    /** The bites, skulls and breath of the vanilla bosses hurt more. One place for all of them. */
    @WrapMethod(method = "hurtServer")
    private boolean spellbeasts$strengthen(ServerLevel level, DamageSource source, float damage, Operation<Boolean> original) {
        return original.call(level, source, VanillaBosses.strengthen(source, damage));
    }
}
