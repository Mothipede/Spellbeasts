package dev.spellbeasts.gate;

import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.colosseum.ColosseumModule;
import dev.spellbeasts.gate.KeystoneBlock.Lock;
import dev.spellbeasts.map.PlaceTrail;
import dev.spellbeasts.map.TrailRunes;
import dev.spellbeasts.rune.RuneItems;
import dev.spellbeasts.rune.RuneStoneBlock;
import dev.spellbeasts.rune.RuneStoneBlockEntity;
import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.test.Fixtures;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.AABB;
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
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) == 2) {
                    helper.setBlock(MIDDLE.offset(x, 0, z), Gate.ringStone(new BlockPos(x, 0, z)));
                }
            }
        }
    }

    /** Dropped from right above the middle. */
    private static void splash(GameTestHelper helper, ServerPlayer player) {
        drop(helper, ((DragonBreathItem) GateModule.SPLASH_DRAGON_BREATH).createPotion(helper.getLevel(), player, new ItemStack(GateModule.SPLASH_DRAGON_BREATH)));
    }

    private static void drop(GameTestHelper helper, AbstractThrownPotion thrown) {
        thrown.setPos(helper.absoluteVec(new Vec3(4.5, 5, 4.5)));
        helper.getLevel().addFreshEntity(thrown);
    }

    @GameTest(maxTicks = 250)
    public void keysAndBreathOpenThePortal(GameTestHelper helper) {
        ring(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(0.5, 2, 0.5));
        List<BlockPos> locks = Direction.Plane.HORIZONTAL.stream().map(side -> MIDDLE.relative(side, 2)).toList();
        locks.subList(0, 3).forEach(lock -> helper.setBlock(lock, helper.getBlockState(lock).setValue(KeystoneBlock.LOCK, Lock.TURNED)));
        use(helper, player, GateModule.RUNE_KEY, locks.get(3));
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the key should be in the lock");
        helper.runAfterDelay(10, () -> {
            use(helper, player, Items.AIR, locks.get(3));
            helper.assertBlockProperty(locks.get(3), KeystoneBlock.LOCK, Lock.EMPTY);
        });
        helper.runAfterDelay(25, () -> {
            locks.forEach(lock -> helper.assertBlockProperty(lock, KeystoneBlock.LOCK, Lock.TURNED));
            helper.assertTrue(Gate.middleBeside(helper.getLevel(), helper.absolutePos(locks.getFirst())) != null, "should be ready");
            for (BlockPos stone : List.of(MIDDLE.offset(2, 0, -1), MIDDLE.offset(1, 0, 2))) {
                Block was = helper.getBlockState(stone).getBlock();
                helper.setBlock(stone, Blocks.GLASS_PANE);
                helper.assertTrue(Gate.middleBeside(helper.getLevel(), helper.absolutePos(locks.getFirst())) == null, "a ring without " + was);
                helper.setBlock(stone, was);
            }
            splash(helper, player);
        });
        // The dragon of the test world is alive.
        helper.runAfterDelay(95, () -> {
            helper.assertBlockNotPresent(GateModule.PORTAL, MIDDLE);
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            splash(helper, player);
        });
        // It fades in first, and nobody goes through before it has.
        helper.runAfterDelay(140, () -> {
            BlockPos.betweenClosed(MIDDLE.offset(-1, 0, -1), MIDDLE.offset(1, 0, 1)).forEach(pos -> helper.assertBlockProperty(pos, PortalBlock.IS_OPEN, false));
            helper.spawnItem(Items.PUMPKIN_PIE, Vec3.atCenterOf(MIDDLE));
        });
        helper.runAfterDelay(150, () -> {
            helper.assertItemEntityPresent(Items.PUMPKIN_PIE, MIDDLE, 1.5);
            helper.killAllEntitiesOfClass(ItemEntity.class);
        });
        helper.runAfterDelay(190, () -> {
            BlockPos.betweenClosed(MIDDLE.offset(-1, 0, -1), MIDDLE.offset(1, 0, 1)).forEach(pos -> helper.assertBlockProperty(pos, PortalBlock.IS_OPEN, true));
            BlockPos.betweenClosed(MIDDLE.offset(-1, 0, -1), MIDDLE.offset(1, 0, 1)).forEach(pos -> helper.assertBlockPresent(GateModule.PORTAL, pos));
            locks.forEach(lock -> helper.assertBlockProperty(lock, KeystoneBlock.LOCK, Lock.OPEN));
            helper.setBlock(locks.getFirst(), Blocks.AIR);
            helper.assertBlockNotPresent(GateModule.PORTAL, MIDDLE);
            locks.subList(1, 4).forEach(lock -> helper.assertBlockProperty(lock, KeystoneBlock.LOCK, Lock.EMPTY));
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** In, round by hitting it, and out again. The lock stays turned. Whoever mines it gets the key and a locked block. */
    @GameTest(maxTicks = 100)
    public void theKeyComesOutAgain(GameTestHelper helper) {
        helper.setBlock(MIDDLE, GateModule.KEYSTONE);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 2, 1.5));
        BlockPos at = helper.absolutePos(MIDDLE);
        use(helper, player, GateModule.RUNE_KEY, MIDDLE);
        helper.runAfterDelay(10, () -> helper.getBlockState(MIDDLE).attack(helper.getLevel(), at, player));
        helper.runAfterDelay(35, () -> {
            helper.assertBlockProperty(MIDDLE, KeystoneBlock.LOCK, Lock.TURNED);
            use(helper, player, Items.AIR, MIDDLE);
            helper.assertTrue(player.getInventory().contains(stack -> stack.is(GateModule.RUNE_KEY)), "the key should be back");
            helper.assertBlockProperty(MIDDLE, KeystoneBlock.LOCK, Lock.TURNED);
            helper.setBlock(MIDDLE, GateModule.KEYSTONE.defaultBlockState().setValue(KeystoneBlock.LOCK, Lock.EMPTY));
        });
        helper.runAfterDelay(50, () -> use(helper, player, GateModule.RUNE_KEY, MIDDLE));
        helper.runAfterDelay(60, () -> {
            helper.getLevel().destroyBlock(at, true);
            helper.assertItemEntityPresent(GateModule.RUNE_KEY, MIDDLE, 2);
            helper.assertItemEntityPresent(GateModule.KEYSTONE_ITEM, MIDDLE, 2);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** The key stands above its block. Looking at it is enough, but looking past it isn't. */
    @GameTest
    public void oneTurnsTheKeyOneLooksAt(GameTestHelper helper) {
        Fixtures.floor(helper);
        helper.setBlock(MIDDLE, GateModule.KEYSTONE);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, 2, 1.5));
        use(helper, player, GateModule.RUNE_KEY, MIDDLE);
        KeystoneBlockEntity lock = helper.getBlockEntity(MIDDLE, KeystoneBlockEntity.class);
        helper.runAfterDelay(10, () -> {
            BlockPos behind = MIDDLE.south(2);
            player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(6.5, 3.4, 4.5)));
            use(helper, player, Items.AIR, behind);
            helper.assertFalse(lock.isTurning(), "turned without being looked at");
            player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(4.5, 3.4, 4.5)));
            use(helper, player, Items.AIR, behind);
            helper.assertTrue(lock.isTurning(), "looking at the key should be enough");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** However it is placed, and whichever comes first: its strip runs along the ring, so it points at the portal once the key has turned. */
    @GameTest
    public void theLocksFitIntoTheRing(GameTestHelper helper) {
        ring(helper);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos pos = MIDDLE.relative(side, 2);
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                helper.setBlock(pos, GateModule.KEYSTONE.defaultBlockState().setValue(KeystoneBlock.FACING, facing));
                helper.setBlock(pos.relative(side.getClockWise()), Blocks.AIR);
                helper.setBlock(pos.relative(side.getClockWise()), Blocks.POLISHED_BLACKSTONE_BRICKS);
                helper.assertTrue(helper.getBlockState(pos).getValue(KeystoneBlock.FACING).getAxis() != side.getAxis(), "the lock in the " + side + " lies wrong");
            }
        }
        Gate.build(helper.getLevel(), helper.absolutePos(MIDDLE));
        Direction.Plane.HORIZONTAL.forEach(side -> helper.assertTrue(helper.getBlockState(MIDDLE.relative(side, 2)).getValue(KeystoneBlock.FACING).getAxis() != side.getAxis(), "a lock of a new portal lies wrong"));
        helper.succeed();
    }

    /** Redstone in the corners, four turned locks that point inwards, and polished blackstone bricks between them. Nothing else will do. */
    @GameTest
    public void onlyTheWholeRingOpens(GameTestHelper helper) {
        ring(helper);
        BlockPos anyLock = MIDDLE.north(2);
        BooleanSupplier isReady = () -> Gate.middleBeside(helper.getLevel(), helper.absolutePos(anyLock)) != null;
        Direction.Plane.HORIZONTAL.forEach(side -> helper.setBlock(MIDDLE.relative(side, 2), helper.getBlockState(MIDDLE.relative(side, 2)).setValue(KeystoneBlock.LOCK, Lock.TURNED)));
        helper.assertTrue(isReady.getAsBoolean(), "the whole ring should be ready");
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) < 2) {
                    continue;
                }
                BlockPos pos = MIDDLE.offset(x, 0, z);
                BlockState right = helper.getBlockState(pos);
                List<BlockState> wrong = new ArrayList<>(Stream.of(Blocks.AIR, Blocks.STONE_BRICKS, Blocks.BLACKSTONE, Blocks.POLISHED_BLACKSTONE, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS,
                    Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.REDSTONE_BLOCK).filter(block -> !right.is(block)).map(Block::defaultBlockState).toList());
                if (right.is(GateModule.KEYSTONE)) {
                    wrong.add(right.setValue(KeystoneBlock.LOCK, Lock.EMPTY));
                    wrong.add(right.setValue(KeystoneBlock.FACING, right.getValue(KeystoneBlock.FACING).getClockWise()));
                }
                for (BlockState state : wrong) {
                    // Without shape updates, or the locks would turn themselves the right way again.
                    helper.getLevel().setBlock(helper.absolutePos(pos), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    helper.assertFalse(isReady.getAsBoolean(), "ready with " + state + " at " + x + ", " + z);
                }
                helper.getLevel().setBlock(helper.absolutePos(pos), right, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        helper.assertTrue(isReady.getAsBoolean(), "the whole ring should be ready again");
        helper.succeed();
    }

    /** Any stone of the ring, also a corner, which the portal itself doesn't touch. */
    @GameTest
    public void itClosesWhenAnyStoneIsBroken(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, 4, 4.5));
        player.setGameMode(GameType.CREATIVE);
        BlockPos middle = helper.absolutePos(MIDDLE);
        for (BlockPos stone : List.of(new BlockPos(2, 0, 2), new BlockPos(-2, 0, 2), new BlockPos(1, 0, -2), new BlockPos(0, 0, 2))) {
            Gate.build(helper.getLevel(), middle);
            helper.assertBlockPresent(GateModule.PORTAL, MIDDLE);
            player.gameMode.destroyBlock(middle.offset(stone));
            for (BlockPos pos : BlockPos.betweenClosed(MIDDLE.offset(-1, 0, -1), MIDDLE.offset(1, 0, 1))) {
                helper.assertTrue(!helper.getBlockState(pos).is(GateModule.PORTAL), "still open without the stone at " + stone);
            }
            BlockPos lock = MIDDLE.north(2);
            helper.assertTrue(helper.getBlockState(lock).getValue(KeystoneBlock.LOCK) == Lock.EMPTY, "the locks stay open without the stone at " + stone);
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void aBrokenLockDropsNoKey(GameTestHelper helper) {
        for (Lock lock : Lock.values()) {
            helper.setBlock(MIDDLE, GateModule.KEYSTONE.defaultBlockState().setValue(KeystoneBlock.LOCK, lock));
            List<ItemStack> drops = Block.getDrops(helper.getBlockState(MIDDLE), helper.getLevel(), helper.absolutePos(MIDDLE), null, null, new ItemStack(Items.IRON_PICKAXE));
            helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(GateModule.KEYSTONE_ITEM)), lock + " drops no keystone");
            helper.assertValueEqual(drops.size(), 1, "drops of " + lock);
        }
        helper.succeed();
    }

    /** And a ring that breaks while it fades in takes it away again. */
    @GameTest(maxTicks = 120)
    public void aLingeringBottleOpensItToo(GameTestHelper helper) {
        ring(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(0.5, 2, 0.5));
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        List<BlockPos> locks = Direction.Plane.HORIZONTAL.stream().map(side -> MIDDLE.relative(side, 2)).toList();
        locks.forEach(lock -> helper.setBlock(lock, helper.getBlockState(lock).setValue(KeystoneBlock.LOCK, Lock.TURNED)));
        drop(helper, ((LingeringDragonBreathItem) GateModule.LINGERING_DRAGON_BREATH).createPotion(helper.getLevel(), player, new ItemStack(GateModule.LINGERING_DRAGON_BREATH)));
        helper.runAfterDelay(30, () -> {
            helper.assertBlockProperty(MIDDLE, PortalBlock.IS_OPEN, false);
            helper.setBlock(locks.getFirst(), Blocks.AIR);
        });
        helper.runAfterDelay(100, () -> {
            helper.assertBlockNotPresent(GateModule.PORTAL, MIDDLE);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void breathIsBrewedWithGunpowder(GameTestHelper helper) {
        var recipe = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.BREWING,
            new BrewingInput(new ItemStack(Items.DRAGON_BREATH), new ItemStack(Items.GUNPOWDER)), helper.getLevel());
        helper.assertTrue(recipe.isPresent() && recipe.get().value().getOutput().create().is(GateModule.SPLASH_DRAGON_BREATH), "no recipe");
        helper.succeed();
    }

    /** One block there is 128 here, the other end stands on the ground, and one comes back to the portal one went in by. */
    @GameTest(maxTicks = 1200)
    public void thereAndBackAgain(GameTestHelper helper) {
        ServerLevel home = helper.getLevel();
        ServerLevel wild = home.getServer().getLevel(BookwildModule.DIMENSION);
        BlockPos first = helper.absolutePos(MIDDLE).offset(4000, 30, 0);
        BlockPos second = first.offset(900, 0, 0);
        BlockPos far = first.offset(12800, 0, 0);
        // Close enough there for its exact place to be beside the first exit, but it needs one of its own.
        BlockPos next = first.offset(-1100, 0, 0);
        List.of(first, second, far, next).forEach(pos -> Gate.build(home, pos));
        helper.succeedWhen(() -> {
            Fixtures.assertInTime(helper, GateTravel.prepare(home, first) & GateTravel.prepare(home, far), "the land never got ready");
            ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 4));
            BlockPos firstExit = go(helper, player, home, first);
            BlockPos secondExit = go(helper, player, home, second);
            helper.assertValueEqual(secondExit, firstExit, "exit of a portal close by");
            helper.assertTrue(firstExit.distManhattan(GateTravel.scaled(home, wild, first).atY(firstExit.getY())) <= 32, "came out at " + firstExit);
            TeleportTransition back = GateTravel.travel(wild, player, secondExit);
            helper.assertTrue(back.newLevel() == home && back.position().distanceTo(Vec3.atCenterOf(second)) < 7, "came home at " + back.position());
            // The command goes the same way, and never into the portal, which would take one straight back.
            GateTravel.goHome(player);
            helper.assertTrue(player.level() == home && player.position().distanceTo(Vec3.atCenterOf(second)) < 7, "the command came home at " + player.position());
            helper.assertFalse(new AABB(second).inflate(1, 3, 1).intersects(player.getBoundingBox()), "the command put them into the portal");
            BlockPos farExit = go(helper, player, home, far);
            helper.assertTrue(Math.abs(farExit.getX() - firstExit.getX() - 100) <= 32, "12800 blocks should be 100, not " + (farExit.getX() - firstExit.getX()));

            BlockPos nextExit = go(helper, player, home, next);
            helper.assertTrue(!nextExit.equals(firstExit) && Math.hypot(nextExit.getX() - firstExit.getX(), nextExit.getZ() - firstExit.getZ()) >= 8, "two exits in one place");
            // In by one and out by the other's exit: that is how one travels.
            helper.assertValueEqual(go(helper, player, wild, firstExit), first, "exit at home");
            go(helper, player, home, first);
            helper.assertValueEqual(go(helper, player, wild, nextExit), next, "exit at home of the next one");

            // A new one there, 50 blocks on, comes out 6400 blocks further here.
            BlockPos built = firstExit.offset(50, 60, 0);
            Gate.build(wild, built);
            BlockPos scaled = GateTravel.scaled(wild, home, built);
            helper.assertTrue(Math.abs(scaled.getX() - built.getX() * 128) <= 128, "scaled to " + scaled);
            helper.assertTrue(go(helper, player, wild, built).distManhattan(scaled) < 32 + 200, "a portal built there leads elsewhere");

            // Broken at the other end: it makes a new one.
            wild.setBlockAndUpdate(farExit, Blocks.AIR.defaultBlockState());
            BlockPos again = go(helper, player, home, far);
            helper.assertTrue(wild.getBlockState(again).is(GateModule.PORTAL), "no new exit");
            Fixtures.leave(player);
        });
    }

    /** The Bookwild ends where the Overworld does, and no trip ends behind a border, also when somebody made it smaller. All in one tick, because other tests are there too. */
    @GameTest(maxTicks = 1200)
    public void nobodyComesOutBehindTheBorder(GameTestHelper helper) {
        ServerLevel home = helper.getLevel();
        ServerLevel wild = home.getServer().getLevel(BookwildModule.DIMENSION);
        WorldBorder here = home.getWorldBorder(), there = wild.getWorldBorder();
        double size = here.getSize(), x = here.getCenterX(), z = here.getCenterZ();
        BlockPos portal = helper.absolutePos(MIDDLE).offset(0, 30, 6000);
        Gate.build(home, portal);
        // Its place at home is behind the small border, in the Bookwild it is within.
        BlockPos outer = new BlockPos(1900, 100, 1900);
        wild.getChunk(outer);
        Gate.build(wild, outer);
        helper.succeedWhen(() -> {
            Fixtures.assertInTime(helper, GateTravel.prepare(home, portal), "the land never got ready");
            ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 4));
            WildBorder.follow(home.getServer());
            helper.assertTrue(Math.abs(there.getSize() * 128 - here.getSize()) < 1 && there.getSize() > 100000, "the border there is " + there.getSize());
            for (double edge : new double[] {there.getMinX(), there.getMaxX()}) {
                BlockPos out = GateTravel.scaled(wild, home, BlockPos.containing(edge, 60, edge));
                helper.assertTrue(here.isWithinBounds(out), "leads behind the border, to " + out);
            }
            go(helper, player, home, portal);
            try {
                here.setCenter(0, 0);
                here.setSize(1000);
                WildBorder.follow(home.getServer());
                helper.assertValueEqual(there.getSize(), WildBorder.SMALLEST, "the smallest Bookwild");
                // By an exit whose place is out there, and by the portal one came in by.
                BlockPos exit = go(helper, player, wild, outer);
                helper.assertTrue(here.isWithinBounds(exit), "came out behind the border, at " + exit);
            } finally {
                here.setCenter(x, z);
                here.setSize(size);
                WildBorder.follow(home.getServer());
            }
            Fixtures.leave(player);
        });
    }

    /** Goes through and says which portal one stands beside. */
    private static BlockPos go(GameTestHelper helper, ServerPlayer player, ServerLevel from, BlockPos portal) {
        TeleportTransition trip = GateTravel.travel(from, player, portal);
        ServerLevel to = trip.newLevel();
        helper.assertTrue(to.noCollision(player.getDimensions(player.getPose()).makeBoundingBox(trip.position())), "arrived in a wall at " + trip.position());
        if (to.dimension() == BookwildModule.DIMENSION) {
            helper.assertValueEqual(WayHome.of(player).pos(), portal, "the way home");
        }
        helper.assertTrue(to.getWorldBorder().isWithinBounds(trip.position()), "arrived behind the border at " + trip.position());
        return BlockPos.betweenClosedStream(BlockPos.containing(trip.position()).offset(-5, -4, -5), BlockPos.containing(trip.position()).offset(5, 4, 5))
            .filter(pos -> to.getBlockState(pos).is(GateModule.PORTAL)).map(pos -> PortalBlock.middle(to.getBlockState(pos), pos)).findFirst()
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

    /** Nobody left runes in the Overworld. */
    @GameTest(maxTicks = 1200)
    public void redRunesLeadOnlyThroughTheRuneWilds(GameTestHelper helper) {
        ServerLevel home = helper.getLevel(), wild = home.getServer().getLevel(BookwildModule.DIMENSION);
        Fixtures.floor(helper);
        ServerPlayer here = Fixtures.player(helper, new Vec3(4, 2, 4));
        BlockPos land = new BlockPos(-3000, 0, 3000);
        wild.getChunk(land);
        BlockPos ground = wild.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, land);
        ServerPlayer there = Fixtures.player(helper, new Vec3(4, 2, 4));
        // Everybody joins in the Overworld.
        there.teleportTo(wild, ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, Set.of(), 0, 0, true);
        helper.succeedWhen(() -> {
            PlaceTrail.show(here, here.blockPosition().east(100), 2);
            PlaceTrail.show(there, ground.east(100), 2);
            helper.assertFalse(isShownRunes(here), "red runes in the Overworld");
            Fixtures.assertInTime(helper, isShownRunes(there), "no red runes in the Rune Wilds");
            Fixtures.leave(here);
            Fixtures.leave(there);
        });
    }

    private static boolean isShownRunes(ServerPlayer player) {
        return Fixtures.take(player, ClientboundLevelParticlesPacket.class).stream().anyMatch(packet -> packet.particle().getType() == TrailRunes.RUNE);
    }

    /** They go in on any side of the altar, and with the last one everyone beside it is taken along. Later a touch is enough. */
    @GameTest(maxTicks = 1200)
    public void sixTabletsTakeOneToTheColosseum(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerLevel home = helper.getLevel();
        ServerLevel colosseum = home.getServer().getLevel(ColosseumModule.DIMENSION);
        BlockPos altar = helper.absolutePos(MIDDLE);
        AltarBlock.build(altar, Direction.WEST, home::setBlockAndUpdate);
        AltarBlockEntity tablets = helper.getBlockEntity(MIDDLE, AltarBlockEntity.class);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 2, 1.5));
        Lands[] lands = Lands.values();
        for (int i = 0; i < lands.length; i++) {
            BlockPos part = MIDDLE.offset(i % 3 - 1, 0, i / 3);
            use(helper, player, lands[Math.max(0, i - 1)].piece(), part);
            helper.assertValueEqual(tablets.missing(), lands.length - Math.max(1, i), "tablets missing after one that is there already");
            use(helper, player, lands[i].piece(), part);
            helper.assertValueEqual(tablets.missing(), lands.length - i - 1, "tablets missing");
        }
        Vec3[] back = {null};
        helper.startSequence()
            .thenWaitUntil(() -> helper.assertTrue(player.level() == colosseum && player.position().distanceTo(ColosseumModule.ENTRANCE) < 1, "should arrive at the entrance"))
            .thenWaitUntil(() -> {
                helper.assertTrue(ColosseumWay.prepare(colosseum, player), "the land around the altar never got ready");
                TeleportTransition out = ColosseumWay.travel(colosseum, player, BlockPos.ZERO);
                back[0] = out.position();
                helper.assertTrue(out.newLevel() == home && back[0].distanceTo(Vec3.atCenterOf(altar)) < 8, "should come back to the altar, not to " + back[0]);
                helper.assertFalse(home.getBlockState(BlockPos.containing(back[0]).below()).is(GateModule.ALTAR), "came back on top of the altar");
                player.teleport(out);
            })
            .thenExecute(() -> {
                helper.assertTrue(tablets.isJoined() && tablets.time(0) < 0, "the altar should rest again");
                use(helper, player, Items.AIR, MIDDLE);
            })
            .thenWaitUntil(() -> helper.assertTrue(player.level() == colosseum, "a touch should be enough the second time"))
            .thenExecute(() -> {
                ColosseumWay.useUpTablets(colosseum);
                helper.assertValueEqual(tablets.missing(), lands.length, "tablets missing once The Founder is beaten");
                helper.assertFalse(tablets.isJoined(), "the altar should be empty");
                Fixtures.leave(player);
            })
            .thenSucceed();
    }

    @GameTest(maxTicks = 1200)
    public void theColosseumHasAWayBack(GameTestHelper helper) {
        ServerLevel colosseum = helper.getLevel().getServer().getLevel(ColosseumModule.DIMENSION);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 2, 1.5));
        helper.succeedWhen(() -> {
            Fixtures.assertInTime(helper, ColosseumWay.prepare(helper.getLevel(), player), "the colosseum never got ready");
            player.teleport(ColosseumWay.travel(helper.getLevel(), player, helper.absolutePos(MIDDLE)));
            BlockPos middle = BlockPos.containing(ColosseumModule.MIDDLE).below();
            Block floor = colosseum.getBlockState(middle).getBlock();
            ColosseumWay.openWayBack(colosseum);
            helper.assertTrue(colosseum.getBlockState(middle).is(GateModule.PORTAL), "no way back");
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

    /** To the bed in the Rune Wilds, or else to where one first arrived there. Never to a bed at home. */
    @GameTest(maxTicks = 1200)
    public void theColosseumLeadsBackIntoTheRuneWilds(GameTestHelper helper) {
        ServerLevel home = helper.getLevel(), wild = home.getServer().getLevel(BookwildModule.DIMENSION), colosseum = home.getServer().getLevel(ColosseumModule.DIMENSION);
        BlockPos first = helper.absolutePos(MIDDLE).offset(-20000, 30, 0), second = first.offset(-6400, 0, 0);
        List.of(first, second).forEach(pos -> Gate.build(home, pos));
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 2, 1.5));
        BlockPos[] exit = {null}, bed = {null};
        helper.startSequence()
            .thenWaitUntil(() -> helper.assertTrue(GateTravel.prepare(home, first) & GateTravel.prepare(home, second), "the land never got ready"))
            .thenExecute(() -> {
                exit[0] = go(helper, player, home, first);
                BlockPos other = go(helper, player, home, second);
                bed[0] = other.offset(0, 20, 0);
                BlockPos.betweenClosed(bed[0].offset(-3, -1, -3), bed[0].offset(3, -1, 3)).forEach(pos -> wild.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
                player.setRespawnPosition(new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(home.dimension(), helper.absolutePos(MIDDLE), 0, 0), true), false);
            })
            .thenWaitUntil(() -> assertWayOut(helper, colosseum, player, wild, exit[0], "should come out where they first arrived"))
            .thenExecute(() -> {
                BlockState foot = Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
                wild.setBlockAndUpdate(bed[0], foot);
                wild.setBlockAndUpdate(bed[0].north(), foot.setValue(BedBlock.PART, BedPart.HEAD));
                player.teleport(new TeleportTransition(wild, Vec3.atBottomCenterOf(bed[0].east()), Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING));
                player.gameMode.useItemOn(player, wild, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(bed[0]), Direction.UP, bed[0], false));
                helper.assertFalse(player.isSleeping(), "nobody sleeps there");
            })
            .thenWaitUntil(() -> assertWayOut(helper, colosseum, player, wild, bed[0], "should come out at the bed"))
            .thenExecute(() -> {
                wild.setBlockAndUpdate(bed[0], Blocks.AIR.defaultBlockState());
                wild.setBlockAndUpdate(bed[0].north(), Blocks.AIR.defaultBlockState());
            })
            .thenWaitUntil(() -> assertWayOut(helper, colosseum, player, wild, exit[0], "should come out where they first arrived once the bed is gone"))
            .thenExecute(() -> Fixtures.leave(player))
            .thenSucceed();
    }

    private static void assertWayOut(GameTestHelper helper, ServerLevel colosseum, ServerPlayer player, ServerLevel wild, BlockPos near, String message) {
        helper.assertTrue(ColosseumWay.prepare(colosseum, player), "the land never got ready");
        TeleportTransition out = ColosseumWay.travel(colosseum, player, BlockPos.ZERO);
        helper.assertTrue(out.newLevel() == wild && out.position().distanceTo(Vec3.atCenterOf(near)) < 8, message + " at " + near + ", not at " + out.position());
    }

    /** On the same stone as runes, but the pieces of the two don't mix. */
    @GameTest(maxTicks = 100)
    public void fourFragmentsMakeAKeyOnARuneStone(GameTestHelper helper) {
        Fixtures.floor(helper);
        helper.setBlock(MIDDLE, RuneItems.STONE);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 2, 1.5));
        use(helper, player, GateModule.KEY_FRAGMENT, MIDDLE);
        use(helper, player, RuneItems.FRAGMENT, MIDDLE);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "rune fragments still in the hand");
        helper.assertValueEqual(helper.getBlockEntity(MIDDLE, RuneStoneBlockEntity.class).fragments(), 1, "pieces on the stone");
        use(helper, player, Items.AIR, MIDDLE);
        helper.assertTrue(player.getInventory().contains(stack -> stack.is(GateModule.KEY_FRAGMENT)), "a key fragment should come back");
        for (int i = 0; i < 4; i++) {
            use(helper, player, GateModule.KEY_FRAGMENT, MIDDLE);
        }
        helper.runAfterDelay(RuneStoneBlock.TAKES + 2, () -> {
            helper.assertItemEntityPresent(GateModule.RUNE_KEY, MIDDLE, 2);
            use(helper, player, RuneItems.FRAGMENT, MIDDLE);
            helper.assertTrue(player.getMainHandItem().isEmpty(), "the stone should take rune fragments again");
            helper.killAllEntitiesOfClass(ItemEntity.class);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** What lies in old worlds under its old name. */
    @GameTest
    public void oldNamesStillWork(GameTestHelper helper) {
        helper.assertTrue(BuiltInRegistries.BLOCK.getValue(Spellbeasts.id("key_block")) == GateModule.KEYSTONE, "key_block");
        helper.assertTrue(BuiltInRegistries.ITEM.getValue(Spellbeasts.id("key_block")) == GateModule.KEYSTONE_ITEM, "the item of key_block");
        helper.assertTrue(BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(Spellbeasts.id("key_block")) == BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(Spellbeasts.id("keystone")), "the block entity of key_block");
        helper.assertTrue(BuiltInRegistries.ITEM.getValue(Spellbeasts.id("gate_key")) == GateModule.RUNE_KEY, "gate_key");
        helper.assertTrue(BuiltInRegistries.ITEM.getValue(Spellbeasts.id("gate_key_fragment")) == GateModule.KEY_FRAGMENT, "gate_key_fragment");
        helper.succeed();
    }

    @GameTest
    public void aKeystoneTakesARune(GameTestHelper helper) {
        ItemStack stone = new ItemStack(Items.BLACKSTONE);
        CraftingInput grid = CraftingInput.of(3, 3, List.of(stone, new ItemStack(Items.IRON_INGOT), stone, stone, new ItemStack(RuneItems.RUNE), stone, stone, new ItemStack(Items.REDSTONE), stone));
        var recipe = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel());
        helper.assertTrue(recipe.isPresent() && recipe.get().value().assemble(grid).is(GateModule.KEYSTONE_ITEM), "no keystone");
        ItemStack fragment = new ItemStack(GateModule.KEY_FRAGMENT);
        CraftingInput fragments = CraftingInput.of(2, 2, List.of(fragment, fragment, fragment, fragment));
        helper.assertFalse(helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, fragments, helper.getLevel()).isPresent(), "a key should only be made on a rune stone");
        helper.succeed();
    }
}
