package dev.spellbeasts.lair;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.binder.Binder;
import dev.spellbeasts.config.SpellbeastsConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.jspecify.annotations.Nullable;

/**
 * Looks after the lairs around the players: puts the beast in when somebody comes near, brings it back if it got lost without a
 * fight (in Peaceful, for example), keeps the walls whole while it lives, and leaves the lair empty once it is beaten.
 *
 * <p>The beast is not part of the land as it is made. So it can be chosen when the lair is found, and none is ever missing.
 */
public final class LairKeeper {
    private static final int INTERVAL = 20;
    /** How near somebody has to come to the lair before there is a beast in it, in blocks. */
    private static final int NEAR = 24;
    /** As far as the beast may have run from its lair. If it isn't loaded within this, it is gone. */
    private static final int STRAY = 32;
    /** How long a lair is empty after its beast died without a fight, in ticks. */
    private static final int REST = 200;

    static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (level.getGameTime() % INTERVAL == 0 && level.getDifficulty() != Difficulty.PEACEFUL) {
                Set<StructureStart> lairs = new LinkedHashSet<>();
                for (ServerPlayer player : level.players()) {
                    if (!player.isSpectator()) {
                        lairs.addAll(near(level, player.blockPosition(), NEAR));
                    }
                }
                lairs.forEach(start -> look(level, start));
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
            if (dead instanceof BeastEntity beast && beast.level() instanceof ServerLevel level) {
                leave(level, beast, beast.winner() != null);
            }
        });
        // Caught in a book, for example. In Peaceful it is only gone for a while.
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (entity instanceof BeastEntity beast && beast.getRemovalReason() == Entity.RemovalReason.DISCARDED) {
                leave(level, beast, level.getDifficulty() != Difficulty.PEACEFUL);
            }
        });
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
            if (player.isCreative() || !holds(level, pos, state)) {
                return true;
            }
            level.playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1, 1);
            return false;
        });
        // LairChestMixin keeps it shut too, but mods like Lootr open chests in their own way.
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            boolean placesBlock = player.isSecondaryUseActive() && !(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty());
            if (level.isClientSide() || player.isSpectator() || placesBlock
                    || !(level.getBlockEntity(hit.getBlockPos()) instanceof RandomizableContainer chest) || !isShut(chest)) {
                return InteractionResult.PASS;
            }
            level.playSound(null, hit.getBlockPos(), SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1, 1);
            return InteractionResult.FAIL;
        });
    }

    /** The lairs that reach within this many blocks of a place, along the ground and up and down. Only looks at loaded chunks. */
    static List<StructureStart> near(ServerLevel level, BlockPos pos, int distance) {
        BoundingBox around = new BoundingBox(pos).inflatedBy(distance);
        Set<StructureStart> found = new LinkedHashSet<>();
        for (int x = SectionPos.blockToSectionCoord(around.minX()); x <= SectionPos.blockToSectionCoord(around.maxX()); x++) {
            for (int z = SectionPos.blockToSectionCoord(around.minZ()); z <= SectionPos.blockToSectionCoord(around.maxZ()); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                chunk.getAllReferences().forEach((structure, starts) -> {
                    if (structure instanceof LairStructure) {
                        for (long packed : starts) {
                            ChunkPos at = ChunkPos.unpack(packed);
                            LevelChunk first = level.getChunkSource().getChunkNow(at.x(), at.z());
                            StructureStart start = first == null ? null : first.getStartForStructure(structure);
                            if (start != null && start.getBoundingBox().intersects(around)) {
                                found.add(start);
                            }
                        }
                    }
                });
            }
        }
        return new ArrayList<>(found);
    }

    /** The land of the lair that this beast lives in, or null if it has none. */
    public static @Nullable BeastGroup landOf(ServerLevel level, BeastEntity beast) {
        return LairStates.of(level).landOf(beast.getUUID());
    }

    /** Puts a beast in, unless it is there or has been beaten. */
    private static void look(ServerLevel level, StructureStart start) {
        LairStructure lair = (LairStructure) start.getStructure();
        LairStates states = LairStates.of(level);
        LairStates.State state = states.getOrCreate(lair.group(), start.getChunkPos());
        if (state.isBeaten() || state.isResting(level.getGameTime()) || state.beast() != null && level.getEntity(state.beast()) != null) {
            return;
        }
        LairPiece room = start.getPieces().stream().filter(piece -> piece instanceof LairPiece part && part.home() != null)
                .map(LairPiece.class::cast).findFirst().orElse(null);
        if (room == null) {
            return;
        }
        BlockPos home = room.inWorld(room.home());
        // One that has been here before may only be out of sight. Otherwise its own room is enough.
        BoundingBox loaded = state.beast() == null ? new BoundingBox(home) : start.getBoundingBox().inflatedBy(STRAY);
        if (!loaded.intersectingChunks().allMatch(chunk -> level.areEntitiesLoaded(chunk.pack()))) {
            return;
        }
        moveIn(level, lair, states, state, home, room);
    }

    private static void moveIn(ServerLevel level, LairStructure lair, LairStates states, LairStates.State state, BlockPos home, LairPiece room) {
        RandomSource random = level.getRandom();
        BeastType<?> type = state.kind() == null ? null : BeastTypes.get(state.kind());
        boolean rare = state.isRare();
        if (type == null) {
            // Some of the Nether only live in the soul sand valley.
            LairDesign design = Lairs.designOf(lair.group(), room);
            List<BeastType<?>> local = lair.group().beastsIn(level.getBiome(home));
            List<BeastType<?>> beasts = design.beasts().stream()
                    .filter(local::contains).toList();
            if (beasts.isEmpty()) {
                return;
            }
            BeastType<?> boss = design.hasRoomForABoss() ? lair.group().bossIn(level.getBiome(home)) : null;
            type = boss != null && BossLuck.of(level).isNow(random) ? boss : beasts.get(random.nextInt(beasts.size()));
            int oneIn = SpellbeastsConfig.get().rareLairOneIn;
            rare = oneIn > 0 && random.nextInt(oneIn) == 0;
        }
        BeastEntity beast = type.entity().create(level, EntitySpawnReason.STRUCTURE);
        if (beast == null) {
            return;
        }
        beast.snapTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, random.nextFloat() * 360, 0);
        // Like packmates, so that its pack only comes when the fight begins.
        beast.finalizeSpawn(level, level.getCurrentDifficultyAt(home), EntitySpawnReason.REINFORCEMENT, null);
        beast.setRare(rare);
        beast.liveInDen(home, room.homeRadius());
        beast.setPersistenceRequired();
        if (level.addFreshEntity(beast)) {
            states.moveIn(state, beast.getUUID(), type.id(), rare);
            Spellbeasts.LOGGER.debug("{} moved into the lair at {}", type.id(), home);
        }
    }

    /** @param beaten whether that was a win, or it only got lost */
    private static void leave(ServerLevel level, BeastEntity beast, boolean beaten) {
        LairStates states = LairStates.of(level);
        LairStates.State state = states.homeOf(beast.getUUID());
        if (state == null) {
            return;
        }
        // The rest of its pack has to be beaten too. What isn't saved is only a trick of its own.
        BeastEntity mate = level.getEntitiesOfClass(BeastEntity.class, beast.getBoundingBox().inflate(STRAY),
                other -> other != beast && other.isAlive() && other.beastType() == beast.beastType() && other.shouldBeSaved())
                .stream().min(Comparator.comparingDouble(beast::distanceToSqr)).orElse(null);
        if (mate != null) {
            states.moveIn(state, mate.getUUID(), state.kind(), state.isRare());
        } else if (beaten) {
            states.beaten(state);
            BossLuck.of(level).beaten(beast.beastType().isBoss());
        } else if (beast.isDeadOrDying()) {
            state.restUntil(level.getGameTime() + REST);
        }
    }

    /** While land is made: whether something that is up to 16 blocks wide would run into a lair from here. */
    public static boolean isLairNear(WorldGenLevel level, BlockPos pos) {
        StructureManager structures = level.getLevel().structureManager();
        if (level instanceof WorldGenRegion region) {
            structures = structures.forWorldGenRegion(region);
        }
        BoundingBox around = new BoundingBox(pos).inflatedBy(16);
        int chunkX = SectionPos.blockToSectionCoord(pos.getX());
        int chunkZ = SectionPos.blockToSectionCoord(pos.getZ());
        for (int x = chunkX - 1; x <= chunkX + 1; x++) {
            for (int z = chunkZ - 1; z <= chunkZ + 1; z++) {
                for (StructureStart start : structures.startsForStructure(x, z, structure -> structure instanceof LairStructure)) {
                    if (start.getPieces().stream().anyMatch(piece -> piece.getBoundingBox().intersects(around))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // Walls

    /**
     * Whether this is the chest of a lair whose beast lives, or of a camp with Binders in it. Then it neither opens nor breaks,
     * and nothing is in it yet.
     */
    public static boolean isShut(RandomizableContainer chest) {
        return chest.getLootTable() != null && (isLivedIn(chest.getLevel(), chest.getBlockPos()) || Binder.areGuarding(chest));
    }

    /** Whether this block is a wall or the chest of a lair whose beast lives. Webs and what players have placed are none. */
    private static boolean holds(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof RandomizableContainer chest) {
            return isShut(chest);
        }
        return SpellbeastsConfig.get().lairWallsHold && !state.getCollisionShape(level, pos).isEmpty() && isLivedIn(level, pos);
    }

    /** Whether the beast of the lair here lives, and no player has put this block there. */
    private static boolean isLivedIn(Level level, BlockPos pos) {
        StructureStart start = Lairs.at(level, pos);
        if (start == null) {
            return false;
        }
        LairStates.State lair = LairStates.of((ServerLevel) level).get(((LairStructure) start.getStructure()).group(), start.getChunkPos());
        return lair == null || !lair.isBeaten() && !lair.isPlaced(pos);
    }

    /** Takes the walls of lairs whose beast lives out of the list of what an explosion destroys. */
    public static void spare(ServerLevel level, List<BlockPos> exploded) {
        exploded.removeIf(pos -> holds(level, pos, level.getBlockState(pos)));
    }

    /** Somebody has put a block here. */
    public static void placed(ServerLevel level, BlockPos pos) {
        StructureStart start = Lairs.at(level, pos);
        if (start != null) {
            LairStates states = LairStates.of(level);
            LairStates.State state = states.getOrCreate(((LairStructure) start.getStructure()).group(), start.getChunkPos());
            if (!state.isBeaten()) {
                states.placed(state, pos);
            }
        }
    }

    private LairKeeper() {
    }
}
