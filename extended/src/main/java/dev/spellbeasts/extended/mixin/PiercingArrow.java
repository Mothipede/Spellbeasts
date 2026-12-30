package dev.spellbeasts.extended.mixin;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets a power decide through how many creatures an arrow flies. The game itself only asks the enchantment of the bow. */
@Mixin(AbstractArrow.class)
public interface PiercingArrow {
    @Invoker("setPierceLevel")
    void spellbeasts$setPierceLevel(byte creatures);
}
