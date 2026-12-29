package dev.spellbeasts.vanillaboss;

import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Rings of particles on the ground where something is about to hit. Drawn by the server alone, so they need no entity. */
final class GroundMarks {
    /** A ring is drawn again this often. Its particles last a little longer. */
    private static final int REDRAW = 3;
    private static final int POINTS_PER_BLOCK = 3;
    /** The height of a second ring over the first. */
    private static final double EYE_CATCHER = 1.1;
    /** How far below a player the ground may be. Whoever is higher up is flying, and safe from what the ground does. */
    private static final int DEEPEST = 8;

    private final float radius;
    private final ParticleOptions particle;
    private final List<Mark> marks = new ArrayList<>();

    /** @param radius of every ring; whoever stands inside with the middle of the body is hit */
    GroundMarks(float radius, ParticleOptions particle) {
        this.radius = radius;
        this.particle = particle;
    }

    /** @param ticks until it hits */
    void add(Vec3 at, int ticks) {
        marks.add(new Mark(at, ticks));
    }

    boolean isEmpty() {
        return marks.isEmpty();
    }

    /** Draws all of them, and hands over the places of those that hit now. */
    void tick(ServerLevel level, Consumer<Vec3> hit) {
        for (Mark mark : List.copyOf(marks)) {
            if (mark.left-- % REDRAW == 0) {
                ring(level, particle, mark.at, radius);
                // Whoever stands in the middle and looks straight ahead doesn't see the ground around their feet.
                ring(level, particle, mark.at.add(0, EYE_CATCHER, 0), radius);
            }
            if (mark.left <= 0) {
                marks.remove(mark);
                hit.accept(mark.at);
            }
        }
    }

    static void ring(ServerLevel level, ParticleOptions particle, Vec3 middle, double radius) {
        int points = (int) Math.ceil(Math.TAU * radius * POINTS_PER_BLOCK / 2);
        for (int i = 0; i < points; i++) {
            Vec3 at = onCircle(middle, radius, i / (double) points);
            WarningParticles.send(level, particle, at.x, at.y + 0.15, at.z, 1, 0, 0, 0, 0);
        }
    }

    /** @param share of the way round, 0 to 1 */
    static Vec3 onCircle(Vec3 middle, double radius, double share) {
        return middle.add(Math.cos(share * Math.TAU) * radius, 0, Math.sin(share * Math.TAU) * radius);
    }

    /** The top of the ground at or below this point, or null if there is none near. */
    static @Nullable Vec3 ground(ServerLevel level, Vec3 from) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(from.x, from.y + 0.01, from.z).mutable();
        for (int i = 0; i <= DEEPEST; i++, pos.move(0, -1, 0)) {
            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (!shape.isEmpty()) {
                return new Vec3(from.x, pos.getY() + shape.max(Direction.Axis.Y), from.z);
            }
        }
        return null;
    }

    /** One ring that waits. */
    private static final class Mark {
        private final Vec3 at;
        private int left;

        private Mark(Vec3 at, int left) {
            this.at = at;
            this.left = left;
        }
    }
}
