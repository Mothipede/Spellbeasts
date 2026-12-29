package dev.spellbeasts.beast;

import com.mojang.serialization.MapCodec;
import dev.spellbeasts.Spellbeasts;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Glowing pawprints in a beast's colour that lead one player to it. They are only particles, so nothing is left behind.
 * They end when the beast has found the player.
 */
public final class Tracks {
    /** Its velocity isn't a movement but the direction the print points in. */
    public static final ParticleType<ColorParticleOption> PAWPRINT = new ParticleType<>(false) {
        @Override
        public MapCodec<ColorParticleOption> codec() {
            return ColorParticleOption.codec(this);
        }

        @Override
        public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec() {
            return ColorParticleOption.streamCodec(this);
        }
    };

    private static final double STEP = 1.6;
    /** The first print is this far from the player: close enough to notice. */
    private static final double BEGINS_AT = 8;
    private static final double SEEN_WITHIN = 24;
    private static final List<Tracks> ALL = new ArrayList<>();

    private final BeastEntity beast;
    private final ServerPlayer hunter;
    /** Where the beast has walked, from near the player to the beast. */
    private final List<Vec3> prints = new ArrayList<>();

    private Tracks(BeastEntity beast, ServerPlayer hunter) {
        this.beast = beast;
        this.hunter = hunter;
        Vec3 way = beast.position().subtract(hunter.position()).multiply(1, 0, 1);
        for (double distance = BEGINS_AT; distance < way.length(); distance += STEP) {
            Vec3 at = hunter.position().add(way.normalize().scale(distance));
            prints.add(new Vec3(at.x, height(at), at.z));
        }
    }

    public static void register() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, Spellbeasts.id("pawprint"), PAWPRINT);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 == 0) {
                ALL.removeIf(tracks -> !tracks.tick());
            }
        });
        // Players and beasts of a closed world must not be kept in memory.
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ALL.clear());
    }

    /** Lays tracks from the player to a beast on the surface. */
    static void lay(BeastEntity beast, ServerPlayer hunter) {
        ALL.add(new Tracks(beast, hunter));
    }

    /** Shows the prints near the hunter. Returns false when the hunt is over. */
    private boolean tick() {
        if (!beast.isAlive() || beast.getTarget() != null || hunter.isRemoved() || hunter.level() != beast.level()) {
            return false;
        }
        // The beast strolls about, and its tracks follow it.
        if (prints.isEmpty() || beast.position().distanceTo(prints.getLast()) > STEP) {
            prints.add(beast.position());
        }
        ServerLevel level = hunter.level();
        ColorParticleOption print = ColorParticleOption.create(PAWPRINT, ARGB.opaque(beast.beastType().color()));
        for (int i = 1; i < prints.size(); i++) {
            Vec3 at = prints.get(i);
            if (!at.closerThan(hunter.position(), SEEN_WITHIN)) {
                continue;
            }
            Vec3 ahead = at.subtract(prints.get(i - 1)).multiply(1, 0, 1).normalize();
            // Left and right foot by turns.
            double side = i % 2 == 0 ? 0.2 : -0.2;
            // A count of 0 sends one particle with exactly this velocity.
            level.sendParticles(hunter, print, false, false, at.x - ahead.z * side, at.y + 0.02, at.z + ahead.x * side,
                    0, ahead.x, 0, ahead.z, 1);
        }
        return true;
    }

    private double height(Vec3 at) {
        return beast.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z));
    }
}
