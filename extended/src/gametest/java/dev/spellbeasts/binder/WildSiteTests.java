package dev.spellbeasts.binder;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bestiary.Bestiary;
import dev.spellbeasts.bestiary.WildFinds;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.CaveSpores;
import dev.spellbeasts.lair.LairTests;
import dev.spellbeasts.places.PlaceTests;
import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The ruins with their dungeons and the open arenas of the Bookwild, each built on level earth. */
public final class WildSiteTests {
    private static final BlockPos RUIN = new BlockPos(47001, 80, 1);
    private static final BlockPos ARENA = new BlockPos(48001, 80, 1);
    private static final BlockPos TEMPLE = new BlockPos(49001, 80, 1);
    /** Ticks until the land is loaded. */
    private static final int LOADING = 20;
    private static final int RUIN_MIDDLE = ArchivistRuin.SIZE / 2;
    private static final int ARENA_MIDDLE = WildArenaPiece.SIZE / 2;

    @GameTest(maxTicks = 400)
    public void chapelLeadsToItsPeopleAndOutAgain(GameTestHelper helper) {
        checkDungeon(helper, RUIN, new ChapelRuin(RUIN, Direction.EAST), -22, 12, 3, 6);
    }

    @GameTest(maxTicks = 400)
    public void observatoryLeadsToItsPeopleAndOutAgain(GameTestHelper helper) {
        BlockPos corner = RUIN.offset(0, 0, 600);
        checkDungeon(helper, corner, new ObservatoryRuin(corner, Direction.NORTH), -22, 8, 3, 6);
    }

    @GameTest(maxTicks = 400)
    public void keepLeadsToItsPeopleAndOutAgain(GameTestHelper helper) {
        BlockPos corner = RUIN.offset(0, 0, 900);
        checkDungeon(helper, corner, new KeepRuin(corner, Direction.SOUTH), -21, 12, 3, 6);
    }

    @GameTest(maxTicks = 400)
    public void hamletLeadsToItsPeopleAndOutAgain(GameTestHelper helper) {
        BlockPos corner = RUIN.offset(0, 0, 1200);
        checkDungeon(helper, corner, new HamletRuin(corner, Direction.WEST), -13, 21, 2, 4);
    }

    /** @param y with z the place of its innermost room */
    private static void checkDungeon(GameTestHelper helper, BlockPos corner, ArchivistRuin ruin, int y, int z, int chestCount, int peopleCount) {
        onLevelEarth(helper, corner, ArchivistRuin.SIZE, level -> {
            BoundingBox box = build(level, ruin);
            BlockPos gate = ruin.world(RUIN_MIDDLE, 0, 3);
            BlockPos archive = ruin.world(RUIN_MIDDLE, y, z);

            Set<BlockPos> in = LairTests.walk(level, box, gate);
            List<BlockPos> chests = BlockPos.betweenClosedStream(box).filter(pos -> level.getBlockState(pos).getBlock() instanceof ChestBlock)
                    .map(BlockPos::immutable).toList();
            helper.assertValueEqual(chests.size(), chestCount, "chests");
            for (BlockPos chest : chests) {
                helper.assertTrue(BlockPos.betweenClosedStream(chest.offset(-2, -1, -2), chest.offset(2, 0, 2)).anyMatch(in::contains), "Nobody gets to the chest at " + chest);
            }
            helper.assertTrue(in.contains(archive), "One should get from the gate down to the innermost room");
            helper.assertTrue(LairTests.walk(level, box, archive).contains(gate), "One should get from the innermost room back up to the gate");

            List<Binder> people = level.getEntitiesOfClass(Binder.class, AABB.of(box));
            helper.assertValueEqual(people.size(), peopleCount, "Archivists");
            for (Binder binder : people) {
                helper.assertTrue(binder.getY() < corner.getY() - 5, "They should hide below, not at " + binder.position());
                helper.assertTrue(in.contains(binder.blockPosition()), "Nobody gets to the Archivist at " + binder.position());
            }
        });
    }

    @GameTest(maxTicks = 400)
    public void arenaIsClearAndHasTwoWaysOut(GameTestHelper helper) {
        onLevelEarth(helper, ARENA, WildArenaPiece.SIZE, level -> {
            WildArenaPiece arena = new WildArenaPiece(ARENA, Direction.WEST);
            BoundingBox box = build(level, arena);
            for (int x = 0; x < WildArenaPiece.SIZE; x++) {
                for (int z = 0; z < WildArenaPiece.SIZE; z++) {
                    if (Math.hypot(x - ARENA_MIDDLE, z - ARENA_MIDDLE) <= WildArenaPiece.FLOOR) {
                        BlockPos floor = arena.world(x, -8, z);
                        helper.assertTrue(level.getBlockState(floor).isSolidRender(), "A hole in the floor at " + floor);
                        for (int up = 1; up <= 20; up++) {
                            helper.assertTrue(level.isEmptyBlock(floor.above(up)), "Something is in the way at " + floor.above(up));
                        }
                    }
                }
            }
            BlockPos middle = arena.world(ARENA_MIDDLE, -7, ARENA_MIDDLE);
            BlockPos gate = arena.world(ARENA_MIDDLE, 0, 2);
            helper.assertTrue(LairTests.walk(level, box, middle).contains(gate), "The stair should lead out");
            // Close the stair, and only the side that slid down is left.
            BlockPos.betweenClosed(arena.world(ARENA_MIDDLE - 5, -7, 0), arena.world(ARENA_MIDDLE + 5, 3, ARENA_MIDDLE - 20))
                    .forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
            helper.assertTrue(LairTests.walk(level, box, middle).contains(arena.world(2, 0, 2)), "The side that slid down should lead out as well");
        });
    }

    /** One chest at its foot, which holds its lore page. */
    @GameTest(maxTicks = 400)
    public void templeHasAChestAtItsFoot(GameTestHelper helper) {
        onLevelEarth(helper, TEMPLE, AltarPiece.SIZE, level -> {
            AltarPiece temple = new AltarPiece(TEMPLE, Direction.NORTH);
            BoundingBox box = build(level, temple);
            List<BlockPos> chests = BlockPos.betweenClosedStream(box).filter(pos -> level.getBlockState(pos).getBlock() instanceof ChestBlock)
                    .map(BlockPos::immutable).toList();
            helper.assertValueEqual(chests.size(), 1, "chests");
            BlockPos chest = chests.getFirst();
            helper.assertValueEqual(chest.getY(), TEMPLE.getY(), "height of the chest");
            BlockPos front = chest.relative(level.getBlockState(chest).getValue(ChestBlock.FACING));
            helper.assertTrue(level.isEmptyBlock(front) && level.isEmptyBlock(chest.above()), "Something is in the way of the chest");
        });
    }

    @GameTest(maxTicks = 600)
    public void stairsOfAllRuinsJoinInEveryDirection(GameTestHelper helper) {
        BlockPos corner = RUIN.offset(0, 0, 300);
        onLevelEarth(helper, corner, ArchivistRuin.SIZE, level -> {
            for (Direction ahead : Direction.Plane.HORIZONTAL) {
                for (var kind : ArchivistRuin.KINDS) {
                    ArchivistRuin ruin = kind.apply(corner, ahead);
                    PlaceTests.stairsJoin(helper, level, ruin.getClass().getSimpleName() + " " + ahead + ": ", build(level, ruin));
                    ground(level, corner, ArchivistRuin.SIZE);
                }
            }
        });
    }

    /** Built into the real caves: its floor is clear, the passage leads to it, and there are no spores in it. */
    @GameTest(maxTicks = 2400)
    public void caveArenasAreClearAndJoinedToTheCaves(GameTestHelper helper) {
        ServerLevel wild = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION);
        int middle = CaveArenaPiece.SIZE / 2;
        int built = 0;
        for (int i = 0; built < 5 && i < 40; i++) {
            StructureStart start = find(wild, "cave_arena", new ChunkPos(600 + 30 * i, 600));
            if (start == null) {
                continue;
            }
            built++;
            CaveArenaPiece arena = (CaveArenaPiece) start.getPieces().getFirst();
            BoundingBox box = arena.getBoundingBox();
            BoundingBox around = new BoundingBox(box.minX() - 24, box.minY(), box.minZ() - 24, box.maxX() + 24, box.maxY() + 10, box.maxZ() + 24);
            for (int x = around.minX() >> 4; x <= around.maxX() >> 4; x++) {
                for (int z = around.minZ() >> 4; z <= around.maxZ() >> 4; z++) {
                    wild.getChunk(x, z);
                }
            }
            build(wild, arena);
            for (int x = 0; x < CaveArenaPiece.SIZE; x++) {
                for (int z = 0; z < CaveArenaPiece.SIZE; z++) {
                    if (Math.hypot(x - middle, z - middle) <= RuneArena.FLOOR) {
                        BlockPos floor = arena.world(x, -6, z);
                        helper.assertTrue(wild.getBlockState(floor).isSolidRender(), "A hole in the floor at " + floor);
                        for (int up = 1; up <= 12; up++) {
                            BlockState above = wild.getBlockState(floor.above(up));
                            helper.assertTrue(above.isAir() || above.is(Blocks.LIGHT), above + " is in the way at " + floor.above(up));
                        }
                    }
                }
            }
            BlockPos center = arena.world(middle, -5, middle);
            Set<BlockPos> in = LairTests.walk(wild, around, center);
            helper.assertTrue(in.contains(arena.front()), "The stair should lead up");
            long sides = in.stream().filter(pos -> Math.max(Math.abs(pos.getX() - center.getX()), Math.abs(pos.getZ() - center.getZ())) > 50)
                    .map(pos -> Math.round(Math.atan2(pos.getZ() - center.getZ(), pos.getX() - center.getX()) / Math.PI * 2) & 3).distinct().count();
            System.out.println("CAVE ARENA at " + center + " has a passage on " + sides + " sides");
            helper.assertTrue(sides >= 1, "No passage leads to the arena at " + center);

            wild.getChunk(start.getChunkPos().x(), start.getChunkPos().z()).setStartForStructure(start.getStructure(), start);
            wild.getChunk(center).addReferenceForStructure(start.getStructure(), start.getChunkPos().pack());
            ServerPlayer player = Fixtures.player(wild, Vec3.atBottomCenterOf(center), new GameProfile(UUID.randomUUID(), "caver"));
            CaveSpores.second(wild, player);
            int breathed = CaveSpores.breathed(player);
            Fixtures.leave(player);
            helper.assertValueEqual(breathed, 0, "seconds of spores in the arena");
            wild.getEntities((Entity) null, AABB.of(box)).forEach(Entity::discard);
        }
        helper.assertValueEqual(built, 5, "arenas");
        helper.succeed();
    }

    /** What the generator would put here, or null. A test world has no structures of its own. */
    private static StructureStart find(ServerLevel wild, String name, ChunkPos chunk) {
        var structure = wild.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, Spellbeasts.id(name)));
        ChunkGenerator generator = wild.getChunkSource().getGenerator();
        RandomState random = wild.getChunkSource().randomState();
        return structure.value().generate(structure, wild.dimension(), wild.registryAccess(), generator, generator.getBiomeSource(),
                random.createClimateSampler(SamplerContext.EMPTY_UNCACHED), random, wild.getStructureTemplateManager(), wild.getSeed(), chunk, wild, structure.value().biomes()::contains);
    }

    /** Counts what would fit where in a wide area, and takes a breath in one of the real dungeons. */
    @GameTest(maxTicks = 1200)
    public void everyPartHasAnArenaAndNoDungeonHasSpores(GameTestHelper helper) {
        ServerLevel wild = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION);
        var placement = (RandomSpreadStructurePlacement) wild.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)
                .getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET, Spellbeasts.id("wild_sites"))).value().placement();
        Map<String, Integer> found = new TreeMap<>();
        StructureStart ruin = null;
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                ChunkPos chunk = placement.getPotentialStructureChunk(wild.getSeed(), x * placement.spacing(), z * placement.spacing());
                for (String name : List.of("archivist_ruin", "open_arena", "arena_in_lakes_or_spires", "cave_arena")) {
                    StructureStart start = find(wild, name, chunk);
                    if (start != null) {
                        BlockPos middle = start.getBoundingBox().getCenter();
                        found.merge(start.getPieces().getFirst().getClass().getSimpleName(), 1, Integer::sum);
                        found.merge((name.equals("archivist_ruin") ? "ruin" : name.equals("cave_arena") ? "cave arena" : "arena") + " in " + wild.getBiome(middle).unwrapKey().orElseThrow().identifier().getPath(), 1, Integer::sum);
                        if (start.getPieces().getFirst() instanceof ArchivistRuin) {
                            ruin = start;
                        }
                    }
                }
            }
        }
        System.out.println("WILD SITES that fit in 361 places: " + found);
        for (var part : List.of(BookwildModule.PAPER_FOREST, BookwildModule.BLANK_PAGE, BookwildModule.INK_FEN, BookwildModule.BLACK_SPIRES, BookwildModule.GOLDEN_PLAINS)) {
            helper.assertTrue(found.containsKey("arena in " + part.identifier().getPath()), "No arena in " + part.identifier());
        }
        helper.assertTrue(found.getOrDefault("CaveArenaPiece", 0) > 100, "Hardly any arena in the caves");
        for (var kind : ArchivistRuin.KINDS) {
            String name = kind.apply(BlockPos.ZERO, Direction.NORTH).getClass().getSimpleName();
            helper.assertTrue(found.containsKey(name), "No " + name);
        }

        // Anywhere below a ruin counts as its dungeon.
        BlockPos room = ((ArchivistRuin) ruin.getPieces().getFirst()).world(RUIN_MIDDLE, -20, 14);
        wild.getChunk(ruin.getChunkPos().x(), ruin.getChunkPos().z()).setStartForStructure(ruin.getStructure(), ruin);
        wild.getChunk(room).addReferenceForStructure(ruin.getStructure(), ruin.getChunkPos().pack());
        BlockPos.betweenClosed(room, room.above(2)).forEach(pos -> wild.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
        ServerPlayer player = Fixtures.player(wild, Vec3.atBottomCenterOf(room), new GameProfile(UUID.randomUUID(), "delver"));
        for (int i = 0; i < 20; i++) {
            CaveSpores.second(wild, player);
        }
        int inside = CaveSpores.breathed(player);
        WildFinds.lookAround(wild, player);
        Set<String> foundInside = Bestiary.of(player).finds();
        player.snapTo(room.getX(), 12, room.getZ() + 70);
        wild.getChunk(player.blockPosition());
        CaveSpores.second(wild, player);
        int outside = CaveSpores.breathed(player);
        WildFinds.lookAround(wild, player);
        Set<String> foundOutside = Bestiary.of(player).finds();
        Fixtures.leave(player);
        helper.assertValueEqual(foundInside, Set.of(WildFinds.RUIN), "what the bestiary learns in a dungeon");
        helper.assertValueEqual(foundOutside, Set.of(WildFinds.RUIN, WildFinds.been(Lands.CAVES)), "and then beside it");
        helper.assertValueEqual(inside, 0, "seconds of spores in the dungeon");
        helper.assertValueEqual(outside, 1, "seconds of spores in the rock beside it");
        helper.succeed();
    }

    private static void onLevelEarth(GameTestHelper helper, BlockPos corner, int size, Consumer<ServerLevel> test) {
        ServerLevel level = helper.getLevel();
        load(level, corner, size, true);
        helper.runAfterDelay(LOADING, () -> {
            ground(level, corner, size);
            test.accept(level);
            level.getEntities((Entity) null, new AABB(corner).inflate(size + 10)).forEach(Entity::discard);
            load(level, corner, size, false);
            helper.succeed();
        });
    }

    private static BoundingBox build(ServerLevel level, SitePiece piece) {
        BoundingBox box = piece.getBoundingBox();
        piece.postProcess(LairTests.asWhenNew(level), level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), box,
                ChunkPos.containing(box.getCenter()), box.getCenter());
        return box;
    }

    private static void load(ServerLevel level, BlockPos corner, int size, boolean isAwake) {
        ChunkPos first = ChunkPos.containing(corner);
        for (int x = -1; x <= size / 16 + 1; x++) {
            for (int z = -1; z <= size / 16 + 1; z++) {
                level.setChunkForced(first.x() + x, first.z() + z, isAwake);
            }
        }
    }

    /** Level earth, and nothing on it. */
    private static void ground(ServerLevel level, BlockPos corner, int size) {
        for (BlockPos pos : BlockPos.betweenClosed(corner.offset(-1, -28, -1), corner.offset(size, 40, size))) {
            level.setBlock(pos, (pos.getY() < corner.getY() ? Blocks.DIRT : Blocks.AIR).defaultBlockState(), 2);
        }
    }
}
