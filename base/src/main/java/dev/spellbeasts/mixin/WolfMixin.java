package dev.spellbeasts.mixin;

import dev.spellbeasts.lair.ScentGoal;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariant;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tame wolves warn their owner of lairs. */
@Mixin(Wolf.class)
abstract class WolfMixin extends TamableAnimal {
    private WolfMixin(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
    }

    @Shadow
    private WolfSoundVariant.WolfSoundSet getSoundSet() {
        throw new AssertionError();
    }

    /** Before it follows its owner, which is 6, and after everything about fighting. */
    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void spellbeasts$smellLairs(CallbackInfo info) {
        goalSelector.addGoal(5, new ScentGoal(this, () -> getSoundSet().growlSound()));
    }
}
