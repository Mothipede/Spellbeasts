package dev.spellbeasts.lair;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.test.Fixtures;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Every lair there is, without a line for each: a new {@link LairDesign} is tested as soon as it is registered. */
public final class LairTests {
    private static final int GROUND = 100;
    private static final int MARGIN = 4;

    /** The data of a structure is only read when a world starts, and a mistake in it leaves the structure out. */
    @GameTest
    public void dataFitsTheCode(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (LairDesign design : Lairs.all()) {
            String name = "lair_" + design.group().getSerializedName();
            Structure structure = registries.lookupOrThrow(Registries.STRUCTURE).getValue(Spellbeasts.id(name));
            helper.assertTrue(structure instanceof LairStructure lair && lair.group() == design.group() && lair.biomes().size() > 0,
                    name + " is missing, of another group or has no biomes");
            helper.assertTrue(registries.lookupOrThrow(Registries.STRUCTURE_SET).stream().anyMatch(set ->
                    set.structures().stream().anyMatch(entry -> entry.structure().value() == structure)), "Nothing places " + name);
            helper.assertTrue(registries.lookupOrThrow(Registries.STRUCTURE).wrapAsHolder(structure).is(design.group().lairs()), "No map finds " + name);
            helper.assertFalse(design.beasts().isEmpty(), "No beast for " + name);
        }
        helper.succeed();
    }

    /** Builds each lair in all four directions, and once more for every biome in which it looks different. */
    @GameTest(maxTicks = 6000)
    public void everyLairIsWhole(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var sequence = helper.startSequence();
        int number = 0;
        for (LairDesign design : Lairs.all()) {
            List<Built> lairs = new ArrayList<>();
            for (Direction ahead : Direction.Plane.HORIZONTAL) {
                lairs.add(new Built(level, design, new BlockPos(60007 + 400 * number, GROUND, 5 + 400 * ahead.get2DDataValue()), ahead));
            }
            Set<Object> looks = new HashSet<>();
            for (Holder<Biome> biome : lairs.getFirst().structure().biomes()) {
                if (looks.add(new Built(level, design, BlockPos.ZERO, Direction.EAST, biome).look()) && looks.size() > 1) {
                    lairs.add(new Built(level, design, new BlockPos(60007 + 400 * number, GROUND, 1605 + 400 * looks.size()), Direction.EAST, biome));
                }
            }
            for (Built lair : lairs) {
                sequence.thenExecute(() -> lair.keepLoaded(true))
                        .thenWaitUntil(() -> Fixtures.assertInTime(helper, lair.isLoaded(), "The land isn't there yet"))
                        .thenExecute(() -> check(helper, lair))
                        .thenExecute(() -> lair.keepLoaded(false));
            }
            number++;
        }
        sequence.thenSucceed();
    }

    private static void check(GameTestHelper helper, Built lair) {
        String name = lair.design.id() + " " + lair.ahead + " in " + lair.biome.getRegisteredName() + ": ";
        ServerLevel level = lair.level;
        // At once and chunk by chunk, the way the world does it, has to give the same.
        lair.land();
        lair.build(List.of(lair.land));
        Map<BlockPos, BlockState> whole = new HashMap<>();
        for (BlockPos pos : blocks(lair.land)) {
            whole.put(pos.immutable(), level.getBlockState(pos));
        }
        lair.land();
        lair.build(lair.land.intersectingChunks().map(chunk -> new BoundingBox(chunk.getMinBlockX(), lair.land.minY(), chunk.getMinBlockZ(),
                chunk.getMaxBlockX(), lair.land.maxY(), chunk.getMaxBlockZ())).toList());
        whole.forEach((pos, state) -> helper.assertValueEqual(level.getBlockState(pos), state, name + "built in chunks, at " + pos));

        nothingFloats(helper, level, name, lair.land);
        BlockPos entrance = Lairs.entrance(lair.start());
        BlockPos home = lair.home();
        for (BlockPos pos : BlockPos.betweenClosed(home.offset(-2, 0, -2), home.offset(2, 2, 2))) {
            helper.assertTrue(isOpen(level, pos), name + "no room for a beast at " + pos);
        }
        Set<BlockPos> reached = walk(level, lair.land, entrance);
        helper.assertTrue(reached.contains(home), name + "no way from " + entrance + " to the beast at " + home + ", only " + reached.size() + " places");
        List<BlockPos> stores = BlockPos.betweenClosedStream(lair.land).map(BlockPos::immutable)
                .filter(pos -> level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity container && container.getLootTable() != null).toList();
        helper.assertFalse(stores.isEmpty(), name + "nothing to find in it");
        for (BlockPos store : stores) {
            helper.assertTrue(reached.stream().anyMatch(pos -> pos.distSqr(store) <= 9), name + "no way to the chest at " + store);
        }
        for (LairPiece piece : lair.pieces) {
            var context = StructurePieceSerializationContext.fromLevel(level);
            var saved = piece.createTag(context);
            helper.assertValueEqual(piece.getType().load(context, saved).createTag(context), saved, name + "after a restart");
        }
    }

    /** Caves, water or lava may lie right behind every wall of the temple, so none of its rooms may touch the land. */
    @GameTest(maxTicks = 1200)
    public void theTempleIsClosedOnAllSides(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Built lair = new Built(level, Lairs.designs(BeastGroup.DESERT).getFirst(), new BlockPos(56005, GROUND, 5), Direction.EAST);
        helper.startSequence()
                .thenExecute(() -> lair.keepLoaded(true))
                .thenWaitUntil(() -> Fixtures.assertInTime(helper, lair.isLoaded(), "The land isn't there yet"))
                .thenExecute(() -> {
                    lair.land();
                    lair.build(List.of(lair.land));
                    for (BlockPos pos : blocks(lair.land)) {
                        // The land is stone, which the temple never uses. Further up are the open stairs.
                        if (pos.getY() < GROUND - 3 && isOpen(level, pos)) {
                            for (Direction side : Direction.values()) {
                                helper.assertFalse(level.getBlockState(pos.relative(side)).is(Blocks.STONE), "The land shows at " + pos.relative(side));
                            }
                        }
                    }
                    lair.keepLoaded(false);
                })
                .thenSucceed();
    }

    /** From the first visit to the win. */
    @GameTest(maxTicks = 1200)
    public void theBeastMovesInAndTheWallsHoldUntilItIsBeaten(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LairDesign design = Lairs.designs(BeastGroup.DESERT).getFirst();
        Built lair = new Built(level, design, new BlockPos(58005, GROUND, 5), Direction.SOUTH);
        ServerPlayer[] player = new ServerPlayer[1];
        BeastEntity[] first = new BeastEntity[1];
        int[] waited = {0};
        BlockPos home = lair.home();
        // In the floor, so that it is a wall of the lair for certain.
        BlockPos wall = home.below();
        BlockPos own = home.offset(3, 0, 0);
        helper.startSequence()
                .thenExecute(() -> lair.keepLoaded(true))
                .thenWaitUntil(() -> Fixtures.assertInTime(helper, lair.isLoaded(), "The land isn't there yet"))
                .thenExecute(() -> {
                    lair.land();
                    lair.build(List.of(lair.land));
                    lair.enter();
                    player[0] = Fixtures.player(level, Vec3.atBottomCenterOf(home.offset(0, 0, -5)), new GameProfile(UUID.randomUUID(), "tester"));
                    player[0].setPermanentlyInvulnerable(true);
                })
                .thenWaitUntil(() -> {
                    helper.assertValueEqual(lair.beasts().size(), 1, "beasts at home");
                    first[0] = lair.beasts().getFirst();
                })
                .thenExecute(() -> {
                    helper.assertTrue(first[0].beastType().group() == BeastGroup.DESERT && first[0].hasHome() && first[0].isPersistenceRequired(), "It should live here");
                    helper.assertFalse(Lairs.isBeaten(level, lair.start()), "It isn't beaten yet");
                    helper.assertFalse(player[0].gameMode.destroyBlock(wall), "The walls should hold");
                    List<BlockPos> exploded = new ArrayList<>(List.of(wall, home.above(40)));
                    LairKeeper.spare(level, exploded);
                    helper.assertValueEqual(exploded, List.of(home.above(40)), "what an explosion breaks");
                    level.setBlockAndUpdate(own, Blocks.STONE.defaultBlockState());
                    helper.assertFalse(player[0].gameMode.destroyBlock(own), "Stone that nobody placed should hold too");
                    LairKeeper.placed(level, own);
                    helper.assertTrue(player[0].gameMode.destroyBlock(own), "One's own blocks can be taken away");
                    // Lost without a fight.
                    first[0].remove(Entity.RemovalReason.KILLED);
                })
                .thenWaitUntil(() -> helper.assertTrue(lair.beasts().size() == 1 && lair.beasts().getFirst() != first[0], "Another one of its kind should come"))
                .thenExecute(() -> {
                    helper.assertTrue(lair.beasts().getFirst().beastType() == first[0].beastType(), "It should be of the same kind");
                    Fixtures.kill(player[0], lair.beasts().getFirst());
                    helper.assertTrue(Lairs.isBeaten(level, lair.start()), "Now it is beaten");
                    helper.assertTrue(player[0].gameMode.destroyBlock(wall), "The walls don't hold any more");
                })
                .thenWaitUntil(() -> helper.assertTrue(++waited[0] > 60, "Waiting"))
                .thenExecute(() -> {
                    helper.assertTrue(lair.beasts().stream().noneMatch(Entity::isAlive), "A beaten lair stays empty");
                    Fixtures.leave(player[0]);
                    lair.keepLoaded(false);
                })
                .thenSucceed();
    }

    /** Every beast has to get at somebody who stands in its room: some need the sky, water or a long run. Only with {@code -Pbase}. */
    @GameTest(maxTicks = 30000)
    public void everyBeastFightsInItsLair(GameTestHelper helper) {
        if (SpellbeastsConfig.isExtended()) {
            // There they sleep by day.
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        var sequence = helper.startSequence();
        int number = 0;
        for (LairDesign design : Lairs.all()) {
            Built lair = new Built(level, design, new BlockPos(64007 + 400 * number++, GROUND, 5), Direction.SOUTH);
            sequence.thenExecute(() -> lair.keepLoaded(true))
                    .thenWaitUntil(() -> Fixtures.assertInTime(helper, lair.isLoaded(), "The land isn't there yet"))
                    .thenExecute(() -> {
                        lair.land();
                        lair.build(List.of(lair.land));
                    });
            for (BeastType<?> type : design.beasts()) {
                ServerPlayer[] player = new ServerPlayer[1];
                BeastEntity[] beast = new BeastEntity[1];
                Set<String> attacks = new TreeSet<>();
                int[] ticks = {0};
                double[] furthest = {0};
                sequence.thenExecute(() -> {
                    BlockPos home = lair.home();
                    BlockPos place = walk(level, lair.land, Lairs.entrance(lair.start())).stream()
                            .filter(pos -> level.getFluidState(pos).isEmpty() && Math.abs(pos.getY() - home.getY()) < 4
                                    // With room to move, not in a corner behind a pillar.
                                    && BlockPos.betweenClosedStream(pos.offset(-1, 0, -1), pos.offset(1, 2, 1)).allMatch(near -> isOpen(level, near)))
                            .min(Comparator.comparingDouble(pos -> Math.abs(Math.sqrt(pos.distSqr(home)) - 9)
                                    // Under the sky, if there is any.
                                    + (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) > pos.getY() ? 3 : 0))).orElseThrow();
                    player[0] = Fixtures.player(level, Vec3.atBottomCenterOf(place), new GameProfile(UUID.randomUUID(), "tester"));
                    // Beasts leave alone whoever can't be hurt.
                    player[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                    beast[0] = type.entity().create(level, EntitySpawnReason.STRUCTURE);
                    beast[0].snapTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0, 0);
                    beast[0].finalizeSpawn(level, level.getCurrentDifficultyAt(home), EntitySpawnReason.REINFORCEMENT, null);
                    beast[0].liveInDen(home, lair.pieces.stream().filter(piece -> piece.home() != null).findFirst().orElseThrow().homeRadius());
                    level.addFreshEntity(beast[0]);
                }).thenWaitUntil(() -> {
                    player[0].setHealth(player[0].getMaxHealth());
                    if (beast[0].currentAttack() != null) {
                        attacks.add(beast[0].currentAttack().name());
                    }
                    furthest[0] = Math.max(furthest[0], Math.sqrt(beast[0].blockPosition().distSqr(lair.home())));
                    helper.assertTrue(++ticks[0] > 600, "Watching");
                }).thenExecute(() -> {
                    Spellbeasts.LOGGER.info("LAIRS {} in {}: {}, up to {} blocks from home, now at {}, player at {}", type.id(), design.id(), attacks, (int) furthest[0],
                            beast[0].position().subtract(Vec3.atBottomCenterOf(lair.home())), player[0].position().subtract(Vec3.atBottomCenterOf(lair.home())));
                    helper.assertTrue(beast[0].isAlive() && !attacks.isEmpty(), type.id() + " doesn't fight in " + design.id());
                    beast[0].discard();
                    Fixtures.leave(player[0]);
                });
            }
            sequence.thenExecute(() -> lair.keepLoaded(false));
        }
        sequence.thenSucceed();
    }

    /** A lair that stands in the test world. */
    private static final class Built {
        private final ServerLevel level;
        private final LairDesign design;
        private final Direction ahead;
        private final BlockPos door;
        private final Holder<Biome> biome;
        private final List<LairPiece> pieces;
        private final BoundingBox land;

        Built(ServerLevel level, LairDesign design, BlockPos door, Direction ahead) {
            this(level, design, door, ahead, null);
        }

        /** @param biome null for any of its own */
        Built(ServerLevel level, LairDesign design, BlockPos door, Direction ahead, @Nullable Holder<Biome> biome) {
            this.level = level;
            this.design = design;
            this.ahead = ahead;
            this.door = door;
            this.biome = biome == null ? structure().biomes().get(0) : biome;
            pieces = design.pieces(door, ahead, this.biome);
            land = StructurePiece.createBoundingBox(pieces.stream().map(StructurePiece.class::cast)).inflatedBy(MARGIN);
        }

        private Structure structure() {
            return level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Spellbeasts.id("lair_" + design.group().getSerializedName()));
        }

        /** Everything that is saved about it. */
        Object look() {
            var context = StructurePieceSerializationContext.fromLevel(level);
            return pieces.stream().map(piece -> piece.createTag(context)).toList();
        }

        StructureStart start() {
            return new StructureStart(structure(), ChunkPos.containing(door), 0, new PiecesContainer(List.copyOf(pieces)));
        }

        BlockPos home() {
            return pieces.stream().filter(piece -> piece.home() != null).map(piece -> piece.inWorld(piece.home())).findFirst().orElseThrow();
        }

        List<BeastEntity> beasts() {
            return level.getEntitiesOfClass(BeastEntity.class, AABB.of(land));
        }

        void keepLoaded(boolean loaded) {
            land.intersectingChunks().forEach(chunk -> level.setChunkForced(chunk.x(), chunk.z(), loaded));
        }

        boolean isLoaded() {
            return land.intersectingChunks().allMatch(chunk -> level.areEntitiesLoaded(chunk.pack()));
        }

        /** As if the world had made it here. */
        void enter() {
            StructureStart start = start();
            level.getChunk(door).setStartForStructure(structure(), start);
            start.getBoundingBox().intersectingChunks().forEach(chunk ->
                    level.getChunk(chunk.x(), chunk.z()).addReferenceForStructure(structure(), start.getChunkPos().pack()));
        }

        /**
         * A gentle slope around the door. For caves and the Nether solid rock with a big cave in front of the door, and for the
         * water a sea of 12 blocks up to the door.
         */
        void land() {
            level.getEntitiesOfClass(Entity.class, AABB.of(land), entity -> !(entity instanceof ServerPlayer)).forEach(Entity::discard);
            boolean isBelow = design.group() == BeastGroup.CAVES || design.group() == BeastGroup.DEEP_CAVES || design.group() == BeastGroup.NETHER;
            boolean isSea = design.group() == BeastGroup.WATER;
            Direction right = LairPiece.right(ahead);
            for (BlockPos pos : blocks(land)) {
                BlockPos from = pos.subtract(door);
                int in = from.getX() * ahead.getStepX() + from.getZ() * ahead.getStepZ();
                int across = from.getX() * right.getStepX() + from.getZ() * right.getStepZ();
                boolean isRock = isBelow ? from.getY() < 0 || in >= 0 || from.getY() > 9 || Math.abs(across) > 14
                        : from.getY() < (isSea ? -12 : Math.clamp(Math.floorDiv(across, 9), -2, 2));
                Block block = isRock ? Blocks.STONE : isSea && from.getY() < 0 ? Blocks.WATER : Blocks.AIR;
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }

        void build(List<BoundingBox> chunks) {
            for (BoundingBox chunk : chunks) {
                for (LairPiece piece : pieces) {
                    if (piece.getBoundingBox().intersects(chunk)) {
                        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), chunk,
                                ChunkPos.containing(chunk.getCenter()), door);
                    }
                }
            }
        }
    }

    private static Iterable<BlockPos> blocks(BoundingBox box) {
        return BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    private static boolean isOpen(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** All places that somebody can get to on foot, or swimming. */
    private static Set<BlockPos> walk(ServerLevel level, BoundingBox land, BlockPos from) {
        Set<BlockPos> reached = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        for (int up = -2; up <= 3 && open.isEmpty(); up++) {
            if (canStand(level, from.above(up))) {
                open.add(from.above(up));
            }
        }
        reached.addAll(open);
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            for (Direction side : Direction.values()) {
                for (int up = side.getAxis().isVertical() ? 0 : 1; up >= (side.getAxis().isVertical() ? 0 : -3); up--) {
                    BlockPos next = at.relative(side).above(up);
                    if (!land.isInside(next) || up < 0 && !isOpen(level, at.relative(side).above(up + 2))) {
                        break;
                    }
                    if (canStand(level, next) && (up < 1 || isOpen(level, at.above(2)))) {
                        if (reached.add(next)) {
                            open.add(next);
                        }
                        break;
                    }
                }
            }
        }
        return reached;
    }

    /** In water one can be anywhere. Stairs and slabs are stood on from the block above, which is near enough. */
    private static boolean canStand(ServerLevel level, BlockPos pos) {
        return isOpen(level, pos) && isOpen(level, pos.above()) && (!isOpen(level, pos.below()) || !level.getFluidState(pos).isEmpty()
                || level.getBlockState(pos).is(net.minecraft.tags.BlockTags.CLIMBABLE));
    }

    /** Everything has to touch something that touches the ground, if only at a corner. */
    private static void nothingFloats(GameTestHelper helper, ServerLevel level, String name, BoundingBox around) {
        Set<BlockPos> held = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        BlockPos start = new BlockPos(around.minX(), around.minY(), around.minZ());
        held.add(start);
        open.add(start);
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            for (BlockPos next : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (around.isInside(next) && isThing(level, next) && held.add(next.immutable())) {
                    open.add(next.immutable());
                }
            }
        }
        for (BlockPos pos : blocks(around)) {
            helper.assertTrue(!isThing(level, pos) || held.contains(pos), name + level.getBlockState(pos) + " floats at " + pos);
        }
    }

    private static boolean isThing(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && !state.liquid();
    }
}
