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
 * Where the runes of a map's trail are:
 * <ul>
 * <li>over the ground and on top of water, and up and down the face of a cliff,
 * <li>in a cave in the air, straight towards the lair until there is rock in the way, and a few of them on that rock,
 * <li>in a ring on the ground above a lair that lies deep below.
 * </ul>
 * In the Nether, where everything has rock above it, there is only the first of these.
 */
final class TrailCourse {
    /** From one rune to the next. */
    private static final double STEP = 1.2;
    /** The first rune on the ground is this far from the player. */
    private static final double BEGINS_AT = 3;
    private static final int SEEN_WITHIN = (int) Pawprints.SEEN_WITHIN;
    /** A rise or a drop of more than this has runes on its face. */
    private static final double CLIFF = 2;
    /** With so many blocks of rock over the head one is in a cave, and not just in a house. */
    private static final int ROCK_OVER_A_CAVE = 4;
    /** With so many blocks of rock or water over it, a lair can't be seen from the surface. */
    private static final int COVER_OVER_A_DEEP_LAIR = 6;
    private static final int RUNES_IN_THE_AIR = 8;
    private static final double AIR_BEGINS_AT = 1.5;
    private static final double AIR_STEP = 0.9;
    /** Above the feet. Lower than the eyes, which would see all runes behind each other. */
    private static final double AIR_HEIGHT = 0.7;
    private static final int RUNES_AT_A_WALL = 3;
    private static final double WALL_STEP = 0.6;
    private static final int RUNES_IN_A_RING = 10;
    private static final double RING = 2;

    /** One rune: the ground below it, and its number along the trail. */
    record Place(Vec3 at, int number) {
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

    /**
     * The runes near the player.
     *
     * @param from where the straight line to the lair begins, so that the runes on the ground keep their places while the player walks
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
            // The face of a cliff belongs to its lower side, where there is air in front of it.
            Vec3 foot = ground.y > before.y ? before : ground;
            double rise = Math.abs(ground.y - before.y);
            int onTheFace = rise > CLIFF ? (int) (Math.min(rise, SEEN_WITHIN) / STEP) : 0;
            for (int up = 1; up <= onTheFace; up++) {
                // Counted in the direction of the trail, which may lead down.
                boolean isUp = ground.y > before.y;
                places.add(new Place(foot.with(Direction.Axis.Y, before.y + (isUp ? up : -up) * STEP), i + up));
            }
            places.add(new Place(ground, i + onTheFace));
            before = ground;
        }
    }

    private void throughTheAir() {
        Vec3 start = player.position().add(0, AIR_HEIGHT, 0);
        Vec3 way = Vec3.atBottomCenterOf(lair).add(0, AIR_HEIGHT, 0).subtract(start);
        // Right above or below the lair they begin where the player looks, or they couldn't be seen.
        Vec3 front = way.horizontalDistance() < AIR_BEGINS_AT ? Vec3.directionFromRotation(0, player.getYRot()) : way.multiply(1, 0, 1).normalize();
        Vec3 first = start.add(front.scale(AIR_BEGINS_AT));
        Vec3 last = start;
        // How far they had to go up to get over steps in the floor.
        int lifted = 0;
        for (int i = 0; i < RUNES_IN_THE_AIR; i++) {
            Vec3 straight = first.add(way.normalize().scale(i * AIR_STEP));
            int lift = lifted;
            while (lift <= lifted + 1 && isRock(BlockPos.containing(straight.add(0, lift, 0)))) {
                lift++;
            }
            if (lift > lifted + 1) {
                gatherAtTheWall(last, i);
                return;
            }
            lifted = lift;
            last = straight.add(0, lifted, 0);
            places.add(new Place(last.subtract(0, TrailRunes.HEIGHT, 0), i));
        }
    }

    /** Rock is in the way of the lair, and that is where the last runes stand, one over the other. */
    private void gatherAtTheWall(Vec3 wall, int number) {
        for (int i = 1; i <= RUNES_AT_A_WALL && !isRock(BlockPos.containing(wall.add(0, i * WALL_STEP, 0))); i++) {
            places.add(new Place(wall.add(0, i * WALL_STEP - TrailRunes.HEIGHT, 0), number + i));
        }
    }

    private void ringAboveTheLair() {
        Vec3 middle = Vec3.atBottomCenterOf(lair);
        for (int i = 0; i < RUNES_IN_A_RING; i++) {
            Vec3 at = middle.add(new Vec3(RING, 0, 0).yRot((float) (2 * Math.PI * i / RUNES_IN_A_RING)));
            if (isLoaded(at.x, at.z)) {
                places.add(new Place(surface(at.x, at.z), i));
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
