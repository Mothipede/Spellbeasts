package dev.spellbeasts.boss.grandmothershell;

import dev.spellbeasts.boss.Elders;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;

/** Grandmother Shell's own power as a bound Elder: while its owner sneaks, the next hit does nothing. */
final class ShrugOff {
    static final int EVERY = 20 * 20;

    static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) ->
                !(victim instanceof ServerPlayer player) || !shrugsOff(player, source, amount));
    }

    private static boolean shrugsOff(ServerPlayer player, DamageSource source, float amount) {
        // Something has to hit: hunger, poison and the like go on, and don't use it up.
        if (amount <= 0 || source.getDirectEntity() == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                // Right after another hit the game ignores this one anyway.
                || player.damageCooldownTime > 10 || !player.isShiftKeyDown() || !Elders.has(player, GrandmotherShellModule.TYPE)
                || !Elders.tryUse(player, GrandmotherShellModule.TYPE, EVERY)) {
            return false;
        }
        player.level().playSound(null, player.blockPosition(), GrandmotherShellModule.CLANG, SoundSource.PLAYERS, 1, 1);
        player.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY(0.6), player.getZ(), 15, 0.3, 0.4, 0.3, 0.4);
        return true;
    }

    private ShrugOff() {
    }
}
