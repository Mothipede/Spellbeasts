package dev.spellbeasts.boss.fatherfathom;

import dev.spellbeasts.boss.Elders;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Father Fathom's own power as a bound Elder: under water its owner has what a conduit gives, without the conduit. */
final class DeepBreath {
    private static final int EVERY = 20;
    /** A little longer than the pause, so that it never flickers. */
    private static final int LASTS = 3 * EVERY;

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % EVERY == 0) {
                server.getPlayerList().getPlayers().forEach(DeepBreath::refresh);
            }
        });
    }

    private static void refresh(ServerPlayer player) {
        if (player.isAlive() && player.isUnderWater() && Elders.has(player, FatherFathomModule.TYPE)) {
            player.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, LASTS, 0, true, false, true));
        }
    }

    private DeepBreath() {
    }
}
