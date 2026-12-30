package dev.spellbeasts.boss.longthunder;

import dev.spellbeasts.boss.Elders;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** The Elder power of Long Thunder: sneak and jump in the rain to leap into the sky. */
public final class SkyLeap {
    /** Carries a player about 13 blocks up. */
    static final double SPEED = 1.6;
    static final int PAUSE = 5 * 20;

    /** Called when a player has jumped, on the server. */
    public static void onJump(ServerPlayer player) {
        ServerLevel level = player.level();
        if (!player.isShiftKeyDown() || !level.isRainingAt(player.blockPosition()) || !Elders.has(player, LongThunderModule.TYPE)
                || !Elders.tryUse(player, LongThunderModule.TYPE, PAUSE)) {
            return;
        }
        Vec3 now = player.getKnownMovement();
        player.setDeltaMovement(now.x, SPEED, now.z);
        player.syncVelocity = true;
        // As after a wind charge, only a fall below this point would hurt. There is nothing below it, so this landing never does.
        player.setIgnoreFallDamageFromCurrentImpulse(true, new Vec3(player.getX(), level.getMinY() - 64, player.getZ()));
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 15, 0.4, 0.1, 0.4, 0.08);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY(), player.getZ(), 15, 0.4, 0.2, 0.4, 0.2);
        level.playSound(null, player.blockPosition(), LongThunderModule.LEAP, SoundSource.PLAYERS, 1, 1);
    }

    private SkyLeap() {
    }
}
