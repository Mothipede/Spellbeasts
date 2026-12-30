package dev.spellbeasts.map;

import dev.spellbeasts.Spellbeasts;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;

/** The trail of a map: letters of the enchanting table that rise from the ground. They are only particles, so nothing is left behind. */
public final class TrailRunes {
    /** Its velocity isn't a movement: along the ground it is the direction in which the trail leads, and upwards the danger from 0 to 1. */
    public static final ParticleType<ColorParticleOption> RUNE = Pawprints.coloredParticle();

    /** Above the ground, so that grass doesn't hide them. */
    static final double HEIGHT = 0.55;

    static void register() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, Spellbeasts.id("trail_rune"), RUNE);
    }

    /**
     * Shows one rune to everyone near it.
     *
     * @param ahead  where the trail leads, along the ground and with a length of 1
     * @param danger how close the lair is, from 0 for far away to 1 for right here
     * @param number of the rune, counted along the trail
     * @param second counts up by one whenever the trail is shown again
     * @param color  as {@code 0xRRGGBB}
     */
    static void show(ServerLevel level, Vec3 at, Vec3 ahead, double danger, int number, long second, int color) {
        ColorParticleOption rune = ColorParticleOption.create(RUNE, ARGB.opaque(color));
        DustParticleOptions sparks = new DustParticleOptions(color, 0.7F);
        // A burst of sparks runs from rune to rune and shows which way they lead.
        boolean isBurst = Math.floorMod(number - second, 5) == 0;
        // Close to the lair the ground smokes, more and more.
        boolean isSmoking = level.getRandom().nextDouble() < danger * 0.6;
        // Not in one line, because seen from behind they would hide each other.
        double side = (level.getRandom().nextDouble() - 0.5) * 0.8;
        Vec3 place = at.add(-ahead.z * side, HEIGHT, ahead.x * side);
        for (ServerPlayer player : level.players()) {
            if (at.closerThan(player.position(), Pawprints.SEEN_WITHIN)) {
                // A count of 0 sends one particle with exactly this velocity. "true" shows it whatever the player's
                // Particles setting is, because without the trail the map is of no use.
                level.sendParticles(player, rune, true, false, place.x, place.y, place.z, 0, ahead.x, danger, ahead.z, 1);
                if (isBurst) {
                    level.sendParticles(player, sparks, true, false, place.x, place.y, place.z, 6, 0.08, 0.2, 0.08, 0);
                }
                if (isSmoking) {
                    level.sendParticles(player, ParticleTypes.LARGE_SMOKE, true, false, at.x, at.y + 0.1, at.z, 1, 0.2, 0.05, 0.2, 0.01);
                }
            }
        }
    }

    private TrailRunes() {
    }
}
