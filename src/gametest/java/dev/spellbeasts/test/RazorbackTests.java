package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.power.PowerEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Razorback's charge on every kind of ground, its other attacks, and what it does in each family of items. */
public final class RazorbackTests {
    /** Where its charges start. It looks to the south and runs off after a wind-up of 24 ticks. */
    private static final Vec3 START = new Vec3(4.5, 2, 1);

    // The trick

    @GameTest(maxTicks = 140)
    public void aWallHoldsItForFourSeconds(GameTestHelper helper) {
        Fixtures.floor(helper);
        wall(helper, 7, 2, 3, Blocks.STONE);
        BeastEntity boar = attack(helper, "charge", START);
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(boar.isOpen(), "It should be stuck");
            double chest = helper.relativeVec(boar.position()).z + boar.getBbWidth() / 2;
            helper.assertTrue(chest > 6.35 && chest < 6.65, "Only the tusks should be in the wall, but its chest is at " + chest);
            // A blow must not knock it out of the wall.
            boar.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(boar), 1);
            helper.assertValueEqual(boar.getDeltaMovement().horizontalDistance(), 0.0, "movement after a blow");
        });
        helper.runAtTickTime(105, () -> helper.assertTrue(boar.isOpen(), "It should still be stuck"));
        helper.runAtTickTime(120, () -> {
            helper.assertFalse(boar.isOpen(), "It should be free again");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void aBlockPutDownAtTheLastMomentStopsIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        BeastEntity boar = attack(helper, "charge", START);
        helper.runAtTickTime(28, () -> helper.setBlock(4, 2, 6, Blocks.DIRT));
        helper.runAtTickTime(45, () -> {
            helper.assertTrue(boar.isOpen(), "A single block should be enough");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void aShortRunHasNoForce(GameTestHelper helper) {
        Fixtures.floor(helper);
        wall(helper, 4, 2, 3, Blocks.STONE);
        neverOpens(helper, attack(helper, "charge", START), 50);
        helper.runAtTickTime(50, helper::succeed);
    }

    @GameTest(maxTicks = 60)
    public void aFenceEndsTheChargeButDoesNotHoldIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        wall(helper, 6, 2, 2, Blocks.OAK_FENCE);
        BeastEntity boar = attack(helper, "charge", START);
        neverOpens(helper, boar, 50);
        helper.runAtTickTime(50, () -> {
            helper.assertTrue(helper.relativeVec(boar.position()).z < 6, "It should stand before the fence");
            helper.succeed();
        });
    }

    // The ground

    @GameTest(maxTicks = 60)
    public void itRunsUpASlope(GameTestHelper helper) {
        Fixtures.floor(helper);
        wall(helper, 4, 2, 2, Blocks.DIRT);
        wall(helper, 5, 2, 3, Blocks.DIRT);
        wall(helper, 6, 2, 4, Blocks.DIRT);
        wall(helper, 7, 2, 4, Blocks.DIRT);
        BeastEntity boar = attack(helper, "charge", START);
        // The barriers around the test area stop it at the top.
        helper.runAtTickTime(45, () -> {
            helper.assertValueEqual(helper.relativeVec(boar.position()).y, 5.0, "height");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void itKeepsItsFeetOnTheGroundDownhill(GameTestHelper helper) {
        Fixtures.floor(helper);
        for (int z = 0; z < 5; z++) {
            wall(helper, z, 2, Math.min(4, 6 - z), Blocks.DIRT);
        }
        // Low enough to miss, if it came flying.
        wall(helper, 7, 2, 2, Blocks.DIRT);
        wall(helper, 7, 3, 3, Blocks.STONE);
        BeastEntity boar = attack(helper, "charge", START.add(0, 3, 0));
        helper.runAtTickTime(45, () -> {
            helper.assertTrue(boar.isOpen(), "It should have hit the wall at the bottom");
            helper.assertValueEqual(helper.relativeVec(boar.position()).y, 2.0, "height");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void itStopsAtACliff(GameTestHelper helper) {
        platform(helper, 5);
        BeastEntity boar = attack(helper, "charge", START.add(0, 4, 0));
        neverOpens(helper, boar, 70);
        helper.runAtTickTime(70, () -> {
            helper.assertValueEqual(helper.relativeVec(boar.position()).y, 6.0, "height");
            helper.assertTrue(helper.relativeVec(boar.position()).z > 3, "It should have run up to the edge");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void aTrunkAtItsShoulderDoesNotStopIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        helper.setBlock(5, 2, 4, Blocks.OAK_LOG);
        helper.setBlock(5, 3, 4, Blocks.OAK_LOG);
        wall(helper, 7, 2, 3, Blocks.STONE);
        BeastEntity boar = attack(helper, "charge", START.add(-0.05, 0, 0));
        helper.runAtTickTime(48, () -> {
            helper.assertTrue(boar.isOpen() && helper.relativeVec(boar.position()).z > 5, "It should have passed the trunk and hit the wall");
            helper.succeed();
        });
    }

    // Attacks

    @GameTest(maxTicks = 60)
    public void theChargeHitsOnlyWhatIsInItsWay(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity inTheWay = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(4.5, 2, 3.5));
        LivingEntity aside = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(6.5, 2, 3.5));
        attack(helper, "charge", START);
        helper.runAtTickTime(22, () -> helper.assertValueEqual(inTheWay.getHealth(), 10F, "health during the wind-up"));
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(inTheWay.getHealth(), 1F, "health after 9 damage");
            helper.assertTrue(helper.relativeVec(inTheWay.position()).z > 6, "It should have been thrown");
            helper.assertValueEqual(aside.getHealth(), 10F, "health of the one that stands aside");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void theSweepHitsInFront(GameTestHelper helper) {
        strikesOnly(helper, "sweep", 2.3, -2, 3.5F);
    }

    @GameTest(maxTicks = 40)
    public void theKickHitsBehind(GameTestHelper helper) {
        strikesOnly(helper, "kick", -2, 2, 5F);
    }

    /** Only the cow at one distance is hurt, and not before the wind-up is over. */
    private static void strikesOnly(GameTestHelper helper, String attack, double hitAt, double missedAt, float healthLeft) {
        Fixtures.floor(helper);
        LivingEntity hit = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(0, 0, hitAt));
        LivingEntity missed = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(0, 0, missedAt));
        attack(helper, attack, MIDDLE);
        helper.runAtTickTime(11, () -> helper.assertValueEqual(hit.getHealth(), 10F, "health during the wind-up"));
        helper.runAtTickTime(20, () -> {
            helper.assertValueEqual(hit.getHealth(), healthLeft, "health of the one it aims at");
            helper.assertValueEqual(missed.getHealth(), 10F, "health of the other one");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void aWeakOneThatMissesTurnsRoundOnce(GameTestHelper helper) {
        missAndReturn(helper, true);
    }

    @GameTest(maxTicks = 100)
    public void aHealthyOneThatMissesRests(GameTestHelper helper) {
        missAndReturn(helper, false);
    }

    /** It runs away from a player to the edge of a cliff. Only a weak one comes straight back. */
    private static void missAndReturn(GameTestHelper helper, boolean weak) {
        platform(helper, 7);
        ServerPlayer player = Fixtures.player(helper, START.add(0, 4, -0.6));
        // Not noticed until the direction of the first charge is fixed.
        player.setGameMode(GameType.CREATIVE);
        BeastEntity boar = attack(helper, "charge", START.add(0, 4, 0.9));
        helper.runAtTickTime(26, () -> {
            player.setGameMode(GameType.SURVIVAL);
            boar.setTarget(player);
            if (weak) {
                // Only now, because getting a target heals it if the players of other tests are near.
                boar.setHealth(boar.getMaxHealth() / 5);
            }
        });
        helper.runAtTickTime(50, () -> helper.assertValueEqual(player.getHealth(), 20F, "health before it can be back"));
        helper.runAtTickTime(90, () -> {
            helper.assertValueEqual(player.getHealth() < 20, weak, "whether it came back");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 300)
    public void itFightsAPlayer(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-2, 0, -2));
        // It notices the player by itself.
        helper.spawn(RazorbackModule.TYPE.entity(), MIDDLE.add(2, 0, 2));
        helper.succeedWhen(() -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "It never hit the player");
            Fixtures.leave(player);
        });
    }

    @GameTest
    public void aColdKillLeavesMeatLeatherAndEssence(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD, false);
        Fixtures.kill(player, Fixtures.beast(helper, RazorbackModule.TYPE, 3, MIDDLE.add(1, 0, 0)));
        int meat = Fixtures.count(helper, Items.PORKCHOP);
        helper.assertTrue(meat >= 2 && meat <= 4, "Expected 2 to 4 porkchops, got " + meat);
        helper.assertTrue(Fixtures.count(helper, Items.LEATHER) >= 1, "No leather");
        helper.assertTrue(Fixtures.count(helper, ModItems.BEAST_ESSENCE) >= 4, "Too little essence");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void lootingAndFireChangeTheMeat(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD, false);
        sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), 3);
        int boars = 40;
        for (int i = 0; i < boars; i++) {
            Fixtures.kill(player, Fixtures.beast(helper, RazorbackModule.TYPE, 1, MIDDLE.add(1, 0, 0)));
        }
        // 3 each without Looting, 4.5 with it. All the meat of a test lies in a few stacks that may have merged.
        int meat = Fixtures.count(helper, Items.PORKCHOP);
        helper.assertTrue(meat > boars * 3.7, "Looting III should bring more meat, but there were " + meat + " from " + boars);
        BeastEntity burning = Fixtures.beast(helper, RazorbackModule.TYPE, 1, MIDDLE.add(1, 0, 0));
        burning.igniteForSeconds(5);
        Fixtures.kill(player, burning);
        helper.assertTrue(Fixtures.count(helper, Items.COOKED_PORKCHOP) >= 2, "A burning one should leave cooked meat");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 120)
    public void fromABookItHitsTwiceAsHardAndIsNeverStuck(GameTestHelper helper) {
        Fixtures.floor(helper);
        wall(helper, 7, 2, 3, Blocks.STONE);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 2, 1));
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(4.5, 2, 3));
        LivingEntity ravager = helper.spawnWithNoFreeWill(EntityTypes.RAVAGER, new Vec3(4.5, 2, 5.5));
        BeastEntity boar = RazorbackModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        Vec3 at = helper.absoluteVec(START);
        boar.snapTo(at.x, at.y, at.z, 0, 0);
        boar.startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(boar);
        player.setLastHurtMob(ravager);
        neverOpens(helper, boar, 100);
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
            LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock());
            Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), player.getMainHandItem().copy());
            arrow.setCritArrow(full);
            golem.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), 2);
            helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), full ? 8F : 2F, "damage, full draw: " + full);
            golem.discard();
        }
        Fixtures.leave(player);
        helper.succeed();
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
    public void aShieldThrowsAwayAndARodPullsNear(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(2, 0, 0));
        BeastEntity beast = Fixtures.beast(helper, RazorbackModule.TYPE, 3, MIDDLE.add(3, 0, 0));
        ItemStack shield = Fixtures.with(Items.SHIELD, RazorbackModule.TYPE, 3);
        PowerEvents.onGuard(player, shield, cow);
        helper.assertValueEqual(cow.getDeltaMovement(), new Vec3(1, 0.4, 0), "throw");
        helper.assertValueEqual(cow.getHealth(), 8F, "health after 2 damage");
        PowerEvents.onGuard(player, shield, beast);
        helper.assertValueEqual(Math.round(beast.getDeltaMovement().x * 100), 33L, "throw of a wild beast, in hundredths");
        PowerEvents.onGuard(player, Fixtures.with(Items.FISHING_ROD, RazorbackModule.TYPE, 3), cow);
        helper.assertTrue(cow.getDeltaMovement().x < -0.2 && cow.getDeltaMovement().x > -0.4, "The rod should pull it near, but not past");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 60)
    public void sprintingButtsAMonsterOnceInAWhile(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, -1));
        player.setItemSlot(EquipmentSlot.CHEST, Fixtures.with(Items.IRON_CHESTPLATE, RazorbackModule.TYPE, 3));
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

    // Setting up

    /** A level III Razorback without a will of its own that has just begun this attack, looking to the south. */
    private static BeastEntity attack(GameTestHelper helper, String name, Vec3 at) {
        BeastEntity boar = helper.spawnWithNoFreeWill(RazorbackModule.TYPE.entity(), at);
        boar.setBeastLevel(3);
        boar.setYBodyRot(0);
        Attack attack = RazorbackModule.TYPE.attacks().stream().filter(one -> one.name().equals(name)).findFirst().orElseThrow();
        Poses.attack(boar, attack);
        return boar;
    }

    private static void neverOpens(GameTestHelper helper, BeastEntity boar, int until) {
        helper.onEachTick(() -> helper.assertFalse(helper.getTick() < until && boar.isOpen(), "It must not be stuck"));
    }

    /** Blocks across the whole test area at this distance to the south. */
    private static void wall(GameTestHelper helper, int z, int fromY, int toY, Block block) {
        for (int x = 0; x < 8; x++) {
            for (int y = fromY; y <= toY; y++) {
                helper.setBlock(x, y, z, block);
            }
        }
    }

    /** Ground 4 blocks higher than usual, this long, with nothing around it. */
    private static void platform(GameTestHelper helper, int length) {
        for (int z = 0; z < length; z++) {
            wall(helper, z, 5, 5, Blocks.STONE);
        }
    }

    /** A player with a level III Razorback in this item. */
    private static ServerPlayer holding(GameTestHelper helper, Item item) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-1, 0, 0));
        player.setItemInHand(InteractionHand.MAIN_HAND, Fixtures.with(item, RazorbackModule.TYPE, 3));
        return player;
    }
}
