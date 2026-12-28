package dev.spellbeasts.test.bookwild;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.DoorwayBlock;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.test.Fixtures;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Tests that need the real Bookwild: the trip there and back, and the land itself. */
public class BookwildWorldTests {
    private static final BlockPos GAP = new BlockPos(3, 2, 4);

    /** Two bookshelves on a floor, with a page opened by a player using a beast book, the way it's meant to be done. */
    private static BlockPos openPage(GameTestHelper helper, ServerPlayer player) {
        Fixtures.floor(helper);
        helper.setBlock(GAP.west(), Blocks.CHISELED_BOOKSHELF);
        helper.setBlock(GAP.east(), Blocks.CHISELED_BOOKSHELF);
        var book = Fixtures.hold(player, ModItems.BEAST_BOOK, false);
        BlockPos shelf = helper.absolutePos(GAP.east());
        player.gameMode.useItemOn(player, helper.getLevel(), book, InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(shelf), Direction.SOUTH, shelf, false));
        helper.assertBlockPresent(BookwildBlocks.DOORWAY, GAP);
        helper.assertTrue(player.getMainHandItem().is(ModItems.BEAST_BOOK), "the book should not be used up");
        return helper.absolutePos(GAP);
    }

    private static TeleportTransition through(ServerLevel level, ServerPlayer player, BlockPos page) {
        return ((DoorwayBlock) BookwildBlocks.DOORWAY).getPortalDestination(level, player, page);
    }

    @GameTest(maxTicks = 400)
    public void tripThereAndBack(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 2, 6.5));
        BlockPos gap = openPage(helper, player);
        Vec3 door = Vec3.atBottomCenterOf(gap);
        ServerLevel home = helper.getLevel();

        TeleportTransition there = through(home, player, gap.above());
        ServerLevel wild = there.newLevel();
        helper.assertTrue(wild.dimension() == BookwildModule.DIMENSION, "should lead to the Bookwild");
        helper.assertTrue(there.position().y > 40, "should arrive on the ground, not at " + there.position());
        assertRoomToStand(helper, wild, there.position());
        BlockPos page = findPage(helper, wild, there.position());
        helper.assertTrue(wild.getBlockState(page).getValue(DoorwayBlock.PERMANENT), "the page there should never close");
        helper.assertValueEqual(through(home, player, gap).position(), there.position(), "place of the second arrival");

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

    private static void fill(ServerLevel level, BlockPos middle, BlockState state) {
        BlockPos.betweenClosed(middle.offset(-4, -1, -4), middle.offset(4, 5, 4)).forEach(pos -> level.setBlockAndUpdate(pos, state));
    }

    /** Two players, two doorways: whichever page they leave by, both come out where they went in. */
    @GameTest(maxTicks = 400)
    public void eachPlayerGoesBackToTheirOwnDoorway(GameTestHelper helper) {
        ServerPlayer first = Fixtures.player(helper, new Vec3(3.5, 2, 6.5));
        ServerPlayer second = Fixtures.player(helper, new Vec3(3.5, 2, 6.5));
        ServerLevel home = helper.getLevel();
        BlockPos firstGap = openPage(helper, first);
        // The second doorway hangs above the first; only its place and the ground around it matter here.
        BlockPos secondGap = firstGap.above(40);
        BlockPos.betweenClosed(secondGap.offset(-1, -1, -2), secondGap.offset(1, -1, 2)).forEach(pos -> home.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        TeleportTransition a = through(home, first, firstGap);
        TeleportTransition b = through(home, second, secondGap);
        ServerLevel wild = a.newLevel();
        BlockPos firstPage = findPage(helper, wild, a.position());
        BlockPos secondPage = findPage(helper, wild, b.position());
        helper.assertFalse(firstPage.equals(secondPage), "each doorway should have its own page");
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

    /** Every biome with everything that belongs in it. Also draws a map: {@code bookwild/map.png} in the test server's folder. */
    @GameTest(maxTicks = 400)
    public void landIsComplete(GameTestHelper helper) {
        ServerLevel wild = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION);
        for (long seed = 1; seed <= 4; seed++) {
            Map<String, Integer> shares = BookwildSurvey.shares(wild, seed);
            System.out.println("BOOKWILD percent of land on seed " + seed + ": " + shares);
            helper.assertTrue(shares.size() == 4, "a biome is missing on seed " + seed + ": " + shares);
        }
        System.out.println("BOOKWILD ms per chunk: " + BookwildSurvey.generate(wild, -12, -12, 24));
        BookwildSurvey land = BookwildSurvey.of(wild, -12, -12, 24, Path.of("bookwild", "map.png"));
        System.out.println("BOOKWILD biomes " + land.biomes);
        System.out.println("BOOKWILD blocks " + land.blocks);
        probe(wild);
        helper.assertTrue(land.paperInCases.isEmpty(), "paper blocks inside bookcases: " + land.paperInCases);
        for (String block : new String[] {"crimson_book", "navy_book", "moss_book", "ochre_book", "plum_book", "runesilver_ore", "ladder", "chest", "barrel",
            "lectern", "paper_log", "page_leaves", "page_grass", "wax_bloom", "inkcap", "quill_reed", "ink"}) {
            helper.assertTrue(land.count(block) > 0, "no " + block + " anywhere");
        }
        helper.assertTrue(land.count("page_leaves") * 5 > land.biomes.getOrDefault("paper_forest", 0), "the forest has too few trees");
        helper.succeed();
    }

    // PROBE START
    private static void probe(ServerLevel wild) {
        var features = wild.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.PLACED_FEATURE);
        var random = wild.getRandom();
        for (String name : new String[] {"forest_trees", "patch_page_grass", "wax_blooms", "quill_reeds"}) {
            var feature = features.getValue(dev.spellbeasts.Spellbeasts.id(name));
            var context = new net.minecraft.world.level.levelgen.placement.PlacementContext(wild, wild.getChunkSource().getGenerator(), java.util.Optional.of(feature));
            java.util.List<BlockPos> at = new java.util.ArrayList<>();
            for (int x = -12; x < 12; x++) {
                for (int z = -12; z < 12; z++) {
                    at.add(new BlockPos(x * 16, 0, z * 16));
                }
            }
            StringBuilder line = new StringBuilder("BOOKWILD probe " + name + " " + at.size());
            for (var step : feature.placement()) {
                java.util.List<BlockPos> next = new java.util.ArrayList<>();
                at.forEach(pos -> step.modify(context, random, pos, next::add));
                at = next;
                line.append(" > ").append(step.getClass().getSimpleName()).append(' ').append(at.size());
            }
            int placed = 0;
            for (BlockPos pos : at) {
                placed += feature.feature().value().place(wild, wild.getChunkSource().getGenerator(), random, pos) ? 1 : 0;
            }
            System.out.println(line + " > placed " + placed);
        }
    }
    // PROBE END
    /** The test server can't read dimensions from data packs, so its world preset repeats ours. They must not drift apart. */
    @GameTest
    public void testServerUsesTheRealDimension(GameTestHelper helper) throws IOException {
        JsonObject real = read("/data/spellbeasts/dimension/bookwild.json");
        JsonObject preset = read("/data/minecraft/worldgen/world_preset/flat_all_dimensions.json");
        helper.assertTrue(preset.getAsJsonObject("dimensions").getAsJsonObject("spellbeasts:bookwild").equals(real), "copy dimension/bookwild.json into the preset");
        helper.succeed();
    }

    private static JsonObject read(String path) throws IOException {
        try (InputStreamReader reader = new InputStreamReader(BookwildWorldTests.class.getResourceAsStream(path))) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}