package dev.spellbeasts.extended.mixin.client;

import dev.spellbeasts.client.CursedSky;
import dev.spellbeasts.colosseum.ColosseumModule;
import dev.spellbeasts.colosseum.Sunset;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.CardinalLighting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets a cursed night change the colours of the sky, in the same way as the game's own lightning does. And at the colosseum the
 * light comes from the west.
 */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @Inject(method = "addEnvironmentAttributeLayers", at = @At("RETURN"))
    private void spellbeasts$colorCursedSky(EnvironmentAttributeSystem.Builder builder,
                                            CallbackInfoReturnable<EnvironmentAttributeSystem.Builder> info) {
        // Not in the Nether, the End or the colosseum, where a cursed player may flee to.
        ClientLevel level = (ClientLevel) (Object) this;
        if (level.dimensionType().hasFixedTime() || level.dimension() == ColosseumModule.DIMENSION) {
            return;
        }
        builder.addTimeBasedLayer(EnvironmentAttributes.SKY_COLOR, (color, tick) -> CursedSky.sky(color));
        builder.addTimeBasedLayer(EnvironmentAttributes.FOG_COLOR, (color, tick) -> CursedSky.fog(color));
        builder.addTimeBasedLayer(EnvironmentAttributes.SUNRISE_SUNSET_COLOR, (color, tick) -> CursedSky.glow(color));
    }

    @Inject(method = "cardinalLighting", at = @At("HEAD"), cancellable = true)
    private void spellbeasts$lightFromTheWest(CallbackInfoReturnable<CardinalLighting> info) {
        if (((ClientLevel) (Object) this).dimension() == ColosseumModule.DIMENSION) {
            info.setReturnValue(Sunset.LIGHT);
        }
    }
}
