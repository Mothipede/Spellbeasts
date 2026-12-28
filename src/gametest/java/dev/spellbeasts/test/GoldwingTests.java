package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.goldwing.Goldwing;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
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
        helper.runAfterDelay(36, () -> begin(stronger, player, "swoop"));
        helper.runAfterDelay(71, () -> {
            assertCarries(helper, stronger, Items.DIAMOND, 2);
            helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 7, "diamonds left");
            finish(helper, player, bird, stronger);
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
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(Entity.class, helper.getBounds().inflate(20),
                    entity -> entity.is(GoldwingModule.FEATHER)).isEmpty(), "Feathers are left over");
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
    public void guardsItsNest(GameTestHelper helper) {
        Fixtures.floor(helper);
        nest(helper);
        ServerPlayer player = rich(helper, Items.STICK, 5);
        Goldwing bird = birdWithNest(helper, NEST);
        helper.assertTrue(bird.canAttack(player), "It should defend its nest");
        finish(helper, player, bird);
    }

    // The trick, and its low health

    @GameTest
    public void rodTearsTheLootAwayAndGroundsIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = rich(helper, Items.STICK, 1);
        Goldwing bird = carrier(helper, IN_THE_AIR);
        bird.onReeled(player);
        helper.assertTrue(bird.isOpen(), "It should be open");
        assertOnTheGround(helper, 2);
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(bird.onGround(), "It should have fallen");
            helper.assertTrue(bird.isOpen(), "It got up too early");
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

    @GameTest(maxTicks = 500, skyAccess = true)
    public void withoutANestItDropsTheLootWhereItLands(GameTestHelper helper) {
        Fixtures.floor(helper);
        Goldwing bird = birdWithNest(helper, null);
        Vec3 start = bird.position();
        // Something that no other test uses, because it flies out of this one.
        bird.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.RESIN_BRICK, 2));
        helper.succeedWhen(() -> {
            helper.assertTrue(bird.getMainHandItem().isEmpty(), "It is still carrying");
            List<ItemEntity> found = onTheGroundAround(helper, Items.RESIN_BRICK, 2);
            helper.assertTrue(found.getFirst().distanceTo(bird) < 6, "The bricks are not where it landed");
            helper.assertTrue(bird.position().distanceTo(start) > 10, "It flew only " + bird.position().distanceTo(start) + " blocks");
            found.forEach(Entity::discard);
            bird.discard();
        });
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
            onTheGroundAround(helper, Items.ECHO_SHARD, 2).forEach(Entity::discard);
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
            helper.assertTrue(Fixtures.count(helper, GoldwingModule.NEST_BLOCK.asItem()) >= 1, "A broken nest should drop itself");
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

    @GameTest(skyAccess = true)
    public void nestsOnlyOnNaturalLeaves(GameTestHelper helper) {
        Fixtures.floor(helper);
        BlockPos planted = new BlockPos(2, 4, 2);
        BlockPos natural = new BlockPos(6, 4, 6);
        helper.setBlock(planted, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        Goldwing first = helper.spawn(GoldwingModule.TYPE.entity(), IN_THE_AIR);
        helper.runAfterDelay(3, () -> {
            helper.assertBlockPresent(Blocks.AIR, planted.above());
            first.discard();
            // Next to a trunk as far as the leaves know, so they don't wither.
            helper.setBlock(natural, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
            helper.spawn(GoldwingModule.TYPE.entity(), IN_THE_AIR);
        });
        helper.runAfterDelay(6, () -> {
            helper.assertBlockPresent(GoldwingModule.NEST_BLOCK, natural.above());
            Container nest = helper.getBlockEntity(natural.above(), BaseContainerBlockEntity.class);
            helper.assertValueEqual(nest.countItem(Items.GOLD_INGOT), 1, "ingots in a new nest");
            helper.killAllEntitiesOfClass(Goldwing.class);
            // Gone before the birds of other tests find it.
            helper.setBlock(natural, Blocks.AIR);
            helper.succeed();
        });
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

    /** Leaves with a nest on them. The birds of other tests can't see it, because tests have a roof unless they say so. */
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
        bird.setInvulnerableTime(0);
        bird.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), damage);
    }

    private static void shoot(GameTestHelper helper, Goldwing bird, ServerPlayer player, float damage) {
        bird.setInvulnerableTime(0);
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

    /** Finds an item that only one test uses, also far outside of the test, and checks how many there are. */
    private static List<ItemEntity> onTheGroundAround(GameTestHelper helper, Item item, int count) {
        List<ItemEntity> found = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(60),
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
