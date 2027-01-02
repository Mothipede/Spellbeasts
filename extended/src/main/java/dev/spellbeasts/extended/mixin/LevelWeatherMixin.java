package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.bookwild.BookwildModule;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
abstract class LevelWeatherMixin {
    /** There is no weather in the Bookwild. Without this, rain in the Overworld would still turn its sky gray. */
    @ModifyReturnValue(method = "canHaveWeather", at = @At("RETURN"))
    private boolean spellbeasts$canHaveWeather(boolean canHaveWeather) {
        return canHaveWeather && ((Level) (Object) this).dimension() != BookwildModule.DIMENSION;
    }
}
