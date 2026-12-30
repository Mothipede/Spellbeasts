package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.beast.razorback.Razorback;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.power.PowerEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What Extended adds to {@link RazorbackTests}. */
public final class RazorbackExtendedTests {
    @GameTest
    public void aColdKillLeavesMeatLeatherAndEssence(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD);
        Fixtures.kill(player, Fixtures.beast(helper, RazorbackModule.TYPE, 3, MIDDLE.add(1, 0, 0)));
        int meat = Fixtures.count(helper, Items.PORKCHOP);
        helper.assertTrue(meat >= 2 && meat <= 4, "Expected 2 to 4 porkchops, got " + meat);
        helper.assertTrue(Fixtures.count(helper, Items.LEATHER) >= 1, "No leather");
        helper.assertTrue(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE) >= 4, "Too little essence");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 80)
    public void fromABookItIsNeverStuck(GameTestHelper helper) {
        Fixtures.floor(helper);
        RazorbackTests.wall(helper, 7, 2, 3, Blocks.STONE);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 2, 1));
        BeastEntity boar = RazorbackTests.attack(helper, "charge", RazorbackTests.START);
        ExtendedBeast.of(boar).startHelping(player, 3, 400);
        RazorbackTests.neverOpens(helper, boar, 60);
        helper.runAtTickTime(45, () -> helper.assertTrue(helper.relativeVec(boar.position()).z > 5, "It should have run into the wall"));
        helper.runAtTickTime(60, () -> {
            boar.discard();
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 120)
    public void fromABookItHitsTwiceAsHard(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 2, 1));
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(4.5, 2, 3));
        LivingEntity ravager = helper.spawnWithNoFreeWill(EntityTypes.RAVAGER, new Vec3(4.5, 2, 5.5));
        BeastEntity boar = RazorbackModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        Vec3 at = helper.absoluteVec(RazorbackTests.START);
        boar.snapTo(at.x, at.y, at.z, 0, 0);
        ExtendedBeast.of(boar).startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(boar);
        player.setLastHurtMob(ravager);
        helper.runAtTickTime(100, () -> {
            float lost = ravager.getMaxHealth() - ravager.getHealth();
            helper.assertTrue(lost >= 9, "Expected at least one hit of 9, but it lost " + lost);
            helper.assertValueEqual(cow.getHealth(), 10F, "health of a harmless cow in the way");
            boar.discard();
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Powers, all at level III

    @GameTest
    public void meleeAddsDamage(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_SWORD);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock());
        golem.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
        helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), 4.5F, "damage: 2 of the sword and 2.5 of the beast");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Real stabs into the air. The player looks to the south, which is along z. */
    @GameTest
    public void aStabWithASpearCarriesThePlayer(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_SPEAR);
        carries(helper, player, 0.687, "at level III, for 1.5 blocks");
        player.setShiftKeyDown(true);
        carries(helper, player, 0, "while sneaking");
        player.setShiftKeyDown(false);
        player.getFoodData().setFoodLevel(6);
        carries(helper, player, 0, "of a hungry player");
        player.getFoodData().setFoodLevel(20);
        player.getMainHandItem().enchant(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LUNGE), 2);
        carries(helper, player, 0.687 + 0.916, "together with Lunge II");
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_SWORD, RazorbackModule.TYPE, 3));
        player.setDeltaMovement(Vec3.ZERO);
        player.attack(helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock()));
        helper.assertValueEqual(player.getDeltaMovement().z, 0.0, "push after a blow with a sword");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Stabs once with the spear in the player's hand and checks how fast that makes the player. */
    private static void carries(GameTestHelper helper, ServerPlayer player, double expected, String when) {
        player.setDeltaMovement(Vec3.ZERO);
        player.getMainHandItem().get(DataComponents.PIERCING_WEAPON).attack(player, EquipmentSlot.MAINHAND);
        double speed = player.getDeltaMovement().z;
        helper.assertTrue(Math.abs(speed - expected) < 0.001, "Push " + when + ": expected " + expected + ", got " + speed);
    }

    @GameTest
    public void withAHushmothItStabsInTheBack(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_SWORD);
        BeastItems.put(player.getMainHandItem(), new BoundBeast(HushmothModule.TYPE, 3));
        // Always 4 of the sword and 2.5 of the Razorback. The player stands to the west. Stabbed in the back once, then
        // both the front and the back get the 45 % that the Hushmoth adds while unnoticed.
        stab(helper, player, Direction.WEST, 8.3F);
        stab(helper, player, Direction.EAST, 14.5F);
        stab(helper, player, Direction.EAST, 8.3F);
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Hits a golem that looks in this direction for 4 damage, and checks what it loses. */
    private static void stab(GameTestHelper helper, ServerPlayer player, Direction looks, float expected) {
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock());
        golem.setYHeadRot(looks.toYRot());
        golem.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
        helper.assertValueEqual(Math.round((golem.getMaxHealth() - golem.getHealth()) * 10), Math.round(expected * 10),
                "damage in tenths to one that looks " + looks);
        golem.discard();
    }

    @GameTest
    public void onlyAFullDrawAddsDamage(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.BOW);
        for (boolean full : new boolean[] {true, false}) {
            Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), player.getMainHandItem().copy());
            arrow.setCritArrow(full);
            shoot(helper, player.damageSources().arrow(arrow, player), full ? 8 : 2);
        }
        // A trident only flies when it is fully drawn.
        ThrownTrident trident = new ThrownTrident(helper.getLevel(), player, ExtendedFixtures.with(Items.TRIDENT, RazorbackModule.TYPE, 3));
        shoot(helper, player.damageSources().trident(trident, player), 8);
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Hits a golem for 2 damage and checks what it loses. */
    private static void shoot(GameTestHelper helper, DamageSource source, float expected) {
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock());
        golem.hurtServer(helper.getLevel(), source, 2);
        helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), expected, "damage of " + source.getDirectEntity());
        golem.discard();
    }

    @GameTest(maxTicks = 100)
    public void diggingBuildsMomentumAndLosesIt(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_PICKAXE);
        dig(helper, player, 3);
        helper.runAtTickTime(15, () -> {
            speedIs(helper, player, 1.12);
            dig(helper, player, 12);
        });
        helper.runAtTickTime(30, () -> speedIs(helper, player, 1.45));
        helper.runAtTickTime(80, () -> {
            speedIs(helper, player, 1);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static void dig(GameTestHelper helper, ServerPlayer player, int blocks) {
        BlockPos pos = Fixtures.middleBlock().above();
        for (int i = 0; i < blocks; i++) {
            helper.setBlock(pos, Blocks.STONE);
            player.gameMode.destroyBlock(helper.absolutePos(pos));
        }
    }

    private static void speedIs(GameTestHelper helper, ServerPlayer player, double expected) {
        helper.assertValueEqual(Math.round(player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED) * 100), Math.round(expected * 100),
                "digging speed in percent");
    }

    @GameTest
    public void aShieldThrowsAway(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(2, 0, 0));
        BeastEntity beast = Fixtures.beast(helper, RazorbackModule.TYPE, 3, MIDDLE.add(3, 0, 0));
        ItemStack shield = ExtendedFixtures.with(Items.SHIELD, RazorbackModule.TYPE, 3);
        PowerEvents.onGuard(player, shield, cow);
        helper.assertValueEqual(cow.getDeltaMovement(), new Vec3(1, 0.4, 0), "throw");
        helper.assertValueEqual(cow.getHealth(), 8F, "health after 2 damage");
        PowerEvents.onGuard(player, shield, beast);
        helper.assertValueEqual(Math.round(beast.getDeltaMovement().x * 100), 33L, "throw of a wild beast, in hundredths");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void aRodPullsNearAndHurts(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack rod = ExtendedFixtures.with(Items.FISHING_ROD, RazorbackModule.TYPE, 3);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(2, 0, 0));
        PowerEvents.onGuard(player, rod, cow);
        helper.assertTrue(cow.getDeltaMovement().x < -0.2 && cow.getDeltaMovement().x > -0.4, "The rod should pull it near, but not past");
        // What a plain rod did to one far below, and to a beast, which is thrown less.
        Vec3 plain = new Vec3(-1.2, 1, 0);
        BeastEntity beast = Fixtures.beast(helper, RazorbackModule.TYPE, 3, MIDDLE.add(3, 0, 0));
        for (LivingEntity creature : new LivingEntity[] {cow, beast}) {
            creature.setDeltaMovement(plain);
            PowerEvents.onGuard(player, rod, creature);
            helper.assertValueEqual(creature.getDeltaMovement(), plain, "pull that was strong already");
        }
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE.add(0, 0, 2));
        PowerEvents.onGuard(player, rod, husk);
        helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "An enemy should be hurt");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 60)
    public void sprintingButtsAMonsterOnceInAWhile(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, -1));
        player.setItemSlot(EquipmentSlot.CHEST, ExtendedFixtures.with(Items.IRON_CHESTPLATE, RazorbackModule.TYPE, 3));
        // Far enough apart that they don't push each other away.
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(1.2, 0, -0.3));
        LivingEntity ravager = helper.spawnWithNoFreeWill(EntityTypes.RAVAGER, MIDDLE.add(0, 0, 1.3));
        helper.runAtTickTime(14, () -> {
            helper.assertValueEqual(ravager.getHealth(), ravager.getMaxHealth(), "health while the player only stands there");
            player.setSprinting(true);
        });
        helper.runAtTickTime(28, () -> helper.assertValueEqual(ravager.getMaxHealth() - ravager.getHealth(), 3F, "damage"));
        helper.runAtTickTime(55, () -> {
            helper.assertValueEqual(ravager.getMaxHealth() - ravager.getHealth(), 3F, "damage before the pause is over");
            helper.assertValueEqual(cow.getHealth(), 10F, "health of a harmless cow");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** A player with a level III Razorback in this item. */
    private static ServerPlayer holding(GameTestHelper helper, Item item) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-1, 0, 0));
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(item, RazorbackModule.TYPE, 3));
        return player;
    }
}
