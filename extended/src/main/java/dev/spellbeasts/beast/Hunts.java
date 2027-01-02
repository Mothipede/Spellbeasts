package dev.spellbeasts.beast;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.config.ExtendedConfig;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Brings the curse beasts that roam the Bookwild. No other beast roams, and none does in any other world. Not through the game's
 * own spawning, because that fills an area with mobs: here one beast at a time appears for one player.
 */
public final class Hunts {
    private static final int INTERVAL = 3 * 60 * 20;
    private static final double CHANCE = 0.7;
    /** While a beast is this close to a player, no other one comes for them. */
    private static final int NEARBY = 128;
    /** The brightest block light a beast appears in, where the game's own limit isn't higher. */
    private static final int BRIGHTEST = 7;
    /** Spots looked at for one hunt. Several, so that a lake or a field of leaves nearby doesn't spoil it. */
    private static final int SPOTS = 10;
    private static final int TRIES_PER_SPOT = 16;
    /** Ground that looks fine but is no place for a hunt. */
    private static final TagKey<Block> NEVER_ON = TagKey.create(Registries.BLOCK, Spellbeasts.id("beasts_never_appear_on"));

    public static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            // While the game is frozen, its time stands still too.
            if (level.dimension() == BookwildModule.DIMENSION && level.getGameTime() % INTERVAL == 0 && level.tickRateManager().runsNormally()) {
                roll(level);
            }
        });
    }

    private static void roll(ServerLevel wilds) {
        if (!wilds.isSpawningMonsters() || wilds.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        for (ServerPlayer player : wilds.players()) {
            boolean inCave = isInCave(wilds, player.blockPosition());
            if (!player.isSpectator() && player.isAlive() && wilds.getRandom().nextDouble() < CHANCE * ExtendedConfig.get().spawnRate
                    && wilds.getEntitiesOfClass(BeastEntity.class, player.getBoundingBox().inflate(NEARBY), beast -> isHunt(beast, inCave)).isEmpty()) {
                start(player);
            }
        }
    }

    /**
     * Whether this beast is enough for a player here. One that never leaves by itself isn't, or there would be no more hunts
     * around it, and one in the caves is nothing to somebody on the surface.
     */
    private static boolean isHunt(BeastEntity beast, boolean inCave) {
        return !beast.isPersistenceRequired() && !beast.requiresCustomPersistence()
                // The Clingers of a cursed night come besides the others.
                && !CursedNight.hasBrought(beast)
                && isInCave(beast.level(), beast.blockPosition()) == inCave;
    }

    /** Only the caves are full of this air. For someone in a room there, down in a dungeon too, the beasts wait outside. */
    private static boolean isInCave(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(Blocks.CAVE_AIR) || level.getBlockState(pos.above()).is(Blocks.CAVE_AIR);
    }

    /** Lets a curse beast that fits the place appear near the player. Null if none fits, as in any world but the Bookwild. */
    public static @Nullable BeastEntity start(ServerPlayer player) {
        ServerLevel level = player.level();
        if (level.dimension() != BookwildModule.DIMENSION) {
            return null;
        }
        boolean inCave = isInCave(level, player.blockPosition());
        BeastType<?> chosen = null;
        for (int i = 0; i < SPOTS; i++) {
            BlockPos pos = inCave ? caveNear(player, 20, 40) : surfaceNear(player, 40, 80, true);
            if (pos == null) {
                continue;
            }
            List<BeastType<?>> fitting = BeastTypes.all().stream().filter(type -> roams(level, pos, type, inCave)).toList();
            if (fitting.isEmpty()) {
                continue;
            }
            // The choice stands until there is room for that beast, or the small ones would come far more often than the big ones.
            if (!fitting.contains(chosen)) {
                chosen = Util.getRandom(fitting, level.getRandom());
            }
            if (level.noCollision(chosen.entity().getSpawnAABB(Vec3.atBottomCenterOf(pos)))) {
                return chosen.entity().spawn(level, pos, EntitySpawnReason.NATURAL);
            }
        }
        return null;
    }

    /** Whether this kind roams such a place. */
    private static boolean roams(ServerLevel level, BlockPos pos, BeastType<?> type, boolean inCave) {
        BeastTraits traits = BeastTraits.of(type);
        return traits.curse() && traits.spawns() != null
                && (inCave ? traits.inBookwildCaves() : level.getBiome(pos).is(type.biomes()))
                && (traits.swims() || !isWater(level, pos.below()))
                && traits.spawns().fits(level, pos);
    }

    /** A free place on the ground, this many blocks away: in the caves for a player who is there, and otherwise under the open sky. */
    static @Nullable BlockPos near(ServerPlayer player, int from, int to) {
        return isInCave(player.level(), player.blockPosition()) ? caveNear(player, from, to) : surfaceNear(player, from, to);
    }

    /** A free place under the open sky, this many blocks from the player. Null if there is none in the loaded area. */
    public static @Nullable BlockPos surfaceNear(ServerPlayer player, int from, int to) {
        return surfaceNear(player, from, to, false);
    }

    /** @param orWater whether a place on the water is just as good */
    private static @Nullable BlockPos surfaceNear(ServerPlayer player, int from, int to, boolean orWater) {
        ServerLevel level = player.level();
        for (int i = 0; i < TRIES_PER_SPOT; i++) {
            BlockPos column = around(player, from, to);
            if (!level.isPositionEntityTicking(column)) {
                continue;
            }
            BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            boolean fits = isGround(level, pos.below()) && canLeave(level, pos) || orWater && isWater(level, pos.below());
            if (fits && isAllowed(level, pos, from)) {
                return pos;
            }
        }
        return null;
    }

    /** The same in a cave, at about the height of the player. */
    private static @Nullable BlockPos caveNear(ServerPlayer player, int from, int to) {
        ServerLevel level = player.level();
        for (int i = 0; i < TRIES_PER_SPOT; i++) {
            BlockPos pos = around(player, from, to).above(level.getRandom().nextInt(17));
            if (!level.isPositionEntityTicking(pos)) {
                continue;
            }
            // Falls through the air of a cave until it stands on something.
            for (int down = 0; down < 24; down++, pos = pos.below()) {
                if (level.isEmptyBlock(pos) && isGround(level, pos.below())) {
                    // Under a high roof the player counts as in a cave too, but beside it there is only the shade of trees.
                    if (isDeep(level, pos) && isInCave(level, pos) && isAllowed(level, pos, from)) {
                        return pos;
                    }
                    break;
                }
            }
        }
        return null;
    }

    private static BlockPos around(ServerPlayer player, int from, int to) {
        RandomSource random = player.level().getRandom();
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = from + random.nextDouble() * (to - from);
        return BlockPos.containing(player.position().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance));
    }

    /** Inside the world, not in bright light, and this far from everybody, not only from the player it comes for. */
    private static boolean isAllowed(ServerLevel level, BlockPos pos, int from) {
        return level.getWorldBorder().isWithinBounds(pos)
                && level.getBrightness(LightLayer.BLOCK, pos) <= Math.max(BRIGHTEST, level.dimensionType().monsterSpawnBlockLightLimit())
                && !level.hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, from);
    }

    /** Whether it can walk eight blocks in one of the four directions. From a treetop, a pillar or a tiny island it can't. */
    private static boolean canLeave(ServerLevel level, BlockPos from) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos pos = from;
            for (int i = 0; i < 8 && pos != null; i++) {
                pos = step(level, pos.relative(direction));
            }
            if (pos != null) {
                return true;
            }
        }
        return false;
    }

    /** Where a step into this column ends: one block up at most, or up to three down. Null if there is no way. */
    private static @Nullable BlockPos step(ServerLevel level, BlockPos column) {
        for (int y = 1; y >= -3; y--) {
            BlockPos pos = column.above(y);
            if (isGround(level, pos.below()) && level.getBlockState(pos).isPathfindable(PathComputationType.LAND)
                    && level.getBlockState(pos.above()).isPathfindable(PathComputationType.LAND)) {
                return pos;
            }
        }
        return null;
    }

    /** Whether the open sky is far above, as in a cave. Under a high and wide roof it is the same. */
    private static boolean isDeep(ServerLevel level, BlockPos pos) {
        return !level.canSeeSky(pos) && pos.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos) - 8;
    }

    private static boolean isWater(ServerLevel level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER);
    }

    private static boolean isGround(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isFaceSturdy(level, pos, Direction.UP) && !state.is(NEVER_ON) && level.getFluidState(pos.above()).isEmpty();
    }

    private Hunts() {
    }
}
