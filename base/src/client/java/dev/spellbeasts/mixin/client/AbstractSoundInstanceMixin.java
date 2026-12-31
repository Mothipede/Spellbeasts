package dev.spellbeasts.mixin.client;

import dev.spellbeasts.Spellbeasts;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A volume above 1 is heard from farther away, but it also makes the parts of a sound that are meant to be quiet as loud as the
 * others. For our own sounds it is only the distance, so that they are mixed the way {@code sounds.json} says.
 */
@Mixin(AbstractSoundInstance.class)
public abstract class AbstractSoundInstanceMixin {
    @Shadow
    @Final
    protected Identifier identifier;
    @Shadow
    protected @Nullable Sound sound;
    @Shadow
    protected float volume;

    @Inject(method = "resolveAndSelectSound", at = @At("RETURN"))
    private void spellbeasts$onlyFarther(SoundManager sounds, CallbackInfoReturnable<Boolean> info) {
        if (sound != null && volume > 1 && identifier.getNamespace().equals(Spellbeasts.MOD_ID)) {
            sound = new Sound(sound.getLocation(), sound.getVolume(), sound.getPitch(), sound.getWeight(), sound.getType(), sound.shouldStream(),
                    sound.shouldPreload(), Math.round(sound.getAttenuationDistance() * volume));
            volume = 1;
        }
    }
}
