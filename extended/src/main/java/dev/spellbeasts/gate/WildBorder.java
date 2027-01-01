package dev.spellbeasts.gate;

import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.config.ExtendedConfig;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.border.WorldBorder;

/**
 * The Bookwild ends where the Overworld does: its world border is the Overworld's, made smaller by {@link ExtendedConfig#bookwildRatio}.
 * So no portal leads past the end of either.
 */
final class WildBorder {
    /** It never gets narrower than this, or a server with a small Overworld would have hardly any Bookwild. Portals still lead inside. */
    static final double SMALLEST = 4000;
    /** How often it is compared with the Overworld's, in ticks. */
    private static final int LOOK_AGAIN = 20;

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % LOOK_AGAIN == 1) {
                follow(server);
            }
        });
    }

    static void follow(MinecraftServer server) {
        ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
        if (wild == null) {
            return;
        }
        WorldBorder home = server.overworld().getWorldBorder(), border = wild.getWorldBorder();
        double ratio = ExtendedConfig.get().bookwildRatio;
        double x = home.getCenterX() / ratio, z = home.getCenterZ() / ratio, size = Math.max(SMALLEST, home.getSize() / ratio);
        // Every change is sent to all players there.
        if (border.getCenterX() != x || border.getCenterZ() != z) {
            border.setCenter(x, z);
        }
        if (border.getSize() != size) {
            border.setSize(size);
        }
    }

    private WildBorder() {
    }
}
