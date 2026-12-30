package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.hushmoth.Hushmoth;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.beast.hushmoth.HushmothPower;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.power.PowerEvents;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What Extended adds to {@link HushmothTests}. */
public final class HushmothExtendedTests {
    // Low health and death

    @GameTest(maxTicks = 100)
    public void weakMothLeavesTwoFalseOnes(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        HushmothTests.turn(player, HushmothTests.NORTH);
        Hushmoth moth = HushmothTests.awake(helper, 1, new Vec3(4, 2.7, 2.5), player);
        moth.setHealth(moth.getMaxHealth() / 8);
        helper.runAfterDelay(8, () -> HushmothTests.turn(player, HushmothTests.SOUTH));
        helper.runAfterDelay(20, () -> {
            List<Hushmoth> copies = HushmothTests.falseMoths(helper);
            helper.assertValueEqual(copies.size(), 2, "false moths");
            Hushmoth copy = copies.getFirst();
            helper.assertTrue(!copy.shouldBeSaved() && !copy.holdsPower(), "A copy is neither saved nor caught");
            helper.assertTrue(copy.distanceTo(copies.getLast()) > 1.5, "They should fly apart");
            copy.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
            helper.assertTrue(copy.isRemoved(), "One hit is enough");
            helper.assertValueEqual(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE) + Fixtures.count(helper, Items.STRING), 0, "drops of a copy");
            // The other one, at the player's back, takes the light but no health.
            Hushmoth other = copies.getLast();
            Vec3 behind = helper.absoluteVec(HushmothTests.BEHIND);
            other.snapTo(behind.x, behind.y, behind.z);
            Poses.attack(other, other.beastType().attacks().getFirst());
        });
        helper.runAfterDelay(48, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after a false kiss");
            helper.assertTrue(player.hasEffect(MobEffects.DARKNESS), "A false kiss still takes the light");
            moth.kill(helper.getLevel());
        });
        helper.runAfterDelay(52, () -> {
            helper.assertValueEqual(HushmothTests.falseMoths(helper).size(), 0, "false moths without the real one");
            HushmothTests.finish(helper, player);
        });
    }

    @GameTest
    public void dropsEssenceAndString(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        Fixtures.kill(player, Fixtures.beast(helper, HushmothModule.TYPE, 3, HushmothTests.BEHIND));
        helper.assertTrue(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE) >= 4, "essence is missing");
        // 1 to 3 string and 0 to 2 berries each, and with Looting III up to 3 more of both.
        killMany(helper, player);
        int string = Fixtures.count(helper, Items.STRING);
        int berries = Fixtures.count(helper, Items.GLOW_BERRIES);
        helper.assertTrue(string > 165 && string < 240, "Expected about 200 string from 101 moths, got " + string);
        helper.assertTrue(berries > 65 && berries < 140, "Expected about 100 berries, got " + berries);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(helper.getLevel().registryAccess().getOrThrow(Enchantments.LOOTING), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        killMany(helper, player);
        int moreString = Fixtures.count(helper, Items.STRING) - string;
        int moreBerries = Fixtures.count(helper, Items.GLOW_BERRIES) - berries;
        helper.assertTrue(moreString > 290 && moreString < 410, "Expected about 350 string with Looting III, got " + moreString);
        helper.assertTrue(moreBerries > 190 && moreBerries < 310, "Expected about 250 berries with Looting III, got " + moreBerries);
        HushmothTests.finish(helper, player);
    }

    private static void killMany(GameTestHelper helper, ServerPlayer player) {
        for (int i = 0; i < 100; i++) {
            Fixtures.kill(player, Fixtures.beast(helper, HushmothModule.TYPE, 3, HushmothTests.BEHIND));
        }
    }

    // Powers

    @GameTest
    public void sneakAttackNeedsABackOrAnUnawareMob(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_SWORD, HushmothModule.TYPE, 3));
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(4, 2, 3.5));
        turnMob(husk, HushmothTests.SOUTH);
        husk.setTarget(player);
        helper.assertValueEqual(hurt(player, husk, 4), 0F, "extra damage in its face");
        turnMob(husk, HushmothTests.NORTH);
        helper.assertValueEqual(hurt(player, husk, 4), 45F, "percent extra from behind");
        turnMob(husk, HushmothTests.SOUTH);
        husk.setTarget(null);
        helper.assertValueEqual(hurt(player, husk, 4), 45F, "percent extra while it hasn't noticed the player");
        HushmothTests.finish(helper, player);
    }

    @GameTest(maxTicks = 100)
    public void backstabWithRealSwings(GameTestHelper helper) {
        ServerPlayer player = holdingBackstab(helper);
        Mob golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new Vec3(4, 2, 3.5));
        turnMob(golem, HushmothTests.NORTH);
        Mob bystander = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(5.5, 2, 3.5));
        turnMob(bystander, HushmothTests.NORTH);
        // The player has only just taken the sword, so this blow has no strength, and it must not use up the pause.
        helper.assertTrue(swingAt(player, golem) < 10, "A hasty blow is no stab");
        Fixtures.tick(player, 30);
        player.setOnGround(true);
        bystander.setHealth(bystander.getMaxHealth());
        bystander.damageCooldownTime = 0;
        float stab = swingAt(player, golem);
        helper.assertTrue(stab > 18 && stab < 24, "Expected three times the 6 of the sword and a little of the Razorback, got " + stab);
        helper.assertTrue(bystander.getHealth() > bystander.getMaxHealth() - 3, "The sweep is no stab");
        Fixtures.tick(player, 30);
        helper.assertTrue(swingAt(player, golem) < 15, "Not twice in 3 seconds");
        helper.runAfterDelay(62, () -> {
            Fixtures.tick(player, 30);
            helper.assertTrue(swingAt(player, golem) > 18, "After 3 seconds it should work again");
            HushmothTests.finish(helper, player);
        });
    }

    @GameTest
    public void backstabHasLimits(GameTestHelper helper) {
        ServerPlayer player = holdingBackstab(helper);
        Mob golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new Vec3(4, 2, 3.5));
        turnMob(golem, HushmothTests.NORTH);
        golem.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 15);
        helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), 35F, "damage of a blow of 15, with at most 20 more");
        golem.discard();
        // Another attacker, because the first one has used up the pause.
        ServerPlayer second = Fixtures.player(helper, HushmothTests.PLAYER);
        second.setItemInHand(InteractionHand.MAIN_HAND, player.getMainHandItem().copy());
        ServerPlayer victim = Fixtures.player(helper, new Vec3(4, 2, 3.5));
        HushmothTests.turn(victim, HushmothTests.NORTH);
        victim.hurtServer(helper.getLevel(), second.damageSources().playerAttack(second), 4);
        helper.assertValueEqual(victim.getHealth(), 10.75F, "health after 4 and half of the 8 and 2.5 that a mob would take");
        Fixtures.leave(victim);
        Fixtures.leave(second);
        HushmothTests.finish(helper, player);
    }

    @GameTest
    public void theDragonIsStabbedInTheTail(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        // Not added to the world, where it would fly off through the other tests. At rotation 0 it flies to the north.
        EnderDragon dragon = new EnderDragon(EntityTypes.ENDER_DRAGON, helper.getLevel());
        // What its head rotation says must not matter.
        dragon.setYHeadRot(HushmothTests.NORTH);
        dragon.snapTo(player.getX(), player.getY(), player.getZ() + 5, 0, 0);
        helper.assertFalse(HushmothPower.isBehind(player, dragon), "This is where its head is");
        dragon.snapTo(player.getX(), player.getY(), player.getZ() - 5, 0, 0);
        helper.assertTrue(HushmothPower.isBehind(player, dragon), "This is where its tail is");
        HushmothTests.finish(helper, player);
    }

    @GameTest
    public void bossesAlwaysNotice(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_SWORD, HushmothModule.TYPE, 5));
        Mob wither = helper.spawnWithNoFreeWill(EntityTypes.WITHER, new Vec3(4, 2, 3));
        turnMob(wither, HushmothTests.SOUTH);
        helper.assertValueEqual(hurt(player, wither, 4), 0F, "extra damage without a target, in its face");
        turnMob(wither, HushmothTests.NORTH);
        helper.assertValueEqual(hurt(player, wither, 4), 35F, "percent extra from behind, half of the usual 70");
        wither.discard();
        HushmothTests.finish(helper, player);
    }

    @GameTest
    public void arrowsSneakToo(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        ItemStack bow = ExtendedFixtures.with(Items.BOW, HushmothModule.TYPE, 5);
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), bow);
        Mob golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new Vec3(4, 2, 3));
        golem.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), 10);
        helper.assertValueEqual(golem.getHealth(), golem.getMaxHealth() - 17, "health after 10 and 70 %");
        HushmothTests.finish(helper, player);
    }

    @GameTest
    public void silkTouchUnlessSneaking(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_PICKAXE, HushmothModule.TYPE, 1));
        BlockPos ore = new BlockPos(4, 2, 4);
        helper.setBlock(ore, Blocks.COAL_ORE);
        player.gameMode.destroyBlock(helper.absolutePos(ore));
        helper.assertValueEqual(Fixtures.count(helper, Items.COAL_ORE), 1, "ore");
        helper.setBlock(ore, Blocks.COAL_ORE);
        player.setShiftKeyDown(true);
        player.gameMode.destroyBlock(helper.absolutePos(ore));
        helper.assertValueEqual(Fixtures.count(helper, Items.COAL), 1, "coal while sneaking");
        HushmothTests.finish(helper, player);
    }

    @GameTest
    public void potsComeOutWhole(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_PICKAXE, HushmothModule.TYPE, 1));
        BlockPos pot = new BlockPos(4, 2, 4);
        helper.setBlock(pot, Blocks.DECORATED_POT);
        player.gameMode.destroyBlock(helper.absolutePos(pot));
        helper.assertValueEqual(Fixtures.count(helper, Items.DECORATED_POT), 1, "pots");
        HushmothTests.finish(helper, player);
    }

    @GameTest
    public void realFortuneStillWorksWhileSneaking(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        ItemStack pickaxe = ExtendedFixtures.with(Items.DIAMOND_PICKAXE, HushmothModule.TYPE, 1);
        pickaxe.enchant(helper.getLevel().registryAccess().getOrThrow(Enchantments.FORTUNE), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        BlockPos ore = new BlockPos(4, 2, 4);
        helper.setBlock(ore, Blocks.DIAMOND_ORE);
        player.gameMode.destroyBlock(helper.absolutePos(ore));
        helper.assertValueEqual(Fixtures.count(helper, Items.DIAMOND_ORE), 1, "Silk Touch comes first, ore");
        player.setShiftKeyDown(true);
        for (int i = 0; i < 40; i++) {
            helper.setBlock(ore, Blocks.DIAMOND_ORE);
            player.gameMode.destroyBlock(helper.absolutePos(ore));
        }
        int diamonds = Fixtures.count(helper, Items.DIAMOND);
        helper.assertTrue(diamonds > 55, "Expected about 88 diamonds from 40 ores, got " + diamonds);
        HushmothTests.finish(helper, player);
    }

    @GameTest
    public void toolsLastLonger(GameTestHelper helper) {
        ItemStack pickaxe = ExtendedFixtures.with(Items.DIAMOND_PICKAXE, HushmothModule.TYPE, 7);
        ItemStack sword = ExtendedFixtures.with(Items.DIAMOND_SWORD, HushmothModule.TYPE, 7);
        int worn = 0;
        for (int i = 0; i < 2000; i++) {
            worn += BeastTraits.of(HushmothModule.TYPE).power().onDurabilityLoss(pickaxe, 7, 1);
            helper.assertValueEqual(BeastTraits.of(HushmothModule.TYPE).power().onDurabilityLoss(sword, 7, 1), 1, "wear of a sword");
        }
        helper.assertTrue(worn > 400 && worn < 600, "Expected about a quarter of 2000 uses to count, got " + worn);
        helper.succeed();
    }

    @GameTest(maxTicks = 80)
    public void blockedMobForgets(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        ItemStack shield = ExtendedFixtures.with(Items.SHIELD, HushmothModule.TYPE, 3);
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(4, 2, 2));
        husk.setTarget(player);
        PowerEvents.onGuard(player, shield, husk);
        helper.assertTrue(husk.getTarget() == null && !husk.canAttack(player), "It should have forgotten the player");
        husk.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
        helper.assertTrue(husk.canAttack(player), "A blow reminds it");
        PowerEvents.onGuard(player, shield, husk);
        helper.assertTrue(husk.canAttack(player), "Only once every 8 seconds");
        // Another player's shield has its own pause.
        ServerPlayer second = Fixtures.player(helper, new Vec3(2, 2, 6));
        PowerEvents.onGuard(second, shield, husk);
        helper.runAfterDelay(32, () -> helper.assertFalse(husk.canAttack(second), "1.7 seconds aren't over"));
        helper.runAfterDelay(36, () -> {
            helper.assertTrue(husk.canAttack(second), "It should remember after 1.7 seconds");
            Fixtures.leave(second);
            HushmothTests.finish(helper, player);
        });
    }

    @GameTest
    public void aRazorbackInTheShieldDoesNotRemindTheMob(GameTestHelper helper) {
        // Whichever of the two was caught first acts first.
        razorbackAndForgetting(helper, HushmothModule.TYPE, RazorbackModule.TYPE);
        razorbackAndForgetting(helper, RazorbackModule.TYPE, HushmothModule.TYPE);
        helper.succeed();
    }

    /** Blocks a husk with a shield that holds these two beasts, in this order. */
    private static void razorbackAndForgetting(GameTestHelper helper, BeastType<?> first, BeastType<?> second) {
        ServerPlayer player = HushmothTests.room(helper);
        ItemStack shield = ExtendedFixtures.with(Items.SHIELD, first, 3);
        BeastItems.put(shield, new BoundBeast(second, 3));
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(4, 2, 2));
        husk.setTarget(player);
        PowerEvents.onGuard(player, shield, husk);
        helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "The Razorback should have hurt it");
        helper.assertTrue(husk.getTarget() == null && !husk.canAttack(player), "It should have forgotten the player");
        husk.discard();
        Fixtures.leave(player);
    }

    @GameTest
    public void beastsAndTheWardenDoNotForget(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        BeastEntity moth = Fixtures.beast(helper, HushmothModule.TYPE, 3, HushmothTests.BEHIND);
        PowerEvents.onGuard(player, ExtendedFixtures.with(Items.SHIELD, HushmothModule.TYPE, 7), moth);
        helper.assertTrue(moth.canAttack(player), "A wild beast can't be made to forget");
        Mob warden = helper.spawnWithNoFreeWill(EntityTypes.WARDEN, new Vec3(4, 2, 2.5));
        PowerEvents.onGuard(player, ExtendedFixtures.with(Items.SHIELD, HushmothModule.TYPE, 7), warden);
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(2, 2, 3));
        PowerEvents.onGuard(player, ExtendedFixtures.with(Items.SHIELD, HushmothModule.TYPE, 7), husk);
        helper.assertFalse(husk.canAttack(player), "Neither of them should have used up the pause");
        HushmothTests.finish(helper, player);
    }

    @GameTest
    public void armourHidesThePlayer(GameTestHelper helper) throws ReflectiveOperationException {
        ServerPlayer player = HushmothTests.room(helper);
        // Only the game itself asks this, so the test has to reach for it.
        var emission = Player.class.getDeclaredMethod("getMovementEmission");
        emission.setAccessible(true);
        helper.assertValueEqual(player.getVisibilityPercent(helper.getLevel(), null), 1.0, "without");
        helper.assertValueEqual(emission.invoke(player).toString(), "ALL", "steps without");
        player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.IRON_BOOTS, HushmothModule.TYPE, 2));
        player.setItemSlot(EquipmentSlot.HEAD, ExtendedFixtures.with(Items.IRON_HELMET, HushmothModule.TYPE, 4));
        double range = player.getVisibilityPercent(helper.getLevel(), null);
        helper.assertTrue(Math.abs(range - 0.76) < 0.001, "The better piece counts, 24 % less, but got " + range);
        helper.assertValueEqual(emission.invoke(player).toString(), "SOUNDS", "steps with");
        // An Anvilback keeps the helmet from breaking, but at its last durability it does nothing any more.
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        ItemStack helmet = ExtendedFixtures.with(Items.IRON_HELMET, HushmothModule.TYPE, 4);
        BeastItems.put(helmet, new BoundBeast(AnvilbackModule.TYPE, 3));
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        helper.assertValueEqual(emission.invoke(player).toString(), "SOUNDS", "steps with a whole helmet");
        helmet.setDamageValue(helmet.getMaxDamage() - 1);
        helper.assertValueEqual(player.getVisibilityPercent(helper.getLevel(), null), 1.0, "with a worn-out helmet");
        helper.assertValueEqual(emission.invoke(player).toString(), "ALL", "steps with a worn-out helmet");
        HushmothTests.finish(helper, player);
    }

    /** Only its level in the leggings counts, and with Swift Sneak it is never faster than a walk. */
    @GameTest(maxTicks = 60)
    public void leggingsSneakFaster(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        player.setItemSlot(EquipmentSlot.HEAD, ExtendedFixtures.with(Items.LEATHER_HELMET, HushmothModule.TYPE, 7));
        helper.runAfterDelay(15, () -> {
            assertSneaks(helper, player, 0.3, "with a moth in the helmet only");
            player.setItemSlot(EquipmentSlot.LEGS, ExtendedFixtures.with(Items.LEATHER_LEGGINGS, HushmothModule.TYPE, 3));
        });
        helper.runAfterDelay(30, () -> {
            assertSneaks(helper, player, 0.47, "with one of level III in the leggings");
            ItemStack best = ExtendedFixtures.with(Items.LEATHER_LEGGINGS, HushmothModule.TYPE, 7);
            best.enchant(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SWIFT_SNEAK), 3);
            player.setItemSlot(EquipmentSlot.LEGS, best);
        });
        helper.runAfterDelay(45, () -> {
            // Only then does the game look at the enchantments of what is worn.
            Fixtures.tick(player, 1);
            assertSneaks(helper, player, 1, "with level VII and Swift Sneak III");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static void assertSneaks(GameTestHelper helper, ServerPlayer player, double expected, String when) {
        double speed = player.getAttributeValue(Attributes.SNEAKING_SPEED);
        helper.assertTrue(Math.abs(speed - expected) < 0.001, "Sneaking " + when + ": expected " + expected + ", got " + speed);
    }

    /** Only its level in the boots counts for a fall, and nothing but a fall. */
    @GameTest
    public void bootsSoftenAFall(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        // Armour never helps against a fall, so every number here is the moth's.
        player.setItemSlot(EquipmentSlot.HEAD, ExtendedFixtures.with(Items.LEATHER_HELMET, HushmothModule.TYPE, 7));
        player.hurtServer(helper.getLevel(), player.damageSources().fall(), 10);
        helper.assertValueEqual(player.getHealth(), 10F, "health with a moth in the helmet only");
        float[] taken = {9.2F, 8.8F, 8.4F, 8, 7.6F, 7, 6.4F};
        for (int level = 1; level <= 7; level++) {
            player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.LEATHER_BOOTS, HushmothModule.TYPE, level));
            player.setHealth(20);
            player.damageCooldownTime = 0;
            player.hurtServer(helper.getLevel(), player.damageSources().fall(), 10);
            helper.assertTrue(Math.abs(20 - taken[level - 1] - player.getHealth()) < 0.01F,
                    "Level " + level + " took " + (20 - player.getHealth()) + " and not " + taken[level - 1]);
        }
        player.setHealth(20);
        player.damageCooldownTime = 0;
        player.hurtServer(helper.getLevel(), player.damageSources().magic(), 10);
        helper.assertValueEqual(player.getHealth(), 10F, "health after something else than a fall");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 120)
    public void helperHidesItsOwner(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(4, 2, 1.5));
        husk.setTarget(player);
        Hushmoth moth = HushmothModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        moth.snapTo(player.getX(), player.getY() + 1, player.getZ() + 1);
        ExtendedBeast.of(moth).startHelping(player, 3, 500);
        helper.getLevel().addFreshEntity(moth);
        helper.runAfterDelay(85, () -> {
            helper.assertFalse(husk.canAttack(player), "The husk should have forgotten the owner");
            helper.assertFalse(moth.isOpen(), "Its owner may look at it");
            helper.assertFalse(moth.bringsSilenceTo(player), "A friend doesn't frighten its owner");
            moth.discard();
            HushmothTests.finish(helper, player);
        });
    }

    @GameTest(maxTicks = 200)
    public void helperKissesWhatItsOwnerFights(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        // An iron golem would not count: a helper only touches hostile creatures.
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(4, 2, 3));
        turnMob(husk, HushmothTests.NORTH);
        player.setLastHurtMob(husk);
        Hushmoth moth = HushmothModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        moth.snapTo(player.getX(), player.getY() + 1, player.getZ() + 1);
        ExtendedBeast.of(moth).startHelping(player, 3, 500);
        helper.getLevel().addFreshEntity(moth);
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "It should have kissed the husk");
            helper.assertValueEqual(player.getHealth(), 20F, "health of its owner");
            moth.discard();
            Fixtures.leave(player);
        });
    }

    /** A player in the room with a Razorback and a Hushmoth of level III in an iron sword. */
    private static ServerPlayer holdingBackstab(GameTestHelper helper) {
        ServerPlayer player = HushmothTests.room(helper);
        HushmothTests.turn(player, HushmothTests.NORTH);
        ItemStack sword = ExtendedFixtures.with(Items.IRON_SWORD, HushmothModule.TYPE, 3);
        BeastItems.put(sword, new BoundBeast(RazorbackModule.TYPE, 3));
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        return player;
    }

    /** A real blow at a mob with full health. Returns what it lost. */
    private static float swingAt(ServerPlayer player, Mob mob) {
        mob.setHealth(mob.getMaxHealth());
        mob.damageCooldownTime = 0;
        player.attack(mob);
        return mob.getMaxHealth() - mob.getHealth();
    }

    private static void turnMob(LivingEntity mob, float yaw) {
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
    }

    /** Hits a mob at full health and says how many percent more than this damage it took. */
    private static float hurt(ServerPlayer player, Mob mob, float amount) {
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.setHealth(mob.getMaxHealth());
        mob.damageCooldownTime = 0;
        mob.hurtServer(player.level(), player.damageSources().playerAttack(player), amount);
        return Math.round((mob.getMaxHealth() - mob.getHealth()) / amount * 100) - 100;
    }
}
