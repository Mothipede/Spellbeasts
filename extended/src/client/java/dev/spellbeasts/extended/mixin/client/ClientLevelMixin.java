package dev.spellbeasts.extended.mixin.client;

import dev.spellbeasts.client.CursedSky;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets a cursed night change the colours of the sky, in the same way as the game's own lightning does. */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @Inject(method = "addEnvironmentAttributeLayers", at = @At("RETURN"))
    private void spellbeasts$colorCursedSky(EnvironmentAttributeSystem.Builder builder,
                                            CallbackInfoReturnable<EnvironmentAttributeSystem.Builder> info) {
        // Not in the Nether or the End, where a cursed player may flee to.
        if (((ClientLevel) (Object) this).dimensionType().hasFixedTime()) {
            return;
        }
        builder.addTimeBasedLayer(EnvironmentAttributes.SKY_COLOR, (color, tick) -> CursedSky.sky(color));
        builder.addTimeBasedLayer(EnvironmentAttributes.FOG_COLOR, (color, tick) -> CursedSky.fog(color));
        builder.addTimeBasedLayer(EnvironmentAttributes.SUNRISE_SUNSET_COLOR, (color, tick) -> CursedSky.glow(color));
    }
}
