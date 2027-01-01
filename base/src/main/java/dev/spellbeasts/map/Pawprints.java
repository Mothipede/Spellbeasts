package dev.spellbeasts.map;

import com.mojang.serialization.MapCodec;
import dev.spellbeasts.Spellbeasts;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;

/** Prints on the ground that lead somewhere. They are only particles, so nothing is left behind. */
public final class Pawprints {
    /** Its velocity isn't a movement but the direction the print points in. */
    public static final ParticleType<ColorParticleOption> PAWPRINT = coloredParticle();

    /** A small one of the {@link TrailRunes}, which rises from a print. */
    public static final ParticleType<ColorParticleOption> RUNE = coloredParticle();

    public static final double SEEN_WITHIN = 24;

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

    /**
     * Shows one print to everyone near it.
     *
     * @param ahead  which way it points, along the ground and with a length of 1
     * @param number of the print, counted along the trail
     * @param second counts up by one whenever the trail is shown again
     * @param color  as {@code 0xRRGGBB}
     */
    public static void show(ServerLevel level, Vec3 at, Vec3 ahead, int number, long second, int color) {
        ColorParticleOption print = ColorParticleOption.create(PAWPRINT, ARGB.opaque(color));
        ColorParticleOption rune = ColorParticleOption.create(RUNE, ARGB.opaque(color));
        // A few runes run from print to print, as if something had just stepped there. They catch the eye where the flat
        // prints are only thin lines, and show which way they lead.
        boolean stepped = Math.floorMod(number - second, 4) == 0;
        // Left and right foot by turns.
        double side = number % 2 == 0 ? 0.2 : -0.2;
        for (ServerPlayer player : level.players()) {
            if (at.closerThan(player.position(), SEEN_WITHIN)) {
                // A count of 0 sends one particle with exactly this velocity. "true" shows it whatever the player's
                // Particles setting is, because without the tracks there is no hunt.
                level.sendParticles(player, print, true, false, at.x - ahead.z * side, at.y + 0.02, at.z + ahead.x * side,
                        0, ahead.x, 0, ahead.z, 1);
                if (stepped) {
                    level.sendParticles(player, rune, true, false, at.x, at.y + 0.2, at.z, 3, 0.15, 0.08, 0.15, 0);
                }
            }
        }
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
