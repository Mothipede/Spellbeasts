package dev.spellbeasts.beast;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.config.SpellbeastsConfig;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Brings beasts into the world. Not through the game's own spawning, because that fills an area with mobs: here one beast
 * at a time appears for one player, somewhere they can track it down.
 */
public final class Hunts {
    private static final int NIGHTFALL = 13000;
    private static final int INTERVAL = 3 * 60 * 20;
    private static final double CHANCE = 0.35;
    /** How much likelier a hunt is in the Bookwild. People go there for the beasts. */
    private static final int BOOKWILD_CHANCE = 2;
    private static final int ALONE_WITHIN = 128;
    /** Spots looked at for one hunt. Several, so that a lake or a field of leaves nearby doesn't spoil it. */
    private static final int SPOTS = 10;
    private static final int TRIES_PER_SPOT = 16;
    /** Ground that looks fine but is no place for a hunt, such as the tops of the bookcases in the Bookwild. */
    private static final TagKey<Block> NEVER_ON = TagKey.create(Registries.BLOCK, Spellbeasts.id("beasts_never_appear_on"));

    public static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            boolean nightfall = SpawnRule.hasDays(level) && level.getGameRules().get(GameRules.ADVANCE_TIME)
                    && level.getDefaultClockTime() % 24000 == NIGHTFALL;
            if (nightfall || level.getGameTime() % INTERVAL == 0) {
                roll(level);
            }
        });
    }

    private static void roll(ServerLevel level) {
        if (!level.isSpawningMonsters() || level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            boolean hunts = !player.isSpectator() && player.isAlive()
                    && level.getRandom().nextDouble() < CHANCE * SpellbeastsConfig.get().spawnRate
                    * (level.dimension() == BookwildModule.DIMENSION ? BOOKWILD_CHANCE : 1);
            if (hunts && level.getEntitiesOfClass(BeastEntity.class, player.getBoundingBox().inflate(ALONE_WITHIN),
                    beast -> !beast.isHelper()).isEmpty()) {
                start(player);
            }
        }
    }

    /** Lets a beast that fits the place and time appear near the player. Null if none fits. */
    public static @Nullable BeastEntity start(ServerPlayer player) {
        ServerLevel level = player.level();
        boolean roofed = level.dimensionType().hasCeiling();
        boolean bookwild = level.dimension() == BookwildModule.DIMENSION;
        // The Bookwild has rooms but no caves. Beasts wait outside, also those that live underground elsewhere.
        boolean inCave = roofed || !bookwild && !level.canSeeSky(player.blockPosition())
                && player.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, player.getBlockX(), player.getBlockZ()) - 8;
        boolean anywhere = roofed || bookwild;
        BeastType<?> chosen = null;
        for (int i = 0; i < SPOTS; i++) {
            BlockPos pos = inCave ? caveNear(player, 20, 40) : surfaceNear(player, 40, 80);
            if (pos == null) {
                continue;
            }
            List<BeastType<?>> fitting = BeastTypes.all().stream().filter(type -> type.spawns() != null
                    && (anywhere || type.underground() == inCave)
                    && level.getBiome(pos).is(type.biomes())
                    && type.spawns().fits(level, pos, player)).toList();
            if (fitting.isEmpty()) {
                continue;
            }
            // The choice stands until there is room for that beast, or the small ones would come far more often than the big ones.
            if (!fitting.contains(chosen)) {
                chosen = Util.getRandom(fitting, level.getRandom());
            }
            if (level.noCollision(chosen.entity().getSpawnAABB(Vec3.atBottomCenterOf(pos)))) {
                BeastEntity beast = chosen.entity().spawn(level, pos, EntitySpawnReason.NATURAL);
                if (beast != null && !inCave) {
                    Tracks.lay(beast, player);
                }
                return beast;
            }
        }
        return null;
    }

    /** A free place under the open sky, this many blocks from the player. Null if there is none in the loaded area. */
    public static @Nullable BlockPos surfaceNear(ServerPlayer player, int from, int to) {
        ServerLevel level = player.level();
        for (int i = 0; i < TRIES_PER_SPOT; i++) {
            BlockPos column = around(player, from, to);
            if (!level.isPositionEntityTicking(column)) {
                continue;
            }
            BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (isGround(level, pos.below()) && level.getWorldBorder().isWithinBounds(pos)) {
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
                    if (!level.canSeeSky(pos) && level.getWorldBorder().isWithinBounds(pos)) {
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

    private static boolean isGround(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isFaceSturdy(level, pos, Direction.UP) && !state.is(NEVER_ON) && level.getFluidState(pos.above()).isEmpty();
    }

    private Hunts() {
    }
}
