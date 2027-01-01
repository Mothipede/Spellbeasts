package dev.spellbeasts.map;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Where the marks of a trail are, be it the {@link Pawprints} of a lair map or something else on the ground:
 * <ul>
 * <li>over the ground and on top of water, up the face of a cliff, and down one like steps in the air,
 * <li>in a cave in the air, straight towards the lair until there is rock in the way, and a few of them on that rock,
 * <li>in a ring on the ground above a lair that lies deep below, as if something walked round and round there.
 * </ul>
 * In the Nether, where everything has rock above it, there is only the first of these.
 */
final class TrailCourse {
    /** From one mark to the next. */
    private static final double STEP = 1;
    /** The first mark on the ground is this far from the player. */
    private static final double BEGINS_AT = 3;
    private static final int SEEN_WITHIN = (int) Pawprints.SEEN_WITHIN;
    /** A rise or a drop of more than this has marks in between. */
    private static final double CLIFF = 2;
    /** With so many blocks of rock over the head one is in a cave, and not just in a house. */
    private static final int ROCK_OVER_A_CAVE = 4;
    /** With so many blocks of rock or water over it, a lair can't be seen from the surface. */
    private static final int COVER_OVER_A_DEEP_LAIR = 6;
    private static final int MARKS_IN_THE_AIR = 8;
    private static final double AIR_BEGINS_AT = 1.5;
    private static final double AIR_STEP = 0.9;
    /** Above the feet. Lower than the eyes, which would see all marks behind each other. */
    private static final double AIR_HEIGHT = 0.7;
    private static final int MARKS_AT_A_WALL = 3;
    private static final double WALL_STEP = 0.6;
    private static final int MARKS_IN_A_RING = 10;
    private static final double RING = 2;

    /** So far from the straight line it is laid anew from where the player is now. */
    private static final double ASTRAY = 8;
    private static final double UPRIGHT = Math.PI / 2;

    /**
     * One mark.
     *
     * @param at     on the ground or on the rock, or in the air
     * @param ahead  where the trail leads, along the ground and with a length of 1
     * @param slope  how steeply it leads up, as an angle: 0 on the ground, half of pi straight up a cliff
     * @param number counted along the trail
     */
    record Place(Vec3 at, Vec3 ahead, double slope, int number) {
        /** Out of the ground or the rock that the mark is on, with a length of 1. */
        Vec3 awayFromTheGround() {
            return ahead.scale(-Math.sin(slope)).add(0, Math.cos(slope), 0);
        }
    }

    private final ServerLevel level;
    private final ServerPlayer player;
    private final BlockPos lair;
    private final boolean isOnWater;
    private final List<Place> places = new ArrayList<>();

    private TrailCourse(ServerLevel level, ServerPlayer player, BlockPos lair) {
        this.level = level;
        this.player = player;
        this.lair = lair;
        isOnWater = !player.isUnderWater();
    }

    /** Where the straight line to this end begins: where it did before, unless the player has left it or there was none. */
    static Vec3 beginning(@Nullable Vec3 before, Vec3 end, Vec3 player) {
        return before == null || distanceFromLine(before, end, player) > ASTRAY ? player : before;
    }

    /** From the straight line between the two, seen from above. Far away if the player has passed the end or gone back behind the start. */
    private static double distanceFromLine(Vec3 from, Vec3 to, Vec3 player) {
        Vec3 line = to.subtract(from).multiply(1, 0, 1);
        Vec3 way = player.subtract(from).multiply(1, 0, 1);
        double along = Math.clamp(way.dot(line.normalize()), 0, line.length());
        return way.subtract(line.normalize().scale(along)).length();
    }

    /**
     * The marks near the player.
     *
     * @param from the {@link #beginning} of the line, so that the marks on the ground keep their places while the player walks
     */
    static List<Place> of(ServerLevel level, ServerPlayer player, BlockPos lair, Vec3 from) {
        TrailCourse course = new TrailCourse(level, player, lair);
        boolean hasSurface = !level.dimensionType().hasCeiling();
        if (hasSurface && course.cover(player.blockPosition().above(), false, ROCK_OVER_A_CAVE)) {
            course.throughTheAir();
            return course.places;
        }
        course.overTheGround(from, hasSurface);
        if (hasSurface && course.isLoaded(lair.getX(), lair.getZ()) && course.cover(lair, true, COVER_OVER_A_DEEP_LAIR)) {
            course.ringAboveTheLair();
        }
        return course.places;
    }

    private void overTheGround(Vec3 from, boolean hasSurface) {
        Vec3 line = Vec3.atBottomCenterOf(lair).subtract(from).multiply(1, 0, 1);
        Vec3 ahead = line.normalize();
        double along = player.position().subtract(from).dot(ahead);
        Vec3 before = player.position().with(Direction.Axis.Y, groundBelowPlayer());
        for (int i = (int) Math.ceil((along + BEGINS_AT) / STEP); i * STEP < Math.min(along + SEEN_WITHIN, line.length()); i++) {
            Vec3 at = from.add(ahead.scale(i * STEP)).with(Direction.Axis.Y, before.y);
            // Never waits for land that isn't there yet.
            if (!isLoaded(at.x, at.z)) {
                return;
            }
            Vec3 ground = nextGround(before, at, hasSurface);
            if (ground == null) {
                continue;
            }
            double rise = ground.y - before.y;
            int between = Math.abs(rise) > CLIFF ? (int) (Math.min(Math.abs(rise), SEEN_WITHIN) / STEP) : 0;
            for (int up = 1; up <= between; up++) {
                double y = before.y + Math.signum(rise) * up * STEP;
                // Those that lead down lie in the air like steps, because from the edge nobody sees the rock below.
                places.add(rise > 0 ? new Place(face(before, ahead, y), ahead, UPRIGHT, i + up) : new Place(ground.with(Direction.Axis.Y, y), ahead, 0, i + up));
            }
            places.add(new Place(ground, ahead, 0, i + between));
            before = ground;
        }
    }

    private void throughTheAir() {
        Vec3 start = player.position().add(0, AIR_HEIGHT, 0);
        Vec3 way = Vec3.atBottomCenterOf(lair).add(0, AIR_HEIGHT, 0).subtract(start);
        // Right above or below the lair they begin where the player looks, or they couldn't be seen.
        Vec3 front = way.horizontalDistance() < AIR_BEGINS_AT ? Vec3.directionFromRotation(0, player.getYRot()) : way.multiply(1, 0, 1).normalize();
        Vec3 first = start.add(front.scale(AIR_BEGINS_AT));
        // Not through a wall that is closer than the first mark.
        for (double far = 0.25; far < AIR_BEGINS_AT; far += 0.25) {
            BlockPos at = BlockPos.containing(start.add(front.scale(far)));
            if (isRock(at) && isRock(at.above())) {
                upTheWall(start, front, 0);
                return;
            }
        }
        Vec3 last = start;
        // How far they had to go up to get over steps in the floor.
        int lifted = 0;
        for (int i = 0; i < MARKS_IN_THE_AIR; i++) {
            Vec3 straight = first.add(way.normalize().scale(i * AIR_STEP));
            int lift = lifted;
            while (lift <= lifted + 1 && isRock(BlockPos.containing(straight.add(0, lift, 0)))) {
                lift++;
            }
            if (lift > lifted + 1) {
                upTheWall(last, front, i);
                return;
            }
            lifted = lift;
            last = straight.add(0, lifted, 0);
            places.add(new Place(last, front, Math.asin(way.normalize().y), i));
        }
    }

    /** Rock is in the way of the lair. The last marks are on it, one over the other. */
    private void upTheWall(Vec3 last, Vec3 ahead, int number) {
        for (int i = 0; i < MARKS_AT_A_WALL && !isRock(BlockPos.containing(last.add(0, i * WALL_STEP, 0))); i++) {
            places.add(new Place(face(last, ahead, last.y + i * WALL_STEP), ahead, UPRIGHT, number + i));
        }
    }

    /** Where there is rock in this direction at this height, or right here if it is farther away than the next mark. */
    private Vec3 face(Vec3 from, Vec3 towards, double y) {
        Vec3 here = from.with(Direction.Axis.Y, y);
        for (double far = 0; far <= STEP; far += 0.05) {
            if (isRock(BlockPos.containing(here.add(towards.scale(far))))) {
                return here.add(towards.scale(Math.max(far - 0.05, 0)));
            }
        }
        return here;
    }

    private void ringAboveTheLair() {
        Vec3 middle = Vec3.atBottomCenterOf(lair);
        for (int i = 0; i < MARKS_IN_A_RING; i++) {
            Vec3 out = new Vec3(1, 0, 0).yRot((float) (2 * Math.PI * i / MARKS_IN_A_RING));
            Vec3 at = middle.add(out.scale(RING));
            if (isLoaded(at.x, at.z)) {
                places.add(new Place(surface(at.x, at.z), out.yRot((float) UPRIGHT), 0, i));
            }
        }
    }

    /** The height of the ground under a player who may be jumping, on a ladder or in the air. */
    private double groundBelowPlayer() {
        BlockPos feet = player.blockPosition();
        for (int down = 0; down < SEEN_WITHIN; down++) {
            if (isGround(feet.below(down + 1))) {
                return feet.getY() - down;
            }
        }
        return player.getY();
    }

    /**
     * The ground on which the trail goes on, or null if there is only rock or only air. It is the nearest one, up or down, that can be
     * reached through the open. Not simply the surface, because under an arch and in the Nether that is far above.
     */
    private @Nullable Vec3 nextGround(Vec3 before, Vec3 at, boolean hasSurface) {
        int height = (int) Math.floor(before.y);
        for (int i = 0; i <= 2 * SEEN_WITHIN; i++) {
            // 0, 1 up, 1 down, 2 up, 2 down ...
            int y = height + (i % 2 == 0 ? -i / 2 : (i + 1) / 2);
            BlockPos open = BlockPos.containing(at.x, y, at.z);
            if (isGround(open.below()) && !isGround(open)
                    && (y > height ? isOpen(before.x, before.z, height + 1, y) : isOpen(at.x, at.z, y, height))) {
                return Pawprints.onTop(level, at.x, y, at.z);
            }
        }
        // A cliff that hangs over, or one that is too tall.
        return hasSurface ? surface(at.x, at.z) : null;
    }

    private boolean isOpen(double x, double z, int from, int to) {
        for (int y = from; y <= to; y++) {
            if (isGround(BlockPos.containing(x, y, z))) {
                return false;
            }
        }
        return true;
    }

    /** What one sees from above, without the trees. */
    private Vec3 surface(double x, double z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
        while (y > level.getMinY() && !isGround(BlockPos.containing(x, y - 1, z))) {
            y--;
        }
        return Pawprints.onTop(level, x, y, z);
    }

    /** Whether there are at least so many blocks of rock over this place, or of rock and water. Trees don't count. */
    private boolean cover(BlockPos place, boolean withWater, int atLeast) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, place.getX(), place.getZ());
        int found = 0;
        for (int y = place.getY() + 1; y < top && found < atLeast; y++) {
            BlockPos at = place.atY(y);
            if (isRock(at) || withWater && !level.getFluidState(at).isEmpty()) {
                found++;
            }
        }
        return found >= atLeast;
    }

    /** Whether one can stand on it, or float on it. */
    private boolean isGround(BlockPos pos) {
        return isRock(pos) || isOnWater && !level.getFluidState(pos).isEmpty();
    }

    /** Trees don't count, or the trail would run over their tops. */
    private boolean isRock(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS) && !state.getCollisionShape(level, pos).isEmpty();
    }

    private boolean isLoaded(double x, double z) {
        return level.getChunkSource().getChunkNow((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4) != null;
    }
}
