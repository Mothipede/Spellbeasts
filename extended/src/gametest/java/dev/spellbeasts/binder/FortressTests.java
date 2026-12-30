package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.boss.Arena;
import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.BossType;
import dev.spellbeasts.test.Fixtures;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Goes through each fortress to the end. The world of these tests makes no structures by itself, so they ask the game's own
 * code where one would stand and then for its blocks, chunk by chunk. {@link FortressPictures} does the same in a normal world.
 */
public final class FortressTests {
    private static final BlockPos SEARCH_FROM = new BlockPos(3000, 0, 3000);
    private static final int SEARCH_RADIUS = 60;
    /** Creatures of new chunks appear a little later than the blocks. */
    private static final int SETTLING = 40;

    /** Those that stand in the normal world, of which these tests have none. */
    static final Set<Fortress> OUTSIDE_THE_BOOKWILD = Set.of(Fortress.NINE_SWORDS, Fortress.SLOW_WINTER);

    @GameTest(maxTicks = 4000)
    public void oldCinder(GameTestHelper helper) {
        visit(helper, Fortress.OLD_CINDER);
    }

    @GameTest(maxTicks = 4000)
    public void grandmotherShell(GameTestHelper helper) {
        visit(helper, Fortress.GRANDMOTHER_SHELL);
    }

    @GameTest(maxTicks = 4000)
    public void theQuietOne(GameTestHelper helper) {
        visit(helper, Fortress.THE_QUIET_ONE);
    }

    @GameTest(maxTicks = 4000)
    public void longThunder(GameTestHelper helper) {
        visit(helper, Fortress.LONG_THUNDER);
    }

    @GameTest(maxTicks = 4000)
    public void fatherFathom(GameTestHelper helper) {
        visit(helper, Fortress.FATHER_FATHOM);
    }

    /** The nearest fortress, or null if there is none nearby. The same search as that of {@code /locate}. */
    private static @Nullable StructureStart find(ServerLevel wild, Fortress fortress, BlockPos from, int radius) {
        Structure wanted = wild.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Spellbeasts.id(fortress.id() + "_fortress"));
        StructureSet set = wild.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getValue(Spellbeasts.id("fortresses"));
        RandomSpreadStructurePlacement spread = (RandomSpreadStructurePlacement) set.placement();
        ChunkGeneratorStructureState state = wild.getChunkSource().getGeneratorState();
        Climate.Sampler climate = state.randomState().createClimateSampler(SamplerContext.builder().enableCaches().build());
        for (int ring = 0; ring <= radius; ring++) {
            StructureStart nearest = null;
            for (int x = -ring; x <= ring; x++) {
                for (int z = -ring; z <= ring; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != ring) {
                        continue;
                    }
                    ChunkPos chunk = spread.getPotentialStructureChunk(state.getLevelSeed(),
                            (from.getX() >> 4) + x * spread.spacing(), (from.getZ() >> 4) + z * spread.spacing());
                    StructureStart start = set.tryGenerateStartInChunk(wild.getChunkSource().getGenerator(), wild.registryAccess(), state,
                            chunk, wild, wild.getStructureTemplateManager(), wild.dimension(), climate);
                    if (start != null && start.getStructure() == wanted && (nearest == null || distance(start, from) < distance(nearest, from))) {
                        nearest = start;
                    }
                }
            }
            if (nearest != null) {
                return nearest;
            }
        }
        return null;
    }

    private static int distance(StructureStart start, BlockPos from) {
        return (int) Math.sqrt(start.getChunkPos().getWorldPosition().distSqr(from));
    }
    private static void visit(GameTestHelper helper, Fortress fortress) {
        ServerLevel wild = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION);
        BossType<?> boss = Fortresses.boss(fortress);
        if (boss == null) {
            helper.assertTrue(find(wild, fortress, SEARCH_FROM, 5) == null, "A fortress without a boss");
            helper.succeed();
            return;
        }
        long time = System.nanoTime();
        StructureStart start = find(wild, fortress, SEARCH_FROM, SEARCH_RADIUS);
        helper.assertTrue(start != null, "/locate finds no fortress");
        List<StructurePiece> pieces = start.getPieces();
        System.out.println("FORTRESS " + fortress.id() + " " + distance(start, SEARCH_FROM)
                + " blocks away, found in " + (System.nanoTime() - time) / 1000000 + " ms, at " + pieces.getFirst().getBoundingBox());
        checkPlan(helper, start);

        BoundingBox box = start.getBoundingBox().inflatedBy(16);
        time = System.nanoTime();
        load(wild, box, true);
        box.intersectingChunks().forEach(chunk -> wild.getChunk(chunk.x(), chunk.z()));
        start.getBoundingBox().intersectingChunks().forEach(chunk -> start.placeInChunk(wild, wild.structureManager(),
                wild.getChunkSource().getGenerator(), wild.getRandom(), new BoundingBox(chunk.getMinBlockX(), wild.getMinY(), chunk.getMinBlockZ(),
                        chunk.getMaxBlockX(), wild.getMaxY(), chunk.getMaxBlockZ()), chunk));
        System.out.println("FORTRESS made in " + (System.nanoTime() - time) / 1000000 + " ms with its surroundings");

        Arena arena = ((ArenaPiece) pieces.getLast()).arena();
        assertNothing(helper, wrongWay(wild, pieces));
        checkBarrels(helper, wild, pieces);
        if (fortress == Fortress.LONG_THUNDER) {
            checkPit(helper, wild, arena.bounds());
        }
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        helper.runAfterDelay(SETTLING, () -> {
            assertNothing(helper, wrongPeople(wild, fortress, pieces));
            Keymaster keymaster = in(wild, start.getBoundingBox(), Keymaster.class).getFirst();
            // First, because only somebody in the same world can beat him.
            player.teleportTo(wild, arena.lectern().getX() + 0.5, arena.lectern().getY(), arena.lectern().getZ() + 2.5, Set.of(), 180, 0, true);
            keymaster.hurtServer(wild, Fixtures.deadlyBlow(player), Float.MAX_VALUE);
            ItemStack key = in(wild, start.getBoundingBox(), ItemEntity.class).stream().map(ItemEntity::getItem)
                    .filter(stack -> stack.is(boss.key())).findFirst().orElseThrow(() -> helper.assertionException("He dropped no key"));
            player.setItemInHand(InteractionHand.MAIN_HAND, key);
            player.gameMode.useItemOn(player, wild, key, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(arena.lectern()), Direction.UP, arena.lectern(), false));
            ArenaLecternBlockEntity lectern = (ArenaLecternBlockEntity) wild.getBlockEntity(arena.lectern());
            helper.assertTrue(lectern.boss() != null, "His key doesn't wake the boss");
            lectern.boss().discard();
            Fixtures.leave(player);
        });
        helper.runAfterDelay(SETTLING + 5, () -> {
            in(wild, box, Entity.class).forEach(Entity::discard);
            load(wild, box, false);
            helper.succeed();
        });
    }

    private static void assertNothing(GameTestHelper helper, @Nullable String wrong) {
        if (wrong != null) {
            throw helper.assertionException(wrong);
        }
    }

    static void load(ServerLevel level, BoundingBox box, boolean awake) {
        box.intersectingChunks().forEach(chunk -> level.setChunkForced(chunk.x(), chunk.z(), awake));
    }

    private static <T extends Entity> List<T> in(ServerLevel level, BoundingBox box, Class<T> type) {
        return level.getEntitiesOfClass(type, AABB.of(box));
    }

    /** The parts and their order, that none runs into another, that the game would load all of it, and that saving loses nothing. */
    private static void checkPlan(GameTestHelper helper, StructureStart start) {
        List<StructurePiece> pieces = start.getPieces();
        long rooms = pieces.stream().filter(RoomPiece.class::isInstance).count();
        helper.assertTrue(rooms >= 4 && rooms <= 6 && pieces.size() == rooms + 3, "The parts are " + pieces);
        helper.assertTrue(pieces.getFirst() instanceof GatePiece && pieces.get(pieces.size() - 2) instanceof KeyHallPiece
                && pieces.getLast() instanceof ArenaPiece, "The order is " + pieces);
        for (int i = 0; i < pieces.size(); i++) {
            for (int j = 0; j < i; j++) {
                BoundingBox earlier = pieces.get(j) instanceof GatePiece gate ? gate.walls() : pieces.get(j).getBoundingBox();
                helper.assertFalse(pieces.get(i).getBoundingBox().intersects(earlier), "Part " + i + " runs into part " + j);
            }
            helper.assertTrue(pieces.get(i).getBoundingBox().intersectingChunks()
                    .allMatch(chunk -> chunk.getChessboardDistance(start.getChunkPos()) <= 8), "Part " + i + " is too far away");
        }
        var context = StructurePieceSerializationContext.fromLevel(helper.getLevel());
        for (StructurePiece piece : pieces) {
            CompoundTag saved = piece.createTag(context);
            helper.assertValueEqual(piece.getType().load(context, saved).createTag(context), saved, "a part after a restart");
        }
    }

    /**
     * Everywhere one gets from here without a door or a tool.
     *
     * @param jumps whether steps as high as a block are allowed. Otherwise only stairs lead up and down
     */
    private static Set<BlockPos> walk(ServerLevel level, BlockPos from, boolean jumps, BoundingBox within) {
        Set<BlockPos> seen = new HashSet<>(Set.of(from));
        ArrayDeque<BlockPos> open = new ArrayDeque<>(seen);
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos next = at.relative(side);
                BlockPos found = null;
                if (canStand(level, next)) {
                    found = next;
                } else if (canStand(level, next.above()) && isFree(level, at.above(2)) && (jumps || isStairs(level, next))) {
                    found = next.above();
                } else if (canStand(level, next.below()) && isFree(level, next.above()) && (jumps || isStairs(level, at.below()))) {
                    found = next.below();
                }
                if (found != null && within.isInside(found) && seen.add(found)) {
                    open.add(found);
                }
            }
        }
        return seen;
    }

    private static boolean isStairs(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof StairBlock;
    }

    private static boolean isFree(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    private static boolean canStand(ServerLevel level, BlockPos pos) {
        return isFree(level, pos) && isFree(level, pos.above()) && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty();
    }

    /** What keeps one from walking from the land outside to the lectern and into every part, or null. */
    static @Nullable String wrongWay(ServerLevel wild, List<StructurePiece> pieces) {
        BoundingBox box = StructurePiece.createBoundingBox(pieces.stream()).inflatedBy(16);
        GatePiece gate = (GatePiece) pieces.getFirst();
        Arena arena = ((ArenaPiece) pieces.getLast()).arena();
        if (!(wild.getBlockEntity(arena.lectern()) instanceof ArenaLecternBlockEntity)) {
            return "No lectern in the arena";
        }
        int ground = gate.getBoundingBox().getYSpan() - 7;
        // Three wide and four high.
        // The arch at the top rounds off its corners.
        if (!isFree(wild, gate.world(4, ground + 3, GatePiece.YARD))
                || !BlockPos.betweenClosedStream(gate.world(3, ground, GatePiece.YARD), gate.world(5, ground + 2, GatePiece.YARD)).allMatch(pos -> isFree(wild, pos))) {
            return "Something lies in the door of the hut";
        }
        BlockPos yard = gate.world(4, ground, 0);
        // Backwards, because up is the hard way.
        Set<BlockPos> way = walk(wild, arena.lectern().relative(arena.door()), false, box);
        if (!way.contains(yard)) {
            return "One can't walk between the yard at " + yard + " and the lectern at " + arena.lectern();
        }
        for (StructurePiece piece : pieces) {
            if (way.stream().noneMatch(piece.getBoundingBox()::isInside)) {
                return "One can't get into " + piece.getBoundingBox();
            }
        }
        boolean isOpen = walk(wild, yard, true, box).stream()
                .anyMatch(pos -> pos.distManhattan(yard) > 14 && !gate.getBoundingBox().isInside(pos) && wild.canSeeSky(pos));
        return isOpen ? null : "The yard at " + yard + " is cut off from the land";
    }
    /**
     * What is wrong with the people in the rooms and the hall, or null. Shared with the pictures, which look again after a
     * restart. Binders may visit the next room, so they count where their home is.
     */
    static @Nullable String wrongPeople(ServerLevel wild, Fortress fortress, List<StructurePiece> pieces) {
        BoundingBox all = StructurePiece.createBoundingBox(pieces.stream());
        List<Binder> everybody = in(wild, all, Binder.class);
        if (!everybody.stream().allMatch(binder -> binder.isPersistenceRequired() && binder.hasHome())) {
            return "These should live here: " + everybody;
        }
        for (StructurePiece piece : pieces) {
            List<Binder> binders = everybody.stream().filter(binder -> piece.getBoundingBox().isInside(binder.getHomePosition())).toList();
            if (piece instanceof KeyHallPiece
                    && !(binders.size() == 1 && binders.getFirst() instanceof FortressKeymaster keymaster && keymaster.fortress() == fortress)) {
                return "In the Key Hall live " + binders;
            }
            if (piece instanceof RoomPiece room) {
                List<BeastEntity> captives = in(wild, piece.getBoundingBox(), BeastEntity.class);
                boolean isShutIn = captives.stream().allMatch(beast -> beast.isNoAi() && beast.isPermanentlyInvulnerable() && beast.beastLevel() == 6);
                int living = room.kind() == RoomPiece.Kind.CELLS || room.kind() == RoomPiece.Kind.STORE ? 1 : 2;
                if (binders.size() != living || !isShutIn || captives.size() != (room.kind() == RoomPiece.Kind.CELLS ? 2 : 0)) {
                    return "In the " + room.kind() + " live " + binders + " and " + captives;
                }
            }
        }
        return null;
    }

    /** Long Thunder's clouds hang in front of dark walls, from the floor up to the turf. */
    private static void checkPit(GameTestHelper helper, ServerLevel wild, BoundingBox arena) {
        BoundingBox pit = new BoundingBox(arena.minX(), arena.minY() + 1, arena.minZ(), arena.maxX(), wild.getMaxY(), arena.maxZ());
        helper.assertValueEqual(find(wild, pit, ArenaPiece::isPaleGround), List.of(), "pale walls of the pit");
        BoundingBox sky = new BoundingBox(arena.minX() + 1, arena.maxY() + 1, arena.minZ() + 1, arena.maxX() - 1, wild.getMaxY(), arena.maxZ() - 1);
        helper.assertValueEqual(find(wild, sky, state -> !state.isAir()), List.of(), "what hangs over the arena");
        // Four sides of 30, at least a few blocks high.
        helper.assertTrue(find(wild, pit, state -> state.is(Fortress.LONG_THUNDER.wall)).size() > 4 * 30 * 5, "The pit has dark walls");
    }

    /** Each barrel that opens upwards has something in it. */
    private static void checkBarrels(GameTestHelper helper, ServerLevel wild, List<StructurePiece> pieces) {
        int barrels = 0;
        for (StructurePiece piece : pieces) {
            for (BlockPos pos : find(wild, piece.getBoundingBox(), state -> state.is(Blocks.BARREL) && state.getValue(BarrelBlock.FACING) == Direction.UP)) {
                BarrelBlockEntity barrel = (BarrelBlockEntity) wild.getBlockEntity(pos);
                barrel.unpackLootTable(null);
                helper.assertFalse(barrel.isEmpty(), "Nothing is in the barrel at " + pos);
                barrels++;
            }
        }
        helper.assertTrue(barrels >= 2, "Only " + barrels + " barrels");
    }

    private static List<BlockPos> find(ServerLevel level, BoundingBox box, Predicate<BlockState> what) {
        return BlockPos.betweenClosedStream(box).filter(pos -> what.test(level.getBlockState(pos))).map(BlockPos::immutable).toList();
    }

    /** How far a traveller has to go, from many places. */
    @GameTest(maxTicks = 4000)
    public void fortressesAreNeitherRareNorEverywhere(GameTestHelper helper) {
        ServerLevel wild = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION);
        for (Fortress fortress : Fortress.values()) {
            if (Fortresses.boss(fortress) == null || OUTSIDE_THE_BOOKWILD.contains(fortress)) {
                continue;
            }
            int sum = 0;
            int places = 8;
            StringBuilder all = new StringBuilder();
            for (int i = 0; i < places; i++) {
                BlockPos from = new BlockPos(-20000 + i * 4000, 0, -20000);
                StructureStart start = find(wild, fortress, from, SEARCH_RADIUS);
                helper.assertTrue(start != null, "No " + fortress.id() + " near " + from);
                int distance = distance(start, from);
                sum += distance;
                all.append(' ').append(distance);
            }
            System.out.println("FORTRESS distances to the next " + fortress.id() + ":" + all);
            helper.assertTrue(sum / places > 200 && sum / places < 1500, fortress.id() + " is " + sum / places + " blocks away on average");
        }
        helper.succeed();
    }

    /** While a world is being made, a piece may only touch the chunk it is asked for. */
    @GameTest(maxTicks = 200)
    public void piecesStayInTheChunkTheyAreGiven(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos door = new BlockPos(37012, 100, 4);
        ChunkPos chunk = ChunkPos.containing(door);
        BoundingBox around = new BoundingBox(chunk.getMinBlockX() - 16, 60, chunk.getMinBlockZ() - 16, chunk.getMaxBlockX() + 16, 125, chunk.getMaxBlockZ() + 16);
        load(level, around, true);
        BoundingBox given = new BoundingBox(chunk.getMinBlockX(), level.getMinY(), chunk.getMinBlockZ(), chunk.getMaxBlockX(), level.getMaxY(), chunk.getMaxBlockZ());
        helper.runAfterDelay(20, () -> {
            for (Direction ahead : Direction.Plane.HORIZONTAL) {
                List<StructurePiece> pieces = new ArrayList<>(List.of(new GatePiece(Fortress.OLD_CINDER, door, ahead, 4),
                        new ArenaPiece(Fortress.OLD_CINDER, Arena.behind(Fortresses.boss(Fortress.OLD_CINDER), door, ahead)),
                        new ArenaPiece(Fortress.LONG_THUNDER, Arena.behind(Fortresses.boss(Fortress.LONG_THUNDER), door, ahead))));
                for (RoomPiece.Kind kind : RoomPiece.Kind.values()) {
                    pieces.add(new RoomPiece(Fortress.OLD_CINDER, kind, door, ahead, ahead.getClockWise()));
                }
                for (StructurePiece piece : pieces) {
                    piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), given, chunk, door);
                    helper.assertFalse(find(level, around, state -> !state.isAir()).isEmpty(), "Nothing was built");
                    helper.assertTrue(find(level, around, state -> !state.isAir()).stream().allMatch(given::isInside), "Built outside its chunk: " + piece);
                }
            }
            find(level, around, state -> !state.isAir()).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16));
            in(level, around, Entity.class).forEach(Entity::discard);
            load(level, around, false);
            helper.succeed();
        });
    }
}
