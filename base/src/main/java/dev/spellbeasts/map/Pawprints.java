package dev.spellbeasts.map;

import com.mojang.serialization.MapCodec;
import dev.spellbeasts.Spellbeasts;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Prints on the ground that lead somewhere. They are only particles, so nothing is left behind. */
public final class Pawprints {
    /** Its velocity isn't a movement: along the ground it is the direction the print points in, and upwards its slope. */
    public static final ParticleType<ColorParticleOption> PAWPRINT = coloredParticle();

    /** A small letter of the enchanting table that rises from a print. Upwards its velocity is the danger from 0 to 1. */
    public static final ParticleType<ColorParticleOption> RUNE = coloredParticle();

    public static final double SEEN_WITHIN = 24;

    /** Of everything that comes off a trail, so much is shown. All of it was too much. */
    private static final double SHARE = 0.7;

    static ParticleType<ColorParticleOption> coloredParticle() {
        return new ParticleType<>(false) {
            @Override
            public MapCodec<ColorParticleOption> codec() {
                return ColorParticleOption.codec(this);
            }

            @Override
            public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec() {
                return ColorParticleOption.streamCodec(this);
            }
        };
    }

    static void register() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, Spellbeasts.id("pawprint"), PAWPRINT);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, Spellbeasts.id("pawprint_rune"), RUNE);
    }

    /** Shows one print that lies flat on the ground, far from any danger. */
    public static void show(ServerLevel level, Vec3 at, Vec3 ahead, int number, long second, int color) {
        show(level, new TrailCourse.Place(at, ahead, 0, number), 0, second, color);
    }

    /**
     * Shows one print to everyone near it.
     *
     * @param danger how close the lair is, from 0 for far away to 1 for right here
     * @param second counts up by one whenever the trail is shown again
     * @param color  as {@code 0xRRGGBB}
     */
    static void show(ServerLevel level, TrailCourse.Place place, double danger, long second, int color) {
        ColorParticleOption print = ColorParticleOption.create(PAWPRINT, ARGB.opaque(color));
        ColorParticleOption rune = ColorParticleOption.create(RUNE, ARGB.opaque(color));
        // Up to three runes run from print to print, as if something had just stepped there. They catch the eye where the flat
        // prints are only thin lines, and show which way they lead.
        int runes = Math.floorMod(place.number() - second, 4) == 0 ? fewer(level.getRandom(), 3) : 0;
        // Close to the lair the ground smokes, more and more.
        boolean isSmoking = level.getRandom().nextDouble() < danger * 0.6;
        // Left and right foot by turns.
        double side = place.number() % 2 == 0 ? 0.15 : -0.15;
        Vec3 ahead = place.ahead();
        Vec3 away = place.awayFromTheGround();
        Vec3 foot = place.at().add(-ahead.z * side, 0, ahead.x * side).add(away.scale(0.02));
        Vec3 above = place.at().add(away.scale(0.2));
        for (ServerPlayer player : level.players()) {
            if (place.at().closerThan(player.position(), SEEN_WITHIN)) {
                // A count of 0 sends one particle with exactly this velocity. "true" shows it whatever the player's
                // Particles setting is, because without the tracks there is no hunt.
                level.sendParticles(player, print, true, false, foot.x, foot.y, foot.z, 0, ahead.x, place.slope(), ahead.z, 1);
                for (int i = 0; i < runes; i++) {
                    Vec3 from = above.offsetRandom(level.getRandom(), 0.4F);
                    level.sendParticles(player, rune, true, false, from.x, from.y, from.z, 0, 0, danger, 0, 1);
                }
                if (isSmoking) {
                    level.sendParticles(player, ParticleTypes.LARGE_SMOKE, true, false, above.x, above.y, above.z, 1, 0.2, 0.05, 0.2, 0.01);
                }
            }
        }
    }

    /** On average {@link #SHARE} of this many. */
    static int fewer(RandomSource random, int most) {
        int left = 0;
        for (int i = 0; i < most; i++) {
            if (random.nextDouble() < SHARE) {
                left++;
            }
        }
        return left;
    }

    /** On top of what lies at these feet or right under them: snow, a carpet, a slab. */
    public static Vec3 onTop(ServerLevel level, double x, double feet, double z) {
        BlockPos pos = BlockPos.containing(x, feet, z);
        for (BlockPos at : List.of(pos, pos.below())) {
            // Of all its shapes, this one has the height that snow is drawn with. What walks on snow sinks in a little.
            double top = level.getBlockState(at).getBlockSupportShape(level, at).max(Direction.Axis.Y, z - at.getZ(), x - at.getX());
            if (top > 0) {
                return new Vec3(x, at.getY() + top, z);
            }
        }
        return new Vec3(x, feet, z);
    }

    private Pawprints() {
    }
}
