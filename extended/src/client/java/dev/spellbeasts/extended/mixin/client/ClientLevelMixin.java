package dev.spellbeasts.extended.mixin.client;

import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.client.CursedSky;
import dev.spellbeasts.client.bookwild.SnowDust;
import dev.spellbeasts.client.bookwild.ToxicFog;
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
 * Lets a cursed night change the sky and the light of the Rune Wilds, in the same way as the game's own lightning does. The caves there
 * get their toxic fog that way too. And at the colosseum the light comes from the west.
 */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @Inject(method = "addEnvironmentAttributeLayers", at = @At("RETURN"))
    private void spellbeasts$colorCursedSky(EnvironmentAttributeSystem.Builder builder,
                                            CallbackInfoReturnable<EnvironmentAttributeSystem.Builder> info) {
        ClientLevel level = (ClientLevel) (Object) this;
        if (level.dimension() == BookwildModule.DIMENSION) {
            builder.addTimeBasedLayer(EnvironmentAttributes.SKY_COLOR, (color, tick) -> CursedSky.sky(color));
            builder.addTimeBasedLayer(EnvironmentAttributes.FOG_COLOR, (color, tick) -> CursedSky.fog(color));
            builder.addTimeBasedLayer(EnvironmentAttributes.SUNRISE_SUNSET_COLOR, (color, tick) -> CursedSky.glow(color));
            builder.addTimeBasedLayer(EnvironmentAttributes.CLOUD_COLOR, (color, tick) -> CursedSky.clouds(color));
            builder.addTimeBasedLayer(EnvironmentAttributes.SKY_LIGHT_COLOR, (color, tick) -> CursedSky.light(color));
            builder.addTimeBasedLayer(EnvironmentAttributes.AMBIENT_LIGHT_COLOR, (color, tick) -> CursedSky.shade(color));
            builder.addTimeBasedLayer(EnvironmentAttributes.SKY_LIGHT_FACTOR, (factor, tick) -> CursedSky.brightness(factor));
            builder.addTimeBasedLayer(EnvironmentAttributes.STAR_BRIGHTNESS, (brightness, tick) -> CursedSky.stars(brightness));
            builder.addTimeBasedLayer(EnvironmentAttributes.SUN_ANGLE, (angle, tick) -> CursedSky.turned(angle));
            builder.addTimeBasedLayer(EnvironmentAttributes.MOON_ANGLE, (angle, tick) -> CursedSky.turned(angle));
            // After them, because in the toxic air nobody sees the sky.
            builder.addTimeBasedLayer(EnvironmentAttributes.FOG_COLOR, (color, tick) -> ToxicFog.color(color));
            builder.addTimeBasedLayer(EnvironmentAttributes.FOG_START_DISTANCE, (distance, tick) -> ToxicFog.start(distance));
            builder.addTimeBasedLayer(EnvironmentAttributes.FOG_END_DISTANCE, (distance, tick) -> ToxicFog.end(distance));
            builder.addTimeBasedLayer(EnvironmentAttributes.SKY_FOG_END_DISTANCE, (distance, tick) -> ToxicFog.end(distance));
        }
        // A Snow Puff bursts anywhere.
        builder.addTimeBasedLayer(EnvironmentAttributes.FOG_COLOR, (color, tick) -> SnowDust.color(color));
        builder.addTimeBasedLayer(EnvironmentAttributes.SUNRISE_SUNSET_COLOR, (color, tick) -> SnowDust.glow(color));
        builder.addTimeBasedLayer(EnvironmentAttributes.FOG_START_DISTANCE, (distance, tick) -> SnowDust.start(distance));
        builder.addTimeBasedLayer(EnvironmentAttributes.FOG_END_DISTANCE, (distance, tick) -> SnowDust.end(distance));
        builder.addTimeBasedLayer(EnvironmentAttributes.SKY_FOG_END_DISTANCE, (distance, tick) -> SnowDust.end(distance));
    }

    @Inject(method = "cardinalLighting", at = @At("HEAD"), cancellable = true)
    private void spellbeasts$lightFromTheWest(CallbackInfoReturnable<CardinalLighting> info) {
        if (((ClientLevel) (Object) this).dimension() == ColosseumModule.DIMENSION) {
            info.setReturnValue(Sunset.LIGHT);
        }
    }
}
