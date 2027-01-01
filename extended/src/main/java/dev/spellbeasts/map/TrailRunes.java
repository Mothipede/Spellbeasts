package dev.spellbeasts.map;

import dev.spellbeasts.Spellbeasts;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;

/**
 * The trail to a ruin in the Rune Wilds: red letters of the enchanting table on the ground, with redstone dust coming off them.
 * Beasts have {@link Pawprints} instead. They are only particles, so nothing is left behind.
 */
public final class TrailRunes {
    /** Its velocity isn't a movement: along the ground it is the direction in which the trail leads, and upwards its slope. */
    public static final ParticleType<ColorParticleOption> RUNE = Pawprints.coloredParticle();
    private static final ColorParticleOption RED_RUNE = ColorParticleOption.create(RUNE, ARGB.opaque(0xE01414));
    private static final DustParticleOptions REDSTONE = DustParticleOptions.REDSTONE;

    public static void register() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, Spellbeasts.id("trail_rune"), RUNE);
    }

    /**
     * Shows one rune to everyone near it.
     *
     * @param second counts up by one whenever the trail is shown again
     */
    static void show(ServerLevel level, TrailCourse.Place place, long second) {
        // More dust runs from rune to rune and shows which way they lead.
        int dust = Pawprints.fewer(level.getRandom(), Math.floorMod(place.number() - second, 5) == 0 ? 6 : 2);
        Vec3 away = place.awayFromTheGround();
        Vec3 rune = place.at().add(away.scale(0.03));
        Vec3 above = place.at().add(away.scale(0.25));
        for (ServerPlayer player : level.players()) {
            if (place.at().closerThan(player.position(), Pawprints.SEEN_WITHIN)) {
                // A count of 0 sends one particle with exactly this velocity. "true" shows it whatever the player's
                // Particles setting is, because without the trail the way can't be found.
                level.sendParticles(player, RED_RUNE, true, false, rune.x, rune.y, rune.z, 0, place.ahead().x, place.slope(), place.ahead().z, 1);
                // A count of 0 would still send one.
                if (dust > 0) {
                    level.sendParticles(player, REDSTONE, true, false, above.x, above.y, above.z, dust, 0.15, 0.1, 0.15, 0);
                }
            }
        }
    }

    private TrailRunes() {
    }
}
