package dev.spellbeasts.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.spellbeasts.client.beast.hushmoth.Silence;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
    /** Works on the result, after the settings and after what other mods did to it. If one of them replaced the method, sound goes on without the hush. */
    @ModifyReturnValue(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F", at = @At("RETURN"), require = 0)
    private float spellbeasts$hush(float volume, @Local(argsOnly = true) SoundSource source) {
        return Silence.hush(source, volume);
    }
}
