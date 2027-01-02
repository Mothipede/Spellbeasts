package dev.spellbeasts.test.bookwild;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Hunts;
import dev.spellbeasts.beast.lureangler.LureAnglerModule;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.CaveFeature;
import dev.spellbeasts.bookwild.SpikeBlock;
import dev.spellbeasts.lair.LairTests;
import dev.spellbeasts.test.Fixtures;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.tags.BlockTags;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/** Tests that need the real Bookwild: the trip there and back, and the land itself. */
public class BookwildWorldTests {
    /** Radius in chunks that covers every place where a hunt can begin, 80 blocks away, and the two rows around it that must be loaded too. */
    private static final int AWAKE = 8;

    /**
     * In each biome beasts really come by the way they come in play, through {@link Hunts}: strong ones. Each biome is
     * home to at least three kinds, except for the black lakes, where only anglers live. The test server has a view distance of 0, so
     * the test itself keeps the land around the player awake.
     */
    @GameTest(maxTicks = 100000)
    public void beastsAppearInEveryBiome(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 4));
        List<ResourceKey<Biome>> biomes = List.of(BookwildModule.GOLDEN_PLAINS, BookwildModule.BLACK_SPIRES, BookwildModule.PAPER_FOREST, BookwildModule.INK_FEN, BookwildModule.BLANK_PAGE);
        ServerLevel wild = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION);
        Map<String, Integer> all = new TreeMap<>();
        GameTestSequence sequence = helper.startSequence();
        for (ResourceKey<Biome> biome : biomes) {
            BlockPos place = BookwildSurvey.middleOf(wild, biome);
            sequence.thenExecute(() -> {
                wild.getChunkSource().addTicketWithRadius(TicketType.FORCED, ChunkPos.containing(place), AWAKE);
                player.teleportTo(wild, place.getX(), wild.getChunk(place).getHeight(Heightmap.Types.MOTION_BLOCKING, place.getX(), place.getZ()) + 1, place.getZ(), Set.of(), 0, 0, true);
            });
            sequence.thenWaitUntil(() -> Fixtures.assertInTime(helper, BlockPos.betweenClosedStream(-5, 0, -5, 5, 0, 5)
                .allMatch(chunk -> wild.isPositionEntityTicking(place.offset(chunk.getX() * 16, 0, chunk.getZ() * 16))), "the land isn't awake yet"));
            sequence.thenExecute(() -> {
                Map<String, Integer> seen = huntIn(helper, player, biome);
                if (biome != BookwildModule.INK_FEN) {
                    seen.forEach((beast, count) -> all.merge(beast, count, Integer::sum));
                }
            });
            if (biome == BookwildModule.INK_FEN) {
                // Anglers never come alone. The first one calls the others a moment later.
                sequence.thenExecute(() -> {
                    // Now and then no place it looks at is in the lake.
                    for (int i = 0; i < 20; i++) {
                        BeastEntity beast = Hunts.start(player);
                        if (beast != null && beast.beastType() == LureAnglerModule.TYPE) {
                            break;
                        }
                    }
                }).thenIdle(5).thenExecute(() -> {
                    List<? extends BeastEntity> anglers = wild.getEntities(EntityTypeTest.forClass(BeastEntity.class), beast -> beast.beastType() == LureAnglerModule.TYPE);
                    System.out.println("BOOKWILD anglers in a black lake: " + anglers.size());
                    helper.assertTrue(anglers.size() >= 3 && anglers.size() <= 18, anglers.size() + " anglers came at once");
                    anglers.forEach(Entity::discard);
                });
            }
            sequence.thenExecute(() -> {
                wild.getChunkSource().removeTicketWithRadius(TicketType.FORCED, ChunkPos.containing(place), AWAKE);
            });
        }
        sequence.thenExecute(() -> {
            // About a fifth would be fair. The rest is luck.
            int hunts = all.values().stream().mapToInt(Integer::intValue).sum();
            helper.assertTrue(all.entrySet().stream().allMatch(beast -> beast.getValue() < hunts * 0.5), "one beast comes far too often: " + all);
            Fixtures.leave(player);
        }).thenSucceed();
    }

    private static Map<String, Integer> huntIn(GameTestHelper helper, ServerPlayer player, ResourceKey<Biome> biome) {
        String name = biome.identifier().getPath();
        List<String> living = BeastTypes.all().stream()
            .filter(type -> BeastTraits.of(type).spawns() != null && BeastTraits.of(type).curse() && player.level().registryAccess().getOrThrow(biome).is(type.biomes()))
            .map(type -> type.id().getPath()).toList();
        helper.assertTrue(biome == BookwildModule.INK_FEN ? living.equals(List.of("lure_angler")) : living.size() >= 3, "only " + living + " can live in " + name);
        Map<String, Integer> seen = new TreeMap<>();
        Vec3 ground = player.position();
        for (int i = 0; i < 40; i++) {
            // Every other time from below, like someone in a cellar. The beast still waits outside.
            Vec3 below = ground.with(Direction.Axis.Y, 30);
            player.setPos(i % 2 == 0 || isCave(player.level(), below) ? ground : below);
            BeastEntity beast = Hunts.start(player);
            if (beast == null) {
                continue;
            }
            seen.merge(beast.beastType().id().getPath(), 1, Integer::sum);
            helper.assertTrue(BeastTraits.of(beast.beastType()).curse(), beast.beastType().id() + " roams the Bookwild, and is no curse beast");
            helper.assertTrue(beast.level() == player.level() && beast.beastLevel() >= 3, "a weak beast in " + name + ": level " + beast.beastLevel());
            beast.discard();
        }
        System.out.println("BOOKWILD 40 hunts in " + name + ", where " + living + " live: " + seen);
        helper.assertTrue(seen.keySet().containsAll(living), "some that live in " + name + " never come: " + seen);
        helper.assertTrue(seen.values().stream().mapToInt(Integer::intValue).sum() >= 30, "hunts in " + name + " find hardly any place: " + seen);
        return seen;
    }

    private static boolean isCave(ServerLevel wild, Vec3 feet) {
        BlockPos pos = BlockPos.containing(feet);
        return wild.getBlockState(pos).is(Blocks.CAVE_AIR) || wild.getBlockState(pos.above()).is(Blocks.CAVE_AIR);
    }

    /** One way in, three halls that each lie deeper, and then it is over: it is joined to no other cave. All of it can be walked. */
    @GameTest(maxTicks = 2400)
    public void cavesGoDownAndEnd(GameTestHelper helper) {
        ServerLevel wild = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION);
        CaveFeature.Land land = CaveFeature.Land.of(wild);
        int cell = CaveFeature.CELL, looked = 0, caves = 0;
        List<CaveFeature.Cave> some = new ArrayList<>();
        for (int x = -5; x < 5; x++) {
            for (int z = -5; z < 5; z++) {
                CaveFeature.Cave cave = CaveFeature.at(wild.getSeed(), land, x * cell, z * cell);
                looked++;
                if (cave != null) {
                    caves++;
                    if (caves % 20 == 1 && some.size() < 3) {
                        some.add(cave);
                    }
                }
            }
        }
        System.out.println("CAVES in " + caves + " of " + looked + " places, each " + cell + " blocks wide");
        helper.assertTrue(caves > looked / 2, "only " + caves + " caves in " + looked + " places");
        for (CaveFeature.Cave cave : some) {
            List<BlockPos> halls = cave.middles();
            BlockPos mouth = cave.mouth(land), middle = halls.get(1);
            int around = cell / 2 + 24;
            BoundingBox box = new BoundingBox(middle.getX() - around, 1, middle.getZ() - around, middle.getX() + around, 90, middle.getZ() + around);
            ChunkPos.rangeClosed(ChunkPos.containing(middle), (around + 15) / 16).forEach(chunk -> wild.getChunk(chunk.x(), chunk.z()));
            // A tree may stand right at the mouth, and nobody can start in its leaves or on its crown.
            Set<BlockPos> ways = Set.of();
            for (BlockPos start : BlockPos.withinManhattan(mouth, 10)) {
                ways = LairTests.walk(wild, box, start.immutable());
                if (ways.size() > 500) {
                    break;
                }
            }
            List<BlockPos> under = ways.stream().filter(pos -> pos.getY() < wild.getHeight(Heightmap.Types.OCEAN_FLOOR, pos.getX(), pos.getZ()) - 5
                && wild.getBlockState(pos).is(Blocks.CAVE_AIR)).toList();
            System.out.println("CAVE from " + mouth + " down to " + halls + ", places to walk " + under.size() + ", the deepest at " + under.stream().mapToInt(BlockPos::getY).min().orElse(0));
            for (int i = 0; i < halls.size(); i++) {
                BlockPos hall = halls.get(i);
                helper.assertTrue(under.stream().anyMatch(pos -> Math.hypot(pos.getX() - hall.getX(), pos.getZ() - hall.getZ()) < 16 && Math.abs(pos.getY() - hall.getY()) < 7),
                    "no way from " + mouth + " to hall " + i + " at " + hall);
                helper.assertTrue(hall.getY() <= (i == 0 ? mouth : halls.get(i - 1)).getY() - 6, "hall " + i + " doesn't lie deeper, at " + hall);
            }
            // From the last hall, and not high enough to get out.
            BoundingBox below = new BoundingBox(box.minX(), 1, box.minZ(), box.maxX(), 40, box.maxZ());
            BlockPos deepest = under.stream().min(Comparator.comparingInt(BlockPos::getY)).orElseThrow();
            for (BlockPos pos : LairTests.walk(wild, below, deepest)) {
                helper.assertTrue(Math.max(Math.abs(pos.getX() - middle.getX()), Math.abs(pos.getZ() - middle.getZ())) < around - 8, "the cave at " + middle + " goes on at " + pos);
            }
        }
        helper.succeed();
    }

    /** No plant, litter or spike without something that holds it, no leaves without a tree, no spike that runs into a block, and no reeds but on the beach. */
    @GameTest(maxTicks = 2400)
    public void nothingFloats(GameTestHelper helper) {
        ServerLevel wild = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION);
        Map<String, Integer> wrong = new TreeMap<>();
        Map<String, String> where = new TreeMap<>();
        int reeds = look(wild, new ChunkPos(-12, -12), 24, wrong, where);
        // And where the caves open, because there the ground is dug away after the next chunk may have grown its trees.
        CaveFeature.Land land = CaveFeature.Land.of(wild);
        int mouths = 0;
        for (int i = 0; i < 24; i++) {
            CaveFeature.Cave cave = CaveFeature.at(wild.getSeed(), land, (4 + i % 6) * CaveFeature.CELL, (4 + i / 6) * CaveFeature.CELL);
            if (cave != null) {
                ChunkPos mouth = ChunkPos.containing(cave.mouth(land));
                look(wild, new ChunkPos(mouth.x() - 2, mouth.z() - 2), 5, wrong, where);
                mouths++;
            }
        }
        // A tree of the next chunk may still grow a branch over a spike of ice.
        wrong.computeIfPresent("spellbeasts:white_ice_spike runs into a block", (what, times) -> times < 3 ? null : times);
        System.out.println("BOOKWILD floating, also at " + mouths + " caves: " + wrong + "\nBOOKWILD floating for example at " + where);
        System.out.println("BOOKWILD reeds on the beaches: " + reeds);
        helper.assertTrue(reeds > 20, "hardly any reeds: " + reeds);
        helper.assertTrue(wrong.isEmpty(), "floating or cut off: " + wrong + ", for example at " + where);
        helper.succeed();
    }

    /** Looks at all but the outermost of so many chunks. Returns the number of reeds. */
    private static int look(ServerLevel wild, ChunkPos from, int chunks, Map<String, Integer> wrong, Map<String, String> where) {
        BookwildSurvey.generate(wild, from.x(), from.z(), chunks);
        BlockPos low = new BlockPos(from.getMinBlockX() + 16, 1, from.getMinBlockZ() + 16), high = new BlockPos(from.getMinBlockX() + chunks * 16 - 17, 130, from.getMinBlockZ() + chunks * 16 - 17);
        int reeds = 0;
        Set<BlockPos> leaves = new HashSet<>();
        ArrayDeque<BlockPos> held = new ArrayDeque<>();
        for (BlockPos pos : BlockPos.betweenClosed(low, high)) {
            BlockState state = wild.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            String what = null;
            if (!state.canSurvive(wild, pos)) {
                what = state.typeHolder().getRegisteredName() + " floats";
            } else if (state.is(BookwildBlocks.QUILL_REED) && !wild.getBlockState(pos.below()).is(BookwildBlocks.QUILL_REED)) {
                reeds++;
                if (!wild.getBlockState(pos.below()).is(Blocks.MUD)) {
                    what = "a reed stands off the beach";
                }
            } else if (state.getBlock() instanceof SpikeBlock) {
                BlockState next = wild.getBlockState(pos.relative(state.getValue(SpikeBlock.HANGING) ? Direction.DOWN : Direction.UP));
                if (next.is(state.getBlock()) ? next.getValue(SpikeBlock.HANGING) != state.getValue(SpikeBlock.HANGING) : state.getValue(SpikeBlock.THICK) > 0 || next.canOcclude()) {
                    what = state.typeHolder().getRegisteredName() + " runs into a block";
                }
            } else if (state.is(BlockTags.LEAVES)) {
                leaves.add(pos.immutable());
            } else if (state.is(BlockTags.LOGS)) {
                held.add(pos.immutable());
            }
            if (what != null) {
                wrong.merge(what, 1, Integer::sum);
                where.putIfAbsent(what, pos.toShortString() + " on " + wild.getBlockState(pos.below()).typeHolder().getRegisteredName());
            }
        }
        // Leaves that no tree holds, also not over other leaves. At the border the tree may be outside.
        while (!held.isEmpty()) {
            for (BlockPos beside : around(held.poll())) {
                if (leaves.remove(beside)) {
                    held.add(beside.immutable());
                }
            }
        }
        leaves.removeIf(pos -> pos.getX() < low.getX() + 12 || pos.getZ() < low.getZ() + 12 || pos.getX() > high.getX() - 12 || pos.getZ() > high.getZ() - 12);
        for (BlockPos pos : leaves) {
            wrong.merge("leaves without a tree", 1, Integer::sum);
            where.putIfAbsent("leaves without a tree", pos.toShortString());
        }
        return reeds;
    }

    private static Iterable<BlockPos> around(BlockPos pos) {
        return BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1));
    }

    /** Down in the caves come those of the caves, and they come in the caves. */
    @GameTest(maxTicks = 20000)
    public void cavesHaveTheirOwnBeasts(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, 2, 4.5));
        ServerLevel wild = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION);
        Fixtures.run(player, "spellbeasts bookwild caves");
        ChunkPos[] awake = {null};
        helper.startSequence()
            .thenWaitUntil(() -> Fixtures.assertInTime(helper, player.level() == wild && isCave(wild, player.position()), "the command should lead to the caves"))
            .thenExecute(() -> {
                awake[0] = ChunkPos.containing(player.blockPosition());
                wild.getChunkSource().addTicketWithRadius(TicketType.FORCED, awake[0], 6);
            })
            .thenWaitUntil(() -> Fixtures.assertInTime(helper, BlockPos.betweenClosedStream(-3, 0, -3, 3, 0, 3)
                .allMatch(chunk -> wild.isPositionEntityTicking(player.blockPosition().offset(chunk.getX() * 16, 0, chunk.getZ() * 16))), "the caves aren't awake yet"))
            .thenExecute(() -> {
                Map<String, Integer> seen = new TreeMap<>();
                for (int i = 0; i < 40; i++) {
                    BeastEntity beast = Hunts.start(player);
                    if (beast != null) {
                        seen.merge(beast.beastType().id().getPath(), 1, Integer::sum);
                        helper.assertTrue(isCave(wild, beast.position()), "it came outside the caves, at " + beast.position());
                        beast.discard();
                    }
                }
                System.out.println("BOOKWILD 40 hunts in the caves: " + seen);
                helper.assertValueEqual(seen.keySet(), Set.of("bloat_leech", "grave_rat", "horn_snail"), "beasts of the caves");
                helper.assertTrue(seen.values().stream().mapToInt(Integer::intValue).sum() >= 30, "hardly any place in the caves: " + seen);
                wild.getChunkSource().removeTicketWithRadius(TicketType.FORCED, awake[0], 6);
                Fixtures.leave(player);
            })
            .thenSucceed();
    }

    /** The test command goes there from anywhere, and home from anywhere there. */
    @GameTest(maxTicks = 3000)
    public void commandGoesThereAndBack(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, 2, 4.5));
        Vec3 before = player.position();
        Fixtures.run(player, "spellbeasts bookwild");
        // The player goes when the land there is made, which happens in the background.
        helper.startSequence()
            .thenWaitUntil(() -> Fixtures.assertInTime(helper, player.level().dimension() == BookwildModule.DIMENSION, "the command should lead to the Bookwild"))
            .thenExecute(() -> {
                Fixtures.run(player, "spellbeasts bookwild");
                helper.assertTrue(player.level() == helper.getLevel(), "the command should lead back home");
                helper.assertTrue(player.position().distanceTo(before) < 4, "should come back where the command was used");
                Fixtures.leave(player);
            })
            .thenSucceed();
    }

    private static void assertRoomToStand(GameTestHelper helper, ServerLevel level, Vec3 spot) {
        BlockPos feet = BlockPos.containing(spot.add(0, 0.1, 0));
        helper.assertTrue(level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
            && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
            && !level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty(), "no room to stand at " + feet);
    }

    /** Every biome with everything that belongs in it, in the shapes that other features and the texts in the game promise. */
    @GameTest(maxTicks = 400)
    public void landIsComplete(GameTestHelper helper) {
        ServerLevel wild = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION);
        for (long seed = 1; seed <= 4; seed++) {
            Map<String, Integer> shares = BookwildSurvey.shares(wild, seed);
            System.out.println("BOOKWILD percent of land on seed " + seed + ": " + shares);
            helper.assertTrue(shares.size() == 5, "a biome is missing on seed " + seed + ": " + shares);
        }
        helper.assertTrue(!wild.canHaveWeather() && helper.getLevel().canHaveWeather(), "only the Bookwild should be without weather");
        System.out.println("BOOKWILD ms per chunk: " + BookwildSurvey.generate(wild, -12, -12, 24));
        BookwildSurvey land = BookwildSurvey.of(wild, -12, -12, 24);
        System.out.println("BOOKWILD biomes " + land.biomes);
        System.out.println("BOOKWILD blocks " + land.blocks);
        for (String biome : land.heights.keySet()) {
            System.out.println("BOOKWILD ground in " + biome + ": " + land.height(biome, 0) + " to " + land.height(biome, 0.999) + ", tenths "
                + land.height(biome, 0.1) + " / " + land.height(biome, 0.5) + " / " + land.height(biome, 0.9));
        }
        int fen = land.biomes.getOrDefault("ink_fen", 0);
        System.out.println("BOOKWILD lakes " + 100 * land.lakeColumns / Math.max(1, fen) + " % of the fen");
        helper.assertTrue(land.lakeColumns * 4 > fen, "less than a quarter of the fen is ink");
        helper.assertTrue(land.height("black_spires", 0.95) - land.height("black_spires", 0.1) >= 15, "the spires are low");
        helper.assertTrue(land.height("paper_forest", 0.9) - land.height("paper_forest", 0.1) >= 6, "the forest is flat");
        System.out.println("BOOKWILD grounds " + land.grounds);
        // A biome's edge is ragged, so a little of the neighbor's ground is fine.
        helper.assertTrue(land.groundShare("paper_forest", "crimson_moss") > 0.7 && land.groundShare("paper_forest", "paper_turf") < 0.1, "the red trees should stand on moss");
        helper.assertTrue(land.groundShare("black_spires", "pressed_paper") > land.groundShare("black_spires", "crimson_moss"), "the spires should be mostly rock");
        helper.assertTrue(land.groundShare("black_spires", "crimson_moss") > 0.1, "the spires should have some moss");
        long open = land.grounds.entrySet().stream().filter(entry -> entry.getKey().endsWith(" pale_stone")).mapToInt(Map.Entry::getValue).sum();
        helper.assertTrue(open == 0, "white stone lies open in " + open + " places");
        helper.assertTrue(land.groundShare("blank_page", "crimson_moss") < 0.15 && land.groundShare("blank_page", "powder_snow") > 0.03
            && land.groundShare("blank_page", "white_ice") > 0.05 && land.groundShare("blank_page", "gravel") > 0.05, "the grove should be snow, ice and stone");
        assertBeachTreesAreDead(helper, wild);
        for (String block : new String[] {"white_lily", "frost_fern", "powder_snow", "runesilver_ore", "pale_stone", "paper_log", "page_leaves", "page_grass", "wax_bloom", "firecap", "quill_reed", "ink", "black_log", "bleached_log", "thorny_bleached_log", "crimson_leaves",
            "golden_leaves", "crimson_moss", "crimson_strands", "white_strands", "golden_strands", "red_lily_pad", "ember_bloom", "tall_crimson_fern", "crimson_litter", "white_litter", "golden_litter", "leaf_litter", "bramble", "poison_cap",
            "bone_block", "black_spike", "white_ice", "white_ice_spike", "snow", "lava", "magma_block", "mud", "red_mushroom_block"}) {
            helper.assertTrue(land.count(block) > 0, "no " + block + " anywhere");
        }
        System.out.println("BOOKWILD mushrooms " + land.mushrooms);
        int burning = 0, forest = 0;
        for (Map.Entry<String, Integer> found : land.mushrooms.entrySet()) {
            helper.assertTrue(!found.getKey().endsWith("poison_cap open"), "poison caps in the open: " + found);
            if (found.getKey().contains("firecap")) {
                burning += found.getValue();
                forest += found.getKey().startsWith("paper_forest") ? found.getValue() : 0;
            }
        }
        // A group at the edge of the forest reaches a few blocks past it.
        helper.assertTrue(forest > burning * 0.8, "firecaps outside the red forest: " + land.mushrooms);
        System.out.println("BOOKWILD plants " + land.plants);
        helper.assertTrue(land.plants.getOrDefault("blank_page frost_fern", 0) > land.count("frost_fern") * 0.8, "ferns outside the grove: " + land.plants);
        helper.assertTrue(land.plants.getOrDefault("golden_plains bramble", 0) * 100 > land.biomes.getOrDefault("golden_plains", 0), "the plains should be full of brambles: " + land.plants);
        // The patches are far apart and only in the plains, of which there are few around the middle.
        BlockPos middle = BookwildSurvey.middleOf(wild, BookwildModule.GOLDEN_PLAINS);
        int chunkX = (middle.getX() >> 4) - 12, chunkZ = (middle.getZ() >> 4) - 12;
        BookwildSurvey.generate(wild, chunkX, chunkZ, 24);
        BookwildSurvey plains = BookwildSurvey.of(wild, chunkX, chunkZ, 24);
        System.out.println("BOOKWILD plains " + plains.biomes + " with red earth " + plains.count("red_terracotta") + " lava " + plains.count("lava"));
        helper.assertTrue(plains.count("red_terracotta") > 0, "no cracked red earth in the plains");
        assertMagmaIsInside(helper, wild);
        helper.assertTrue(land.count("crimson_leaves") * 5 > land.biomes.getOrDefault("paper_forest", 0), "the forest has too few trees");
        helper.succeed();
    }

    /** Nothing with leaves grows out of the mud beside the oil. */
    private static void assertBeachTreesAreDead(GameTestHelper helper, ServerLevel wild) {
        int dead = 0, living = 0;
        for (BlockPos foot : BlockPos.betweenClosed(-180, 36, -180, 179, 44, 179)) {
            BlockState log = wild.getBlockState(foot);
            if (!log.is(BlockTags.LOGS) || log.getValue(RotatedPillarBlock.AXIS) != Direction.Axis.Y || wild.getBlockState(foot.below()).is(BlockTags.LOGS)) {
                continue;
            }
            if (Direction.Plane.HORIZONTAL.stream().filter(side -> wild.getBlockState(foot.below().relative(side)).is(Blocks.MUD)).count() > 1) {
                if (log.is(BookwildBlocks.PAPER_LOG)) {
                    dead++;
                } else {
                    living++;
                    System.out.println("BOOKWILD living tree on the beach at " + foot.toShortString() + " of " + log);
                }
            }
        }
        System.out.println("BOOKWILD trees on the beach: dead " + dead + ", living " + living);
        helper.assertTrue(dead > 0 && living == 0, living + " living trees on the beach");
    }

    /** The glow in the spires shows only through the split in front of it, and never lies on the outside of a mountain. */
    private static void assertMagmaIsInside(GameTestHelper helper, ServerLevel wild) {
        int all = 0, outside = 0;
        for (BlockPos pos : BlockPos.betweenClosed(-180, 42, -180, 179, 120, 179)) {
            if (!wild.getBlockState(pos).is(Blocks.MAGMA_BLOCK)) {
                continue;
            }
            all++;
            // A cave that runs past the back of a split is still inside the mountain.
            long open = Direction.Plane.HORIZONTAL.stream().map(side -> wild.getBlockState(pos.relative(side)))
                    .filter(beside -> !beside.canOcclude() && !beside.is(Blocks.CAVE_AIR)).count();
            if (open > 1) {
                outside++;
                System.out.println("BOOKWILD magma outside at " + pos.toShortString());
            }
        }
        System.out.println("BOOKWILD magma in the spires " + all + ", outside " + outside);
        helper.assertTrue(all > 0 && outside == 0, outside + " of " + all + " magma blocks lie outside");
    }

    /** {@code /spellbeasts bookwild <place>} for every place but the ruin and the arena, which the test server never makes. From home and from one to the next. */
    @GameTest(maxTicks = 2400)
    public void theTourGoesEverywhere(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 2, 3.5));
        Map<String, String> biomes = Map.of("red_forest", "paper_forest", "white_grove", "blank_page", "black_spires", "black_spires",
            "black_lakes", "ink_fen", "golden_plains", "golden_plains");
        GameTestSequence tour = helper.startSequence();
        for (String place : List.of("red_forest", "white_grove", "black_spires", "black_lakes", "golden_plains", "caves")) {
            Vec3[] before = new Vec3[1];
            tour.thenExecute(() -> {
                before[0] = player.position();
                Fixtures.run(player, "spellbeasts bookwild " + place);
            }).thenWaitUntil(() -> {
                helper.assertTrue(player.level().dimension() == BookwildModule.DIMENSION && !player.position().equals(before[0]), "still on the way to " + place);
                System.out.println("TOUR " + place + " " + player.position() + " " + player.getYRot());
                assertRoomToStand(helper, player.level(), player.position());
                if (place.equals("caves")) {
                    helper.assertTrue(player.getY() < 36 && player.level().getBlockState(player.blockPosition()).is(Blocks.CAVE_AIR), "not in a cave but at " + player.position());
                } else {
                    helper.assertTrue(player.level().getBiome(player.blockPosition()).is(Spellbeasts.id(biomes.get(place))), place + " is another biome");
                }
            });
        }
        tour.thenExecute(() -> Fixtures.leave(player)).thenSucceed();
    }

    /** The test server can't read dimensions from data packs, so its world preset repeats ours. They must not drift apart. */
    @GameTest
    public void testServerUsesTheRealDimension(GameTestHelper helper) throws IOException {
        JsonObject real = read(helper, Spellbeasts.id("dimension/bookwild.json"));
        JsonObject preset = read(helper, Identifier.withDefaultNamespace("worldgen/world_preset/flat_all_dimensions.json"));
        helper.assertTrue(preset.getAsJsonObject("dimensions").getAsJsonObject("spellbeasts:bookwild").equals(real), "copy dimension/bookwild.json into the preset");
        helper.succeed();
    }

    /** As the game reads it: the base mod's tests have a world without the Bookwild, and the one from here wins. */
    private static JsonObject read(GameTestHelper helper, Identifier file) throws IOException {
        try (Reader reader = helper.getLevel().getServer().getResourceManager().openAsReader(file)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
