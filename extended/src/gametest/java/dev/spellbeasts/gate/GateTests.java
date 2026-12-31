package dev.spellbeasts.gate;

import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.Doorways;
import dev.spellbeasts.colosseum.ColosseumModule;
import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.gate.KeyBlock.Lock;
import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The portal to the Bookwild, the altar and the way to the colosseum, used as a player would. */
public class GateTests {
    private static final BlockPos MIDDLE = new BlockPos(4, 2, 4);

    private static void use(GameTestHelper helper, ServerPlayer player, Item item, BlockPos at) {
        BlockPos pos = helper.absolutePos(at);
        player.gameMode.useItemOn(player, helper.getLevel(), Fixtures.hold(player, item), InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static void ring(GameTestHelper helper) {
        Fixtures.floor(helper);
        Direction.Plane.HORIZONTAL.forEach(side -> helper.setBlock(MIDDLE.relative(side), GateModule.KEY_BLOCK));
    }

    /** Dropped from right above the middle. */
    private static void splash(GameTestHelper helper, ServerPlayer player) {
        DragonBreathItem item = (DragonBreathItem) GateModule.SPLASH_DRAGON_BREATH;
        var thrown = item.createPotion(helper.getLevel(), player, new ItemStack(item));
        thrown.setPos(helper.absoluteVec(new Vec3(4.5, 5, 4.5)));
        helper.getLevel().addFreshEntity(thrown);
    }

    /** Whether this line has come in the chat since the last time somebody asked. */
    private static boolean isTold(ServerPlayer player, String key) {
        return Fixtures.take(player, ClientboundSystemChatPacket.class).stream().anyMatch(packet -> packet.toString().contains(key));
    }

    @GameTest(maxTicks = 200)
    public void keysAndBreathOpenThePortal(GameTestHelper helper) {
        ring(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 2, 1.5));
        List<BlockPos> locks = Direction.Plane.HORIZONTAL.stream().map(MIDDLE::relative).toList();
        for (BlockPos lock : locks.subList(0, 3)) {
            use(helper, player, GateModule.GATE_KEY, lock);
            helper.assertBlockProperty(lock, KeyBlock.LOCK, Lock.TURNED);
        }
        helper.assertTrue(!isTold(player, "portal.keys_set"), "the hint came too early");
        use(helper, player, GateModule.GATE_KEY, locks.get(3));
        helper.assertTrue(isTold(player, "portal.keys_set"), "no hint");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the key should be in the lock");
        splash(helper, player);
        // The dragon of the test world is alive.
        helper.runAfterDelay(70, () -> {
            helper.assertBlockNotPresent(GateModule.PORTAL, MIDDLE);
            helper.assertTrue(isTold(player, "portal.dragon_lives"), "nobody says that the dragon lives");
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            splash(helper, player);
        });
        helper.runAfterDelay(140, () -> {
            helper.assertBlockPresent(GateModule.PORTAL, MIDDLE);
            locks.forEach(lock -> helper.assertBlockProperty(lock, KeyBlock.LOCK, Lock.OPEN));
            helper.setBlock(locks.getFirst(), Blocks.AIR);
            helper.assertBlockNotPresent(GateModule.PORTAL, MIDDLE);
            locks.subList(1, 4).forEach(lock -> helper.assertBlockProperty(lock, KeyBlock.LOCK, Lock.EMPTY));
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Only until the portal opens. Or every portal that appears by itself would be four free keys. */
    @GameTest
    public void aBrokenLockGivesItsKeyBack(GameTestHelper helper) {
        for (Lock lock : Lock.values()) {
            helper.setBlock(MIDDLE, GateModule.KEY_BLOCK.defaultBlockState().setValue(KeyBlock.LOCK, lock));
            List<ItemStack> drops = Block.getDrops(helper.getBlockState(MIDDLE), helper.getLevel(), helper.absolutePos(MIDDLE), null, null, new ItemStack(Items.IRON_PICKAXE));
            helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(GateModule.KEY_BLOCK_ITEM)), lock + " drops no key block");
            helper.assertValueEqual(drops.stream().anyMatch(stack -> stack.is(GateModule.GATE_KEY)), lock == Lock.TURNED, "a key from " + lock);
        }
        helper.succeed();
    }

    @GameTest
    public void breathIsBrewedWithGunpowder(GameTestHelper helper) {
        var recipe = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.BREWING,
            new BrewingInput(new ItemStack(Items.DRAGON_BREATH), new ItemStack(Items.GUNPOWDER)), helper.getLevel());
        helper.assertTrue(recipe.isPresent() && recipe.get().value().getOutput().create().is(GateModule.SPLASH_DRAGON_BREATH), "no recipe");
        helper.succeed();
    }

    /** One block there is 16 here, the other end stands on the ground, and one comes back to the portal one went in by. */
    @GameTest(maxTicks = 1200)
    public void thereAndBackAgain(GameTestHelper helper) {
        ServerLevel home = helper.getLevel();
        ServerLevel wild = home.getServer().getLevel(BookwildModule.DIMENSION);
        BlockPos first = helper.absolutePos(MIDDLE).offset(4000, 30, 0);
        BlockPos second = first.offset(100, 0, 0);
        BlockPos far = first.offset(1600, 0, 0);
        List.of(first, second, far).forEach(pos -> Gate.build(home, pos));
        helper.succeedWhen(() -> {
            Fixtures.assertInTime(helper, GateTravel.prepare(home, first) & GateTravel.prepare(home, far), "the land never got ready");
            ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 4));
            BlockPos firstExit = go(helper, player, home, first);
            BlockPos secondExit = go(helper, player, home, second);
            helper.assertValueEqual(secondExit, firstExit, "exit of a portal close by");
            helper.assertTrue(firstExit.distManhattan(GateTravel.scaled(home, wild, first).atY(firstExit.getY())) <= 32, "came out at " + firstExit);
            TeleportTransition back = GateTravel.travel(wild, player, secondExit);
            helper.assertTrue(back.newLevel() == home && back.position().distanceTo(Vec3.atCenterOf(second)) < 6, "came home at " + back.position());
            BlockPos farExit = go(helper, player, home, far);
            helper.assertTrue(Math.abs(farExit.getX() - firstExit.getX() - 100) <= 32, "1600 blocks should be 100, not " + (farExit.getX() - firstExit.getX()));

            // A new one there, 50 blocks on, comes out 800 blocks further here.
            BlockPos built = firstExit.offset(50, 60, 0);
            Gate.build(wild, built);
            BlockPos scaled = GateTravel.scaled(wild, home, built);
            helper.assertTrue(Math.abs(scaled.getX() - built.getX() * 16) <= 16, "scaled to " + scaled);
            helper.assertTrue(go(helper, player, wild, built).distManhattan(scaled) < 32 + 400, "a portal built there leads elsewhere");

            // Broken at the other end: it makes a new one.
            wild.setBlockAndUpdate(farExit, Blocks.AIR.defaultBlockState());
            BlockPos again = go(helper, player, home, far);
            helper.assertTrue(wild.getBlockState(again).is(GateModule.PORTAL), "no new exit");
            Fixtures.leave(player);
        });
    }

    /** Goes through and says which portal one stands beside. */
    private static BlockPos go(GameTestHelper helper, ServerPlayer player, ServerLevel from, BlockPos portal) {
        TeleportTransition trip = GateTravel.travel(from, player, portal);
        ServerLevel to = trip.newLevel();
        helper.assertTrue(to.noCollision(player.getDimensions(player.getPose()).makeBoundingBox(trip.position())), "arrived in a wall at " + trip.position());
        if (to.dimension() == BookwildModule.DIMENSION) {
            helper.assertValueEqual(Doorways.lastEntry(player).pos(), portal, "the way home");
        }
        return BlockPos.betweenClosedStream(BlockPos.containing(trip.position()).offset(-5, -4, -5), BlockPos.containing(trip.position()).offset(5, 4, 5))
            .filter(pos -> to.getBlockState(pos).is(GateModule.PORTAL)).map(BlockPos::immutable).findFirst()
            .orElseThrow(() -> helper.assertionException("no portal near " + trip.position()));
    }

    /** By falling into it, as in the game. */
    @GameTest(maxTicks = 1200)
    public void thingsFallThroughThePortal(GameTestHelper helper) {
        ServerLevel wild = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION);
        Fixtures.floor(helper);
        Gate.build(helper.getLevel(), helper.absolutePos(MIDDLE));
        ItemEntity thrown = helper.spawnItem(Items.PUMPKIN_PIE, new Vec3(4.5, 3, 4.5));
        helper.succeedWhen(() -> {
            Fixtures.assertInTime(helper, thrown.isRemoved(), "the pie is still here");
            helper.assertFalse(wild.getEntities(net.minecraft.world.entity.EntityTypes.ITEM, item -> item.getItem().is(Items.PUMPKIN_PIE)).isEmpty(), "no pie in the Bookwild");
        });
    }

    @GameTest(maxTicks = 1200)
    public void sixPiecesOpenTheWayToTheColosseum(GameTestHelper helper) {
        Fixtures.floor(helper);
        helper.setBlock(MIDDLE.below(), GateModule.ALTAR_SEAL);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 2, 1.5));
        Lands[] lands = Lands.values();
        for (int i = 0; i < lands.length; i++) {
            helper.setBlock(i + 1, 2, 7, GateModule.ALTAR_STAND);
        }
        for (int i = 0; i < lands.length; i++) {
            BlockPos stand = new BlockPos(i + 1, 2, 7);
            helper.assertBlockPresent(GateModule.ALTAR_SEAL, MIDDLE.below());
            use(helper, player, lands[Math.max(0, i - 1)].piece(), stand);
            if (i > 0) {
                helper.assertBlockProperty(stand, AltarStandBlock.PIECE, 0);
                use(helper, player, lands[i].piece(), stand);
            }
            helper.assertBlockProperty(stand, AltarStandBlock.PIECE, i + 1);
        }
        helper.assertBlockPresent(GateModule.COLOSSEUM_WAY, MIDDLE.below());

        ServerLevel colosseum = helper.getLevel().getServer().getLevel(ColosseumModule.DIMENSION);
        BlockPos hole = helper.absolutePos(MIDDLE.below());
        helper.succeedWhen(() -> {
            Fixtures.assertInTime(helper, ColosseumWay.prepare(helper.getLevel(), player), "the colosseum never got ready");
            TeleportTransition in = ColosseumWay.travel(helper.getLevel(), player, hole);
            helper.assertTrue(in.newLevel() == colosseum && in.position().equals(ColosseumModule.ENTRANCE), "should arrive at the entrance");
            player.teleport(in);

            BlockPos middle = BlockPos.containing(ColosseumModule.MIDDLE).below();
            Block floor = colosseum.getBlockState(middle).getBlock();
            ColosseumWay.openWayBack(colosseum);
            helper.assertTrue(colosseum.getBlockState(middle).is(GateModule.COLOSSEUM_WAY), "no way back");
            TeleportTransition out = ColosseumWay.travel(colosseum, player, middle);
            helper.assertTrue(out.newLevel() == helper.getLevel() && out.position().distanceTo(Vec3.atCenterOf(hole)) < 8, "should come back to the altar, not to " + out.position());
            ColosseumWay.closeWayBack(colosseum);
            helper.assertTrue(colosseum.getBlockState(middle).is(floor), "the floor is not as it was");

            // What a dead player had waits at the entrance.
            player.teleportTo(0.5, 85, 20.5);
            player.getInventory().add(new ItemStack(Items.NETHER_STAR));
            player.die(player.damageSources().generic());
            List<ItemEntity> stars = colosseum.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(BlockPos.containing(ColosseumModule.ENTRANCE)).inflate(4), item -> item.getItem().is(Items.NETHER_STAR));
            helper.assertValueEqual(stars.size(), 1, "stars at the entrance");
            stars.forEach(Entity::discard);
            Fixtures.leave(player);
        });
    }

    @GameTest
    public void theOldWayInIsOff(GameTestHelper helper) {
        helper.assertFalse(new ExtendedConfig().bookshelfDoorways, "bookshelves would go around the portal");
        helper.succeed();
    }
}
