package dev.spellbeasts.beast;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.util.Daytime;
import dev.spellbeasts.util.Later;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Brings beasts into the world. Not through the game's own spawning, because that fills an area with mobs: here one beast
 * at a time appears for one player, somewhere they can track it down.
 */
public final class Hunts {
    private static final int INTERVAL = 3 * 60 * 20;
    private static final double CHANCE = 0.35;
    /** How much likelier a hunt is in the Bookwild. Nobody goes there for a quiet walk. */
    private static final int BOOKWILD_CHANCE = 2;
    /** Higher, because it is the only roll of the night for a player who goes to bed at once. */
    private static final double CHANCE_AT_DUSK = 0.5;
    /** A beast this close to a player is that player's hunt: no other one comes, and its tracks lead to it. */
    static final int NEARBY = 128;
    /** The brightest block light a beast appears in, where the game's own limit isn't higher, as it is in the Nether. */
    private static final int BRIGHTEST = 7;
    /** Spots looked at for one hunt. Several, so that a lake or a field of leaves nearby doesn't spoil it. */
    private static final int SPOTS = 10;
    private static final int TRIES_PER_SPOT = 16;
    /** Ground that looks fine but is no place for a hunt. */
    private static final TagKey<Block> NEVER_ON = TagKey.create(Registries.BLOCK, Spellbeasts.id("beasts_never_appear_on"));
    /** Until a player has beaten a beast, this many nights surely bring one. */
    private static final int FIRST_NIGHTS = 3;
    /** The days in whose night a sure beast has come for this player. */
    private static final AttachmentType<List<Long>> FIRST_BEASTS = AttachmentRegistry.create(Spellbeasts.id("first_beasts"),
            builder -> builder.persistent(Codec.LONG.listOf()).copyOnDeath());
    /** On such a beast. Not saved, because only what happens as it appears depends on it. */
    private static final AttachmentType<Boolean> IS_FIRST = AttachmentRegistry.create(Spellbeasts.id("is_first_beast"));
    /** Whether it was night in the last tick. The clock can stand still, run fast or jump, so only the change counts. */
    private static final AttachmentType<Boolean> WAS_NIGHT = AttachmentRegistry.create(Spellbeasts.id("was_night"));

    public static void register() {
        Bait.register();
        OldFoes.register();
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            boolean night = Daytime.hasDays(level) && SpawnRule.isNight(level);
            // Null right after the start: opening a world at night is no dusk.
            boolean dusk = Boolean.FALSE.equals(level.setAttached(WAS_NIGHT, night)) && night;
            // While the game is frozen, its time stands still too.
            if (dusk || level.getGameTime() % INTERVAL == 0 && level.tickRateManager().runsNormally()) {
                roll(level, dusk ? CHANCE_AT_DUSK : CHANCE);
            }
        });
    }

    private static void roll(ServerLevel level, double chance) {
        if (!level.isSpawningMonsters() || level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            boolean first = isFirstNight(level, player);
            boolean hunts = !player.isSpectator() && player.isAlive()
                    && (first || level.getRandom().nextDouble() < chance * ExtendedConfig.get().spawnRate
                    * (isBookwild(level) ? BOOKWILD_CHANCE : 1));
            boolean inCave = isInCave(level, player.blockPosition());
            // In a first night only the player's own counts, or of two who begin together one would get nothing.
            if (hunts && level.getEntitiesOfClass(BeastEntity.class, player.getBoundingBox().inflate(NEARBY),
                    beast -> isHunt(beast, inCave) && (!first || Tracks.leadTo(beast, player))).isEmpty()) {
                BeastEntity beast = start(player);
                if (first && beast != null) {
                    List<Long> nights = new ArrayList<>(player.getAttachedOrElse(FIRST_BEASTS, List.of()));
                    nights.add(day(level));
                    player.setAttached(FIRST_BEASTS, nights);
                    beast.setBeastLevel(1);
                    beast.setAttached(IS_FIRST, true);
                    // The sun is down by then. Twice, because the first time nobody knows yet where to listen.
                    Later.run(60 * 20, () -> call(beast, player.getUUID()));
                    Later.run(63 * 20, () -> call(beast, player.getUUID()));
                } else if (beast != null) {
                    OldFoes.mayBe(beast, player);
                }
            }
        }
    }

    /**
     * Whether this wild beast is enough for a player here. One that never leaves by itself isn't, or there would be no more
     * hunts around it, and one in the caves is nothing to somebody on the surface.
     */
    private static boolean isHunt(BeastEntity beast, boolean inCave) {
        return !beast.isHelper() && !beast.isPersistenceRequired() && !beast.requiresCustomPersistence()
                // Those come besides the others.
                && !CursedNight.hasBrought(beast)
                && (isBookwild(beast.level()) ? isInBookwildCave(beast.level(), beast.blockPosition()) == inCave
                : beast.level().dimensionType().hasCeiling() || isAtHome(beast.beastType(), inCave, beast.level().getBiome(beast.blockPosition())));
    }

    /** Whether this kind roams such a place. */
    private static boolean roams(ServerLevel level, BlockPos pos, BeastType<?> type, boolean inCave) {
        BeastTraits traits = BeastTraits.of(type);
        if (isBookwild(level)) {
            // Nothing but curses. The other beasts there have their arenas.
            return traits.curse() && (inCave ? traits.inBookwildCaves() : level.getBiome(pos).is(type.biomes()));
        }
        // The Nether is one big cave, where those of the caves and of the surface live side by side.
        return level.getBiome(pos).is(type.biomes()) && (level.dimensionType().hasCeiling() || isAtHome(type, inCave, level.getBiome(pos)));
    }

    /** Only the caves are full of this air. For someone in a room there, down in a dungeon too, the beasts wait outside. */
    private static boolean isInBookwildCave(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(Blocks.CAVE_AIR) || level.getBlockState(pos.above()).is(Blocks.CAVE_AIR);
    }

    private static boolean isInCave(ServerLevel level, BlockPos pos) {
        return isBookwild(level) ? isInBookwildCave(level, pos) : isDeep(level, pos);
    }

    private static boolean isBookwild(Level level) {
        return level.dimension() == BookwildModule.DIMENSION;
    }

    /** Whether a beast has to come for this player tonight. If no place fits, that is tried again until the morning. */
    private static boolean isFirstNight(ServerLevel level, ServerPlayer player) {
        List<Long> nights = player.getAttachedOrElse(FIRST_BEASTS, List.of());
        return Daytime.hasDays(level) && SpawnRule.isNight(level) && ExtendedConfig.get().spawnRate > 0
                && nights.size() < FIRST_NIGHTS && !nights.contains(day(level)) && !player.isCreative()
                && beaten(player) == 0
                // Down there is no trail to it, and nothing easy.
                && !isDeep(level, player.blockPosition());
    }

    /** Lets the player hear the beast from its direction, though it is too far away for that. */
    private static void call(BeastEntity beast, UUID hunter) {
        // Looked up again, because the player may have died or left meanwhile.
        ServerPlayer player = beast.level().getServer().getPlayerList().getPlayer(hunter);
        SoundEvent voice = beast.voice();
        if (player != null && player.level() == beast.level() && beast.isAlive() && beast.getTarget() == null && voice != null) {
            Vec3 way = beast.position().subtract(player.position());
            Vec3 from = player.getEyePosition().add(way.normalize().scale(Math.min(way.length(), 12)));
            player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(voice), SoundSource.HOSTILE,
                    from.x, from.y, from.z, 2, beast.getVoicePitch(), player.getRandom().nextLong()));
        }
    }

    /** How many beasts the player has killed, by the game's own statistics. */
    private static int beaten(ServerPlayer player) {
        return BeastTypes.all().stream().mapToInt(type -> player.getStats().getValue(Stats.ENTITY_KILLED.get(type.entity()))).sum();
    }

    static long day(ServerLevel level) {
        return level.getDefaultClockTime() / 24000;
    }

    /** Whether this is one of the sure beasts for a new player. It comes with a smaller pack. Known one tick after it is made. */
    public static boolean isFirst(BeastEntity beast) {
        return beast.hasAttached(IS_FIRST);
    }

    /** Lets a beast that fits the place and time appear near the player. Null if none fits. */
    public static @Nullable BeastEntity start(ServerPlayer player) {
        return start(player, BeastTypes.all(), 80, false);
    }

    /** The same for one kind that the player has put out bait for. A little nearer, because it still has to come. */
    static @Nullable BeastEntity lure(ServerPlayer player, BeastType<?> type) {
        ServerLevel level = player.level();
        boolean mayCome = level.isSpawningMonsters() && level.getDifficulty() != Difficulty.PEACEFUL && ExtendedConfig.get().spawnRate > 0;
        BeastEntity beast = mayCome ? start(player, List.of(type), 60, true) : null;
        if (beast != null) {
            OldFoes.mayBe(beast, player);
        }
        return beast;
    }

    /** @param farthest how far away it may appear on the surface, in blocks */
    private static @Nullable BeastEntity start(ServerPlayer player, Collection<BeastType<?>> types, int farthest, boolean lured) {
        ServerLevel level = player.level();
        boolean inCave = level.dimensionType().hasCeiling() || isInCave(level, player.blockPosition());
        BeastType<?> chosen = null;
        for (int i = 0; i < SPOTS; i++) {
            BlockPos pos = inCave ? caveNear(player, 20, 40) : surfaceNear(player, 40, farthest, true);
            if (pos == null) {
                continue;
            }
            List<BeastType<?>> fitting = types.stream().filter(type -> BeastTraits.of(type).spawns() != null
                    && roams(level, pos, type, inCave)
                    && (BeastTraits.of(type).swims() || !isWater(level, pos.below()))
                    && BeastTraits.of(type).spawns().fits(level, pos, lured ? null : player)).toList();
            if (fitting.isEmpty()) {
                continue;
            }
            // The choice stands until there is room for that beast, or the small ones would come far more often than the big ones.
            if (!fitting.contains(chosen)) {
                List<BeastType<?>> lots = new ArrayList<>(fitting);
                fitting.stream().filter(type -> BeastTraits.of(type).comesOften()).forEach(lots::add);
                chosen = Util.getRandom(lots, level.getRandom());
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

    /** Whether it lives in caves or on the surface, wherever this is. Beasts of the snow are also at home in the ice caves. */
    static boolean isAtHome(BeastType<?> type, boolean inCave, Holder<Biome> biome) {
        return BeastTraits.of(type).underground() == inCave || inCave && biome.is(Biomes.ICE_CAVES);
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
