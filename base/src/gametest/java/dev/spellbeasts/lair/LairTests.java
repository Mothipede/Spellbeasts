package dev.spellbeasts.lair;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.bestiary.Bestiary;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.places.PlaceTests;
import dev.spellbeasts.map.MapsModule;
import dev.spellbeasts.test.Fixtures;
import java.util.EnumMap;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.util.RandomSource;
import dev.spellbeasts.rune.Prize;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.slf4j.LoggerFactory;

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

    /** A map is used up at the way in and in the beast's room, but not somewhere on top of the lair or behind it. */
    @GameTest
    public void mapsLeadAllTheWayIn(GameTestHelper helper) {
        for (LairDesign design : Lairs.all()) {
            for (Direction ahead : Direction.Plane.HORIZONTAL) {
                Built lair = new Built(helper.getLevel(), design, new BlockPos(0, GROUND, 0), ahead);
                StructureStart start = lair.start();
                String name = design.group() + " looking " + ahead + ": ";
                BlockPos entrance = Lairs.entrance(start);
                helper.assertTrue(Lairs.hasReached(start, entrance), name + "not there at the way in");
                for (BlockPos place : lair.arena()) {
                    helper.assertTrue(Lairs.hasReached(start, place), name + "not there in the beast's room at " + place);
                }
                start.getBoundingBox().forAllCorners(corner -> {
                    BlockPos onLand = corner.atY(entrance.getY());
                    helper.assertTrue(onLand.closerThan(entrance, 12) || !Lairs.hasReached(start, onLand), name + "there already at " + onLand.subtract(entrance));
                });
            }
        }
        helper.succeed();
    }

    /** Above ground a biome belongs to one kind of land at most, those of other mods too. */
    @GameTest
    public void noBiomeIsTwoKindsOfLand(GameTestHelper helper) {
        List<BeastGroup> lands = Arrays.stream(BeastGroup.values()).filter(land -> land != BeastGroup.CAVES && land != BeastGroup.DEEP_CAVES).toList();
        helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).listElements().forEach(biome -> {
            List<BeastGroup> found = lands.stream().filter(land -> biome.is(land.biomes())).toList();
            helper.assertTrue(found.size() <= 1, biome.getRegisteredName() + " is " + found);
        });
        helper.succeed();
    }

    /** A lair that searches beyond its chunk needs more room to the next one of its land. Beside Biomes O' Plenty that goes for the swamps too. */
    @GameTest
    public void lairsThatSearchFarHaveRoom(GameTestHelper helper) {
        var sets = helper.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
        for (LairDesign design : Lairs.all()) {
            var placement = (RandomSpreadStructurePlacement) sets.getValue(Spellbeasts.id("lair_" + design.group().getSerializedName())).placement();
            helper.assertTrue(design.reach() == 0 || placement.separation() * 16 >= 80 + 2 * design.reach(), design.getClass().getSimpleName() + " searches too far");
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
            whole.put(pos.immutable(), connected(level, pos));
        }
        lair.land();
        lair.build(lair.land.intersectingChunks().map(chunk -> new BoundingBox(chunk.getMinBlockX(), lair.land.minY(), chunk.getMinBlockZ(),
                chunk.getMaxBlockX(), lair.land.maxY(), chunk.getMaxBlockZ())).toList());
        whole.forEach((pos, state) -> helper.assertValueEqual(connected(level, pos), state, name + "built in chunks, at " + pos));

        PlaceTests.nothingFloats(helper, level, name, lair.land);
        PlaceTests.stairsJoin(helper, level, name, lair.land);
        lavaStaysIn(helper, level, name, lair.land);
        for (BlockPos pos : blocks(lair.land)) {
            helper.assertFalse(level.getBlockState(pos).getBlock() instanceof FallingBlock && FallingBlock.isFree(level.getBlockState(pos.below())),
                    name + level.getBlockState(pos) + " would fall at " + pos);
        }
        BlockPos entrance = Lairs.entrance(lair.start());
        BlockPos home = lair.home();
        for (BlockPos pos : BlockPos.betweenClosed(home.offset(-2, 0, -2), home.offset(2, 2, 2))) {
            helper.assertTrue(isOpen(level, pos), name + "no room for a beast at " + pos);
        }
        // Something one block high is all that may stand on the floor of the room in which one fights.
        for (BlockPos pos : lair.arena()) {
            for (int up = 1; up <= 3; up++) {
                BlockPos over = pos.above(up);
                helper.assertTrue(isOpen(level, over), name + "one can hide from the beast behind " + level.getBlockState(over) + " at " + over);
            }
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

    /** Sand with a cave below it is as common in a desert as sand with none. Neither may come down when the lair is there. */
    @GameTest(maxTicks = 1200)
    public void noSandFallsWhereADesertLairIs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Built lair = new Built(level, Lairs.designs(BeastGroup.DESERT).getFirst(), new BlockPos(54005, GROUND, 5), Direction.EAST);
        helper.startSequence()
                .thenExecute(() -> lair.keepLoaded(true))
                .thenWaitUntil(() -> Fixtures.assertInTime(helper, lair.isLoaded(), "The land isn't there yet"))
                .thenExecute(() -> {
                    for (BlockPos pos : blocks(lair.land)) {
                        int deep = GROUND - pos.getY();
                        boolean isCave = deep > 4 && deep < 9 && Math.floorMod(pos.getX() + pos.getZ(), 20) < 10;
                        level.setBlock(pos, (deep <= 0 || isCave ? Blocks.AIR : Blocks.SAND).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                    lair.build(List.of(lair.land));
                    BoundingBox box = lair.pieces.getFirst().getBoundingBox();
                    for (BlockPos pos : blocks(box)) {
                        helper.assertFalse(level.getBlockState(pos).getBlock() instanceof FallingBlock && FallingBlock.isFree(level.getBlockState(pos.below())),
                                level.getBlockState(pos) + " would fall at " + pos.subtract(lair.door));
                    }
                    lair.land();
                    lair.keepLoaded(false);
                })
                .thenSucceed();
    }

    /**
     * The same for those in caves. They leave the rock as it is, so here they lie in water, up to the cave in front of the gate.
     * It could as well be lava, so nothing that burns may be close to it.
     */
    @GameTest(maxTicks = 3000)
    public void nothingRunsIntoTheLairsUnderground(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var sequence = helper.startSequence();
        int number = 0;
        for (LairDesign design : Lairs.all()) {
            Built lair = new Built(level, design, new BlockPos(52005 + 400 * number++, GROUND, 5), Direction.SOUTH);
            if (!lair.isUnderground()) {
                continue;
            }
            sequence.thenExecute(() -> lair.keepLoaded(true))
                    .thenWaitUntil(() -> Fixtures.assertInTime(helper, lair.isLoaded(), "The land isn't there yet"))
                    .thenExecute(() -> {
                        for (BlockPos pos : blocks(lair.land)) {
                            level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                        }
                        lair.build(List.of(lair.land));
                        Set<String> burning = new TreeSet<>();
                        for (BlockPos pos : blocks(lair.land)) {
                            if (pos.getZ() > lair.door.getZ() + 14 && level.getBlockState(pos).ignitedByLava() && !level.getBlockState(pos).is(Blocks.CHEST)
                                    && BlockPos.betweenClosedStream(pos.offset(-3, -3, -3), pos.offset(3, 3, 3)).anyMatch(near -> level.getBlockState(near).is(Blocks.WATER))) {
                                burning.add(level.getBlockState(pos).getBlock() + " at " + pos.subtract(lair.door).toShortString());
                            }
                        }
                        helper.assertTrue(burning.isEmpty(), design.id() + ": lava behind the wall could reach " + burning.size() + " blocks that burn: " + burning.stream().limit(12).toList());
                        for (BlockPos pos : blocks(lair.land)) {
                            // Ahead is south. In front of the gate is the cave, which nobody can keep dry.
                            if (pos.getZ() > lair.door.getZ() && level.getFluidState(pos).isEmpty() && isOpen(level, pos)) {
                                for (Direction side : Direction.values()) {
                                    helper.assertFalse(level.getBlockState(pos.relative(side)).is(Blocks.WATER),
                                            design.id() + ": water at " + pos.relative(side).subtract(lair.door) + " from the door");
                                }
                            }
                        }
                        lair.land();
                        lair.keepLoaded(false);
                    });
        }
        sequence.thenSucceed();
    }

    /** The test world is flat, so this asks the land of a normal one, without making any of it. */
    @GameTest(maxTicks = 1200)
    public void thereArePlacesForTheLairsUnderground(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registries = level.registryAccess();
        List<String> rare = new ArrayList<>();
        for (LairDesign design : Lairs.all()) {
            boolean isNether = design.group() == BeastGroup.NETHER;
            if (!isNether && design.group() != BeastGroup.CAVES && design.group() != BeastGroup.DEEP_CAVES) {
                continue;
            }
            var settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(isNether ? NoiseGeneratorSettings.NETHER : NoiseGeneratorSettings.OVERWORLD);
            var biomes = MultiNoiseBiomeSource.createFromPreset(registries.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                    .getOrThrow(isNether ? MultiNoiseBiomeSourceParameterLists.NETHER : MultiNoiseBiomeSourceParameterLists.OVERWORLD));
            var generator = new NoiseBasedChunkGenerator(biomes, settings);
            LevelHeightAccessor heights = isNether ? LevelHeightAccessor.create(0, 256) : LevelHeightAccessor.create(-64, 384);
            RandomState state = RandomState.createForGenerator(registries.lookupOrThrow(Registries.NOISE), 7, generator, heights);
            Structure structure = registries.lookupOrThrow(Registries.STRUCTURE).getValue(Spellbeasts.id("lair_" + design.group().getSerializedName()));
            int found = 0;
            int asked = 100;
            long before = System.nanoTime();
            for (int i = 0; i < asked; i++) {
                ChunkPos chunk = new ChunkPos(17 * (i % 10), 17 * (i / 10));
                var start = structure.findValidGenerationPoint(new Structure.GenerationContext(registries, generator, biomes,
                        state.createClimateSampler(SamplerContext.builder().build()), state, level.getStructureTemplateManager(), 7, chunk, heights, structure.biomes()::contains));
                found += start.isPresent() ? 1 : 0;
            }
            Spellbeasts.LOGGER.info("LAIRS {}: {} of {} chunks have a place, {} ms", design.id(), found, asked, (System.nanoTime() - before) / 1_000_000);
            if (found < 8) {
                rare.add(design.id() + " " + found);
            }
        }
        helper.assertTrue(rare.isEmpty(), "Too few of 100 chunks have a place for them: " + rare);
        helper.succeed();
    }

    /** Each spell boss in the lairs of its own lands, and never one under water, where only the squid can fight. */
    @GameTest
    public void spellBossesHaveTheirOwnLands(GameTestHelper helper) {
        Map<BeastGroup, String> bosses = new EnumMap<>(Map.of(BeastGroup.WATER, "stormheron", BeastGroup.SWAMP, "stormheron", BeastGroup.MOUNTAIN, "stormheron",
                BeastGroup.PLAINS, "nine_blades", BeastGroup.SNOW, "nine_blades", BeastGroup.DEEP_CAVES, "thousandshard", BeastGroup.CAVES, "quiet_one", BeastGroup.NETHER, "cinder"));
        List.of(BeastGroup.DESERT, BeastGroup.JUNGLE, BeastGroup.FOREST).forEach(group -> bosses.put(group, "mother_shell"));
        var biomes = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
        for (LairDesign design : Lairs.all()) {
            BeastType<?> boss = design.group().bossIn(biomes.getOrThrow(Biomes.THE_VOID));
            helper.assertValueEqual(boss == null ? "none" : boss.id().getPath(), bosses.getOrDefault(design.group(), "none"), "boss of " + design.group());
            helper.assertTrue(design.beasts().stream().noneMatch(BeastType::isBoss), "A boss counts as an ordinary beast of " + design.id());
        }
        helper.assertValueEqual(BeastGroup.MOUNTAIN.bossIn(biomes.getOrThrow(Biomes.MEADOW)).id().getPath(), "nine_blades", "boss of the meadows");
        helper.assertTrue(BeastTypes.all().stream().filter(BeastType::isBoss).allMatch(type -> type.prize().equals(Prize.BOSS)), "What a win is worth");
        helper.succeed();
    }

    /** About 27 lairs from one to the next, and never more than 40. */
    @GameTest
    public void spellBossesComeSoonerOrLater(GameTestHelper helper) {
        RandomSource random = RandomSource.create(1);
        BossLuck luck = new BossLuck(0);
        int lairs = 0;
        int longest = 0;
        for (int boss = 0; boss < 2000; boss++) {
            int since = 1;
            while (!luck.isNow(random)) {
                luck.beaten(false);
                since++;
            }
            luck.beaten(true);
            longest = Math.max(longest, since);
            lairs += since;
        }
        helper.assertTrue(lairs / 2000 >= 25 && lairs / 2000 <= 29 && longest == 40, lairs / 2000 + " on average, " + longest + " at most");
        helper.succeed();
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
                    helper.assertTrue(dogSmells(lair, player[0]), "A dog should smell it");
                    helper.assertFalse(player[0].gameMode.destroyBlock(wall), "The walls should hold");
                    List<BlockPos> exploded = new ArrayList<>(List.of(wall, home.above(40)));
                    LairKeeper.spare(level, exploded);
                    helper.assertValueEqual(exploded, List.of(home.above(40)), "what an explosion breaks");
                    level.setBlockAndUpdate(own, Blocks.STONE.defaultBlockState());
                    helper.assertFalse(player[0].gameMode.destroyBlock(own), "Stone that nobody placed should hold too");
                    LairKeeper.placed(level, own);
                    helper.assertTrue(player[0].gameMode.destroyBlock(own), "One's own blocks can be taken away");
                    // The scorpion's trick needs water in here. Straight down, onto the floor in front of the feet.
                    player[0].setXRot(90);
                    ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
                    player[0].setItemInHand(InteractionHand.MAIN_HAND, bucket);
                    player[0].gameMode.useItem(player[0], level, bucket, InteractionHand.MAIN_HAND);
                    helper.assertTrue(level.getBlockState(player[0].blockPosition()).is(Blocks.WATER), "Water can be poured out in a lair");
                    helper.assertTrue(player[0].getMainHandItem().is(Items.BUCKET), "The bucket should be empty");
                    helper.assertFalse(chest(lair).canOpen(player[0]), "The chest should be locked");
                    helper.assertTrue(Fixtures.lookInto(player[0], chest(lair).getBlockPos()) == null, "Nothing should open");
                    helper.assertFalse(player[0].gameMode.destroyBlock(chest(lair).getBlockPos()), "The chest should hold");
                    chest(lair).unpackLootTable(null);
                    helper.assertTrue(chest(lair).getLootTable() != null, "A hopper should find nothing");
                    // Lost without a fight.
                    first[0].remove(Entity.RemovalReason.KILLED);
                })
                .thenWaitUntil(() -> helper.assertTrue(lair.beasts().size() == 1 && lair.beasts().getFirst() != first[0], "Another one of its kind should come"))
                .thenExecute(() -> {
                    helper.assertTrue(lair.beasts().getFirst().beastType() == first[0].beastType(), "It should be of the same kind");
                    BeastEntity second = lair.beasts().getFirst();
                    second.hurtServer(level, second.damageSources().lava(), 10000);
                    helper.assertTrue(second.isDeadOrDying(), "Lava should kill it");
                    helper.assertFalse(Lairs.isBeaten(level, lair.start()), "Lava is no win");
                    helper.assertTrue(Fixtures.lookInto(player[0], chest(lair).getBlockPos()) == null, "The chest should stay locked");
                })
                .thenWaitUntil(() -> helper.assertTrue(lair.beasts().stream().anyMatch(Entity::isAlive), "It should come back"))
                .thenExecute(() -> {
                    BeastEntity third = lair.beasts().stream().filter(Entity::isAlive).findFirst().orElseThrow();
                    BeastEntity mate = (BeastEntity) third.beastType().entity().create(level, EntitySpawnReason.COMMAND);
                    mate.snapTo(third.position());
                    level.addFreshEntity(mate);
                    Fixtures.kill(player[0], third);
                    helper.assertFalse(Lairs.isBeaten(level, lair.start()), "One of its pack is left");
                    Fixtures.kill(player[0], mate);
                    RandomizableContainerBlockEntity chest = chest(lair);
                    helper.assertTrue(chest.canOpen(player[0]), "The chest should open now");
                    List<ItemStack> found = Fixtures.lookInto(player[0], chest.getBlockPos());
                    helper.assertTrue(found != null && !found.isEmpty(), "Something should be in it");
                    helper.assertTrue(Lairs.isBeaten(level, lair.start()), "Now it is beaten");
                    helper.assertTrue(Bestiary.of(player[0]).knows(Bestiary.livesIn(third.beastType(), BeastGroup.DESERT)), "The bestiary should know where it lived");
                    helper.assertFalse(dogSmells(lair, player[0]), "A dog should smell nothing any more");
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

    /** At every kind of lair: they wait at the way in and run back and forth, whatever their owner does inside, and come along again after the win. */
    @GameTest(maxTicks = 3000)
    public void dogsNeverGoIn(GameTestHelper helper) {
        List<DogWatch> watches = new ArrayList<>();
        for (LairDesign design : Lairs.all()) {
            watches.add(new DogWatch(helper.getLevel(), design, new BlockPos(110007 + 400 * watches.size(), GROUND, 5)));
        }
        helper.onEachTick(() -> watches.forEach(DogWatch::tick));
        helper.succeedWhen(() -> {
            helper.assertTrue(watches.stream().allMatch(DogWatch::isOver), "Still watching");
            List<String> failures = watches.stream().flatMap(watch -> watch.failures.stream()).toList();
            helper.assertTrue(failures.isEmpty(), String.join("; ", failures));
        });
    }

    /** Four dogs of one player at one lair. */
    private static final class DogWatch {
        private static final int CARRIED_IN = 200;
        private static final int PUSHED_IN = 300;
        private static final int BEATEN = 1400;
        private static final int END = 1700;

        private final Built lair;
        private final List<String> failures = new ArrayList<>();
        private final List<Wolf> dogs = new ArrayList<>();
        /** How often each has come up to the way in after it had run away from it. */
        private final int[] visits = new int[4];
        private final boolean[] isBack = new boolean[4];
        private ServerPlayer owner;
        private BeastEntity beast;
        private int ticks;

        DogWatch(ServerLevel level, LairDesign design, BlockPos door) {
            lair = new Built(level, design, door, Direction.SOUTH);
            lair.keepLoaded(true);
        }

        boolean isOver() {
            return ticks > END;
        }

        void tick() {
            if (isOver() || owner == null && !lair.isLoaded()) {
                return;
            }
            BlockPos place = Lairs.waitingPlace(lair.start());
            if (owner == null) {
                lair.land();
                lair.build(List.of(lair.land));
                lair.enter();
                owner = Fixtures.player(lair.level, Vec3.atBottomCenterOf(place.north(3)), new GameProfile(UUID.randomUUID(), "walker"));
                owner.setPermanentlyInvulnerable(true);
                for (int i = 0; i < visits.length; i++) {
                    Wolf dog = EntityTypes.WOLF.create(lair.level, EntitySpawnReason.COMMAND);
                    dog.snapTo(Vec3.atBottomCenterOf(place.offset(i - 1, 0, -1)));
                    dog.tame(owner);
                    // What matters here is where they are, and some beasts have long arms.
                    dog.setPermanentlyInvulnerable(true);
                    lair.level.addFreshEntity(dog);
                    dogs.add(dog);
                }
            }
            ticks++;
            BlockPos home = lair.home();
            owner.snapTo(Vec3.atBottomCenterOf(ticks < 20 ? place.north(3) : home.north(4)));
            if (ticks > 40 && beast == null && !lair.beasts().isEmpty()) {
                beast = lair.beasts().getFirst();
                beast.setPermanentlyInvulnerable(true);
            }
            if (beast != null && ticks < BEATEN) {
                // Both are what makes a dog fight for its owner.
                owner.setLastHurtMob(beast);
                owner.setLastHurtByMob(beast);
            }
            if (ticks == CARRIED_IN) {
                dogs.get(0).snapTo(Vec3.atBottomCenterOf(home));
            }
            if (ticks >= PUSHED_IN && ticks < PUSHED_IN + 60) {
                // Into the sunken one it is down.
                boolean isBelow = lair.design instanceof SunkenLair;
                dogs.get(1).setDeltaMovement(0, isBelow ? -0.6 : dogs.get(1).getDeltaMovement().y, isBelow ? 0 : 0.6);
            }
            for (int i = 0; i < dogs.size() && ticks < BEATEN; i++) {
                watch(i, place);
            }
            if (ticks == BEATEN) {
                if (beast == null) {
                    failures.add(lair.design.id() + " has no beast");
                }
                // As if it had been. What a win takes is for other tests.
                LairStates states = LairStates.of(lair.level);
                states.beaten(states.getOrCreate(lair.design.group(), lair.start().getChunkPos()));
                lair.beasts().forEach(Entity::discard);
                for (int i = 0; i < visits.length; i++) {
                    if (visits[i] < (lair.design.group() == BeastGroup.WATER ? 2 : 3)) {
                        failures.add(lair.design.id() + ": dog " + i + " came to the way in " + visits[i] + " times, now at " + dogs.get(i).blockPosition().subtract(place));
                    }
                }
            }
            if (ticks == END) {
                // Dogs can't come to somebody who swims.
                if (lair.design.group() != BeastGroup.WATER && dogs.stream().noneMatch(dog -> dog.closerThan(owner, 14))) {
                    failures.add(lair.design.id() + ": no dog came in after the win, the first is at " + dogs.getFirst().blockPosition().subtract(home));
                }
                dogs.forEach(Entity::discard);
                Fixtures.leave(owner);
                lair.keepLoaded(false);
            }
        }

        private void watch(int i, BlockPos place) {
            Wolf dog = dogs.get(i);
            BlockPos from = dog.blockPosition().subtract(place);
            boolean isJustCarried = i == 0 && ticks >= CARRIED_IN && ticks <= CARRIED_IN + 1;
            if (failures.size() < 5 && !isJustCarried && (Lairs.isInside(lair.start(), dog.blockPosition()) || from.distSqr(BlockPos.ZERO) > 400 || dog.getTarget() != null)) {
                failures.add(lair.design.id() + ": dog " + i + " is at " + from + " from the way in after " + ticks + ", and is after " + dog.getTarget());
            }
            double away = Math.hypot(from.getX(), from.getZ());
            // Dogs swim slowly, and turn round sooner.
            boolean isAtSea = lair.design.group() == BeastGroup.WATER;
            if (away >= (isAtSea ? 3 : 5.5)) {
                isBack[i] = true;
            } else if (away <= (isAtSea ? 2.5 : 3.5) && isBack[i]) {
                isBack[i] = false;
                visits[i]++;
            }
        }
    }

    /** Whether a dog of this player would, from a place high above the way in. */
    private static boolean dogSmells(Built lair, ServerPlayer owner) {
        Wolf dog = EntityTypes.WOLF.create(lair.level, EntitySpawnReason.COMMAND);
        Vec3 before = owner.position();
        owner.setPos(Vec3.atBottomCenterOf(lair.door.above(15)));
        dog.snapTo(owner.position());
        dog.tame(owner);
        boolean smells = new ScentGoal(dog, Optional::empty).canUse();
        owner.setPos(before);
        return smells;
    }

    /** Always steak, iron, gold and one kind of apple, and always worth the same, but for a few points that buy nothing. */
    @GameTest
    public void theChestIsAlwaysWorthTheSame(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(Lairs.LOOT);
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        for (int seed = 1; seed <= 1000; seed++) {
            SimpleContainer chest = new SimpleContainer(27);
            table.fill(chest, params, seed);
            int points = chest.getItems().stream().filter(stack -> !stack.isEmpty()).mapToInt(stack -> stack.getCount() * LairLoot.price(stack)).sum();
            helper.assertTrue(points <= LairLoot.POINTS && points > LairLoot.POINTS - 5, points + " points in chest " + seed);
            boolean isBest = chest.countItem(Items.ENCHANTED_GOLDEN_APPLE) > 0;
            int golden = chest.countItem(Items.GOLDEN_APPLE) + (isBest ? 1 : 0);
            int gold = chest.countItem(Items.GOLD_INGOT);
            helper.assertValueEqual(golden + chest.countItem(Items.APPLE), 1, "apples in chest " + seed);
            helper.assertTrue(chest.countItem(Items.COOKED_BEEF) > 0 && chest.countItem(Items.IRON_INGOT) > 0, "No steak or iron in chest " + seed);
            helper.assertTrue(gold >= 1 && gold <= (golden == 1 ? 2 : 7), gold + " gold in chest " + seed);
            helper.assertFalse(isBest && chest.hasAnyOf(Set.of(Items.DIAMOND, Items.EMERALD, MapsModule.LAIR_MAP)), "Too good: chest " + seed);
        }
        helper.succeed();
    }

    private static RandomizableContainerBlockEntity chest(Built lair) {
        return BlockPos.betweenClosedStream(lair.land).map(pos -> lair.level.getBlockEntity(pos))
                .filter(RandomizableContainerBlockEntity.class::isInstance).map(RandomizableContainerBlockEntity.class::cast)
                .filter(store -> store.getLootTable() != null).findFirst().orElseThrow();
    }

    /** Some beasts need a run-up, some height or bare rock. Each has to find a way to hit someone who stands in its room. Only counts without an add-on. */
    @GameTest(maxTicks = 8000)
    public void everyBeastCanFightInItsLair(GameTestHelper helper) {
        everyBeastFights(helper, false, 70007);
    }

    /** Rare ones are larger, and still have to get at somebody in there. */
    @GameTest(maxTicks = 8000)
    public void everyRareBeastCanFightInItsLair(GameTestHelper helper) {
        everyBeastFights(helper, true, 90007);
    }

    private static void everyBeastFights(GameTestHelper helper, boolean rare, int x) {
        if (!Fixtures.isAlone()) {
            // With an add-on they sleep by day, or have other things on their mind.
            helper.succeed();
            return;
        }
        List<Bout> bouts = new ArrayList<>();
        int number = 0;
        for (LairDesign design : Lairs.all()) {
            bouts.add(new Bout(helper.getLevel(), design, new BlockPos(x + 400 * number++, GROUND, 5), rare));
        }
        helper.onEachTick(() -> bouts.forEach(Bout::tick));
        helper.succeedWhen(() -> {
            helper.assertTrue(bouts.stream().allMatch(bout -> bout.beast == null && bout.next == bout.types.size()), "Still fighting");
            List<String> failures = bouts.stream().flatMap(bout -> bout.failures.stream()).toList();
            helper.assertTrue(failures.isEmpty(), String.join("; ", failures));
        });
    }

    /** All beasts of one lair, one after the other, against a player who only stands there. */
    private static final class Bout {
        private static final int LONGEST = 900;
        private static final int HITS = 3;

        private final Built lair;
        private final List<BeastType<?>> types;
        private final boolean rare;
        private final List<String> failures = new ArrayList<>();
        private ServerPlayer player;
        private Vec3 stand;
        private BeastEntity beast;
        private int next;
        private int ticks;
        private int hits;

        Bout(ServerLevel level, LairDesign design, BlockPos door, boolean rare) {
            this.rare = rare;
            lair = new Built(level, design, door, Direction.SOUTH);
            types = new ArrayList<>(design.beasts());
            lair.keepLoaded(true);
        }

        void tick() {
            if (player == null) {
                if (!lair.isLoaded()) {
                    return;
                }
                lair.land();
                lair.build(List.of(lair.land));
                BlockPos home = lair.home();
                BlockPos place = walk(lair.level, lair.land, Lairs.entrance(lair.start())).stream().filter(pos -> Math.abs(pos.getY() - home.getY()) <= 1)
                        .min(Comparator.comparingDouble(pos -> Math.abs(Math.sqrt(pos.distSqr(home)) - 6))).orElse(home);
                stand = Vec3.atBottomCenterOf(place);
                player = Fixtures.player(lair.level, stand, new GameProfile(UUID.randomUUID(), "bout"));
                // As much as armour would save: a single blow of a rare one can kill without it, and the dead can't be hit again.
                player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
            }
            if (beast == null) {
                if (next == types.size()) {
                    return;
                }
                beast = types.get(next).entity().create(lair.level, EntitySpawnReason.COMMAND);
                beast.snapTo(Vec3.atBottomCenterOf(lair.home()), 0, 0);
                beast.setBeastLevel(3);
                beast.setRare(rare);
                beast.setPersistenceRequired();
                beast.setHomeTo(lair.home(), 24);
                lair.level.addFreshEntity(beast);
                // With the add-on, one of them leaves everyone in peace who leaves it in peace.
                beast.setLastHurtByMob(player);
                ticks = 0;
                hits = 0;
            }
            if (player.getHealth() < player.getMaxHealth()) {
                hits++;
            }
            player.setHealth(player.getMaxHealth());
            player.clearFire();
            player.setAirSupply(player.getMaxAirSupply());
            player.snapTo(stand.x, stand.y, stand.z);
            // It starts out at random, and in play it always follows the eyes. A Hushmoth goes by it to find what is behind somebody.
            player.setYHeadRot(player.getYRot());
            player.setOnGround(true);
            if (hits >= HITS || ++ticks > LONGEST) {
                String name = lair.design.id() + (rare ? " rare " : " ") + types.get(next).id().getPath();
                LoggerFactory.getLogger("bout").info("BOUT {}: {} hits in {} ticks", name, hits, ticks);
                if (hits < HITS) {
                    failures.add(name + " hit " + hits + " times, now at " + beast.position().subtract(stand));
                }
                lair.level.getEntitiesOfClass(Entity.class, AABB.of(lair.land), entity -> !(entity instanceof ServerPlayer)).forEach(Entity::discard);
                player.removeAllEffects();
                beast = null;
                if (++next == types.size()) {
                    Fixtures.leave(player);
                    lair.keepLoaded(false);
                }
            }
        }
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

        /** Every place on the floor of the room in which one fights. */
        List<BlockPos> arena() {
            return pieces.stream().filter(piece -> piece.home() != null).flatMap(piece -> piece.arena().places().map(piece::inWorld)).toList();
        }

        List<BeastEntity> beasts() {
            return level.getEntitiesOfClass(BeastEntity.class, AABB.of(land));
        }

        boolean isUnderground() {
            return design.group() == BeastGroup.CAVES || design.group() == BeastGroup.DEEP_CAVES || design.group() == BeastGroup.NETHER;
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
            boolean isBelow = isUnderground();
            boolean isSea = design.group() == BeastGroup.WATER;
            // The door of this one is on the bed.
            int deep = design instanceof SunkenLair ? SunkenLair.Piece.SHALLOWEST : 0;
            Direction right = LairPiece.right(ahead);
            for (BlockPos pos : blocks(land)) {
                BlockPos from = pos.subtract(door);
                int in = from.getX() * ahead.getStepX() + from.getZ() * ahead.getStepZ();
                int across = from.getX() * right.getStepX() + from.getZ() * right.getStepZ();
                boolean isRock = isBelow ? from.getY() < 0 || in >= 0 || from.getY() > 9 || Math.abs(across) > 14
                        : from.getY() < (isSea ? Math.min(deep, 1) * 12 - 12 : Math.clamp(Math.floorDiv(across, 9), -2, 2));
                Block block = isRock ? Blocks.STONE : isSea && from.getY() < deep ? Blocks.WATER : Blocks.AIR;
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }

        void build(List<BoundingBox> chunks) {
            for (BoundingBox chunk : chunks) {
                for (LairPiece piece : pieces) {
                    if (piece.getBoundingBox().intersects(chunk)) {
                        piece.postProcess(asWhenNew(level), level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), chunk,
                                ChunkPos.containing(chunk.getCenter()), door);
                    }
                }
            }
        }
    }

    /** Where lava stands beside nothing, or over it, it runs out as soon as somebody comes near. */
    private static void lavaStaysIn(GameTestHelper helper, ServerLevel level, String name, BoundingBox land) {
        for (BlockPos pos : blocks(land)) {
            if (level.getFluidState(pos).is(FluidTags.LAVA)) {
                for (Direction side : Direction.values()) {
                    helper.assertFalse(side != Direction.UP && level.getBlockState(pos.relative(side)).isAir(), name + "lava runs out at " + pos + ", " + side);
                }
            }
        }
    }

    private static Iterable<BlockPos> blocks(BoundingBox box) {
        return BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    /** Here blocks that stand side by side are fitted to each other at once. A new world leaves them as they were placed, and so does this. */
    public static WorldGenLevel asWhenNew(ServerLevel level) {
        return (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(), new Class<?>[] {WorldGenLevel.class}, (proxy, method, args) -> {
            if (method.getName().equals("setBlock")) {
                args[2] = (int) args[2] | Block.UPDATE_KNOWN_SHAPE;
            }
            return method.invoke(level, args);
        });
    }

    /** Fences and bars join up with what stands beside them. Here that depends on which was built first, in a new world it doesn't. */
    private static BlockState connected(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof CrossCollisionBlock ? Block.updateFromNeighbourShapes(state, level, pos) : state;
    }

    private static boolean isOpen(ServerLevel level, BlockPos pos) {
        return isClimbable(level, pos) || level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** An open trapdoor over a ladder is climbed like the ladder. */
    private static boolean isClimbable(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(BlockTags.CLIMBABLE) || state.getBlock() instanceof TrapDoorBlock && state.getValue(TrapDoorBlock.OPEN) && level.getBlockState(pos.below()).is(BlockTags.CLIMBABLE);
    }

    /** All places that somebody can get to on foot, climbing or swimming. */
    public static Set<BlockPos> walk(ServerLevel level, BoundingBox land, BlockPos from) {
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
                || isClimbable(level, pos));
    }
}
