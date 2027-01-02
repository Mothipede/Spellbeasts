package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.goldwing.Goldwing;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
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
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The Goldwing's fight, and above all that what it stole is never lost and never there twice.
 *
 * <p>Delays are all set up at the start of a test. Doing it inside of another delay changes a map that the game is
 * going through, and can crash the server.
 */
public final class GoldwingTests {
    private static final Vec3 PLAYER = new Vec3(4.5, 2, 6.5);
    static final Vec3 IN_THE_AIR = new Vec3(4.5, 6, 1.5);

    // Attacks

    /** All of it, and nothing out of the pockets. Once it has it, its blows are still its own. */
    @GameTest(maxTicks = 60)
    public void swoopTakesWhatIsHeld(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.DIAMOND_AXE, 1);
        player.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 10));
        Goldwing bird = bird(helper, 3, IN_THE_AIR);
        begin(bird, player, "swoop");
        helper.runAfterDelay(35, () -> {
            assertCarries(helper, bird, Items.DIAMOND_AXE, 1);
            helper.assertTrue(bird.getWeaponItem().isEmpty(), "It should not fight with the axe");
            helper.assertTrue(player.getMainHandItem().isEmpty(), "The hand should be empty");
            helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 10, "diamonds in the pocket");
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The dive should have hurt");
            helper.assertFalse(bird.isOpen(), "It is open after a dive that worked");
            finish(helper, player, bird);
        });
    }

    /** An animal beside you is no shield, and your other hand is no safe place. Only a totem is, or it would save the bird. */
    @GameTest(maxTicks = 60)
    public void swoopPassesACowAndTakesFromTheOffHand(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.TOTEM_OF_UNDYING, 1);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.EMERALD, 3));
        Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(4.5, 2, 5.6));
        Goldwing bird = bird(helper, 3, IN_THE_AIR);
        begin(bird, player, "swoop");
        helper.runAfterDelay(35, () -> {
            assertCarries(helper, bird, Items.EMERALD, 3);
            helper.assertTrue(player.getOffhandItem().isEmpty(), "The off hand should be empty");
            helper.assertTrue(player.getMainHandItem().is(Items.TOTEM_OF_UNDYING), "The totem should still be there");
            helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "health of the cow");
            finish(helper, player, bird);
        });
    }

    /** It hits, but goes without, and says so. */
    @GameTest(maxTicks = 60)
    public void swoopCannotTakeATotem(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.TOTEM_OF_UNDYING, 1);
        Goldwing bird = bird(helper, 3, IN_THE_AIR);
        // Outside of a lair it only dives at someone without loot who has hurt it.
        hit(helper, bird, player, 1);
        begin(bird, player, "swoop");
        helper.runAfterDelay(35, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The dive should have hurt");
            helper.assertTrue(bird.getMainHandItem().isEmpty(), "Its beak should be empty");
            helper.assertTrue(player.getMainHandItem().is(Items.TOTEM_OF_UNDYING), "The totem should still be there");
            finish(helper, player, bird);
        });
    }

    @GameTest(maxTicks = 60)
    public void swoopMissesWhoStepsAside(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.EMERALD, 5);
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
        ServerPlayer player = holding(helper, Items.EMERALD, 5);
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
        ServerPlayer player = holding(helper, Items.EMERALD, 5);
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
        ServerPlayer still = holding(helper, Items.EMERALD, 1);
        ServerPlayer between = Fixtures.player(helper, PLAYER);
        Goldwing bird = bird(helper, 3, new Vec3(4.5, 2, 0.5));
        begin(bird, still, "feathers");
        // Not the other one, who is as near.
        helper.onEachTick(() -> bird.setTarget(still));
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

    /** Whoever stays where the row goes is hit, and one step to the side is enough. */
    @GameTest(maxTicks = 80)
    public void theRowOfBladesFallsWhereItFlies(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer still = Fixtures.player(helper, new Vec3(4.5, 2, 5));
        LivingEntity aside = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(7, 2, 5));
        Goldwing bird = bird(helper, 3, new Vec3(4.5, 5, 0.5));
        bird.setRare(true);
        begin(bird, still, "bombs");
        helper.onEachTick(() -> bird.setTarget(still));
        helper.runAfterDelay(20 + 20, () -> {
            helper.assertTrue(still.getHealth() < still.getMaxHealth(), "A blade should have hit");
            helper.assertValueEqual(aside.getHealth(), aside.getMaxHealth(), "health of the one aside");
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

    @GameTest
    public void leavesCreativePlayersAlone(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.DIAMOND, 5);
        player.setGameMode(GameType.CREATIVE);
        Goldwing bird = bird(helper, 3, IN_THE_AIR);
        bird.setTarget(player);
        helper.assertTrue(bird.getTarget() == null, "It attacks a creative player");
        finish(helper, player, bird);
    }

    // The trick, and its low health

    /** With a real hook on a real line. */
    @GameTest(maxTicks = 140)
    public void rodTearsTheLootAwayAndGroundsIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.STICK, 1);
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
        ServerPlayer player = holding(helper, Items.DIAMOND, 1);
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
        ServerPlayer player = holding(helper, Items.STICK, 1);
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
        ServerPlayer player = holding(helper, Items.STICK, 1);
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

    @GameTest
    public void dropsFeathersAndNuggets(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.STICK, 1);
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
    // Helpers

    /** A player with this in the hand, who can be robbed. */
    static ServerPlayer holding(GameTestHelper helper, Item item, int count) {
        ServerPlayer player = Fixtures.player(helper, PLAYER);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, count));
        return player;
    }

    static Goldwing bird(GameTestHelper helper, int level, Vec3 at) {
        Goldwing bird = helper.spawn(GoldwingModule.TYPE.entity(), IN_THE_AIR);
        bird.setBeastLevel(level);
        bird.snapTo(helper.absoluteVec(at));
        return bird;
    }

    /** A bird on its way with two amethyst shards. */
    static Goldwing carrier(GameTestHelper helper, Vec3 at) {
        Goldwing bird = bird(helper, 3, at);
        bird.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.AMETHYST_SHARD, 2));
        return bird;
    }

    static CompoundTag save(Goldwing bird) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, bird.registryAccess());
        bird.saveWithoutId(output);
        return output.buildResult();
    }

    static void load(Goldwing bird, CompoundTag data) {
        bird.load(TagValueInput.create(ProblemReporter.DISCARDING, bird.registryAccess(), data));
    }

    static void begin(Goldwing bird, ServerPlayer target, String name) {
        Attack attack = GoldwingModule.TYPE.attacks().stream().filter(one -> one.name().equals(name)).findFirst().orElseThrow();
        bird.setTarget(target);
        bird.setYBodyRot(0);
        Poses.attack(bird, attack);
    }

    static void hit(GameTestHelper helper, Goldwing bird, ServerPlayer player, float damage) {
        bird.damageCooldownTime = 0;
        bird.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), damage);
    }

    private static void shoot(GameTestHelper helper, Goldwing bird, ServerPlayer player, float damage) {
        bird.damageCooldownTime = 0;
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
        bird.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), damage);
    }

    static void assertCarries(GameTestHelper helper, Goldwing bird, Item item, int count) {
        helper.assertValueEqual(bird.getMainHandItem().is(item) ? bird.getMainHandItem().getCount() : 0, count, "things in its beak");
    }

    /** Counts the shards of {@link #carrier}. */
    static void assertOnTheGround(GameTestHelper helper, int shards) {
        helper.assertValueEqual(Fixtures.count(helper, Items.AMETHYST_SHARD), shards, "shards on the ground");
    }

    /** Finds these items up to so far outside of the test, and checks how many there are. */
    static List<ItemEntity> onTheGroundAround(GameTestHelper helper, Item item, int count, int range) {
        List<ItemEntity> found = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(range),
                entity -> entity.getItem().is(item));
        helper.assertValueEqual(found.stream().mapToInt(entity -> entity.getItem().getCount()).sum(), count, "things on the ground");
        return found;
    }

    static void finish(GameTestHelper helper, ServerPlayer player, Goldwing... birds) {
        for (Goldwing bird : birds) {
            bird.discard();
        }
        Fixtures.leave(player);
        helper.succeed();
    }
}
