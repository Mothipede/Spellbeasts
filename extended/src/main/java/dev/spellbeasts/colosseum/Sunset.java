package dev.spellbeasts.colosseum;

import dev.spellbeasts.Spellbeasts;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.level.CardinalLighting;

/**
 * It is always sunset at the colosseum, although no sun is in its sky. Without shaders the light is orange, and strongest on what
 * faces west. Shader packs draw their own sun and shadows: some look at the sun's angle, which is in the dimension type, and
 * others at the time, so the clock stands still at the moment that belongs to that angle. The dimension must not say that its time is
 * fixed, because shader mods may then take the time to be 0, which is sunrise.
 */
public final class Sunset {
    public static final ResourceKey<WorldClock> CLOCK = ResourceKey.create(Registries.WORLD_CLOCK, Spellbeasts.id("colosseum"));
    /** A little before the sun would touch the horizon, so that it still shines over the broken walls. */
    static final long TIME = 11800;
    /** How bright each side of a block is: below, above, north, south, west and east. In the Overworld west is as dark as east. */
    public static final CardinalLighting LIGHT = new CardinalLighting(0.45F, 0.92F, 0.7F, 0.76F, 1, 0.52F);

    static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(Sunset::stopTheClock);
    }

    private static void stopTheClock(MinecraftServer server) {
        Holder<WorldClock> clock = server.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK).getOrThrow(CLOCK);
        server.clockManager().setTotalTicks(clock, TIME);
        server.clockManager().setPaused(clock, true);
    }

    private Sunset() {
    }
}
