package dev.spellbeasts.map;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.places.TestLair;
import dev.spellbeasts.rune.RuneItems;
import dev.spellbeasts.test.Fixtures;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.Vec3;

/** Maps to lairs. {@code spellbeasts_test:test_lair} stands in for a real lair and belongs to the snow, of which the test world has none. */
public final class MapTests {
    static final ResourceKey<Structure> LAIR = ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath("spellbeasts_test", "test_lair"));
    private static final BlockPos TABLE = new BlockPos(4, 2, 5);

    // The table

    @GameTest
    public void theTableMakesAMap(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        MapTableMenu menu = open(helper, player);
        menu.getSlot(MapTableMenu.MAP).set(new ItemStack(Items.MAP));
        menu.getSlot(MapTableMenu.LAPIS).set(new ItemStack(Items.LAPIS_LAZULI, 2));
        menu.getSlot(MapTableMenu.PLACE).set(new ItemStack(Items.BONE, 3));
        helper.assertFalse(menu.getSlot(MapTableMenu.RESULT).hasItem(), "Two lapis are not enough");
        menu.getSlot(MapTableMenu.LAPIS).set(new ItemStack(Items.LAPIS_LAZULI, 5));
        ItemStack shown = menu.getSlot(MapTableMenu.RESULT).getItem();
        helper.assertTrue(ItemStack.matches(shown, LairMapItem.of(BeastGroup.DESERT, MapStrength.WEAK)), "A bone should make one weak map of the dry lands, got " + shown);
        menu.clicked(MapTableMenu.RESULT, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(LairMapItem.groupOf(menu.getCarried()) == BeastGroup.DESERT, "The click took " + menu.getCarried());
        helper.assertFalse(menu.getSlot(MapTableMenu.MAP).hasItem(), "The empty map is used up");
        helper.assertValueEqual(menu.getSlot(MapTableMenu.LAPIS).getItem().getCount(), 2, "lapis left");
        helper.assertValueEqual(menu.getSlot(MapTableMenu.PLACE).getItem().getCount(), 1, "bones left");
        helper.assertValueEqual(player.experienceLevel, 0, "experience");
        helper.assertFalse(menu.getSlot(MapTableMenu.RESULT).hasItem(), "Nothing is left to make a second one of");
        player.closeContainer();
        helper.assertValueEqual(maps(player), 1, "maps after closing");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** A finished map that isn't taken costs nothing, and is gone as soon as something is missing. */
    @GameTest
    public void aMapThatIsNotTakenIsNotMade(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        MapTableMenu menu = open(helper, player);
        fill(menu, 1, 3, 2);
        helper.assertTrue(menu.getSlot(MapTableMenu.RESULT).hasItem(), "Everything is there");
        menu.clicked(MapTableMenu.PLACE, 0, ContainerInput.PICKUP, player);
        helper.assertFalse(menu.getSlot(MapTableMenu.RESULT).hasItem(), "The kelp was taken out again");
        menu.clicked(MapTableMenu.PLACE, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(menu.getSlot(MapTableMenu.RESULT).hasItem(), "The kelp is back");
        player.closeContainer();
        helper.assertValueEqual(maps(player), 0, "finished maps");
        helper.assertValueEqual(player.getInventory().countItem(Items.MAP), 1, "empty maps given back");
        helper.assertValueEqual(player.getInventory().countItem(Items.LAPIS_LAZULI), 3, "lapis given back");
        helper.assertValueEqual(player.getInventory().countItem(Items.KELP), 2, "kelp given back");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** A shift-click makes as many as there is lapis for, and a full inventory takes none and pays for none. */
    @GameTest
    public void aShiftClickMakesThemAll(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        MapTableMenu menu = open(helper, player);
        fill(menu, 5, 7, 5);
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        menu.clicked(MapTableMenu.RESULT, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertValueEqual(maps(player), 0, "maps in a full inventory");
        helper.assertValueEqual(menu.getSlot(MapTableMenu.LAPIS).getItem().getCount(), 7, "lapis with a full inventory");
        player.getInventory().clearContent();
        menu.clicked(MapTableMenu.RESULT, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertValueEqual(maps(player), 2, "maps for seven lapis");
        helper.assertValueEqual(menu.getSlot(MapTableMenu.MAP).getItem().getCount(), 3, "empty maps left");
        helper.assertValueEqual(menu.getSlot(MapTableMenu.LAPIS).getItem().getCount(), 1, "lapis left");
        helper.assertValueEqual(menu.getSlot(MapTableMenu.PLACE).getItem().getCount(), 1, "kelp left");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Bookshelves make better maps, and with all of them a map takes less. */
    @GameTest
    public void bookshelvesMakeBetterMaps(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Map<Integer, MapStrength> expected = Map.of(0, MapStrength.WEAK, 4, MapStrength.WEAK, 5, MapStrength.MEDIUM, 9, MapStrength.MEDIUM,
                10, MapStrength.STRONG, 14, MapStrength.STRONG, 15, MapStrength.STRONG, 17, MapStrength.STRONG);
        for (int shelves = 0; shelves <= 17; shelves++) {
            if (shelves > 0) {
                helper.setBlock(TABLE.offset(EnchantingTableBlock.BOOKSHELF_OFFSETS.get(shelves - 1)), Blocks.BOOKSHELF);
            }
            if (!expected.containsKey(shelves)) {
                continue;
            }
            boolean isMax = shelves >= MapStrength.ALL_SHELVES;
            MapTableMenu menu = open(helper, player);
            fill(menu, 1, 1, 1);
            helper.assertValueEqual(menu.getSlot(MapTableMenu.RESULT).hasItem(), isMax, "one lapis and one kelp are enough with " + shelves + " bookshelves");
            fill(menu, 1, 3, 2);
            ItemStack made = menu.getSlot(MapTableMenu.RESULT).getItem();
            helper.assertTrue(ItemStack.matches(made, LairMapItem.of(BeastGroup.WATER, expected.get(shelves))), shelves + " bookshelves made " + made);
            menu.clicked(MapTableMenu.RESULT, 0, ContainerInput.PICKUP, player);
            helper.assertValueEqual(menu.getSlot(MapTableMenu.LAPIS).getItem().getCount(), isMax ? 2 : 0, "lapis left with " + shelves + " bookshelves");
            helper.assertValueEqual(menu.getSlot(MapTableMenu.PLACE).getItem().getCount(), isMax ? 1 : 0, "kelp left with " + shelves + " bookshelves");
            player.closeContainer();
            player.getInventory().clearContent();
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void everyPlaceHasItsItem(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        MapTableMenu menu = open(helper, player);
        Set<Object> items = new HashSet<>();
        for (BeastGroup group : BeastGroup.values()) {
            ItemStack item = new ItemStack(group.mapItem());
            helper.assertTrue(items.add(group.mapItem()), item + " stands for two places");
            helper.assertTrue(MapTableMenu.groupFor(item) == group && menu.getSlot(MapTableMenu.PLACE).mayPlace(item), item + " doesn't fit");
        }
        helper.assertFalse(menu.getSlot(MapTableMenu.PLACE).mayPlace(new ItemStack(Items.DIRT)), "Dirt is from nowhere");
        helper.assertFalse(menu.getSlot(MapTableMenu.MAP).mayPlace(new ItemStack(Items.DIAMOND_SWORD)), "Nothing is enchanted here");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Shift-clicks sort everything into its slot and back, and nothing is lost or doubled. */
    @GameTest
    public void shiftClicksFindTheSlots(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.getInventory().setItem(0, new ItemStack(Items.MAP, 3));
        player.getInventory().setItem(1, new ItemStack(Items.LAPIS_LAZULI, 9));
        player.getInventory().setItem(2, new ItemStack(Items.KELP, 4));
        player.getInventory().setItem(3, new ItemStack(Items.DIRT, 4));
        MapTableMenu menu = open(helper, player);
        // The hotbar is the last row.
        for (int slot = 0; slot < 4; slot++) {
            menu.quickMoveStack(player, MapTableMenu.RESULT + 1 + 27 + slot);
        }
        helper.assertValueEqual(menu.getSlot(MapTableMenu.MAP).getItem().getCount(), 3, "maps in the table");
        helper.assertValueEqual(menu.getSlot(MapTableMenu.LAPIS).getItem().getCount(), 9, "lapis in the table");
        helper.assertValueEqual(menu.getSlot(MapTableMenu.PLACE).getItem().getCount(), 4, "kelp in the table");
        helper.assertValueEqual(player.getInventory().countItem(Items.DIRT), 4, "dirt");
        menu.quickMoveStack(player, MapTableMenu.PLACE);
        helper.assertValueEqual(player.getInventory().countItem(Items.KELP), 4, "kelp taken back");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void theSettingBringsEnchantingBack(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        try {
            SpellbeastsConfig.get().beastMaps = false;
            helper.setBlock(TABLE, Blocks.ENCHANTING_TABLE);
            player.openMenu(helper.getBlockState(TABLE).getMenuProvider(helper.getLevel(), helper.absolutePos(TABLE)));
            helper.assertTrue(player.containerMenu instanceof EnchantmentMenu, "Not vanilla's table");
        } finally {
            SpellbeastsConfig.get().beastMaps = true;
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    // The search

    /** Lairs in several squares: the closest one is found, and the next one if that is beaten. */
    @GameTest(maxTicks = 2000)
    public void theSearchFindsTheClosest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Holder<Structure> lair = lair(level);
        RandomSpreadStructurePlacement spread = (RandomSpreadStructurePlacement) level.getChunkSource().getGeneratorState().getPlacementsForStructure(lair).getFirst();
        // Far away from the other tests, and not at the corner of a square.
        BlockPos from = new BlockPos(700_000, 5, 700_000);
        long seed = level.getChunkSource().getGeneratorState().getLevelSeed();
        List<ChunkPos> chunks = List.of(1, -1, 2).stream().map(square -> spread.getPotentialStructureChunk(seed,
                (from.getX() >> 4) + square * spread.spacing(), from.getZ() >> 4))
                .sorted(Comparator.comparingDouble(chunk -> Math.hypot(chunk.getMiddleBlockX() - from.getX(), chunk.getMiddleBlockZ() - from.getZ()))).toList();
        chunks.forEach(chunk -> put(level, lair, chunk, chunk.getBlockAt(8, 5, 8)));
        Set<ChunkPos> beaten = new HashSet<>();
        GameTestSequence sequence = helper.startSequence();
        for (ChunkPos expected : chunks) {
            LairSearch search = new LairSearch(level, from, LairSearch.FARTHEST, HolderSet.direct(lair), start -> !beaten.contains(start.getChunkPos()));
            helper.assertFalse(search.isDone(), "There is something to look through");
            sequence.thenWaitUntil(() -> finish(helper, search)).thenExecute(() -> {
                helper.assertTrue(search.nearest() != null, "Found nothing");
                helper.assertValueEqual(search.nearest().getChunkPos(), expected, "the closest that isn't beaten");
                beaten.add(expected);
            });
        }
        sequence.thenSucceed();
    }

    /** A lair two squares away is too far for a weak map. */
    @GameTest(maxTicks = 2000)
    public void aWeakMapDoesNotLookFar(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Holder<Structure> lair = lair(level);
        RandomSpreadStructurePlacement spread = (RandomSpreadStructurePlacement) level.getChunkSource().getGeneratorState().getPlacementsForStructure(lair).getFirst();
        BlockPos from = new BlockPos(800_000, 5, 800_000);
        ChunkPos chunk = spread.getPotentialStructureChunk(level.getChunkSource().getGeneratorState().getLevelSeed(),
                (from.getX() >> 4) + 3 * spread.spacing(), from.getZ() >> 4);
        put(level, lair, chunk, chunk.getBlockAt(8, 5, 8));
        GameTestSequence sequence = helper.startSequence();
        for (MapStrength strength : MapStrength.values()) {
            LairSearch search = new LairSearch(level, from, strength.range(), HolderSet.direct(lair), start -> true);
            sequence.thenWaitUntil(() -> finish(helper, search)).thenExecute(() ->
                    helper.assertTrue((search.nearest() == null) == (strength == MapStrength.WEAK), strength + " found " + search.nearest()));
        }
        sequence.thenSucceed();
    }

    /** Goes on with a search. The land is made in the background, so this takes some ticks. */
    private static void finish(GameTestHelper helper, LairSearch search) {
        search.step(50_000_000);
        Fixtures.assertInTime(helper, search.isDone(), "Still looking");
    }

    /** The whole way: a new map is held, finds a lair, and shows a trail. */
    @GameTest(maxTicks = 6000)
    public void aHeldMapLooksForALair(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        // The search takes a while, and a beast of a test next door may come over. The map of a dead player finds nothing.
        player.setPermanentlyInvulnerable(true);
        Holder<Structure> lair = lair(level);
        RandomSpreadStructurePlacement spread = (RandomSpreadStructurePlacement) level.getChunkSource().getGeneratorState().getPlacementsForStructure(lair).getFirst();
        ChunkPos chunk = spread.getPotentialStructureChunk(level.getChunkSource().getGeneratorState().getLevelSeed(),
                (player.getBlockX() >> 4) + spread.spacing(), player.getBlockZ() >> 4);
        put(level, lair, chunk, chunk.getBlockAt(8, 5, 8));
        player.setItemInHand(InteractionHand.MAIN_HAND, LairMapItem.of(BeastGroup.SNOW, MapStrength.STRONG));
        helper.startSequence().thenWaitUntil(() -> {
            LairTarget target = player.getMainHandItem().get(MapsModule.TARGET);
            Fixtures.assertInTime(helper, target != null, "Still looking, from " + player.position() + (player.isRemoved() ? ", but the player is gone" : ""));
            helper.assertValueEqual(target.chunk(), chunk, "the lair");
            MapItemSavedData land = MapItem.getSavedData(player.getMainHandItem(), level);
            helper.assertTrue(land != null && land.scale == 3, "It shows no land, or too little: " + land);
        }).thenWaitUntil(() -> helper.assertFalse(Fixtures.prints(player).isEmpty(), "No prints")).thenExecute(() -> {
            Fixtures.leave(player);
        }).thenSucceed();
    }

    /** There are no lairs of the Nether in the Overworld. The map says so and is kept. */
    @GameTest(maxTicks = 200)
    public void theWrongDimension(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemInHand(InteractionHand.OFF_HAND, LairMapItem.of(BeastGroup.NETHER));
        helper.succeedWhen(() -> {
            helper.assertTrue(said(player, "map.spellbeasts.wrong_dimension"), "Not a word");
            helper.assertTrue(LairMapItem.groupOf(player.getOffhandItem()) == BeastGroup.NETHER, "The map is gone");
            Fixtures.leave(player);
        });
    }

    // The trail

    /** Where the trails lead, in blocks. Beyond all other tests, because some of them wipe the lairs out of their own land. */
    private static final int FAR = 400;
    /** A print lies so far over the ground. */
    private static final double ON_THE_GROUND = 0.02;

    @GameTest(maxTicks = 200)
    public void printsLeadToTheLair(GameTestHelper helper) {
        Fixtures.floor(helper);
        // A step up on the way, which the prints climb.
        helper.setBlock(4, 2, 7, Blocks.STONE);
        ServerPlayer player = holdMapTo(helper, new Vec3(4.5, 2, 1.5), new BlockPos(4, 2, FAR));
        helper.startSequence().thenWaitUntil(() -> {
            List<ClientboundLevelParticlesPacket> prints = printsOnTheWay(helper, player);
            helper.assertFalse(prints.isEmpty(), "No prints");
            boolean isOnTheStep = false;
            for (ClientboundLevelParticlesPacket print : prints) {
                Vec3 at = helper.relativeVec(new Vec3(print.x(), print.y(), print.z()));
                ColorParticleOption look = (ColorParticleOption) print.particle();
                helper.assertValueEqual(ARGB.colorFromFloat(1, look.getRed(), look.getGreen(), look.getBlue()), ARGB.opaque(BeastGroup.SNOW.color()), "colour");
                helper.assertTrue(at.z > 4, "A print too close, at " + at);
                if (at.z > 7 && at.z < 8) {
                    // Behind the step is the wall around the test, which they climb as well.
                    helper.assertTrue(at.y > 3 + ON_THE_GROUND - 0.01, "It should stand on the step, not at " + at.y);
                    isOnTheStep |= at.y < 3 + ON_THE_GROUND + 0.01;
                }
            }
            helper.assertTrue(isOnTheStep, "None on the step");
        }).thenExecute(() -> {
            ItemStack map = player.getMainHandItem();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.getInventory().setItem(20, map);
        }).thenExecuteAfter(25, () -> Fixtures.prints(player)).thenExecuteAfter(45, () -> {
            helper.assertTrue(printsOnTheWay(helper, player).isEmpty(), "The trail stays although the map is put away");
            Fixtures.leave(player);
        }).thenSucceed();
    }

    /** Too high to find the ground again from print to print, so they climb its face. */
    @GameTest(maxTicks = 200)
    public void printsClimbATallCliff(GameTestHelper helper) {
        Fixtures.floor(helper);
        int top = 16;
        // Wider than the trail.
        fillRock(helper, new BlockPos(3, 2, 6), new BlockPos(5, top - 1, 7));
        ServerPlayer player = holdMapTo(helper, new Vec3(4.5, 2, 1.5), new BlockPos(4, 2, FAR));
        helper.startSequence().thenWaitUntil(() -> {
            List<Vec3> prints = printsOnTheWay(helper, player).stream().map(print -> helper.relativeVec(new Vec3(print.x(), print.y(), print.z()))).toList();
            helper.assertTrue(prints.stream().filter(at -> at.z < 6 && at.y > 4 && at.y < top + 1).count() >= 5, "None on its face: " + prints);
            helper.assertTrue(prints.stream().anyMatch(at -> at.z > 6 && at.z < 8 && at.y > top), "None on its top: " + prints);
        }).thenExecute(() -> {
            fillAir(helper, new BlockPos(3, 2, 6), new BlockPos(5, top - 1, 7));
            Fixtures.leave(player);
        }).thenSucceed();
    }

    /** In a cave there is no trail on the floor. The prints float towards the lair, here up through the roof, and stop at the rock. */
    @GameTest(maxTicks = 200)
    public void printsFloatInACave(GameTestHelper helper) {
        Fixtures.floor(helper);
        fillRock(helper, new BlockPos(2, 8, 0), new BlockPos(6, 14, 7));
        ServerPlayer player = holdMapTo(helper, new Vec3(4.5, 2, 1.5), new BlockPos(4, FAR + 1, FAR));
        helper.startSequence().thenWaitUntil(() -> {
            List<Vec3> prints = printsOnTheWay(helper, player).stream().map(print -> helper.relativeVec(new Vec3(print.x(), print.y(), print.z()))).toList();
            helper.assertTrue(prints.size() >= 5, "Too few prints: " + prints);
            for (Vec3 at : prints) {
                // The lair is as far up as it is ahead.
                helper.assertTrue(Math.abs(at.y - 2.7 - (at.z - 3) * 0.99) < 0.6 && at.y < 8, "Not on the straight way to the lair: " + at);
            }
        }).thenExecute(() -> {
            fillAir(helper, new BlockPos(2, 8, 0), new BlockPos(6, 14, 7));
            Fixtures.leave(player);
        }).thenSucceed();
    }

    /**
     * Above a lair that lies deep below they stand in a ring, here on a thick floor with the lair under it. Without a real map,
     * because a test next door may write another lair down in the same chunk.
     */
    @GameTest
    public void printsGoRoundTheLairBelow(GameTestHelper helper) {
        int top = 12;
        fillRock(helper, new BlockPos(0, 4, 0), new BlockPos(7, top, 7));
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, top + 1, 4.5));
        List<Vec3> prints = TrailCourse.of(helper.getLevel(), player, helper.absolutePos(new BlockPos(4, 1, 4)), player.position()).stream()
                .map(place -> helper.relativeVec(place.at())).toList();
        helper.assertValueEqual(prints.size(), 10, "how many prints there are");
        for (Vec3 at : prints) {
            helper.assertTrue(Math.abs(at.subtract(4.5, 0, 4.5).horizontalDistance() - 2) < 0.01 && Math.abs(at.y - top - 1) < 0.01, "Not in the ring: " + at);
        }
        fillAir(helper, new BlockPos(0, 4, 0), new BlockPos(7, top, 7));
        Fixtures.leave(player);
        helper.succeed();
    }

    /** One of the game's maps with a red cross and our mark shows red runes instead of prints, and a map without the mark shows nothing. */
    @GameTest(maxTicks = 200)
    public void redRunesLeadToAPlace(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, 2, 1.5));
        BlockPos place = helper.absolutePos(new BlockPos(4, 2, FAR));
        ItemStack map = MapItem.create(level, place.getX(), place.getZ(), (byte) 2, true, true);
        MapItemSavedData.addTargetDecoration(map, place, "+", MapDecorationTypes.RED_X);
        player.setItemInHand(InteractionHand.MAIN_HAND, map);
        helper.startSequence().thenExecuteAfter(45, () -> {
            helper.assertTrue(redRunesOnTheWay(helper, player).isEmpty(), "Runes for a map without the mark");
            map.set(MapsModule.LEADS_TO_PLACE, Unit.INSTANCE);
        }).thenWaitUntil(() -> helper.assertFalse(redRunesOnTheWay(helper, player).isEmpty(), "No runes")).thenExecute(() -> Fixtures.leave(player)).thenSucceed();
    }

    private static List<ClientboundLevelParticlesPacket> redRunesOnTheWay(GameTestHelper helper, ServerPlayer player) {
        return Fixtures.runes(player).stream().filter(rune -> rune.zDist() > 0.99 && Math.abs(helper.relativeVec(new Vec3(rune.x(), rune.y(), rune.z())).x - 4.5) < 0.1).toList();
    }

    /** A player with a map to this place, where a lair is written down. */
    private static ServerPlayer holdMapTo(GameTestHelper helper, Vec3 from, BlockPos to) {
        ServerPlayer player = Fixtures.player(helper, from);
        BlockPos end = helper.absolutePos(to);
        // Otherwise the map gives up on it as soon as the land over there is loaded, which other tests may do.
        put(helper.getLevel(), lair(helper.getLevel()), ChunkPos.containing(end), end);
        ItemStack map = LairMapItem.of(BeastGroup.SNOW);
        map.set(MapsModule.TARGET, new LairTarget(helper.getLevel().dimension(), LAIR, ChunkPos.containing(end), end));
        player.setItemInHand(InteractionHand.MAIN_HAND, map);
        return player;
    }

    private static void fillRock(GameTestHelper helper, BlockPos from, BlockPos to) {
        BlockPos.betweenClosed(from, to).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
    }

    private static void fillAir(GameTestHelper helper, BlockPos from, BlockPos to) {
        BlockPos.betweenClosed(from, to).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
    }

    /** Those that lead straight ahead from the player. In the tests next to this one others may be on their way, and everybody sees their prints. */
    private static List<ClientboundLevelParticlesPacket> printsOnTheWay(GameTestHelper helper, ServerPlayer player) {
        return Fixtures.prints(player).stream().filter(print -> print.zDist() > 0.99
                && Math.abs(helper.relativeVec(new Vec3(print.x(), print.y(), print.z())).x - 4.5) < 0.5).toList();
    }

    /** On arrival, even in the backpack, only a normal map of the land is left. A map to another place stays. */
    @GameTest(maxTicks = 200)
    public void theMapLosesItsMagicAtTheLair(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ChunkPos chunk = player.chunkPosition();
        BlockPos lair = player.blockPosition();
        put(level, lair(level), chunk, lair);
        ItemStack map = LairMapItem.of(BeastGroup.SNOW);
        map.set(MapsModule.TARGET, new LairTarget(level.dimension(), LAIR, chunk, lair));
        LairMapItem.draw(level, player, map);
        player.getInventory().setItem(20, map);
        player.getInventory().setItem(21, LairMapItem.of(BeastGroup.SNOW));
        helper.succeedWhen(() -> {
            ItemStack left = player.getInventory().getItem(20);
            helper.assertTrue(left.is(Items.FILLED_MAP) && !left.hasFoil() && LairMapItem.groupOf(left) == null, "Still magic: " + left);
            helper.assertValueEqual(left.get(DataComponents.MAP_ID), map.get(DataComponents.MAP_ID), "the land on it");
            helper.assertTrue(LairMapItem.groupOf(player.getInventory().getItem(21)) == BeastGroup.SNOW, "The other one has lost it too");
            level.getChunk(chunk.x(), chunk.z()).setAllStarts(Map.of());
            Fixtures.leave(player);
        });
    }

    /** A map whose lair is gone, or beaten by somebody else, forgets it and looks for another one. */
    @GameTest(maxTicks = 200)
    public void aLostLairIsForgotten(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack map = LairMapItem.of(BeastGroup.SNOW);
        // The next chunk, because the test above may have put its lair into this one, right beside the player.
        ChunkPos here = player.chunkPosition();
        map.set(MapsModule.TARGET, new LairTarget(helper.getLevel().dimension(), LAIR, new ChunkPos(here.x() + 1, here.z() + 1), player.blockPosition()));
        player.getInventory().setItem(20, map);
        helper.succeedWhen(() -> {
            helper.assertFalse(player.getInventory().getItem(20).isEmpty(), "The map is used up");
            helper.assertFalse(player.getInventory().getItem(20).has(MapsModule.TARGET), "It still leads to nothing");
            Fixtures.leave(player);
        });
    }

    /** A copy from the cartography table would be a second lair for a sheet of paper. */
    @GameTest
    public void lairMapsAreNotCopied(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack map = LairMapItem.of(BeastGroup.SNOW);
        LairMapItem.draw(helper.getLevel(), player, map);
        Slot slot = new CartographyTableMenu(1, player.getInventory()).getSlot(CartographyTableMenu.MAP_SLOT);
        helper.assertFalse(slot.mayPlace(map), "It takes a lair map");
        helper.assertTrue(slot.mayPlace(LairMapItem.withoutMagic(map)), "It takes no normal map any more");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Librarians

    @GameTest
    public void librariansSellFragments(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int fragments = 0;
        for (int i = 0; i < 40; i++) {
            Villager villager = helper.spawn(EntityTypes.VILLAGER, BlockPos.containing(MIDDLE));
            for (int rank = 1; rank <= 5; rank++) {
                villager.setVillagerData(villager.getVillagerData().withProfession(level.registryAccess(), VillagerProfession.LIBRARIAN).withLevel(rank));
                villager.setOffers(null);
                for (MerchantOffer offer : villager.getOffers()) {
                    helper.assertFalse(offer.getResult().is(Items.ENCHANTED_BOOK), "An enchanted book at rank " + rank);
                    if (offer.getResult().is(RuneItems.FRAGMENT)) {
                        fragments++;
                        int price = offer.getBaseCostA().getCount();
                        helper.assertTrue(offer.getBaseCostA().is(Items.EMERALD) && price >= 5 && price <= 64 && offer.getCostB().is(Items.BOOK),
                                "Not the price of a book: " + offer.getBaseCostA() + " and " + offer.getCostB());
                    }
                }
            }
            villager.discard();
        }
        helper.assertTrue(fragments > 40, "Only " + fragments + " fragments from 40 librarians");
        helper.succeed();
    }

    // Helpers

    private static MapTableMenu open(GameTestHelper helper, ServerPlayer player) {
        helper.setBlock(TABLE, Blocks.ENCHANTING_TABLE);
        player.openMenu(helper.getBlockState(TABLE).getMenuProvider(helper.getLevel(), helper.absolutePos(TABLE)));
        return (MapTableMenu) player.containerMenu;
    }

    private static void fill(MapTableMenu menu, int maps, int lapis, int kelp) {
        menu.getSlot(MapTableMenu.MAP).set(new ItemStack(Items.MAP, maps));
        menu.getSlot(MapTableMenu.LAPIS).set(new ItemStack(Items.LAPIS_LAZULI, lapis));
        menu.getSlot(MapTableMenu.PLACE).set(new ItemStack(Items.KELP, kelp));
    }

    /** How many finished maps the player has. */
    private static int maps(ServerPlayer player) {
        int maps = 0;
        for (ItemStack stack : player.getInventory()) {
            maps += LairMapItem.groupOf(stack) == null ? 0 : stack.getCount();
        }
        return maps;
    }

    private static Holder<Structure> lair(ServerLevel level) {
        return level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(LAIR);
    }

    /** Writes a lair down in the chunk, as the game does when it makes land. The test world makes none by itself. */
    private static void put(ServerLevel level, Holder<Structure> lair, ChunkPos pos, BlockPos corner) {
        // A finished chunk only takes it directly, and one far away needn't be finished.
        ChunkAccess chunk = level.getChunkSource().getChunkNow(pos.x(), pos.z());
        if (chunk == null) {
            chunk = level.getChunk(pos.x(), pos.z(), ChunkStatus.STRUCTURE_STARTS);
        }
        StructureStart start = TestLair.start(lair.value(), pos, corner);
        chunk.setStartForStructure(lair.value(), start);
        level.onStructureStartsAvailable(chunk);
    }

    private static boolean said(ServerPlayer player, String key) {
        return Fixtures.messages(player).stream().anyMatch(message -> message.getContents() instanceof TranslatableContents text && text.getKey().equals(key));
    }
}
