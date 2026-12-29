package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.goldwing.Goldwing;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.item.BoundBeast;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The Goldwing's fight, and above all that what it stole is never lost and never there twice.
 *
 * <p>Delays are all set up at the start of a test. Doing it inside of another delay changes a map that the game is
 * going through, and can crash the server.
 */
public final class GoldwingTests {
    private static final Vec3 PLAYER = new Vec3(4.5, 2, 6.5);
    private static final Vec3 IN_THE_AIR = new Vec3(4.5, 6, 1.5);
    private static final BlockPos NEST = new BlockPos(6, 3, 2);
    private static final int POCKET = 20;

    // Attacks

    @GameTest(maxTicks = 80)
    public void swoopTakesOneThingAndTwoFromLevelThree(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = rich(helper, Items.DIAMOND, 10);
        Goldwing bird = bird(helper, 2, IN_THE_AIR);
        begin(bird, player, "swoop");
        helper.runAfterDelay(35, () -> {
            assertCarries(helper, bird, Items.DIAMOND, 1);
            helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 9, "diamonds left");
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The dive should have hurt");
            helper.assertFalse(bird.isOpen(), "It is open after a dive that worked");
        });
        Goldwing stronger = bird(helper, 3, IN_THE_AIR.add(0, 0, -0.5));
        helper.runAfterDelay(36, () -> {
            player.setHealth(player.getMaxHealth());
            begin(stronger, player, "swoop");
        });
        helper.runAfterDelay(71, () -> {
            assertCarries(helper, stronger, Items.DIAMOND, 2);
            helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 7, "diamonds left");
            finish(helper, player, bird, stronger);
        });
    }

    /** An animal beside you is no shield, and your other hand is no safe place. */
    @GameTest(maxTicks = 60)
    public void swoopPassesACowAndTakesFromTheOffHand(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = rich(helper, Items.STICK, 1);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.EMERALD, 3));
        Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(4.5, 2, 5.6));
        Goldwing bird = bird(helper, 3, IN_THE_AIR);
        begin(bird, player, "swoop");
        helper.runAfterDelay(35, () -> {
            assertCarries(helper, bird, Items.EMERALD, 2);
            helper.assertValueEqual(player.getOffhandItem().getCount(), 1, "emeralds left in the off hand");
            helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "health of the cow");
            finish(helper, player, bird);
        });
    }

    @GameTest(maxTicks = 60)
    public void swoopMissesWhoStepsAside(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = rich(helper, Items.EMERALD, 5);
        Goldwing bird = bird(helper, 3, IN_THE_AIR);
        begin(bird, player, "swoop");
        // The aim is fixed 6 ticks before the dive.
        helper.runAfterDelay(17, () -> player.snapTo(player.position().add(-2.5, 0, 0)));
        helper.runAfterDelay(40, () -> {
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health");
            helper.assertValueEqual(player.getInventory().countItem(Items.EMERALD), 5, "emeralds");
            finish(helper, player, bird);
        });
    }

    @GameTest(maxTicks = 60)
    public void shieldSavesTheLootAndOpensIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = rich(helper, Items.EMERALD, 5);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.snapTo(player.getX(), player.getY(), player.getZ(), 180, 0);
        player.setYHeadRot(180);
        player.startUsingItem(InteractionHand.OFF_HAND);
        // A player without a client has to be ticked by hand for the shield to come up.
        helper.onEachTick(player::doTick);
        Goldwing bird = bird(helper, 3, IN_THE_AIR);
        begin(bird, player, "swoop");
        helper.runAfterDelay(31, () -> {
            helper.assertTrue(bird.isOpen(), "The shield should have opened it");
            helper.assertValueEqual(player.getInventory().countItem(Items.EMERALD), 5, "emeralds");
            finish(helper, player, bird);
        });
    }

    @GameTest
    public void onlyAHitDuringTheSwoopOrAHardShotOpensIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = rich(helper, Items.EMERALD, 5);
        Goldwing calm = bird(helper, 7, IN_THE_AIR);
        hit(helper, calm, player, 2);
        helper.assertFalse(calm.isOpen(), "A hit outside of the swoop opened it");
        shoot(helper, calm, player, 7);
        helper.assertFalse(calm.isOpen(), "A weak shot opened it");
        shoot(helper, calm, player, 9);
        helper.assertTrue(calm.isOpen(), "A hard shot should bring it down");

        Goldwing diving = bird(helper, 7, IN_THE_AIR);
        begin(diving, player, "swoop");
        helper.runAfterDelay(5, () -> {
            hit(helper, diving, player, 2);
            helper.assertTrue(diving.isOpen(), "A hit during the swoop should open it");
            finish(helper, player, calm, diving);
        });
    }

    @GameTest(maxTicks = 60)
    public void onlyWhoStandsBetweenTwoFeathersIsSafe(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer still = rich(helper, Items.EMERALD, 1);
        ServerPlayer between = Fixtures.player(helper, PLAYER);
        Goldwing bird = bird(helper, 3, new Vec3(4.5, 2, 0.5));
        begin(bird, still, "feathers");
        // Half an angle to the side, in the gap next to the middle feather.
        Vec3 gap = still.position().subtract(bird.position()).yRot((float) Math.toRadians(9)).add(bird.position());
        between.snapTo(gap);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(still.getHealth() < still.getMaxHealth(), "The middle feather should have hit");
            helper.assertValueEqual(between.getHealth(), between.getMaxHealth(), "health between the feathers");
            // Only its own: other tests throw feathers near here.
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(Projectile.class, helper.getBounds().inflate(20),
                    feather -> feather.getOwner() == bird).isEmpty(), "Feathers are left over");
            Fixtures.leave(between);
            finish(helper, still, bird);
        });
    }

    @GameTest
    public void peckHurtsInFrontOnly(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer near = Fixtures.player(helper, new Vec3(4.5, 2, 4));
        ServerPlayer behind = Fixtures.player(helper, new Vec3(4.5, 2, 1));
        Goldwing bird = bird(helper, 3, new Vec3(4.5, 2, 2.5));
        begin(bird, near, "peck");
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(near.getHealth() < near.getMaxHealth(), "The peck should have hit");
            helper.assertValueEqual(behind.getHealth(), behind.getMaxHealth(), "health behind it");
            Fixtures.leave(behind);
            finish(helper, near, bird);
        });
    }

    // Whom it bothers

    @GameTest
    public void leavesThoseAloneWhoHaveNothing(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = rich(helper, Items.STICK, 5);
        Goldwing bird = bird(helper, 3, IN_THE_AIR);
        helper.assertFalse(bird.canAttack(player), "It attacks someone without gems or ingots");
        player.getInventory().setItem(POCKET, new ItemStack(Items.IRON_INGOT));
        helper.assertTrue(bird.canAttack(player), "It should want the ingot");
        bird.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_INGOT));
        helper.assertFalse(bird.canAttack(player), "It wants more while its beak is full");
        hit(helper, bird, player, 1);
        helper.assertTrue(bird.canAttack(player), "It should fight back");
        finish(helper, player, bird);
    }

    @GameTest
    public void leavesCreativePlayersAlone(GameTestHelper helper) {
        Fixtures.floor(helper);
        nest(helper);
        ServerPlayer player = rich(helper, Items.DIAMOND, 5);
        player.setGameMode(GameType.CREATIVE);
        Goldwing bird = birdWithNest(helper, NEST);
        bird.setTarget(player);
        helper.assertTrue(bird.getTarget() == null, "It attacks a creative player");
        finish(helper, player, bird);
    }

    /** One that the Keymaster has pulled out of an item fights, but it isn't saved, so it must not hold anyone's things. */
    @GameTest(maxTicks = 60)
    public void aBorrowedBirdFightsButNeverSteals(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = rich(helper, Items.DIAMOND, 5);
        Goldwing bird = bird(helper, 3, IN_THE_AIR);
        bird.pullOut(new BoundBeast(GoldwingModule.TYPE, 3), 1);
        helper.assertTrue(bird.canAttack(player), "It should fight");
        begin(bird, player, "swoop");
        helper.runAfterDelay(35, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The dive should have hurt");
            helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 5, "diamonds left");
            finish(helper, player, bird);
        });
    }

    @GameTest
    public void waitsAfterATheftAlsoWhenReloaded(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = rich(helper, Items.DIAMOND, 5);
        Goldwing bird = carrier(helper, IN_THE_AIR);
        bird.open(40);
        helper.assertFalse(bird.canAttack(player), "It steals again at once");
        Goldwing again = bird(helper, 3, IN_THE_AIR);
        helper.assertTrue(again.canAttack(player), "Another bird should want the diamonds");
        load(again, save(bird));
        helper.assertFalse(again.canAttack(player), "After loading it steals again at once");
        finish(helper, player, bird, again);
    }

    /** Someone with nothing to steal comes too close: it flies to its nest and throws feathers from there. */
    @GameTest(maxTicks = 300)
    public void guardsItsNest(GameTestHelper helper) {
        Fixtures.floor(helper);
        nest(helper);
        ServerPlayer player = rich(helper, Items.STICK, 5);
        Goldwing bird = birdWithNest(helper, NEST);
        helper.succeedWhen(() -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "No feather has hit yet");
            helper.assertTrue(bird.position().distanceTo(helper.absoluteVec(Vec3.atBottomCenterOf(NEST))) < 1.5, "It isn't on its nest");
            bird.discard();
            Fixtures.leave(player);
        });
    }

    // The trick, and its low health

    /** With a real hook on a real line. */
    @GameTest(maxTicks = 140)
    public void rodTearsTheLootAwayAndGroundsIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = rich(helper, Items.STICK, 1);
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        player.setItemInHand(InteractionHand.MAIN_HAND, rod);
        Goldwing bird = carrier(helper, IN_THE_AIR);
        FishingHook hook = new FishingHook(player, helper.getLevel(), 0, 0);
        hook.snapTo(bird.position().add(0, 0.5, 1));
        hook.setDeltaMovement(0, 0, -0.9);
        helper.getLevel().addFreshEntity(hook);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(hook.getHookedIn() == bird, "The hook missed");
            hook.retrieve(rod);
            helper.assertTrue(bird.isOpen(), "It should be open");
            assertOnTheGround(helper, 2);
        });
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(bird.onGround(), "It should have fallen");
            helper.assertTrue(bird.isOpen(), "It got up too early");
        });
        helper.runAfterDelay(108, () -> {
            helper.assertFalse(bird.isOpen(), "It should have got up after 100 ticks");
            finish(helper, player, bird);
        });
    }

    @GameTest(maxTicks = 60)
    public void weakBirdLetsGoAndStaysOnTheGround(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = rich(helper, Items.DIAMOND, 1);
        Goldwing bird = carrier(helper, IN_THE_AIR);
        // First the target: the players of other tests add to its health when its fight begins.
        bird.setTarget(player);
        bird.setHealth(bird.getMaxHealth() / 4);
        double limit = helper.absoluteVec(PLAYER).y + 1.5;
        helper.runAfterDelay(20, () -> assertOnTheGround(helper, 2));
        for (int tick = 20; tick < 50; tick++) {
            helper.runAfterDelay(tick, () -> helper.assertTrue(bird.getY() < limit, "It flies with a broken wing"));
        }
        helper.runAfterDelay(50, () -> finish(helper, player, bird));
    }

    // Nothing gets lost and nothing doubles

    @GameTest
    public void lootDropsHoweverItEnds(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = rich(helper, Items.STICK, 1);
        List<Consumer<Goldwing>> ends = List.of(
                bird -> bird.kill(helper.getLevel()),
                Entity::discard,
                bird -> Fixtures.kill(player, bird),
                bird -> bird.open(40),
                bird -> {
                    bird.open(40);
                    bird.kill(helper.getLevel());
                    bird.discard();
                });
        int dropped = 0;
        for (Consumer<Goldwing> end : ends) {
            Goldwing bird = carrier(helper, IN_THE_AIR);
            end.accept(bird);
            dropped += 2;
            assertOnTheGround(helper, dropped);
            // Being taken away afterwards must not drop it again.
            bird.discard();
            assertOnTheGround(helper, dropped);
        }
        finish(helper, player);
    }

    @GameTest
    public void lootDropsWhenTheWorldTurnsPeaceful(GameTestHelper helper) {
        Fixtures.floor(helper);
        Goldwing bird = carrier(helper, IN_THE_AIR);
        MinecraftServer server = helper.getLevel().getServer();
        Difficulty before = helper.getLevel().getDifficulty();
        server.setDifficulty(Difficulty.PEACEFUL, true);
        bird.checkDespawn();
        server.setDifficulty(before, true);
        helper.assertTrue(bird.isRemoved(), "It should be gone");
        assertOnTheGround(helper, 2);
        helper.succeed();
    }

    @GameTest
    public void unloadingKeepsTheLootInTheBeak(GameTestHelper helper) {
        Fixtures.floor(helper);
        Goldwing bird = carrier(helper, IN_THE_AIR);
        helper.assertTrue(bird.requiresCustomPersistence(), "It may leave with a player's things");
        CompoundTag saved = save(bird);
        bird.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        assertOnTheGround(helper, 0);
        Goldwing again = GoldwingModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.LOAD);
        load(again, saved);
        helper.getLevel().addFreshEntity(again);
        assertCarries(helper, again, Items.AMETHYST_SHARD, 2);
        again.kill(helper.getLevel());
        assertOnTheGround(helper, 2);
        helper.succeed();
    }

    /** Under the floor of the world: to the player it was taken from, or else to where the bird last stood. */
    @GameTest
    public void lootComesBackFromTheVoid(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = rich(helper, Items.STICK, 1);
        Vec3 stood = helper.absoluteVec(new Vec3(1.5, 2, 1.5));
        for (boolean isHere : new boolean[] {true, false}) {
            Goldwing bird = carrier(helper, IN_THE_AIR);
            CompoundTag data = save(bird);
            data.store("Robbed", UUIDUtil.CODEC, isHere ? player.getUUID() : UUID.randomUUID());
            data.store("LastGround", BlockPos.CODEC, BlockPos.containing(stood));
            load(bird, data);
            bird.snapTo(bird.getX(), helper.getLevel().getMinY() - 5, bird.getZ());
            bird.discard();
            List<ItemEntity> found = onTheGroundAround(helper, Items.AMETHYST_SHARD, 2, 1);
            Vec3 expected = isHere ? player.position() : stood;
            helper.assertTrue(found.getFirst().position().distanceTo(expected) < 1, "It came out in the wrong place");
            found.forEach(Entity::discard);
        }
        finish(helper, player);
    }

    @GameTest
    public void takesTheLootToAnotherDimension(GameTestHelper helper) {
        Fixtures.floor(helper);
        Goldwing bird = carrier(helper, IN_THE_AIR);
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        Entity there = bird.teleport(new TeleportTransition(nether, new Vec3(0.5, 100, 0.5), Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING));
        assertCarries(helper, (Goldwing) there, Items.AMETHYST_SHARD, 2);
        assertOnTheGround(helper, 0);
        ((Goldwing) there).setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        there.discard();
        helper.succeed();
    }

    @GameTest
    public void droppedLootSurvivesLava(GameTestHelper helper) {
        Fixtures.floor(helper);
        helper.setBlock(4, 2, 2, Blocks.LAVA);
        carrier(helper, new Vec3(4.5, 2, 2.5)).discard();
        helper.runAfterDelay(15, () -> {
            assertOnTheGround(helper, 2);
            helper.succeed();
        });
    }

    // The nest

    @GameTest(maxTicks = 300)
    public void bringsTheLootHome(GameTestHelper helper) {
        Fixtures.floor(helper);
        nest(helper);
        Goldwing bird = birdWithNest(helper, NEST);
        bird.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.AMETHYST_SHARD, 2));
        helper.succeedWhen(() -> {
            helper.assertValueEqual(container(helper).countItem(Items.AMETHYST_SHARD), 2, "shards in the nest");
            helper.assertTrue(bird.getMainHandItem().isEmpty(), "It still holds what is in the nest");
            assertOnTheGround(helper, 0);
        });
    }

    @GameTest(maxTicks = 300)
    public void whatDoesntFitFallsBesideTheNest(GameTestHelper helper) {
        Fixtures.floor(helper);
        nest(helper);
        Container nest = container(helper);
        nest.setItem(0, new ItemStack(Items.AMETHYST_SHARD, 63));
        for (int slot = 1; slot < nest.getContainerSize(); slot++) {
            nest.setItem(slot, new ItemStack(Items.DIRT));
        }
        Goldwing bird = birdWithNest(helper, NEST);
        bird.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.AMETHYST_SHARD, 2));
        helper.succeedWhen(() -> {
            helper.assertValueEqual(container(helper).countItem(Items.AMETHYST_SHARD), 64, "shards in the nest");
            assertOnTheGround(helper, 1);
        });
    }

    /**
     * In free air, because it flies out of its own area. The padding keeps other tests away and lifts this one off the ground,
     * so the bird starts under it, where no walls are. It starts 31 blocks up, because a steep way down ends just beside the
     * perch. The land around is loaded, or it would find no place to sit.
     */
    @GameTest(maxTicks = 2000, padding = 34, environment = "spellbeasts_test:alone")
    public void withoutANestItDropsTheLootWhereItLands(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos middle = ChunkPos.containing(helper.absolutePos(BlockPos.ZERO));
        List<ChunkPos> land = ChunkPos.rangeClosed(middle, 2).toList();
        land.forEach(chunk -> level.setChunkForced(chunk.x(), chunk.z(), true));
        // Makes the land at once, with the two chunks around it that it needs to be awake. The test server runs a thousand ticks
        // in a second, so waiting for it by ticks would be a race against the disk.
        ChunkPos.rangeClosed(middle, 4).forEach(chunk -> level.getChunk(chunk.x(), chunk.z()));
        level.waitForEntities(middle, 2);
        Goldwing bird = birdWithNest(helper, null);
        bird.snapTo(helper.absoluteVec(new Vec3(4.5, -4, 4.5)));
        Vec3 start = bird.position();
        // Looking down must not shorten its flight.
        bird.setXRot(80);
        // Something that no other test uses, because it flies out of this one.
        bird.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.RESIN_BRICK, 2));
        bird.setNoAi(true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(land.stream().allMatch(chunk -> level.isPositionEntityTicking(chunk.getMiddleBlockPosition(0))),
                        "The land isn't awake yet"))
                .thenExecute(() -> bird.setNoAi(false))
                .thenWaitUntil(() -> {
                    helper.assertTrue(bird.getMainHandItem().isEmpty(), "It is still carrying");
                    List<ItemEntity> found = onTheGroundAround(helper, Items.RESIN_BRICK, 2, 40);
                    helper.assertTrue(found.getFirst().distanceTo(bird) < 6, "The bricks are not where it landed");
                    double flown = bird.position().subtract(start).horizontalDistance();
                    helper.assertTrue(flown > 10 && flown < 23, "It should fly once, not " + flown + " blocks");
                    found.forEach(Entity::discard);
                    bird.discard();
                })
                .thenSucceed();
    }

    @GameTest(maxTicks = 500)
    public void nestBrokenOnTheWay(GameTestHelper helper) {
        Fixtures.floor(helper);
        nest(helper);
        Goldwing bird = birdWithNest(helper, NEST);
        bird.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.ECHO_SHARD, 2));
        helper.runAfterDelay(4, () -> {
            assertCarries(helper, bird, Items.ECHO_SHARD, 2);
            helper.destroyBlock(NEST);
        });
        helper.succeedWhen(() -> {
            helper.assertBlockNotPresent(GoldwingModule.NEST_BLOCK, NEST);
            helper.assertTrue(bird.getMainHandItem().isEmpty(), "It is still carrying");
            onTheGroundAround(helper, Items.ECHO_SHARD, 2, 60).forEach(Entity::discard);
            bird.discard();
        });
    }

    /** The leaves wither, someone breaks it, or it blows up: each time everything in it comes out once. */
    @GameTest(maxTicks = 40)
    public void nestSpillsHoweverItBreaks(GameTestHelper helper) {
        ServerPlayer player = rich(helper, Items.STICK, 1);
        Vec3 middle = helper.absoluteVec(Vec3.atCenterOf(NEST));
        List<Runnable> ends = List.of(
                () -> helper.setBlock(NEST.below(), Blocks.AIR),
                () -> player.gameMode.destroyBlock(helper.absolutePos(NEST)),
                () -> helper.getLevel().explode(null, middle.x, middle.y, middle.z, 2, Level.ExplosionInteraction.BLOCK));
        int spilled = 0;
        for (Runnable end : ends) {
            // Counted before the blast, which may burn the nests themselves. Only what was in them is protected.
            helper.assertValueEqual(Fixtures.count(helper, GoldwingModule.NEST_BLOCK.asItem()), spilled / 5, "nests that dropped themselves");
            nest(helper);
            container(helper).setItem(4, new ItemStack(Items.AMETHYST_SHARD, 5));
            end.run();
            helper.assertBlockNotPresent(GoldwingModule.NEST_BLOCK, NEST);
            spilled += 5;
            assertOnTheGround(helper, spilled);
        }
        int left = spilled;
        // Neither the blast nor falling hurts them.
        helper.runAfterDelay(20, () -> {
            assertOnTheGround(helper, left);
            finish(helper, player);
        });
    }

    @GameTest
    public void newNestHoldsGold(GameTestHelper helper) {
        for (int i = 0; i < 10; i++) {
            nest(helper);
            RandomizableContainerBlockEntity nest = helper.getBlockEntity(NEST, RandomizableContainerBlockEntity.class);
            nest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/goldwing_nest")), i);
            int nuggets = nest.countItem(Items.GOLD_NUGGET);
            helper.assertTrue(nuggets >= 4 && nuggets <= 8, nuggets + " nuggets, not 4 to 8");
            helper.assertValueEqual(nest.countItem(Items.GOLD_INGOT), 1, "ingots");
            helper.setBlock(NEST, Blocks.AIR);
        }
        helper.succeed();
    }

    @GameTest
    public void dropsFeathersAndNuggets(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = rich(helper, Items.STICK, 1);
        for (int i = 0; i < 40; i++) {
            Goldwing bird = bird(helper, 1, PLAYER);
            bird.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
            bird.discard();
        }
        int feathers = Fixtures.count(helper, Items.FEATHER);
        int nuggets = Fixtures.count(helper, Items.GOLD_NUGGET);
        helper.assertTrue(feathers > 60 && feathers < 100, feathers + " feathers from 40 birds, not about 80");
        helper.assertTrue(nuggets > 120 && nuggets < 200, nuggets + " nuggets from 40 birds, not about 160");
        finish(helper, player);
    }

    /**
     * Three birds one after the other: the first finds only planted leaves, the second builds, and the third moves in. Not at
     * the same time as the other tests, and farther from their places than a bird looks, because these birds would also move
     * into nests that those have left behind.
     */
    @GameTest(skyAccess = true, padding = 34, environment = "spellbeasts_test:alone")
    public void nestsOnlyOnNaturalLeavesAndSharesThem(GameTestHelper helper) {
        Fixtures.floor(helper);
        BlockPos planted = new BlockPos(2, 4, 2);
        List<BlockPos> natural = List.of(new BlockPos(6, 4, 6), new BlockPos(6, 4, 2), new BlockPos(2, 4, 6), new BlockPos(4, 4, 4));
        helper.setBlock(planted, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        // Always the latest of the three.
        Goldwing[] bird = {helper.spawn(GoldwingModule.TYPE.entity(), IN_THE_AIR)};
        helper.startSequence()
                .thenWaitUntil(() -> assertHasLookedForNest(helper, bird[0]))
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.AIR, planted.above());
                    bird[0].discard();
                    // Next to a trunk as far as the leaves know, so they don't wither.
                    natural.forEach(pos -> helper.setBlock(pos, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1)));
                    bird[0] = helper.spawn(GoldwingModule.TYPE.entity(), IN_THE_AIR);
                })
                .thenWaitUntil(() -> assertHasLookedForNest(helper, bird[0]))
                .thenExecute(() -> {
                    helper.assertValueEqual(nestsOn(helper, natural).size(), 1, "nests after the second bird, whose own is at " + nestOf(bird[0]));
                    Container nest = helper.getBlockEntity(nestsOn(helper, natural).getFirst(), BaseContainerBlockEntity.class);
                    helper.assertValueEqual(nest.countItem(Items.GOLD_INGOT), 1, "ingots in a new nest");
                    bird[0].discard();
                    bird[0] = helper.spawn(GoldwingModule.TYPE.entity(), IN_THE_AIR);
                })
                .thenWaitUntil(() -> assertHasLookedForNest(helper, bird[0]))
                .thenExecute(() -> {
                    List<BlockPos> nests = nestsOn(helper, natural);
                    helper.assertValueEqual(nests.size(), 1, "nests after the third bird");
                    helper.assertValueEqual(nestOf(bird[0]), helper.absolutePos(nests.getFirst()), "nest of the third bird");
                    bird[0].discard();
                })
                .thenSucceed();
    }

    /** A bird looks once, in its first tick, and that comes later if the land around it isn't awake yet. */
    private static void assertHasLookedForNest(GameTestHelper helper, Goldwing bird) {
        helper.assertTrue(save(bird).getBooleanOr("LookedForNest", false), "The bird hasn't looked for a nest yet");
    }

    private static BlockPos nestOf(Goldwing bird) {
        return save(bird).read("Nest", BlockPos.CODEC).orElse(null);
    }
    private static List<BlockPos> nestsOn(GameTestHelper helper, List<BlockPos> leaves) {
        return leaves.stream().map(BlockPos::above).filter(pos -> helper.getBlockState(pos).is(GoldwingModule.NEST_BLOCK)).toList();
    }
    // Helpers

    /** A player with this in the pocket, who can be robbed. */
    private static ServerPlayer rich(GameTestHelper helper, Item item, int count) {
        ServerPlayer player = Fixtures.player(helper, PLAYER);
        player.getInventory().setItem(POCKET, new ItemStack(item, count));
        return player;
    }

    /** A bird with all its wits that has no nest and won't look for one. */
    private static Goldwing bird(GameTestHelper helper, int level, Vec3 at) {
        Goldwing bird = birdWithNest(helper, null);
        bird.setBeastLevel(level);
        bird.snapTo(helper.absoluteVec(at));
        return bird;
    }

    private static Goldwing birdWithNest(GameTestHelper helper, BlockPos nest) {
        Goldwing bird = helper.spawn(GoldwingModule.TYPE.entity(), IN_THE_AIR);
        CompoundTag data = save(bird);
        data.putBoolean("LookedForNest", true);
        if (nest != null) {
            data.store("Nest", BlockPos.CODEC, helper.absolutePos(nest));
        }
        load(bird, data);
        return bird;
    }

    /** A bird on its way with two amethyst shards. */
    private static Goldwing carrier(GameTestHelper helper, Vec3 at) {
        Goldwing bird = bird(helper, 3, at);
        bird.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.AMETHYST_SHARD, 2));
        return bird;
    }

    private static CompoundTag save(Goldwing bird) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, bird.registryAccess());
        bird.saveWithoutId(output);
        return output.buildResult();
    }

    private static void load(Goldwing bird, CompoundTag data) {
        bird.load(TagValueInput.create(ProblemReporter.DISCARDING, bird.registryAccess(), data));
    }

    /** Leaves with a nest on them. */
    private static void nest(GameTestHelper helper) {
        helper.setBlock(NEST.below(), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        helper.setBlock(NEST, GoldwingModule.NEST_BLOCK);
    }

    private static Container container(GameTestHelper helper) {
        return helper.getBlockEntity(NEST, BaseContainerBlockEntity.class);
    }

    private static void begin(Goldwing bird, ServerPlayer target, String name) {
        Attack attack = GoldwingModule.TYPE.attacks().stream().filter(one -> one.name().equals(name)).findFirst().orElseThrow();
        bird.setTarget(target);
        bird.setYBodyRot(0);
        Poses.attack(bird, attack);
    }

    private static void hit(GameTestHelper helper, Goldwing bird, ServerPlayer player, float damage) {
        bird.damageCooldownTime = 0;
        bird.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), damage);
    }

    private static void shoot(GameTestHelper helper, Goldwing bird, ServerPlayer player, float damage) {
        bird.damageCooldownTime = 0;
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
        bird.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), damage);
    }

    private static void assertCarries(GameTestHelper helper, Goldwing bird, Item item, int count) {
        helper.assertValueEqual(bird.getMainHandItem().is(item) ? bird.getMainHandItem().getCount() : 0, count, "things in its beak");
    }

    /** Counts the shards of {@link #carrier}. */
    private static void assertOnTheGround(GameTestHelper helper, int shards) {
        helper.assertValueEqual(Fixtures.count(helper, Items.AMETHYST_SHARD), shards, "shards on the ground");
    }

    /** Finds these items up to so far outside of the test, and checks how many there are. */
    private static List<ItemEntity> onTheGroundAround(GameTestHelper helper, Item item, int count, int range) {
        List<ItemEntity> found = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(range),
                entity -> entity.getItem().is(item));
        helper.assertValueEqual(found.stream().mapToInt(entity -> entity.getItem().getCount()).sum(), count, "things on the ground");
        return found;
    }

    private static void finish(GameTestHelper helper, ServerPlayer player, Goldwing... birds) {
        for (Goldwing bird : birds) {
            bird.discard();
        }
        Fixtures.leave(player);
        helper.succeed();
    }
}
