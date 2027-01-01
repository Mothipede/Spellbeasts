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
import dev.spellbeasts.bookwild.DoorwayBlock;
import dev.spellbeasts.bookwild.Doorways;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.test.Fixtures;
import java.io.IOException;
import java.io.Reader;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import dev.spellbeasts.config.ExtendedConfig;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Tests that need the real Bookwild: the trip there and back, and the land itself. */
public class BookwildWorldTests {
    private static final BlockPos GAP = new BlockPos(3, 2, 4);
    /** Radius in chunks that covers every place where a hunt can begin, 80 blocks away, and the two rows around it that must be loaded too. */
    private static final int AWAKE = 8;

    /** Two bookshelves on a floor, with a page opened by a player using a beast book, the way it's meant to be done. */
    private static BlockPos openPage(GameTestHelper helper, ServerPlayer player) {
        Fixtures.floor(helper);
        helper.setBlock(GAP.west(), Blocks.CHISELED_BOOKSHELF);
        helper.setBlock(GAP.east(), Blocks.CHISELED_BOOKSHELF);
        useOnShelf(helper, player, ExtendedItems.BEAST_BOOK);
        helper.assertBlockPresent(BookwildBlocks.DOORWAY, GAP);
        helper.assertTrue(player.getMainHandItem().is(ExtendedItems.BEAST_BOOK), "the book should not be used up");
        return helper.absolutePos(GAP);
    }

    private static void useOnShelf(GameTestHelper helper, ServerPlayer player, Item item) {
        // The old way in, off unless somebody turns it on.
        ExtendedConfig.get().bookshelfDoorways = true;
        ItemStack book = Fixtures.hold(player, item);
        BlockPos shelf = helper.absolutePos(GAP.east());
        player.gameMode.useItemOn(player, helper.getLevel(), book, InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(shelf), Direction.SOUTH, shelf, false));
    }

    /** A second way in high above the first, close enough to share its page there. Only its place and the ground around it matter. */
    private static BlockPos secondDoorway(GameTestHelper helper, BlockPos firstGap) {
        BlockPos gap = firstGap.above(40);
        BlockPos.betweenClosed(gap.offset(-1, -1, -2), gap.offset(1, -1, 2))
            .forEach(pos -> helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        return gap;
    }

    private static TeleportTransition through(ServerLevel level, Entity traveller, BlockPos page) {
        return ((DoorwayBlock) BookwildBlocks.DOORWAY).getPortalDestination(level, traveller, page);
    }

    @GameTest(maxTicks = 400)
    public void tripThereAndBack(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 2, 6.5));
        BlockPos gap = openPage(helper, player);
        Vec3 door = Vec3.atBottomCenterOf(gap);
        ServerLevel home = helper.getLevel();

        // Opening the page has started to load the land, but the test goes through at once, so this is the longest anybody waits.
        long start = System.nanoTime();
        TeleportTransition there = through(home, player, gap.above());
        System.out.println("BOOKWILD first trip prepared in ms: " + (System.nanoTime() - start) / 1000000);
        ServerLevel wild = there.newLevel();
        helper.assertTrue(wild.dimension() == BookwildModule.DIMENSION, "should lead to the Bookwild");
        helper.assertTrue(there.position().y >= 40, "should arrive on the ground, not at " + there.position());
        assertRoomToStand(helper, wild, there.position());
        BlockPos page = findPage(helper, wild, there.position());
        helper.assertTrue(wild.getBlockState(page).getValue(DoorwayBlock.PERMANENT), "the page there should never close");
        helper.assertValueEqual(through(home, player, gap).position(), there.position(), "place of the second arrival");

        helper.assertTrue(Fixtures.has(player, "between_the_lines"), "Advancement");
        player.teleport(there);
        TeleportTransition back = through(wild, player, page);
        helper.assertTrue(back.newLevel() == home, "should lead home");
        helper.assertTrue(back.position().distanceTo(door) < 4, "should come out beside the bookshelves");
        assertRoomToStand(helper, home, back.position());

        // Walled in: the player's spawn point takes over.
        fill(home, gap, Blocks.STONE.defaultBlockState());
        TeleportTransition spawn = through(wild, player, page);
        helper.assertTrue(spawn != null && spawn.position().distanceTo(door) > 4, "a blocked exit should lead to the spawn point");
        fill(home, gap, Blocks.AIR.defaultBlockState());
        Fixtures.leave(player);
        helper.succeed();
    }

    /** The page finds and makes its land in the background and lets nobody through before. Then the trip must not stop the server. */
    @GameTest(maxTicks = 3000)
    public void landIsReadyWhenThePageOpens(GameTestHelper helper) {
        ServerLevel home = helper.getLevel();
        // Far from the other tests, so nothing there is made yet.
        BlockPos gap = helper.absolutePos(GAP).offset(3000, 100, 3000);
        home.setBlockAndUpdate(gap.west(), Blocks.CHISELED_BOOKSHELF.defaultBlockState());
        home.setBlockAndUpdate(gap.east(), Blocks.CHISELED_BOOKSHELF.defaultBlockState());
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 2, 6.5));
        long opened = System.nanoTime();
        helper.assertTrue(Doorways.open(home, gap.west()), "no page opened");
        long searched = System.nanoTime();
        helper.assertFalse(Doorways.isReady(home, gap), "nobody has been there, so the land can't be ready");
        long[] trip = {-1};
        helper.succeedWhen(() -> {
            Fixtures.assertInTime(helper, Doorways.isReady(home, gap), "the land never got ready");
            // Only the first trip counts, also when this runs again because it took too long.
            if (trip[0] < 0) {
                long start = System.nanoTime();
                through(home, player, gap);
                trip[0] = (System.nanoTime() - start) / 1_000_000;
                System.out.println("BOOKWILD opening took " + (searched - opened) / 1_000_000 + " ms, the land " + (start - searched) / 1_000_000
                    + " ms in the background, the first trip " + trip[0] + " ms");
                Fixtures.leave(player);
            }
            helper.assertTrue(trip[0] < 1000, "the first trip stops the server for " + trip[0] + " ms");
        });
    }

    private static void fill(ServerLevel level, BlockPos middle, BlockState state) {
        BlockPos.betweenClosed(middle.offset(-4, -1, -4), middle.offset(4, 5, 4)).forEach(pos -> level.setBlockAndUpdate(pos, state));
    }

    /** Two players, two doorways side by side: they share a page there, and both come out where they went in. */
    @GameTest(maxTicks = 400)
    public void doorwaysShareAPageButNotTheWayHome(GameTestHelper helper) {
        ServerPlayer first = Fixtures.player(helper, new Vec3(3.5, 2, 6.5));
        ServerPlayer second = Fixtures.player(helper, new Vec3(3.5, 2, 6.5));
        ServerLevel home = helper.getLevel();
        BlockPos firstGap = openPage(helper, first);
        BlockPos secondGap = secondDoorway(helper, firstGap);
        TeleportTransition a = through(home, first, firstGap);
        TeleportTransition b = through(home, second, secondGap);
        ServerLevel wild = a.newLevel();
        BlockPos firstPage = findPage(helper, wild, a.position());
        BlockPos secondPage = findPage(helper, wild, b.position());
        helper.assertValueEqual(secondPage, firstPage, "the page of a doorway close by");
        first.teleport(a);
        second.teleport(b);
        helper.assertTrue(through(wild, first, secondPage).position().distanceTo(Vec3.atBottomCenterOf(firstGap)) < 4,
            "the first player should go back to the first doorway");
        helper.assertTrue(through(wild, second, firstPage).position().distanceTo(Vec3.atBottomCenterOf(secondGap)) < 4,
            "the second player should go back to the second doorway");
        Fixtures.leave(first);
        Fixtures.leave(second);
        helper.succeed();
    }

    /** Whoever rides through goes home the same way, not to where they once walked in. */
    @GameTest(maxTicks = 400)
    public void ridersGoBackToWhereTheyCameIn(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 2, 6.5));
        ServerLevel home = helper.getLevel();
        BlockPos walkedIn = openPage(helper, player);
        BlockPos rodeIn = secondDoorway(helper, walkedIn);
        through(home, player, walkedIn);
        Entity pig = helper.spawn(EntityTypes.PIG, 3, 2, 6);
        player.startRiding(pig, true, false);
        TeleportTransition there = through(home, pig, rodeIn);
        BlockPos page = findPage(helper, there.newLevel(), there.position());
        assertLeadsTo(helper, there.newLevel(), pig, page, rodeIn);
        player.stopRiding();
        assertLeadsTo(helper, there.newLevel(), player, page, rodeIn);
        pig.discard();
        Fixtures.leave(player);
        helper.succeed();
    }

    private static void assertLeadsTo(GameTestHelper helper, ServerLevel wild, Entity traveller, BlockPos page, BlockPos gap) {
        Vec3 home = through(wild, traveller, page).position();
        helper.assertTrue(home.distanceTo(Vec3.atBottomCenterOf(gap)) < 4, traveller.getType() + " came home at " + home + " instead of near " + gap);
    }

    /** Pets and thrown things follow their owner's last trip. An empty boat goes back to where it came in itself. */
    @GameTest(maxTicks = 400)
    public void petsAndThingsGoToTheRightHome(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 2, 6.5));
        ServerLevel home = helper.getLevel();
        // The shared page belongs to the first doorway, and everybody here uses the second.
        BlockPos first = openPage(helper, player);
        BlockPos second = secondDoorway(helper, first);
        TeleportTransition there = through(home, player, first);
        BlockPos page = findPage(helper, there.newLevel(), there.position());
        Entity boat = helper.spawn(EntityTypes.OAK_BOAT, 3, 2, 6);
        through(home, boat, second);
        assertLeadsTo(helper, there.newLevel(), boat, page, second);

        Wolf dog = helper.spawn(EntityTypes.WOLF, 3, 2, 6);
        dog.tame(player);
        ItemEntity thrown = helper.spawnItem(Items.CAKE, new Vec3(3, 2, 6));
        thrown.setThrower(player);
        through(home, dog, first);
        through(home, player, second);
        assertLeadsTo(helper, there.newLevel(), dog, page, second);
        assertLeadsTo(helper, there.newLevel(), thrown, page, second);
        List.of(boat, dog, thrown).forEach(Entity::discard);
        Fixtures.leave(player);
        helper.succeed();
    }

    /** After a death there, an empty chained book opens one page. Without that it is no use on a shelf. */
    @GameTest(maxTicks = 400)
    public void chainedBookOpensOnePageAfterADeath(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 2, 6.5));
        BlockPos gap = openPage(helper, player);
        player.teleport(through(helper.getLevel(), player, gap));
        helper.setBlock(GAP, Blocks.AIR);
        useOnShelf(helper, player, ExtendedItems.CHAINED_BOOK);
        helper.assertBlockNotPresent(BookwildBlocks.DOORWAY, GAP);
        player.die(player.damageSources().generic());
        // Through the respawn, because that makes a new player.
        ServerPlayer again = helper.getLevel().getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        useOnShelf(helper, again, ExtendedItems.CHAINED_BOOK);
        helper.assertBlockPresent(BookwildBlocks.DOORWAY, GAP);
        helper.setBlock(GAP, Blocks.AIR);
        useOnShelf(helper, again, ExtendedItems.CHAINED_BOOK);
        helper.assertBlockNotPresent(BookwildBlocks.DOORWAY, GAP);
        Fixtures.leave(again);
        helper.succeed();
    }

    /** The whole way as the game does it: something falls into the page and lies on the ground over there. */
    @GameTest(maxTicks = 3000)
    public void thingsFallThroughThePage(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 2, 6.5));
        BlockPos gap = openPage(helper, player);
        Fixtures.leave(player);
        ItemEntity thrown = helper.spawnItem(Items.CAKE, Vec3.atBottomCenterOf(GAP));
        ServerLevel wild = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION);
        helper.succeedWhen(() -> {
            Fixtures.assertInTime(helper, Doorways.isReady(helper.getLevel(), gap), "the land never got ready");
            helper.assertTrue(thrown.isRemoved(), "the cake is still here");
            helper.assertFalse(wild.getEntities(EntityTypes.ITEM, item -> item.getItem().is(Items.CAKE)).isEmpty(), "no cake in the Bookwild");
        });
    }

    /** With a small world border in the Bookwild, the page still stands inside it. All in one tick, because other tests are there too. */
    @GameTest(maxTicks = 400)
    public void arrivalStaysInsideTheBorder(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 2, 6.5));
        BlockPos gap = openPage(helper, player);
        WorldBorder border = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION).getWorldBorder();
        double size = border.getSize(), x = border.getCenterX(), z = border.getCenterZ();
        border.setCenter(-4000, -4000);
        border.setSize(200);
        try {
            Vec3 arrival = through(helper.getLevel(), player, gap.above(80)).position();
            helper.assertTrue(border.isWithinBounds(arrival), "arrived outside the border, at " + arrival);
        } finally {
            border.setCenter(x, z);
            border.setSize(size);
        }
        Fixtures.leave(player);
        helper.succeed();
    }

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
                sequence.thenExecute(() -> Hunts.start(player)).thenIdle(5).thenExecute(() -> {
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
            // About a quarter would be fair. The rest is luck.
            int hunts = all.values().stream().mapToInt(Integer::intValue).sum();
            helper.assertTrue(all.values().stream().allMatch(count -> count < hunts * 0.4), "one beast comes far too often: " + all);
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

    private static BlockPos findPage(GameTestHelper helper, ServerLevel level, Vec3 near) {
        for (BlockPos pos : BlockPos.withinManhattan(BlockPos.containing(near), 4)) {
            if (level.getBlockState(pos).is(BookwildBlocks.DOORWAY) && !level.getBlockState(pos.below()).is(BookwildBlocks.DOORWAY)) {
                return pos.immutable();
            }
        }
        throw helper.assertionException(Component.literal("no page near " + near));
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
        for (String block : new String[] {"runesilver_ore", "pale_stone", "chest", "paper_log", "page_leaves", "page_grass", "wax_bloom", "inkcap", "quill_reed", "ink", "black_log", "bleached_log", "thorny_bleached_log", "crimson_leaves",
            "golden_leaves", "crimson_moss", "crimson_strands", "white_strands", "golden_strands", "red_lily_pad", "ember_bloom", "tall_crimson_fern", "bramble", "poison_cap",
            "bone_block", "black_spike", "white_ice", "white_ice_spike", "snow", "lava", "magma_block", "mud", "red_mushroom_block"}) {
            helper.assertTrue(land.count(block) > 0, "no " + block + " anywhere");
        }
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
