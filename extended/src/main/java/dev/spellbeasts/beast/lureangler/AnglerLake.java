package dev.spellbeasts.beast.lureangler;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;

/**
 * How many anglers a lake holds: one to three groups of {@value #SMALLEST_GROUP} to {@value #LARGEST_GROUP}, depending on how large it is.
 * All of them come at once, and no more come while one of them is near, so there are never too many for the game.
 */
final class AnglerLake {
    static final int SMALLEST_GROUP = 3;
    static final int LARGEST_GROUP = 6;
    static final int MOST_GROUPS = 3;
    /** The lake is measured by looking at one block of every so many, up to so far away. */
    private static final int STEP = 12;
    private static final int MEASURED = 48;
    /** From so many of them on, that is from about 2000 and 5000 blocks of open water, there is room for one more group. */
    private static final int[] ROOM_FOR_MORE = {14, 35};
    /** Between two groups. */
    private static final double APART = 24;
    private static final int GROUP_RADIUS = 4;
    /** Blocks under the one at the surface. */
    private static final int HIDES = 2;

    /** Calls the rest of the lake to one that has just appeared. On dry land it is alone with its own group. */
    static void fill(ServerLevel level, LureAngler first) {
        RandomSource random = level.getRandom();
        BlockPos middle = first.blockPosition();
        while (!isWater(level, middle) && middle.getY() > first.getY() - 3) {
            middle = middle.below();
        }
        if (!isWater(level, middle)) {
            addGroup(level, first, middle, sizeOfGroup(random) - 1);
            return;
        }
        // It came at the surface, and all of them start where nobody sees them.
        if (isDeepEnough(level, middle.above())) {
            first.snapTo(first.getX(), middle.getY() - HIDES, first.getZ(), first.getYRot(), 0);
        }
        addGroup(level, first, middle, sizeOfGroup(random) - 1);
        List<BlockPos> water = openWater(level, middle);
        List<BlockPos> groups = new ArrayList<>(List.of(middle));
        for (int more = groupsFor(water.size()) - 1; more > 0; more--) {
            List<BlockPos> free = water.stream().filter(pos -> groups.stream().allMatch(group -> group.distSqr(pos) > APART * APART)).toList();
            if (free.isEmpty()) {
                return;
            }
            BlockPos next = Util.getRandom(free, random);
            groups.add(next);
            addGroup(level, first, next, sizeOfGroup(random));
        }
    }

    private static int sizeOfGroup(RandomSource random) {
        return SMALLEST_GROUP + random.nextInt(LARGEST_GROUP - SMALLEST_GROUP + 1);
    }

    /** @param measured in how many of the places that were looked at there is water */
    static int groupsFor(int measured) {
        return measured >= ROOM_FOR_MORE[1] ? MOST_GROUPS : measured >= ROOM_FOR_MORE[0] ? 2 : 1;
    }

    /** Whether an angler can hide under this place on the surface. */
    static boolean isDeepEnough(ServerLevel level, BlockPos above) {
        return isWater(level, above.below()) && isWater(level, above.below(2)) && isWater(level, above.below(3));
    }

    /** Places at the height of this one where the water is deep enough, in the part of the lake that is loaded. */
    private static List<BlockPos> openWater(ServerLevel level, BlockPos middle) {
        List<BlockPos> water = new ArrayList<>();
        for (int x = -MEASURED; x <= MEASURED; x += STEP) {
            for (int z = -MEASURED; z <= MEASURED; z += STEP) {
                BlockPos pos = middle.offset(x, 0, z);
                if (level.isPositionEntityTicking(pos) && isDeepEnough(level, pos.above())) {
                    water.add(pos);
                }
            }
        }
        return water;
    }

    private static void addGroup(ServerLevel level, LureAngler first, BlockPos middle, int size) {
        RandomSource random = level.getRandom();
        for (int i = 0; i < size; i++) {
            BlockPos beside = middle.offset(random.nextInt(2 * GROUP_RADIUS + 1) - GROUP_RADIUS, 0, random.nextInt(2 * GROUP_RADIUS + 1) - GROUP_RADIUS);
            // Where there is no room, they start in the same place and push each other apart.
            BlockPos start = isWater(level, beside) ? beside : middle;
            Vec3 place = Vec3.atBottomCenterOf(isDeepEnough(level, start.above()) ? start.below(HIDES) : start);
            LureAngler mate = LureAnglerModule.TYPE.entity().create(level, EntitySpawnReason.REINFORCEMENT);
            mate.snapTo(place.x, place.y, place.z, random.nextFloat() * 360, 0);
            mate.setBeastLevel(first.beastLevel());
            mate.finalizeSpawn(level, level.getCurrentDifficultyAt(middle), EntitySpawnReason.REINFORCEMENT, null);
            if (first.isPersistenceRequired()) {
                // Somebody put the first one here on purpose, so the others stay as well.
                mate.setPersistenceRequired();
            }
            level.addFreshEntity(mate);
        }
    }

    private static boolean isWater(ServerLevel level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER);
    }

    private AnglerLake() {
    }
}
