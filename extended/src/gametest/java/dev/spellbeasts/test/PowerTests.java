package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.PowerTargets;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.test.ExtendedTestMod.TestPower;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** Whether each hook is called when it should be, and only then. */
public final class PowerTests {

    @GameTest
    public void hitAddsDamageAndNeverSetsOffItself(GameTestHelper helper) {
        ServerPlayer player = holding(helper, new ItemStack(Items.IRON_SWORD));
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock());
        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityTypes.HUSK, Fixtures.middleBlock().east());
        float before = golem.getHealth();
        TestPower.CALLS.clear();
        golem.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
        helper.assertValueEqual(TestPower.CALLS, List.of("hit", "landed"), "hooks");
        helper.assertValueEqual(before - golem.getHealth(), 5F, "damage: 2 of the sword and 3 of the beast");
        helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "The power should have hurt the husk");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void killAndDrops(GameTestHelper helper) {
        ServerPlayer player = holding(helper, new ItemStack(Items.IRON_SWORD));
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, Fixtures.middleBlock());
        TestPower.CALLS.clear();
        pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
        helper.assertTrue(TestPower.CALLS.contains("kill"), "onKill wasn't called");
        helper.assertValueEqual(Fixtures.count(helper, Items.STICK), 1, "extra drops");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void miningRunsOnceAndUsesSilkTouch(GameTestHelper helper) {
        ServerPlayer player = holding(helper, new ItemStack(Items.IRON_PICKAXE));
        BlockPos top = Fixtures.middleBlock();
        helper.setBlock(top, Blocks.STONE);
        helper.setBlock(top.below(), Blocks.STONE);
        TestPower.CALLS.clear();
        player.gameMode.destroyBlock(helper.absolutePos(top));
        helper.assertValueEqual(TestPower.CALLS, List.of("mined"), "hooks");
        helper.assertBlockPresent(Blocks.AIR, top.below());
        // Both blocks went through the normal way, with Silk Touch and the extra drop.
        helper.assertValueEqual(Fixtures.count(helper, Items.STONE), 2, "stone");
        helper.assertValueEqual(Fixtures.count(helper, Items.STICK), 2, "extra drops");
        helper.assertValueEqual(player.getMainHandItem().getDamageValue(), 0, "durability lost");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void onlyTheBestArmourPieceCounts(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.HEAD, ExtendedFixtures.with(Items.LEATHER_HELMET, ExtendedTestMod.testBeast, 2));
        player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.LEATHER_BOOTS, ExtendedTestMod.testBeast, 4));
        TestPower.CALLS.clear();
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 8);
        helper.assertValueEqual(TestPower.CALLS, List.of("hurt 4"), "hooks");
        helper.assertValueEqual(player.getHealth(), 16F, "health after half of 8");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 40)
    public void attributesLastAsLongAsTheItemIsHeld(GameTestHelper helper) {
        ServerPlayer player = holding(helper, new ItemStack(Items.IRON_SWORD));
        double normal = player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        helper.runAtTickTime(15, () -> {
            helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) > normal * 1.29, "The bonus is missing");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        helper.runAtTickTime(30, () -> {
            helper.assertValueEqual(player.getAttributeValue(Attributes.MOVEMENT_SPEED), normal, "speed without the item");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void throwsMoveBeastsLessAndBossesNotAtAll(GameTestHelper helper) {
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, Fixtures.middleBlock());
        LivingEntity beast = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, MIDDLE);
        LivingEntity wither = helper.spawnWithNoFreeWill(EntityTypes.WITHER, Fixtures.middleBlock());
        for (LivingEntity creature : List.of(cow, beast, wither)) {
            creature.setDeltaMovement(Vec3.ZERO);
            Targets.toss(creature, new Vec3(2, 5, 0), 0.9);
        }
        helper.assertValueEqual(cow.getDeltaMovement(), new Vec3(0.9, 0.4, 0), "a cow");
        helper.assertValueEqual(Math.round(beast.getDeltaMovement().x * 100), 30L, "a wild beast, in hundredths");
        helper.assertValueEqual(wither.getDeltaMovement(), Vec3.ZERO, "a boss");
        wither.discard();
        helper.succeed();
    }

    @GameTest
    public void aBeastIsThrownSeldomAndNeverOutOfAnAttack(GameTestHelper helper) {
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, Fixtures.middleBlock());
        BeastEntity beast = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, MIDDLE);
        Poses.attack(beast, beast.attacks().getFirst());
        helper.assertFalse(PowerTargets.tryThrow(beast), "It is winding up");
        Poses.idle(beast);
        helper.assertTrue(PowerTargets.tryThrow(beast), "The first time");
        helper.assertFalse(PowerTargets.tryThrow(beast), "Again at once");
        helper.assertTrue(PowerTargets.tryThrow(cow) && PowerTargets.tryThrow(cow), "A cow can always be thrown");
        helper.succeed();
    }

    @GameTest(maxTicks = 20)
    public void aKeyPressedInTheAirReachesTheArmourUntilThePlayerLands(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.LEATHER_BOOTS, ExtendedTestMod.testBeast, 1));
        TestPower.CALLS.clear();
        player.setOnGround(true);
        press(player, false, true);
        helper.assertValueEqual(TestPower.CALLS, List.of(), "hooks for a key pressed on the ground");
        player.setOnGround(false);
        press(player, false, true);
        helper.assertValueEqual(TestPower.CALLS, List.of(), "hooks for a key that was already down");
        press(player, false, false);
        press(player, true, false);
        press(player, true, true);
        helper.assertValueEqual(TestPower.CALLS, List.of("JUMP true", "SNEAK false"), "keys, and whether that started a move");
        player.setOnGround(true);
        press(player, false, false);
        helper.assertValueEqual(TestPower.CALLS, List.of("JUMP true", "SNEAK false", "down"), "hooks after landing");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** What a client sends when the player presses or lets go of a key. */
    private static void press(ServerPlayer player, boolean jump, boolean sneak) {
        player.connection.handlePlayerInput(new ServerboundPlayerInputPacket(new Input(false, false, false, false, jump, sneak, false)));
    }

    @GameTest
    public void armourHoldsWhenHitsComeQuickly(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.LEATHER_BOOTS, ExtendedTestMod.testBeast, 4));
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 8);
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 8);
        helper.assertValueEqual(player.getHealth(), 16F, "health after the same hit twice");
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 12);
        helper.assertValueEqual(player.getHealth(), 14F, "health after a stronger one");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void blockedBlowDoesNotReachTheArmour(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.LEATHER_BOOTS, ExtendedTestMod.testBeast, 4));
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.SHIELD, ExtendedTestMod.testBeast, 1));
        // The player looks to the south, straight at it.
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, Fixtures.middleBlock().south(2));
        player.startUsingItem(InteractionHand.MAIN_HAND);
        Fixtures.tick(player, 10);
        TestPower.CALLS.clear();
        player.hurtServer(helper.getLevel(), player.damageSources().mobAttack(husk), 4);
        helper.assertValueEqual(TestPower.CALLS, List.of("guard"), "hooks");
        helper.assertValueEqual(player.getHealth(), 20F, "health");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void shieldSparesAFriendWhoHitsByAccident(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.SHIELD, ExtendedTestMod.testBeast, 1));
        ServerPlayer friend = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        player.startUsingItem(InteractionHand.MAIN_HAND);
        Fixtures.tick(player, 10);
        // All test players have the same name, so both are in this team until it is gone again below.
        Scoreboard scoreboard = helper.getLevel().getScoreboard();
        PlayerTeam team = scoreboard.addPlayerTeam("shield");
        scoreboard.addPlayerToTeam(player.getScoreboardName(), team);
        TestPower.CALLS.clear();
        player.hurtServer(helper.getLevel(), player.damageSources().playerAttack(friend), 4);
        List<String> withFriend = List.copyOf(TestPower.CALLS);
        scoreboard.removePlayerTeam(team);
        player.damageCooldownTime = 0;
        player.hurtServer(helper.getLevel(), player.damageSources().playerAttack(friend), 4);
        helper.assertValueEqual(withFriend, List.of(), "hooks for a friend");
        helper.assertValueEqual(TestPower.CALLS, List.of("guard"), "hooks for the same player as an enemy");
        Fixtures.leave(friend);
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void realAttackTellsChargeAndCritical(GameTestHelper helper) {
        ServerPlayer player = holding(helper, new ItemStack(Items.IRON_SWORD));
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock());
        Fixtures.tick(player, 30);
        // Falling, so this is a critical hit.
        player.setOnGround(false);
        player.fallDistance = 1;
        TestPower.CALLS.clear();
        player.attack(golem);
        helper.assertValueEqual(TestPower.CALLS, List.of("hit", "landed"), "hooks");
        helper.assertTrue(TestPower.lastHit.critical() && TestPower.lastHit.charge() == 1, "A full critical hit");
        golem.damageCooldownTime = 0;
        player.attack(golem);
        helper.assertTrue(TestPower.lastHit.charge() < 0.5F, "The next blow comes too soon to be a full one");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** A hot weapon sets its target alight, and the fire hurts it just before the next blow of an axe. */
    @GameTest(maxTicks = 40)
    public void fireDoesNotTakeTheBeastsOutOfABlow(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack axe = ExtendedFixtures.with(Items.IRON_AXE, RazorbackModule.TYPE, 3);
        BeastItems.heat(axe, helper.getLevel());
        player.setItemInHand(InteractionHand.MAIN_HAND, axe);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE.add(0, 0, 2));
        Fixtures.tick(player, 30);
        player.setOnGround(true);
        player.attack(golem);
        helper.assertValueEqual(golem.getHealth(), 88.5F, "health after 9 of the axe and 2.5 of the beast");
        helper.runAfterDelay(22, () -> {
            helper.assertValueEqual(golem.getHealth(), 87.5F, "health after the fire has hurt it once");
            helper.assertTrue(golem.damageCooldownTime > 10, "The fire should have been just now");
            Fixtures.tick(player, 22);
            player.setOnGround(true);
            player.attack(golem);
            // As in vanilla, the 1 of the fire is taken off.
            helper.assertValueEqual(golem.getHealth(), 77F, "health after the second blow, with its beast");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 20)
    public void clickingFastSetsOffNothing(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_SWORD, RazorbackModule.TYPE, 3));
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE.add(0, 0, 2));
        Fixtures.tick(player, 30);
        player.setOnGround(true);
        player.attack(golem);
        for (int delay = 2; delay <= 8; delay += 2) {
            helper.runAfterDelay(delay, () -> {
                Fixtures.tick(player, 2);
                player.setOnGround(true);
                player.attack(golem);
                helper.assertValueEqual(golem.getHealth(), 91.5F, "health after one full blow, 6 and 2.5, and quick ones");
            });
        }
        helper.runAfterDelay(9, () -> {
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void sweepHurtsBystandersOnlyAsInVanilla(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, new ItemStack(Items.IRON_SWORD));
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE.add(0, 0, 1.5));
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(1.2, 0, 1.5));
        Fixtures.tick(player, 30);
        player.setOnGround(true);
        TestPower.CALLS.clear();
        player.attack(golem);
        helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "The sweep should have reached the cow");
        helper.assertValueEqual(TestPower.CALLS, List.of("hit", "landed"), "hooks, only for the golem");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void beastsAddOnlySoMuchAndHalfOfItAgainstPlayers(GameTestHelper helper) {
        ServerPlayer player = holding(helper, new ItemStack(Items.IRON_SWORD));
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock());
        ServerPlayer other = Fixtures.player(helper, MIDDLE.add(2, 0, 0));
        TestPower.extra = 100;
        golem.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
        TestPower.extra = 4;
        other.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
        TestPower.extra = 3;
        helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), 22F, "damage: 2 of the sword and at most 20 of the beast");
        helper.assertValueEqual(other.getHealth(), 16F, "health of a player: 2 of the sword and half of 4");
        Fixtures.leave(player);
        Fixtures.leave(other);
        helper.succeed();
    }

    @GameTest
    public void arrowFromABowSetsOffItsBeast(GameTestHelper helper) {
        ServerPlayer player = holding(helper, new ItemStack(Items.BOW));
        ItemStack bow = player.getMainHandItem();
        player.getInventory().setItem(9, new ItemStack(Items.ARROW));
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, Fixtures.middleBlock());
        // Right where the player looks.
        husk.snapTo(player.position().add(0, 0, 3));
        TestPower.CALLS.clear();
        // Drawn for a second, which is all the way.
        bow.releaseUsing(helper.getLevel(), player, bow.getUseDuration(player) - 20);
        Arrow arrow = helper.getLevel().getEntitiesOfClass(Arrow.class, helper.getBounds()).getFirst();
        // Flies within this tick, because the other tests write into the same list.
        for (int i = 0; i < 10 && husk.getHealth() == husk.getMaxHealth(); i++) {
            arrow.tick();
        }
        helper.assertValueEqual(TestPower.CALLS, List.of("projectile"), "hooks");
        helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "The arrow should have hurt it");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void beastStandsInForLooting(GameTestHelper helper) {
        ServerPlayer player = holding(helper, new ItemStack(Items.IRON_SWORD));
        // Several, because the amount of flesh is still random.
        for (int i = 0; i < 5; i++) {
            LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, Fixtures.middleBlock());
            husk.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
        }
        helper.assertTrue(Fixtures.count(helper, Items.ROTTEN_FLESH) > 10, "Without Looting they drop 10 at most");
        int rare = Fixtures.count(helper, Items.IRON_INGOT) + Fixtures.count(helper, Items.CARROT) + Fixtures.count(helper, Items.POTATO);
        helper.assertValueEqual(rare, 5, "rare drops, with so much Looting one each");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void dragonIsHitThroughItsParts(GameTestHelper helper) {
        ServerPlayer player = holding(helper, new ItemStack(Items.IRON_SWORD));
        // Not added to the world, where it would fly off through the other tests.
        EnderDragon dragon = new EnderDragon(EntityTypes.ENDER_DRAGON, helper.getLevel());
        dragon.snapTo(player.position());
        TestPower.CALLS.clear();
        player.attack(dragon.getSubEntities()[0]);
        helper.assertValueEqual(TestPower.CALLS, List.of("hit", "landed"), "hooks");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 40)
    public void bonusComesBackForANewPlayerObject(GameTestHelper helper) {
        ServerPlayer player = holding(helper, new ItemStack(Items.IRON_SWORD));
        double normal = player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        // What leaving the End does: our memory of the player goes on, but the attributes start afresh.
        helper.runAtTickTime(15, () -> player.getAttribute(Attributes.MOVEMENT_SPEED).removeModifiers());
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) > normal * 1.29, "The bonus is missing");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void petsAndCalmBeastsAreNoEnemies(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Wolf wolf = helper.spawnWithNoFreeWill(EntityTypes.WOLF, Fixtures.middleBlock());
        wolf.setTarget(player);
        helper.assertTrue(Targets.isHostile(wolf), "An angry wild wolf");
        // Somebody else's, because a wolf never turns against its own player.
        ServerPlayer owner = Fixtures.player(helper, MIDDLE);
        wolf.tame(owner);
        wolf.setTarget(player);
        helper.assertTrue(wolf.getTarget() == player, "It should be after the player");
        helper.assertFalse(Targets.isHostile(wolf), "Somebody's wolf");
        Fixtures.leave(owner);
        BeastEntity beast = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, MIDDLE);
        helper.assertFalse(Targets.isHostile(beast), "A beast that hasn't noticed anyone");
        beast.setTarget(player);
        helper.assertTrue(Targets.isHostile(beast), "A beast in a fight");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void friendsAreOnlyHitAsInVanilla(GameTestHelper helper) {
        ServerPlayer player = holding(helper, new ItemStack(Items.IRON_SWORD));
        BeastItems.heat(player.getMainHandItem(), helper.getLevel());
        Wolf wolf = helper.spawnWithNoFreeWill(EntityTypes.WOLF, Fixtures.middleBlock());
        wolf.tame(player);
        List<LivingEntity> friends = List.of(wolf,
                helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, Fixtures.middleBlock().east()));
        for (LivingEntity friend : friends) {
            float before = friend.getHealth();
            TestPower.CALLS.clear();
            friend.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
            helper.assertValueEqual(TestPower.CALLS, List.of(), "hooks for " + friend);
            helper.assertValueEqual(before - friend.getHealth(), 2F, "damage to " + friend);
            helper.assertFalse(friend.isOnFire(), "The hot sword must not burn " + friend);

            friend.damageCooldownTime = 0;
            Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW),
                    ExtendedFixtures.with(Items.BOW, ExtendedTestMod.testBeast, 3));
            friend.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), 1);
            helper.assertValueEqual(TestPower.CALLS, List.of("friend"), "hooks for a shot at " + friend);

            friend.damageCooldownTime = 0;
            helper.assertFalse(PowerDamage.hurt(player, friend, 1), "No power hurts " + friend);
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void rodOnlyHarmsWhatIsHostile(GameTestHelper helper) {
        ServerPlayer player = holding(helper, new ItemStack(Items.FISHING_ROD));
        player.setXRot(25);
        Vec3 ahead = MIDDLE.add(-1, 0, 2);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, ahead);
        TestPower.CALLS.clear();
        reelIn(helper, player, cow);
        helper.assertValueEqual(TestPower.CALLS, List.of(), "hooks for a cow");
        cow.discard();
        reelIn(helper, player, helper.spawnWithNoFreeWill(EntityTypes.HUSK, ahead));
        helper.assertValueEqual(TestPower.CALLS, List.of("guard"), "hooks for a husk");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Throws the rod at this creature, which stands right in front of the player, and pulls it in. */
    private static void reelIn(GameTestHelper helper, ServerPlayer player, LivingEntity creature) {
        FishingHook hook = new FishingHook(player, helper.getLevel(), 0, 0);
        for (int i = 0; i < 20 && hook.getHookedIn() == null; i++) {
            hook.tick();
        }
        helper.assertTrue(hook.getHookedIn() == creature, "The hook missed");
        hook.retrieve(player.getMainHandItem());
    }

    @GameTest
    public void dropsChangeOnceForTablesInsideTables(GameTestHelper helper) {
        ServerPlayer player = holding(helper, new ItemStack(Items.IRON_SWORD));
        // Its wool is a loot table of its own.
        LivingEntity sheep = helper.spawnWithNoFreeWill(EntityTypes.SHEEP, Fixtures.middleBlock());
        sheep.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
        helper.assertValueEqual(Fixtures.count(helper, Items.STICK), 1, "extra drops");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** A player with a level III test beast in this item. */
    private static ServerPlayer holding(GameTestHelper helper, ItemStack item) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-1, 0, 0));
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(item.getItem(), ExtendedTestMod.testBeast, 3));
        return player;
    }
}
