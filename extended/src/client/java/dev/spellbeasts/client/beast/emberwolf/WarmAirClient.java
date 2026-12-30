package dev.spellbeasts.client.beast.emberwolf;

import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfPower;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;

/** Lifts the player's elytra over heat. */
public final class WarmAirClient {
    /** Whether warm air lifted the player in the last tick, so that the sound plays once for each rise. */
    private static boolean lifting;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(WarmAirClient::liftElytra);
    }

    /** Runs here because the client decides how its own player moves. */
    private static void liftElytra(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null || client.isPaused()) {
            return;
        }
        boolean lifted = EmberwolfPower.lift(player);
        if (lifted) {
            if (!lifting) {
                player.playSound(EmberwolfModule.LIFT_SOUND, 1, 1);
            }
            player.level().addParticle(ParticleTypes.SMALL_FLAME, player.getRandomX(1), player.getY() - 0.3, player.getRandomZ(1), 0, 0.1, 0);
        }
        lifting = lifted;
    }

    private WarmAirClient() {
    }
}
